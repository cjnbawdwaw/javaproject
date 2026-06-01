package com.courseai.module.course.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.courseai.module.course.entity.Coupon;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface CouponMapper extends BaseMapper<Coupon> {
    @Update("UPDATE t_coupon SET used_count = used_count + 1 WHERE id = #{id} AND used_count < total_count")
    int incrementUsed(Long id);
}
