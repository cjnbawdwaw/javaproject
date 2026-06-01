package com.courseai.module.course.controller;

import com.courseai.common.response.Result;
import com.courseai.module.course.entity.Course;
import com.courseai.module.course.service.BilibiliService;
import com.courseai.module.course.service.BilibiliService.BilibiliVideo;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/bilibili")
@RequiredArgsConstructor
public class BilibiliController {

    private final BilibiliService bilibiliService;

    /**
     * 搜索B站视频
     */
    @GetMapping("/search")
    public Result<List<BilibiliVideo>> search(@RequestParam String keyword,
                                               @RequestParam(defaultValue = "1") int page,
                                               @RequestParam(defaultValue = "20") int size) {
        return Result.success(bilibiliService.search(keyword, page, size));
    }

    /**
     * 获取视频详情
     */
    @GetMapping("/video/{bvid}")
    public Result<BilibiliVideo> getVideoInfo(@PathVariable String bvid) {
        return Result.success(bilibiliService.getVideoInfo(bvid));
    }

    /**
     * 获取合集视频列表
     */
    @GetMapping("/collection/{collectionId}")
    public Result<List<BilibiliVideo>> getCollection(@PathVariable long collectionId) {
        return Result.success(bilibiliService.getCollectionVideos(collectionId));
    }

    /**
     * 将B站视频导入为课程（需管理员权限）
     */
    @PostMapping("/import/video")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Course> importVideo(@RequestBody Map<String, Object> params) {
        String bvid = (String) params.get("bvid");
        Long categoryId = toLong(params.get("categoryId"));
        Long teacherId = toLong(params.get("teacherId"));
        return Result.success(bilibiliService.importAsCourse(bvid, categoryId, teacherId));
    }

    /**
     * 将B站合集导入为课程（需管理员权限）
     */
    @PostMapping("/import/collection")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Course> importCollection(@RequestBody Map<String, Object> params) {
        long collectionId = Long.parseLong(params.get("collectionId").toString());
        String title = (String) params.get("title");
        String desc = (String) params.getOrDefault("description", "");
        Long categoryId = toLong(params.get("categoryId"));
        Long teacherId = toLong(params.get("teacherId"));
        return Result.success(bilibiliService.importCollectionAsCourse(collectionId, title, desc, categoryId, teacherId));
    }

    private Long toLong(Object obj) {
        if (obj == null) return null;
        if (obj instanceof Number) return ((Number) obj).longValue();
        return Long.parseLong(obj.toString());
    }
}
