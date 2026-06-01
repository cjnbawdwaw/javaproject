package com.courseai.module.course.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.courseai.module.course.entity.UserCoupon;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

@Mapper
public interface UserCouponMapper extends BaseMapper<UserCoupon> {

    @Select("SELECT COUNT(*) FROM t_user_coupon WHERE user_id = #{userId} AND coupon_id = #{couponId} AND deleted = 0")
    int countByUserAndCoupon(Long userId, Long couponId);

    @Select("""
        SELECT CAST(uc.id AS CHAR) as id, uc.coupon_id, uc.status, uc.expire_time, uc.receive_time,
               c.name, c.description, c.type, c.discount_value, c.min_amount, c.valid_days
        FROM t_user_coupon uc
        LEFT JOIN t_coupon c ON uc.coupon_id = c.id AND c.deleted = 0
        WHERE uc.user_id = #{userId} AND uc.deleted = 0
        ORDER BY uc.create_time DESC
    """)
    List<Map<String, Object>> selectByUser(Long userId);
}
