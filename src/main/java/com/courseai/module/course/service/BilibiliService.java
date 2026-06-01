package com.courseai.module.course.service;

import cn.hutool.core.util.StrUtil;
import com.courseai.module.course.entity.Chapter;
import com.courseai.module.course.entity.Course;
import com.courseai.module.course.mapper.ChapterMapper;
import com.courseai.module.course.mapper.CourseMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class BilibiliService {

    private final CourseMapper courseMapper;
    private final ChapterMapper chapterMapper;

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10)).build();
    private static final String UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36";
    private static final ObjectMapper MAPPER = new ObjectMapper();

    public List<BilibiliVideo> search(String keyword, int page, int size) {
        String url = "https://api.bilibili.com/x/web-interface/search/all/v2?keyword="
                + urlEncode(keyword) + "&page=" + page + "&page_size=" + Math.min(size, 50);
        try {
            String body = httpGet(url);
            JsonNode root = MAPPER.readTree(body);
            if (root.get("code").asInt() != 0) return Collections.emptyList();

            JsonNode results = root.at("/data/result");
            if (results == null || results.isArray()) {
                // /search/all/v2 returns grouped results
                results = root.at("/data/result");
                if (results.isArray()) {
                    // Find video type results
                    for (JsonNode group : results) {
                        if ("video".equals(safeStr(group, "result_type"))) {
                            results = group.get("data");
                            break;
                        }
                    }
                }
            }
            if (results == null || !results.isArray()) return Collections.emptyList();

            List<BilibiliVideo> list = new ArrayList<>();
            for (JsonNode v : results) {
                BilibiliVideo bv = new BilibiliVideo();
                bv.setBvid(safeStr(v, "bvid"));
                bv.setAid(safeLong(v, "aid"));
                bv.setTitle(cleanHtml(safeStr(v, "title")));
                bv.setDescription(cleanHtml(safeStr(v, "description")));
                bv.setCover(fixUrl(safeStr(v, "pic")));
                bv.setDuration(parseDuration(safeStr(v, "duration")));
                bv.setPlayCount(safeLong(v, "play"));
                bv.setAuthor(safeStr(v, "author"));
                bv.setMid(safeLong(v, "mid"));
                list.add(bv);
            }
            return list;
        } catch (Exception e) {
            log.error("B站搜索失败: {}", keyword, e);
            return Collections.emptyList();
        }
    }

    public BilibiliVideo getVideoInfo(String bvid) {
        String url = "https://api.bilibili.com/x/web-interface/view?bvid=" + bvid;
        try {
            String body = httpGet(url);
            JsonNode data = MAPPER.readTree(body).get("data");
            if (data == null) return null;

            BilibiliVideo bv = new BilibiliVideo();
            bv.setBvid(safeStr(data, "bvid"));
            bv.setAid(safeLong(data, "aid"));
            bv.setTitle(safeStr(data, "title"));
            bv.setDescription(safeStr(data, "desc"));
            bv.setCover(fixUrl(safeStr(data, "pic")));
            bv.setDuration(data.path("duration").asInt());
            bv.setAuthor(data.at("/owner/name").asText(""));
            bv.setMid(data.at("/owner/mid").asLong());

            JsonNode pages = data.get("pages");
            if (pages != null && pages.isArray() && pages.size() > 0) {
                List<BilibiliVideo.Page> pageList = new ArrayList<>();
                for (JsonNode p : pages) {
                    BilibiliVideo.Page pageObj = new BilibiliVideo.Page();
                    pageObj.setCid(p.get("cid").asLong());
                    pageObj.setPage(p.get("page").asInt());
                    pageObj.setTitle(p.get("part").asText(""));
                    pageObj.setDuration(p.get("duration").asInt());
                    pageList.add(pageObj);
                }
                bv.setPages(pageList);
            }
            return bv;
        } catch (Exception e) {
            log.error("获取B站视频信息失败: {}", bvid, e);
            return null;
        }
    }

    public List<BilibiliVideo> getCollectionVideos(long collectionId) {
        String url = "https://api.bilibili.com/x/polymer/web-space/seasons_series?season_id="
                + collectionId + "&page_size=100";
        try {
            String body = httpGet(url);
            JsonNode root = MAPPER.readTree(body);
            if (root.get("code").asInt() != 0) return Collections.emptyList();

            JsonNode archives = root.at("/data/archives");
            if (archives == null || !archives.isArray()) return Collections.emptyList();

            List<BilibiliVideo> list = new ArrayList<>();
            for (JsonNode a : archives) {
                BilibiliVideo bv = new BilibiliVideo();
                bv.setBvid(safeStr(a, "bvid"));
                bv.setAid(safeLong(a, "aid"));
                bv.setTitle(safeStr(a, "title"));
                bv.setCover(fixUrl(safeStr(a, "pic")));
                bv.setDuration(a.path("duration").asInt());
                bv.setAuthor(a.at("/owner/name").asText(""));
                list.add(bv);
            }
            return list;
        } catch (Exception e) {
            log.error("获取B站合集失败: {}", collectionId, e);
            return Collections.emptyList();
        }
    }

    @Transactional
    public Course importAsCourse(String bvid, Long categoryId, Long teacherId) {
        BilibiliVideo video = getVideoInfo(bvid);
        if (video == null) throw new RuntimeException("获取视频信息失败: " + bvid);

        Course course = new Course();
        course.setTitle(video.getTitle());
        course.setDescription(video.getDescription() != null ? video.getDescription() : "");
        course.setCover(video.getCover());
        course.setCategoryId(categoryId);
        course.setTeacherId(teacherId);
        course.setPrice(BigDecimal.ZERO);
        course.setOriginalPrice(BigDecimal.ZERO);
        course.setStatus(1);
        course.setDifficulty(1);
        course.setTotalDuration(video.getDuration());
        course.setTags("B站," + (video.getAuthor() != null ? video.getAuthor() : ""));
        course.setSort(0);

        if (video.getPages() != null) {
            course.setTotalChapters(video.getPages().size());
            int totalDur = video.getPages().stream().mapToInt(BilibiliVideo.Page::getDuration).sum();
            course.setTotalDuration(totalDur);
        }

        courseMapper.insert(course);

        if (video.getPages() != null) {
            int sort = 1;
            for (BilibiliVideo.Page page : video.getPages()) {
                Chapter ch = new Chapter();
                ch.setCourseId(course.getId());
                ch.setTitle(page.getTitle());
                ch.setDuration(page.getDuration());
                ch.setSort(sort++);
                ch.setStatus(1);
                ch.setVideoUrl("bilibili://" + bvid + "?p=" + page.getPage() + "&cid=" + page.getCid());
                chapterMapper.insert(ch);
            }
        }

        log.info("从B站导入课程成功: {} -> courseId={}", video.getTitle(), course.getId());
        return course;
    }

    @Transactional
    public Course importCollectionAsCourse(long collectionId, String courseTitle,
                                            String description, Long categoryId, Long teacherId) {
        List<BilibiliVideo> videos = getCollectionVideos(collectionId);
        if (videos.isEmpty()) throw new RuntimeException("合集为空: " + collectionId);

        String cover = videos.get(0).getCover();

        Course course = new Course();
        course.setTitle(courseTitle);
        course.setDescription(description != null ? description : "");
        course.setCover(cover);
        course.setCategoryId(categoryId);
        course.setTeacherId(teacherId);
        course.setPrice(BigDecimal.ZERO);
        course.setOriginalPrice(BigDecimal.ZERO);
        course.setStatus(1);
        course.setDifficulty(1);
        course.setTotalChapters(videos.size());
        course.setTotalDuration(videos.stream().mapToInt(BilibiliVideo::getDuration).sum());
        course.setSort(0);
        courseMapper.insert(course);

        int sort = 1;
        for (BilibiliVideo v : videos) {
            Chapter ch = new Chapter();
            ch.setCourseId(course.getId());
            ch.setTitle(v.getTitle());
            ch.setDuration(v.getDuration());
            ch.setSort(sort++);
            ch.setStatus(1);
            ch.setVideoUrl("bilibili://" + v.getBvid());
            chapterMapper.insert(ch);
        }
        log.info("从B站合集导入课程成功: {} -> courseId={}, 共{}集", courseTitle, course.getId(), videos.size());
        return course;
    }

    // ==================== helpers ====================

    private String httpGet(String url) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("User-Agent", UA)
                .header("Referer", "https://www.bilibili.com")
                .header("Cookie", "buvid3=auto; fingerprint=auto; buvid4=auto")
                .header("Accept", "application/json, text/plain, */*")
                .header("Accept-Language", "zh-CN,zh;q=0.9")
                .timeout(Duration.ofSeconds(10))
                .GET().build();
        HttpResponse<String> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
        return resp.body();
    }

    private String urlEncode(String s) {
        try { return java.net.URLEncoder.encode(s, java.nio.charset.StandardCharsets.UTF_8); }
        catch (Exception e) { return s; }
    }

    private String fixUrl(String url) {
        if (url == null || url.isEmpty()) return "";
        if (url.startsWith("//")) return "https:" + url;
        return url;
    }

    private String cleanHtml(String s) {
        if (s == null) return "";
        return s.replaceAll("<[^>]+>", "").replaceAll("&amp;", "&")
                .replaceAll("&lt;", "<").replaceAll("&gt;", ">")
                .replaceAll("&quot;", "\"").replaceAll("&nbsp;", " ");
    }

    private int parseDuration(String d) {
        if (StrUtil.isBlank(d)) return 0;
        String[] parts = d.split(":");
        if (parts.length == 2) return Integer.parseInt(parts[0]) * 60 + Integer.parseInt(parts[1]);
        if (parts.length == 3) return Integer.parseInt(parts[0]) * 3600 + Integer.parseInt(parts[1]) * 60 + Integer.parseInt(parts[2]);
        return 0;
    }

    private String safeStr(JsonNode node, String field) {
        JsonNode val = node.get(field);
        return val != null && !val.isNull() ? val.asText("") : "";
    }

    private Long safeLong(JsonNode node, String field) {
        JsonNode val = node.get(field);
        return val != null && !val.isNull() ? val.asLong() : null;
    }

    // ==================== DTO ====================

    @lombok.Data
    public static class BilibiliVideo {
        private String bvid;
        private Long aid;
        private String title;
        private String description;
        private String cover;
        private int duration;
        @com.fasterxml.jackson.annotation.JsonIgnore
        private Long playCount;
        private String author;
        private Long mid;
        private List<Page> pages;

        @lombok.Data
        public static class Page {
            private Long cid;
            private int page;
            private String title;
            private int duration;
        }
    }
}
