package com.courseai.module.order.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.courseai.module.course.entity.CoursePurchase;
import com.courseai.module.course.mapper.CoursePurchaseMapper;
import com.courseai.module.order.vo.OrderVO;
import com.courseai.module.points.entity.PointsRedemption;
import com.courseai.module.points.mapper.PointsRedemptionMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private final CoursePurchaseMapper coursePurchaseMapper;
    private final PointsRedemptionMapper pointsRedemptionMapper;

    public long countByUser(Long userId) {
        long count = coursePurchaseMapper.selectCount(
                new LambdaQueryWrapper<CoursePurchase>().eq(CoursePurchase::getUserId, userId));
        count += pointsRedemptionMapper.selectCount(
                new LambdaQueryWrapper<PointsRedemption>().eq(PointsRedemption::getUserId, userId));
        return count;
    }

    public List<OrderVO> getUserOrders(Long userId, int page, int size) {
        List<OrderVO> all = new ArrayList<>();

        // 课程购买订单
        Page<CoursePurchase> cpPage = new Page<>(page, size);
        coursePurchaseMapper.selectPage(cpPage,
                new LambdaQueryWrapper<CoursePurchase>()
                        .eq(CoursePurchase::getUserId, userId)
                        .orderByDesc(CoursePurchase::getCreateTime));
        for (CoursePurchase cp : cpPage.getRecords()) {
            OrderVO vo = new OrderVO();
            vo.setId(cp.getId());
            vo.setOrderType("course");
            vo.setOrderNo(cp.getOrderNo());
            vo.setItemName("课程购买");
            vo.setAmount(cp.getAmount());
            vo.setPayStatus(cp.getPayStatus());
            vo.setOrderTime(cp.getCreateTime());
            all.add(vo);
        }

        // 积分兑换订单
        Page<PointsRedemption> prPage = new Page<>(page, size);
        pointsRedemptionMapper.selectPage(prPage,
                new LambdaQueryWrapper<PointsRedemption>()
                        .eq(PointsRedemption::getUserId, userId)
                        .orderByDesc(PointsRedemption::getCreateTime));
        for (PointsRedemption pr : prPage.getRecords()) {
            OrderVO vo = new OrderVO();
            vo.setId(pr.getId());
            vo.setOrderType("points");
            vo.setItemName(pr.getProductName());
            vo.setPointsCost(pr.getPointsCost());
            vo.setPayStatus(1);
            vo.setOrderTime(pr.getCreateTime());
            all.add(vo);
        }

        // 合并后按时间倒序
        all.sort(Comparator.comparing(OrderVO::getOrderTime, Comparator.nullsLast(Comparator.reverseOrder())));
        return all;
    }
}
