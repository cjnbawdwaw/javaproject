package com.courseai.common.response;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum ResultCode {

    SUCCESS(200, "操作成功"),
    BAD_REQUEST(400, "请求参数错误"),
    UNAUTHORIZED(401, "未授权，请先登录"),
    FORBIDDEN(403, "无权限访问"),
    NOT_FOUND(404, "资源不存在"),
    METHOD_NOT_ALLOWED(405, "请求方法不允许"),
    CONFLICT(409, "资源冲突"),
    TOO_MANY_REQUESTS(429, "请求过于频繁"),

    // 用户模块 1xxx
    USER_NOT_FOUND(1001, "用户不存在"),
    USER_PASSWORD_ERROR(1002, "密码错误"),
    USER_ACCOUNT_LOCKED(1003, "账号已被锁定"),
    USER_ACCOUNT_EXISTS(1004, "账号已存在"),
    USER_CODE_ERROR(1005, "验证码错误"),
    USER_TOKEN_EXPIRED(1006, "Token已过期"),
    USER_TOKEN_INVALID(1007, "Token无效"),

    // 课程模块 2xxx
    COURSE_NOT_FOUND(2001, "课程不存在"),
    COURSE_PURCHASED(2002, "已购买该课程"),
    COURSE_NOT_PURCHASED(2003, "未购买该课程"),
    COURSE_OFFLINE(2004, "课程已下架"),

    // 学习模块 3xxx
    LEARNING_PROGRESS_ERROR(3001, "学习进度保存失败"),
    LEARNING_RECORD_NOT_FOUND(3002, "学习记录不存在"),
    CHECK_IN_REPEAT(3003, "今日已签到"),

    // 问答模块 4xxx
    QA_QUESTION_EMPTY(4001, "问题不能为空"),
    QA_KNOWLEDGE_NOT_FOUND(4002, "未找到相关知识"),
    QA_STREAM_ERROR(4003, "流式问答异常"),
    QA_DOCUMENT_PARSE_ERROR(4004, "文档解析失败"),

    // 积分模块 5xxx
    POINTS_INSUFFICIENT(5001, "积分不足"),
    POINTS_PRODUCT_NOT_FOUND(5002, "商品不存在"),
    POINTS_PRODUCT_OFFLINE(5003, "商品已下架"),
    POINTS_PRODUCT_OUT_OF_STOCK(5004, "商品库存不足"),
    POINTS_REDEMPTION_NOT_FOUND(5005, "兑换记录不存在"),
    POINTS_EARNED(5006, "积分已发放"),

    // 系统模块 9xxx
    INTERNAL_ERROR(500, "服务器内部错误"),
    RATE_LIMIT_ERROR(9001, "系统繁忙，请稍后重试"),
    FILE_UPLOAD_ERROR(9002, "文件上传失败"),
    SERVICE_UNAVAILABLE(9003, "服务暂不可用");

    private final Integer code;
    private final String message;
}
