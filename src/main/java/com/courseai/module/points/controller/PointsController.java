package com.courseai.module.points.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.courseai.common.response.PageResult;
import com.courseai.common.response.Result;
import com.courseai.module.points.entity.PointsProduct;
import com.courseai.module.points.entity.PointsRedemption;
import com.courseai.module.points.entity.UserProps;
import com.courseai.module.points.service.PointsService;
import com.courseai.security.utils.SecurityContextUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/points")
@RequiredArgsConstructor
public class PointsController {

    private final PointsService pointsService;

    // ==================== 用户端 ====================

    @GetMapping("/earning-rules")
    public Result<List<Map<String, Object>>> earningRules() {
        List<Map<String, Object>> rules = new ArrayList<>();

        Map<String, Object> r1 = new LinkedHashMap<>();
        r1.put("action", "每日签到");
        r1.put("points", "5 + 连续签到奖励（2~15）");
        r1.put("total", "5~20");
        r1.put("icon", "Sunny");
        r1.put("daily", true);
        rules.add(r1);

        Map<String, Object> r2 = new LinkedHashMap<>();
        r2.put("action", "购买课程");
        r2.put("points", "课程价格的10%");
        r2.put("total", "每¥10 = 1积分");
        r2.put("icon", "ShoppingCart");
        r2.put("daily", false);
        rules.add(r2);

        Map<String, Object> r3 = new LinkedHashMap<>();
        r3.put("action", "完成章节学习");
        r3.put("points", "2");
        r3.put("total", "2积分/章");
        r3.put("icon", "Reading");
        r3.put("daily", false);
        rules.add(r3);

        return Result.success(rules);
    }

    @GetMapping("/balance")
    public Result<Integer> balance() {
        Long userId = SecurityContextUtils.getCurrentUserId();
        return Result.success(pointsService.getUserPoints(userId));
    }

    @GetMapping("/products")
    public Result<List<PointsProduct>> products() {
        return Result.success(pointsService.getAvailableProducts());
    }

    @PostMapping("/redeem")
    public Result<Void> redeem(@RequestBody Map<String, Object> body) {
        Long userId = SecurityContextUtils.getCurrentUserId();
        Long productId = Long.valueOf(body.get("productId").toString());
        pointsService.redeemProduct(userId, productId);
        return Result.success("兑换成功", null);
    }

    @GetMapping("/redemption-history")
    public Result<PageResult<PointsRedemption>> redemptionHistory(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        Long userId = SecurityContextUtils.getCurrentUserId();
        Page<PointsRedemption> p = pointsService.getRedemptionHistory(userId, page, size);
        return Result.success(PageResult.of(p.getTotal(), p.getCurrent(), p.getSize(), p.getRecords()));
    }

    // ==================== 道具背包 ====================

    @GetMapping("/props")
    public Result<List<UserProps>> myProps() {
        Long userId = SecurityContextUtils.getCurrentUserId();
        return Result.success(pointsService.getUserProps(userId));
    }

    @GetMapping("/props/equipped")
    public Result<Map<String, String>> equippedProps() {
        Long userId = SecurityContextUtils.getCurrentUserId();
        return Result.success(pointsService.getEquippedProps(userId));
    }

    @PostMapping("/props/equip/{id}")
    public Result<Void> equipProp(@PathVariable Long id) {
        Long userId = SecurityContextUtils.getCurrentUserId();
        pointsService.equipProp(userId, id);
        return Result.success();
    }

    @PostMapping("/props/unequip/{id}")
    public Result<Void> unequipProp(@PathVariable Long id) {
        Long userId = SecurityContextUtils.getCurrentUserId();
        pointsService.unequipProp(userId, id);
        return Result.success();
    }

    // ==================== 管理端 ====================

    @GetMapping("/admin/products")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<List<PointsProduct>> adminProducts() {
        return Result.success(pointsService.getAllProducts());
    }

    @PostMapping("/admin/product")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<PointsProduct> createProduct(@RequestBody PointsProduct product) {
        return Result.success(pointsService.createProduct(product));
    }

    @PutMapping("/admin/product")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<PointsProduct> updateProduct(@RequestBody PointsProduct product) {
        return Result.success(pointsService.updateProduct(product));
    }

    @DeleteMapping("/admin/product/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> deleteProduct(@PathVariable Long id) {
        pointsService.deleteProduct(id);
        return Result.success();
    }

    @PostMapping("/admin/award")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> awardPoints(@RequestBody Map<String, Object> body) {
        Long userId = Long.valueOf(body.get("userId").toString());
        Integer points = Integer.valueOf(body.get("points").toString());
        String remark = (String) body.getOrDefault("remark", "管理员调整");
        pointsService.changePoints(userId, points, 5, remark, null);
        return Result.success("积分调整成功", null);
    }

    @GetMapping("/admin/redemptions")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<PageResult<PointsRedemption>> adminRedemptions(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        Page<PointsRedemption> p = pointsService.getAllRedemptions(page, size);
        return Result.success(PageResult.of(p.getTotal(), p.getCurrent(), p.getSize(), p.getRecords()));
    }
}
