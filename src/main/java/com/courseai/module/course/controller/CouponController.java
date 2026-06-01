package com.courseai.module.course.controller;

import com.courseai.common.response.Result;
import com.courseai.module.course.entity.Coupon;
import com.courseai.module.course.service.CouponService;
import com.courseai.security.utils.SecurityContextUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/coupon")
@RequiredArgsConstructor
public class CouponController {

    private final CouponService couponService;

    // ==================== 用户端 ====================

    @GetMapping("/my")
    public Result<List<Map<String, Object>>> myCoupons() {
        Long userId = SecurityContextUtils.getCurrentUserId();
        return Result.success(couponService.getUserCoupons(userId));
    }

    @PostMapping("/claim/{couponId}")
    public Result<Void> claim(@PathVariable Long couponId) {
        Long userId = SecurityContextUtils.getCurrentUserId();
        couponService.claimCoupon(userId, couponId);
        return Result.success();
    }

    @PostMapping("/use")
    public Result<Map<String, Object>> use(@RequestParam Long userCouponId,
                                            @RequestParam BigDecimal orderAmount) {
        Long userId = SecurityContextUtils.getCurrentUserId();
        BigDecimal discount = couponService.useCoupon(userId, userCouponId, orderAmount);
        return Result.success(Map.of("discount", discount));
    }

    @GetMapping("/available")
    public Result<List<Coupon>> available() {
        List<Coupon> list = couponService.getAllCoupons();
        List<Coupon> available = list.stream()
                .filter(c -> c.getStatus() == 1 && c.getUsedCount() < c.getTotalCount())
                .toList();
        return Result.success(available);
    }

    // ==================== 管理端 ====================

    @GetMapping("/admin/list")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<List<Coupon>> list() {
        return Result.success(couponService.getAllCoupons());
    }

    @PostMapping("/admin/create")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Coupon> create(@RequestBody Coupon coupon) {
        return Result.success(couponService.createCoupon(coupon));
    }

    @PutMapping("/admin/update")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Coupon> update(@RequestBody Coupon coupon) {
        return Result.success(couponService.updateCoupon(coupon));
    }

    @DeleteMapping("/admin/delete/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> delete(@PathVariable Long id) {
        couponService.deleteCoupon(id);
        return Result.success();
    }
}
