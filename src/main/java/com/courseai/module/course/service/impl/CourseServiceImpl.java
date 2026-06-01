package com.courseai.module.course.service.impl;

import cn.hutool.core.bean.BeanUtil;
import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.SortOrder;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.search.Hit;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.courseai.common.constant.Constants;
import com.courseai.common.exception.BusinessException;
import com.courseai.common.response.PageResult;
import com.courseai.common.response.ResultCode;
import com.courseai.common.utils.RedisUtils;
import com.courseai.module.course.dto.CourseQueryDTO;
import com.courseai.module.course.entity.*;
import com.courseai.module.course.mapper.*;
import com.courseai.module.course.service.CourseService;
import com.courseai.module.course.vo.CourseDetailVO;
import com.courseai.module.points.service.PointsService;
import com.courseai.module.course.vo.CourseDetailVO.ChapterVO;
import com.courseai.module.course.vo.CourseVO;
import com.courseai.module.user.entity.User;
import com.courseai.module.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CourseServiceImpl implements CourseService {

    private final CourseMapper courseMapper;
    private final CategoryMapper categoryMapper;
    private final ChapterMapper chapterMapper;
    private final CoursePurchaseMapper purchaseMapper;
    private final UserMapper userMapper;
    private final RedisUtils redisUtils;
    private final ElasticsearchClient esClient;
    private final PointsService pointsService;

    @Override
    public PageResult<CourseVO> queryCourses(CourseQueryDTO dto, Long userId) {
        String cacheKey = Constants.COURSE_LIST_CACHE + dto.hashCode();
        String cached = redisUtils.get(cacheKey);

        Page<Course> page = new Page<>(dto.getPage(), dto.getSize());
        LambdaQueryWrapper<Course> wrapper = new LambdaQueryWrapper<Course>()
                .eq(Course::getStatus, 1);
        if (dto.getCategoryId() != null) wrapper.eq(Course::getCategoryId, dto.getCategoryId());
        if (dto.getDifficulty() != null) wrapper.eq(Course::getDifficulty, dto.getDifficulty());
        if (dto.getKeyword() != null && !dto.getKeyword().isEmpty()) {
            wrapper.and(w -> w.like(Course::getTitle, dto.getKeyword()).or().like(Course::getDescription, dto.getKeyword()));
        }
        String orderDir = "ASC".equalsIgnoreCase(dto.getOrderDir()) ? "ASC" : "DESC";
        switch (dto.getOrderBy() != null ? dto.getOrderBy() : "") {
            case "price": wrapper.orderBy(true, "ASC".equals(orderDir), Course::getPrice); break;
            case "rating": wrapper.orderBy(true, "ASC".equals(orderDir), Course::getRating); break;
            case "students": wrapper.orderBy(true, "ASC".equals(orderDir), Course::getTotalStudents); break;
            case "createTime": wrapper.orderByDesc(Course::getCreateTime); break;
            default: wrapper.orderByDesc(Course::getSort).orderByDesc(Course::getCreateTime);
        }
        Page<Course> result = courseMapper.selectPage(page, wrapper);

        List<CourseVO> vos = result.getRecords().stream()
                .map(this::convertToVO)
                .collect(Collectors.toList());

        // 设置购买状态
        if (userId != null) {
            Set<Long> purchasedIds = purchaseMapper.selectPurchasedCourseIds(userId);
            vos.forEach(vo -> vo.setPurchased(purchasedIds.contains(vo.getId())));
        }

        PageResult<CourseVO> pageResult = PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), vos);

        // 缓存10分钟
        redisUtils.set(cacheKey, cn.hutool.json.JSONUtil.toJsonStr(pageResult), 10, TimeUnit.MINUTES);

        return pageResult;
    }

    @Override
    public CourseDetailVO getCourseDetail(Long courseId, Long userId) {
        String cacheKey = Constants.COURSE_DETAIL_CACHE + courseId;
        String cached = redisUtils.get(cacheKey);

        CourseDetailVO detail;

        Course course = courseMapper.selectById(courseId);
        if (course == null || course.getStatus() == 2) {
            throw new BusinessException(ResultCode.COURSE_NOT_FOUND);
        }

        detail = convertToDetail(course);

        // 获取章节
        List<Chapter> chapters = chapterMapper.selectByCourseId(courseId);
        detail.setChapters(chapters.stream().map(c -> {
            ChapterVO cv = new ChapterVO();
            cv.setId(c.getId());
            cv.setTitle(c.getTitle());
            cv.setDescription(c.getDescription());
            cv.setVideoUrl(c.getVideoUrl());
            cv.setDuration(c.getDuration());
            cv.setSort(c.getSort());
            cv.setResourceUrl(c.getResourceUrl());
            cv.setCompleted(false);
            return cv;
        }).collect(Collectors.toList()));

        // 检查是否已购买
        if (userId != null) {
            boolean purchased = isPurchased(userId, courseId);
            detail.setPurchased(purchased);
        }

        redisUtils.set(cacheKey, cn.hutool.json.JSONUtil.toJsonStr(detail), 30, TimeUnit.MINUTES);
        return detail;
    }

    @Override
    public List<Category> getCategories() {
        return categoryMapper.selectList(new LambdaQueryWrapper<Category>()
                .eq(Category::getStatus, 1)
                .orderByAsc(Category::getSort));
    }

    @Override
    public List<Category> getCategoryTree() {
        List<Category> all = getCategories();
        Map<Long, List<Category>> parentMap = all.stream()
                .collect(Collectors.groupingBy(c -> c.getParentId() != null ? c.getParentId() : 0L));

        return all.stream()
                .filter(c -> c.getParentId() == null || c.getParentId() == 0)
                .peek(c -> c.setSubCategories(parentMap.getOrDefault(c.getId(), Collections.emptyList())))
                .collect(Collectors.toList());
    }

    @Override
    public PageResult<CourseVO> searchCourses(String keyword, int page, int size, Long userId) {
        try {
            SearchResponse<CourseDocument> response = esClient.search(s -> s
                    .index("courseai_courses")
                    .from((page - 1) * size)
                    .size(size)
                    .query(q -> q
                            .multiMatch(m -> m
                                    .fields("title^3", "description", "tags", "categoryName", "teacherName")
                                    .query(keyword)
                            )
                    )
                    .sort(so -> so.field(f -> f.field("_score").order(SortOrder.Desc))),
                    CourseDocument.class
            );

            List<CourseVO> vos = response.hits().hits().stream()
                    .map(Hit::source)
                    .filter(Objects::nonNull)
                    .map(doc -> {
                        CourseVO vo = new CourseVO();
                        vo.setId(doc.getCourseId());
                        vo.setTitle(doc.getTitle());
                        vo.setDescription(doc.getDescription());
                        vo.setCategoryName(doc.getCategoryName());
                        vo.setTeacherName(doc.getTeacherName());
                        vo.setPrice(doc.getPrice());
                        vo.setDifficulty(doc.getDifficulty());
                        vo.setRating(doc.getRating());
                        vo.setTotalStudents(doc.getTotalStudents());
                        vo.setTags(doc.getTags());
                        return vo;
                    })
                    .collect(Collectors.toList());

            long total = response.hits().total() != null ? response.hits().total().value() : 0;

            // 设置购买状态
            if (userId != null) {
                Set<Long> purchasedIds = purchaseMapper.selectPurchasedCourseIds(userId);
                vos.forEach(vo -> vo.setPurchased(purchasedIds.contains(vo.getId())));
            }

            return PageResult.of(total, (long) page, (long) size, vos);

        } catch (Exception e) {
            log.warn("ES搜索异常，回退到数据库搜索", e);
            // 回退到数据库搜索
            CourseQueryDTO dto = new CourseQueryDTO();
            dto.setKeyword(keyword);
            dto.setPage(page);
            dto.setSize(size);
            return queryCourses(dto, userId);
        }
    }

    @Override
    public List<CourseVO> getMyCourses(Long userId) {
        List<CourseVO> vos = courseMapper.selectUserCourses(userId).stream()
                .map(this::convertToVO)
                .collect(Collectors.toList());
        vos.forEach(vo -> vo.setPurchased(true));
        return vos;
    }

    @Override
    @Transactional
    public void purchaseCourse(Long userId, Long courseId) {
        // 检查是否已购买
        if (isPurchased(userId, courseId)) {
            throw new BusinessException(ResultCode.COURSE_PURCHASED);
        }

        Course course = courseMapper.selectById(courseId);
        if (course == null) {
            throw new BusinessException(ResultCode.COURSE_NOT_FOUND);
        }

        // 创建购买记录
        CoursePurchase purchase = new CoursePurchase();
        purchase.setUserId(userId);
        purchase.setCourseId(courseId);
        purchase.setAmount(course.getPrice());
        purchase.setOrderNo(generateOrderNo());
        purchase.setPayStatus(1); // 简化处理，直接支付成功
        purchase.setPayTime(LocalDateTime.now());
        purchaseMapper.insert(purchase);

        // 更新课程学习人数
        courseMapper.incrementStudents(courseId);

        // 购买课程积分奖励（每¥10 = 1积分）
        if (course.getPrice() != null && course.getPrice().compareTo(BigDecimal.ZERO) > 0) {
            int earnPoints = course.getPrice().intValue() / 10;
            if (earnPoints > 0) {
                pointsService.changePoints(userId, earnPoints, 2,
                        "购买课程: " + course.getTitle(),
                        String.valueOf(purchase.getId()));
            }
        }

        // 清除缓存
        redisUtils.delete(Constants.COURSE_DETAIL_CACHE + courseId);
    }

    @Override
    public boolean isPurchased(Long userId, Long courseId) {
        return purchaseMapper.countByUserAndCourse(userId, courseId) > 0;
    }

    private CourseVO convertToVO(Course course) {
        CourseVO vo = new CourseVO();
        BeanUtil.copyProperties(course, vo);

        if (course.getCategoryId() != null) {
            Category category = categoryMapper.selectById(course.getCategoryId());
            if (category != null) {
                vo.setCategoryName(category.getName());
            }
        }

        if (course.getTeacherId() != null) {
            User teacher = userMapper.selectById(course.getTeacherId());
            if (teacher != null) {
                vo.setTeacherName(teacher.getNickname());
            }
        }

        return vo;
    }

    private CourseDetailVO convertToDetail(Course course) {
        CourseDetailVO vo = new CourseDetailVO();
        BeanUtil.copyProperties(course, vo);

        if (course.getCategoryId() != null) {
            Category category = categoryMapper.selectById(course.getCategoryId());
            if (category != null) vo.setCategoryName(category.getName());
        }
        if (course.getTeacherId() != null) {
            User teacher = userMapper.selectById(course.getTeacherId());
            if (teacher != null) vo.setTeacherName(teacher.getNickname());
        }

        return vo;
    }

    private String generateOrderNo() {
        return "CO" + System.currentTimeMillis() + String.format("%06d", new Random().nextInt(999999));
    }

    // ==================== ES 同步 ====================

    @Override
    public void syncCourseToEs(Course course) {
        try {
            Category category = null;
            User teacher = null;
            if (course.getCategoryId() != null) category = categoryMapper.selectById(course.getCategoryId());
            if (course.getTeacherId() != null) teacher = userMapper.selectById(course.getTeacherId());

            CourseDocument doc = CourseDocument.builder()
                    .id(String.valueOf(course.getId()))
                    .courseId(course.getId())
                    .title(course.getTitle())
                    .description(course.getDescription())
                    .categoryName(category != null ? category.getName() : "")
                    .teacherName(teacher != null ? teacher.getNickname() : "")
                    .price(course.getPrice())
                    .difficulty(course.getDifficulty())
                    .rating(course.getRating())
                    .totalStudents(course.getTotalStudents())
                    .tags(course.getTags())
                    .build();

            esClient.index(i -> i.index("courseai_courses")
                    .id(doc.getId())
                    .document(doc));
            log.debug("ES indexed course: {}", course.getId());
        } catch (Exception e) {
            log.warn("ES sync failed for course {}: {}", course.getId(), e.getMessage());
        }
    }

    @Override
    public void deleteCourseFromEs(Long courseId) {
        try {
            esClient.delete(d -> d.index("courseai_courses").id(String.valueOf(courseId)));
            log.debug("ES deleted course: {}", courseId);
        } catch (Exception e) {
            log.warn("ES delete failed for course {}: {}", courseId, e.getMessage());
        }
    }

    @Override
    public int syncAllCoursesToEs() {
        List<Course> all = courseMapper.selectList(null);
        int count = 0;
        for (Course c : all) {
            try {
                syncCourseToEs(c);
                count++;
            } catch (Exception e) {
                log.warn("sync failed for course {}", c.getId());
            }
        }
        log.info("ES bulk synced {}/{} courses", count, all.size());
        return count;
    }
}
