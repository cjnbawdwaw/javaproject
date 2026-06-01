package com.courseai.module.points.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.courseai.common.exception.BusinessException;
import com.courseai.common.response.ResultCode;
import com.courseai.module.points.entity.PointsLog;
import com.courseai.module.points.entity.PointsProduct;
import com.courseai.module.points.entity.PointsRedemption;
import com.courseai.module.points.entity.UserProps;
import com.courseai.module.points.mapper.PointsLogMapper;
import com.courseai.module.points.mapper.PointsProductMapper;
import com.courseai.module.points.mapper.PointsRedemptionMapper;
import com.courseai.module.points.mapper.UserPropsMapper;
import com.courseai.module.user.entity.User;
import com.courseai.module.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class PointsService {

    private final PointsProductMapper productMapper;
    private final PointsRedemptionMapper redemptionMapper;
    private final PointsLogMapper pointsLogMapper;
    private final UserPropsMapper userPropsMapper;
    private final UserMapper userMapper;

    // ==================== 用户端 ====================

    public Integer getUserPoints(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) throw new BusinessException(ResultCode.USER_NOT_FOUND);
        return user.getPoints() != null ? user.getPoints() : 0;
    }

    public List<PointsProduct> getAvailableProducts() {
        return productMapper.selectList(new LambdaQueryWrapper<PointsProduct>()
                .eq(PointsProduct::getStatus, 1)
                .orderByAsc(PointsProduct::getSort)
                .orderByDesc(PointsProduct::getCreateTime));
    }

    @Transactional
    public void redeemProduct(Long userId, Long productId) {
        PointsProduct product = productMapper.selectById(productId);
        if (product == null) throw new BusinessException(ResultCode.POINTS_PRODUCT_NOT_FOUND);
        if (product.getStatus() != 1) throw new BusinessException(ResultCode.POINTS_PRODUCT_OFFLINE);

        if (product.getStock() != -1 && product.getStock() <= 0) {
            throw new BusinessException(ResultCode.POINTS_PRODUCT_OUT_OF_STOCK);
        }

        User user = userMapper.selectById(userId);
        if (user == null) throw new BusinessException(ResultCode.USER_NOT_FOUND);
        int current = user.getPoints() != null ? user.getPoints() : 0;
        if (current < product.getPoints()) {
            throw new BusinessException(ResultCode.POINTS_INSUFFICIENT);
        }

        int affected = productMapper.decrementStock(productId);
        if (affected == 0 && product.getStock() != -1) {
            throw new BusinessException(ResultCode.POINTS_PRODUCT_OUT_OF_STOCK);
        }

        int newBalance = current - product.getPoints();
        user.setPoints(newBalance);
        userMapper.updateById(user);

        // 写兑换记录
        PointsRedemption redemption = new PointsRedemption();
        redemption.setUserId(userId);
        redemption.setProductId(productId);
        redemption.setProductName(product.getName());
        redemption.setProductImage(product.getImage());
        redemption.setPointsCost(product.getPoints());
        redemptionMapper.insert(redemption);

        // 自动写入用户道具背包，并自动装备（同类型旧装备自动卸下）
        String propType = product.getPropType() != null ? product.getPropType() : "";
        if (!propType.isEmpty()) {
            List<UserProps> equipped = userPropsMapper.selectList(new LambdaQueryWrapper<UserProps>()
                    .eq(UserProps::getUserId, userId)
                    .eq(UserProps::getPropType, propType)
                    .eq(UserProps::getIsEquipped, 1));
            for (UserProps e : equipped) {
                e.setIsEquipped(0);
                userPropsMapper.updateById(e);
            }
        }
        UserProps prop = new UserProps();
        prop.setUserId(userId);
        prop.setProductId(productId);
        prop.setProductName(product.getName());
        prop.setPropType(propType);
        prop.setEffectConfig(product.getEffectConfig() != null ? product.getEffectConfig() : "");
        prop.setIsEquipped(propType.isEmpty() ? 0 : 1);
        prop.setExpireTime(LocalDateTime.now().plusDays(10));
        userPropsMapper.insert(prop);

        writeLog(userId, -product.getPoints(), newBalance, 4,
                "兑换道具: " + product.getName(), String.valueOf(redemption.getId()));

        log.info("用户 {} 兑换道具 {}，消耗 {} 积分", userId, product.getName(), product.getPoints());
    }

    public Page<PointsRedemption> getRedemptionHistory(Long userId, int page, int size) {
        Page<PointsRedemption> p = new Page<>(page, size);
        return redemptionMapper.selectPage(p, new LambdaQueryWrapper<PointsRedemption>()
                .eq(PointsRedemption::getUserId, userId)
                .orderByDesc(PointsRedemption::getCreateTime));
    }

    // ==================== 道具背包 ====================

    public List<UserProps> getUserProps(Long userId) {
        return userPropsMapper.selectList(new LambdaQueryWrapper<UserProps>()
                .eq(UserProps::getUserId, userId)
                .orderByDesc(UserProps::getCreateTime));
    }

    public Map<String, String> getEquippedProps(Long userId) {
        List<UserProps> list = userPropsMapper.selectList(new LambdaQueryWrapper<UserProps>()
                .eq(UserProps::getUserId, userId)
                .eq(UserProps::getIsEquipped, 1));
        Map<String, String> map = new LinkedHashMap<>();
        LocalDateTime now = LocalDateTime.now();
        for (UserProps p : list) {
            // 过期自动卸下
            if (p.getExpireTime() != null && p.getExpireTime().isBefore(now)) {
                p.setIsEquipped(0);
                userPropsMapper.updateById(p);
                continue;
            }
            if (p.getPropType() != null && !p.getPropType().isEmpty()) {
                map.put(p.getPropType(), p.getEffectConfig() != null ? p.getEffectConfig() : "{}");
            }
        }
        return map;
    }

    @Transactional
    public void equipProp(Long userId, Long propId) {
        UserProps prop = userPropsMapper.selectById(propId);
        if (prop == null || !prop.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.POINTS_REDEMPTION_NOT_FOUND);
        }
        // 同类型旧装备卸下
        if (prop.getPropType() != null && !prop.getPropType().isEmpty()) {
            List<UserProps> equipped = userPropsMapper.selectList(new LambdaQueryWrapper<UserProps>()
                    .eq(UserProps::getUserId, userId)
                    .eq(UserProps::getPropType, prop.getPropType())
                    .eq(UserProps::getIsEquipped, 1));
            for (UserProps e : equipped) {
                e.setIsEquipped(0);
                userPropsMapper.updateById(e);
            }
        }
        prop.setIsEquipped(1);
        userPropsMapper.updateById(prop);
    }

    @Transactional
    public void unequipProp(Long userId, Long propId) {
        UserProps prop = userPropsMapper.selectById(propId);
        if (prop == null || !prop.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.POINTS_REDEMPTION_NOT_FOUND);
        }
        prop.setIsEquipped(0);
        userPropsMapper.updateById(prop);
    }

    // ==================== 积分变更 ====================

    @Transactional
    public void changePoints(Long userId, int points, int type, String remark, String bizId) {
        User user = userMapper.selectById(userId);
        if (user == null) throw new BusinessException(ResultCode.USER_NOT_FOUND);
        int current = user.getPoints() != null ? user.getPoints() : 0;
        int newBalance = current + points;
        if (newBalance < 0) throw new BusinessException(ResultCode.POINTS_INSUFFICIENT);
        user.setPoints(newBalance);
        userMapper.updateById(user);
        writeLog(userId, points, newBalance, type, remark, bizId);
    }

    private void writeLog(Long userId, int points, int balance, int type, String remark, String bizId) {
        PointsLog log = new PointsLog();
        log.setUserId(userId);
        log.setPoints(points);
        log.setBalance(balance);
        log.setType(type);
        log.setRemark(remark != null ? remark : "");
        log.setBizId(bizId != null ? bizId : "");
        pointsLogMapper.insert(log);
    }

    // ==================== 管理端 ====================

    public List<PointsProduct> getAllProducts() {
        return productMapper.selectList(new LambdaQueryWrapper<PointsProduct>()
                .orderByAsc(PointsProduct::getSort)
                .orderByDesc(PointsProduct::getCreateTime));
    }

    public PointsProduct createProduct(PointsProduct product) {
        productMapper.insert(product);
        return product;
    }

    public PointsProduct updateProduct(PointsProduct product) {
        productMapper.updateById(product);
        return product;
    }

    public void deleteProduct(Long id) {
        productMapper.deleteById(id);
    }

    public Page<PointsRedemption> getAllRedemptions(int page, int size) {
        return redemptionMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<PointsRedemption>()
                        .orderByDesc(PointsRedemption::getCreateTime));
    }
}
