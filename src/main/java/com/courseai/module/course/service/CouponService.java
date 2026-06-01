package com.courseai.module.course.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.courseai.common.exception.BusinessException;
import com.courseai.common.response.ResultCode;
import com.courseai.module.course.entity.Coupon;
import com.courseai.module.course.entity.UserCoupon;
import com.courseai.module.course.mapper.CouponMapper;
import com.courseai.module.course.mapper.UserCouponMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class CouponService {

    private final CouponMapper couponMapper;
    private final UserCouponMapper userCouponMapper;

    // ==================== 管理端 ====================

    public List<Coupon> getAllCoupons() {
        return couponMapper.selectList(new LambdaQueryWrapper<Coupon>()
                .orderByDesc(Coupon::getCreateTime));
    }

    public Coupon createCoupon(Coupon coupon) {
        coupon.setUsedCount(0);
        couponMapper.insert(coupon);
        return coupon;
    }

    public Coupon updateCoupon(Coupon coupon) {
        couponMapper.updateById(coupon);
        return coupon;
    }

    public void deleteCoupon(Long id) {
        couponMapper.deleteById(id);
    }

    // ==================== 用户端 ====================

    public List<Map<String, Object>> getUserCoupons(Long userId) {
        return userCouponMapper.selectByUser(userId);
    }

    @Transactional
    public void claimCoupon(Long userId, Long couponId) {
        Coupon coupon = couponMapper.selectById(couponId);
        if (coupon == null || coupon.getStatus() == 0) {
            throw new BusinessException("优惠券不存在或已下架");
        }
        if (coupon.getUsedCount() >= coupon.getTotalCount()) {
            throw new BusinessException("优惠券已被领完");
        }
        int myCount = userCouponMapper.countByUserAndCoupon(userId, couponId);
        if (myCount >= coupon.getPerUserLimit()) {
            throw new BusinessException("已达到领取上限");
        }

        UserCoupon uc = new UserCoupon();
        uc.setUserId(userId);
        uc.setCouponId(couponId);
        uc.setStatus(0);
        uc.setReceiveTime(LocalDateTime.now());
        uc.setExpireTime(LocalDateTime.now().plusDays(coupon.getValidDays()));
        userCouponMapper.insert(uc);

        couponMapper.incrementUsed(couponId);
    }

    @Transactional
    public BigDecimal useCoupon(Long userId, Long userCouponId, BigDecimal orderAmount) {
        UserCoupon uc = userCouponMapper.selectById(userCouponId);
        if (uc == null || !uc.getUserId().equals(userId)) {
            throw new BusinessException("优惠券不存在");
        }
        if (uc.getStatus() != 0) {
            throw new BusinessException("优惠券已使用或已过期");
        }
        if (uc.getExpireTime().isBefore(LocalDateTime.now())) {
            uc.setStatus(2);
            userCouponMapper.updateById(uc);
            throw new BusinessException("优惠券已过期");
        }

        Coupon coupon = couponMapper.selectById(uc.getCouponId());
        if (coupon == null) throw new BusinessException("优惠券不存在");

        if (orderAmount.compareTo(coupon.getMinAmount()) < 0) {
            throw new BusinessException("订单金额不足，需满¥" + coupon.getMinAmount());
        }

        BigDecimal discount;
        if (coupon.getType() == 2) {
            // 折扣券
            discount = orderAmount.multiply(BigDecimal.ONE.subtract(coupon.getDiscountValue()));
        } else {
            // 满减券
            discount = coupon.getDiscountValue().min(orderAmount);
        }

        uc.setStatus(1);
        uc.setUseTime(LocalDateTime.now());
        userCouponMapper.updateById(uc);

        return discount;
    }
}
