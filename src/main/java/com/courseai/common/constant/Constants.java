package com.courseai.common.constant;

public interface Constants {

    /** Redis Key 前缀 */
    String REDIS_PREFIX = "courseai:";

    /** JWT Token 黑名单前缀 */
    String TOKEN_BLACKLIST = REDIS_PREFIX + "token:blacklist:";

    /** 验证码前缀 */
    String VERIFY_CODE = REDIS_PREFIX + "verify:";

    /** 课程缓存 */
    String COURSE_CACHE = REDIS_PREFIX + "course:";
    String COURSE_LIST_CACHE = REDIS_PREFIX + "course:list:";
    String COURSE_DETAIL_CACHE = REDIS_PREFIX + "course:detail:";

    /** 学习进度缓存 */
    String LEARNING_PROGRESS = REDIS_PREFIX + "learning:progress:";
    String LEARNING_RECORD = REDIS_PREFIX + "learning:record:";

    /** 签到 Bitmap 前缀 */
    String CHECK_IN_BITMAP = REDIS_PREFIX + "checkin:";

    /** 学习排行榜 ZSet Key */
    String LEARNING_RANKING = REDIS_PREFIX + "ranking:learning:daily";
    String LEARNING_RANKING_WEEKLY = REDIS_PREFIX + "ranking:learning:weekly";
    String LEARNING_RANKING_MONTHLY = REDIS_PREFIX + "ranking:learning:monthly";

    /** 用户会话 */
    String USER_SESSION = REDIS_PREFIX + "session:";

    /** 问答缓存 */
    String QA_HISTORY = REDIS_PREFIX + "qa:history:";
    String QA_RATE_LIMIT = REDIS_PREFIX + "qa:rate:";

    /** 积分缓存 */
    String POINTS_PRODUCT_CACHE = REDIS_PREFIX + "points:product:";
    String POINTS_PRODUCT_LIST_CACHE = REDIS_PREFIX + "points:product:list";

    /** MQ 队列/交换机 */
    String MQ_EXCHANGE_LEARNING = "courseai.learning.exchange";
    String MQ_QUEUE_PROGRESS = "courseai.learning.progress.queue";
    String MQ_QUEUE_RECORD = "courseai.learning.record.queue";
    String MQ_QUEUE_LOG = "courseai.log.queue";
    String MQ_ROUTING_KEY_PROGRESS = "learning.progress";
    String MQ_ROUTING_KEY_RECORD = "learning.record";
    String MQ_ROUTING_KEY_LOG = "log.record";

    /** 用户角色 */
    String ROLE_USER = "ROLE_USER";
    String ROLE_ADMIN = "ROLE_ADMIN";
    String ROLE_TEACHER = "ROLE_TEACHER";

    /** 课程状态 */
    Integer COURSE_STATUS_DRAFT = 0;
    Integer COURSE_STATUS_ONLINE = 1;
    Integer COURSE_STATUS_OFFLINE = 2;

    /** 默认分页 */
    Integer DEFAULT_PAGE = 1;
    Integer DEFAULT_SIZE = 20;
    Integer MAX_SIZE = 100;
}
