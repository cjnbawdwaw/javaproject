package com.courseai.module.points.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.courseai.module.points.entity.PointsProduct;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface PointsProductMapper extends BaseMapper<PointsProduct> {

    @Update("UPDATE t_points_product SET stock = stock - 1 WHERE id = #{id} AND (stock > 0 OR stock = -1)")
    int decrementStock(Long id);
}
