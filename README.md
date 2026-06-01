# 课讯智答 CourseAI Q&A — 后端服务

基于 Spring Boot 3.2 的智能教育平台后端，提供课程管理、AI 问答（RAG）、学习追踪、积分商城、优惠券系统等完整业务能力。采用前后端分离架构，通过 JWT 无状态认证 + RESTful API 与 Vue 3 前端交互。

## 目录

- [系统架构](#系统架构)
- [技术栈](#技术栈)
- [项目结构](#项目结构)
- [数据库设计](#数据库设计)
- [API 接口文档](#api-接口文档)
  - [用户模块](#1-用户模块-apiuser)
  - [课程模块](#2-课程模块-apicourse)
  - [学习模块](#3-学习模块-apilearning)
  - [AI 问答模块](#4-ai-问答模块-apiqa)
  - [知识库模块](#5-知识库模块-apiknowledge)
  - [优惠券模块](#6-优惠券模块-apicoupon)
  - [积分模块](#7-积分模块-apipoints)
  - [B站导入模块](#8-b站导入模块-apibilibili)
  - [订单模块](#9-订单模块-apiorder)
  - [管理后台](#10-管理后台-apiadmin)
- [安全设计](#安全设计)
- [核心业务流程](#核心业务流程)
- [Redis 缓存策略](#redis-缓存策略)
- [消息队列架构](#消息队列架构)
- [RAG 检索增强生成](#rag-检索增强生成)
- [Elasticsearch 搜索引擎](#elasticsearch-搜索引擎)
- [配置参考](#配置参考)
- [快速开始](#快速开始)
- [Docker 部署](#docker-部署)
- [开发指南](#开发指南)
- [常见问题](#常见问题)

---

## 系统架构

```
┌─────────────────────────────────────────────────────────────┐
│                       Nginx (端口 80)                        │
│             静态资源 + API 反向代理 + SSE 透传                │
└─────────────┬───────────────────────────────┬───────────────┘
              │                               │
     ┌────────▼────────┐             ┌───────▼────────┐
     │  Vue 3 前端      │             │  Spring Boot   │
     │  (Element Plus)  │             │  后端 :8080     │
     └─────────────────┘             └───────┬────────┘
                                             │
        ┌────────────┬──────────┬────────────┼────────────┬──────────┐
        │            │          │            │            │          │
   ┌────▼───┐  ┌────▼───┐ ┌───▼────┐  ┌───▼────┐  ┌───▼────┐ ┌──▼──────┐
   │ MySQL  │  │ Redis  │ │RabbitMQ│  │  ES    │  │ Milvus │ │  MinIO  │
   │ :3306  │  │ :6379  │ │ :5672  │  │ :9200  │  │ :19530 │ │ :9000   │
   └────────┘  └────────┘ └────────┘  └────────┘  └──┬─────┘ └─────────┘
                                                      │
                                                ┌─────▼──────┐
                                                │    etcd     │
                                                │   :2379    │
                                                └────────────┘

                     ┌──────────────────┐
                     │   RAG 服务        │
                     │ Python FastAPI   │
                     │    :8000          │
                     │ (LLM 问答推理)    │
                     └──────────────────┘
```

**核心交互流**：

1. **用户请求** → Nginx 反向代理 → Spring Boot 后端
2. **学习进度** → RabbitMQ 异步队列 → MySQL 持久化
3. **课程搜索** → Elasticsearch 全文检索（异常回退 MySQL）
4. **AI 问答** → Java 后端 → RAG Python 服务 → Milvus 向量检索 + BM25 → LLM 生成 → SSE 流式返回
5. **知识库文档** → PDF 解析 → 文本分块 → OpenAI Embedding → Milvus 向量存储

---

## 技术栈

### 核心框架

| 类别 | 技术 | 版本 | 选型原因 |
|------|------|------|----------|
| 语言 | Java | 17 | LTS 版本，生态成熟，虚拟线程预备 |
| 框架 | Spring Boot | 3.2.5 | 最新稳定版，原生支持 GraalVM、虚拟线程 |
| ORM | MyBatis-Plus | 3.5.6 | 零 SQL  CRUD + 逻辑删除 + 自动填充 + 分页插件 |
| 数据库 | MySQL | 8.0 | 关系型数据，utf8mb4 字符集，FULLTEXT 索引 |
| 连接池 | Druid | 1.2.22 | 阿里开源，SQL 监控 + 慢查询日志 + 防火墙 |

### 中间件

| 类别 | 技术 | 版本 | 用途 |
|------|------|------|------|
| 缓存 | Redis (Lettuce) | 7.2 | 响应式连接池；缓存 / Token 黑名单 / 签到 Bitmap / 排行榜 ZSet |
| 消息队列 | RabbitMQ | 3.13 | 学习进度异步持久化，死信队列保证消息不丢 |
| 搜索引擎 | Elasticsearch | 8.13 | Java API Client，课程多字段全文搜索 |
| 向量数据库 | Milvus | 2.4 | 知识库 Embedding 存储 + IP 内积相似度检索 |
| 对象存储 | MinIO | latest | S3 兼容，头像/文件上传存储 |

### AI / LLM

| 类别 | 技术 | 版本 | 用途 |
|------|------|------|------|
| AI 框架 | LangChain4j | 0.32.0 | Java LLM 集成标准，统一 Embedding 接口 |
| LLM 对接 | langchain4j-open-ai | 0.32.0 | OpenAI / 兼容 API（支持国内模型） |
| 文档解析 | PDFBox | 3.0.1 | PDF 文本提取 |
| OCR | Tesseract (tess4j) | 5.9.0 | 图片文字识别（Docker 预装中文语言包） |
| 向量维度 | text-embedding-3-small | 1536 维 | OpenAI Embedding 模型 |

### 安全

| 类别 | 技术 | 版本 |
|------|------|------|
| 认证框架 | Spring Security 6 | 3.2.5 |
| Token | jjwt (api/impl/jackson) | 0.12.5 |
| 密码加密 | BCrypt | — |

### 工具库

| 库 | 用途 |
|----|------|
| Lombok | 减少样板代码（@Data, @Builder, @RequiredArgsConstructor） |
| MapStruct | 对象转换（Entity ↔ VO ↔ DTO） |
| Hutool 5.8.27 | Java 工具集（JSON、Bean 拷贝、随机数） |
| FastJSON 2.0.49 | 高性能 JSON 序列化 |
| SnowflakeIdGenerator | 分布式 ID 生成（内嵌实现） |

---

## 项目结构

```
backend/
├── pom.xml                                    # Maven 依赖管理
├── .gitignore                                 # Git 忽略配置
├── src/main/java/com/courseai/
│   ├── CourseAiApplication.java               # 启动类 (@MapperScan + @EnableAsync + @EnableScheduling)
│   │
│   ├── common/                                # 公共基础设施
│   │   ├── constant/Constants.java            # 全局常量 (Redis Key / MQ / 角色 / 状态)
│   │   ├── entity/BaseEntity.java             # 实体基类 (id/createTime/updateTime/deleted)
│   │   ├── exception/
│   │   │   ├── BusinessException.java         # 业务异常 (code + message)
│   │   │   └── GlobalExceptionHandler.java    # @RestControllerAdvice 全局异常处理
│   │   ├── response/
│   │   │   ├── Result.java                    # 统一响应体 Result<T> {code, message, data, timestamp}
│   │   │   ├── PageResult.java                # 分页响应 {total, page, size, records}
│   │   │   └── ResultCode.java                # 错误码枚举 (1xxx 用户/2xxx 课程/3xxx 学习/4xxx QA/5xxx 积分/9xxx 系统)
│   │   └── utils/
│   │       ├── RedisUtils.java                # Redis 工具类 (String/Hash/List/Set/ZSet/Bitmap)
│   │       └── SnowflakeIdGenerator.java      # 雪花算法 ID 生成器
│   │
│   ├── config/                                # Spring 配置
│   │   ├── ElasticsearchConfig.java           # ES Java API Client (Lazy 初始化)
│   │   ├── MilvusConfig.java                  # Milvus Service Client (Lazy 连接)
│   │   ├── RabbitMQConfig.java                # Exchange/Queue/Binding 声明 + 死信队列 + JSON 序列化
│   │   ├── RedisConfig.java                   # StringRedisTemplate + Jackson 序列化 + @EnableCaching
│   │   ├── WebMvcConfig.java                  # CORS 全局配置
│   │   ├── StaticResourceConfig.java          # 本地文件上传目录映射为 URL
│   │   └── MyMetaObjectHandler.java           # MyBatis-Plus 自动填充 createTime/updateTime/deleted
│   │
│   ├── security/                              # 认证鉴权
│   │   ├── config/SecurityConfig.java         # SecurityFilterChain (无状态 + 公开/认证/ADMIN 路径)
│   │   ├── filter/JwtAuthenticationFilter.java # OncePerRequestFilter (Token 校验 + 上下文注入 + 公开路径识别)
│   │   └── utils/
│   │       ├── JwtUtils.java                  # Token 生成/解析/黑名单/刷新
│   │       └── SecurityContextUtils.java      # 从 SecurityContext 获取当前用户 ID
│   │
│   └── module/                                # 业务模块 (每个模块含 controller/service/mapper/entity)
│       ├── user/                              # 用户模块
│       │   ├── controller/UserController.java
│       │   ├── service/UserService.java + impl/
│       │   ├── mapper/UserMapper.java
│       │   ├── entity/User.java               # t_user 表
│       │   ├── dto/ (LoginDTO, RegisterDTO, UpdateUserDTO, ChangePasswordDTO)
│       │   └── vo/ (LoginVO, UserVO)
│       │
│       ├── course/                            # 课程模块
│       │   ├── controller/ (Course, Coupon, Bilibili, ImageProxy)
│       │   ├── service/ (Course, Coupon, Bilibili) + impl/
│       │   ├── mapper/ (Course, Category, Chapter, Coupon, Purchase, UserCoupon)
│       │   ├── entity/ (Course, Category, Chapter, Coupon, CoursePurchase, UserCoupon, CourseDocument)
│       │   ├── dto/CourseQueryDTO.java        # 课程筛选条件
│       │   └── vo/ (CourseVO, CourseDetailVO)
│       │
│       ├── learning/                          # 学习模块
│       │   ├── controller/LearningController.java
│       │   ├── service/LearningService.java + impl/
│       │   ├── mapper/ (LearningProgress, LearningRecord)
│       │   ├── entity/ (LearningProgress, LearningRecord)
│       │   ├── dto/SaveProgressDTO.java
│       │   └── mq/LearningProgressConsumer.java  # RabbitMQ 消费者
│       │
│       ├── ai/                                # AI 问答模块
│       │   ├── controller/ (QaController, KnowledgeController)
│       │   ├── service/QaService.java + impl/QaServiceImpl.java
│       │   ├── mapper/ (QaConversation, QaMessage, KnowledgeDocument)
│       │   ├── entity/ (QaConversation, QaMessage, KnowledgeDocument)
│       │   ├── parser/DocumentParserService.java  # PDF 解析 + 文本分块 (滑动窗口)
│       │   └── rag/                           # RAG 核心
│       │       ├── RagClient.java             # HTTP 调用 Python RAG 服务
│       │       ├── EmbeddingService.java      # LangChain4j Embedding (OpenAI / 本地随机降级)
│       │       ├── VectorStoreService.java    # Milvus 集合管理 + 向量插入/检索
│       │       └── Bm25SearchService.java     # 内存 BM25 全文检索 (自实现)
│       │
│       ├── order/                             # 订单模块
│       │   ├── controller/OrderController.java
│       │   ├── service/OrderService.java
│       │   └── vo/OrderVO.java
│       │
│       ├── points/                            # 积分模块
│       │   ├── controller/PointsController.java
│       │   ├── service/PointsService.java
│       │   ├── mapper/ (PointsLog, PointsProduct, PointsRedemption, UserProps)
│       │   └── entity/ (PointsLog, PointsProduct, PointsRedemption, UserProps)
│       │
│       └── admin/                             # 管理后台
│           ├── controller/AdminController.java
│           └── service/AdminService.java + impl/
│
└── src/main/resources/
    └── application.yml                        # 主配置文件 (数据库/Redis/MQ/ES/Milvus/JWT/AI/日志)
```

---

## 数据库设计

### ER 图（核心表关系）

```
t_user ──1:N──→ t_course_purchase ──N:1──→ t_course ──1:N──→ t_chapter
  │                                              │
  │ 1:N                                         │ 1:N
  ▼                                              ▼
t_qa_conversation ──1:N──→ t_qa_message    t_knowledge_document
  │                                              │
  │                                              │ (Milvus + BM25)
  ▼                                              ▼
t_learning_progress                         Vector Store
  │
  │ (异步 MQ)
  ▼
t_learning_record

t_user ──1:N──→ t_user_coupon ──N:1──→ t_coupon
t_user ──1:N──→ t_points_log
t_user ──1:N──→ t_points_redemption ──N:1──→ t_points_product
t_user ──1:N──→ t_user_props
```

### 核心表说明

| 表名 | 说明 | 关键字段 |
|------|------|----------|
| `t_user` | 用户表 | username, password(BCrypt), role(ROLE_USER/ADMIN/TEACHER), status, points, continuous_check_in_days |
| `t_course` | 课程表 | title, category_id, teacher_id, price, status(0草稿/1发布/2下架), difficulty(1初/2中/3高), tags |
| `t_chapter` | 章节表 | course_id, video_url, duration, sort, resource_url |
| `t_category` | 分类表 | name, parent_id(树形结构), sort, icon |
| `t_course_purchase` | 购买记录 | user_id, course_id, amount, order_no, pay_status(0待付/1已付/2退款) |
| `t_learning_progress` | 学习进度 | user_id, course_id, chapter_id, progress(0-100), current_time, status(0未/1学/2完) |
| `t_learning_record` | 学习记录 | user_id, course_id, chapter_id, study_time, start_time, end_time |
| `t_qa_conversation` | 问答对话 | user_id, course_id, title, message_count |
| `t_qa_message` | 问答消息 | conversation_id, user_id, role(user/assistant), content, sources(JSON), tokens |
| `t_knowledge_document` | 知识文档 | course_id, file_name, file_url, content, vector_id, chunk_count, status(0处理中/1完成/2失败) |
| `t_coupon` | 优惠券 | name, type(1满减/2折扣/3免费), discount_value, min_amount, total_count, per_user_limit, valid_days |
| `t_user_coupon` | 用户优惠券 | user_id, coupon_id, status(0未用/1已用/2过期), expire_time |
| `t_points_product` | 积分商品 | name, points, stock, prop_type, effect_config(JSON) |
| `t_points_redemption` | 兑换记录 | user_id, product_id, product_name, points_cost |
| `t_points_log` | 积分日志 | user_id, points(正增负减), balance, type(1签到/2购课/3章节/4兑换/5管理员), biz_id |
| `t_user_props` | 用户道具 | user_id, product_id, prop_type, is_equipped, expire_time |
| `t_sys_log` | 系统日志 | user_id, operation, method, ip, execute_time |

### 表设计特点

- **主键策略**：使用雪花算法 (MyBatis-Plus `IdType.ASSIGN_ID`)，全局唯一，避免 DB 自增 ID 的分布式问题
- **逻辑删除**：所有表通过 `deleted` 字段软删除 (`@TableLogic`)，数据可恢复
- **自动填充**：`createTime` / `updateTime` / `deleted` 由 `MyMetaObjectHandler` 自动维护
- **字符集**：全部 `utf8mb4` + `utf8mb4_unicode_ci` 排序，支持 Emoji
- **索引**：高频查询字段均建立索引 (user_id, course_id, status, create_time 等)
- **课程表**：额外建立 FULLTEXT 全文索引 (`title`, `description`)，作为 ES 不可用时的搜索回退

---

## API 接口文档

### 约定

- **Base URL**: `http://localhost:8080/api`
- **认证方式**: 请求头 `Authorization: Bearer <access_token>`
- **Content-Type**: `application/json` (上传文件使用 `multipart/form-data`)
- **响应格式**: 统一封装为 `Result<T>`，分页为 `PageResult<T>`

**统一响应示例**：

```json
// 成功
{ "code": 200, "message": "操作成功", "data": {...}, "timestamp": 1716912000000 }

// 失败
{ "code": 1001, "message": "用户不存在", "data": null, "timestamp": 1716912000000 }
```

**分页响应示例**：

```json
{
  "code": 200,
  "data": {
    "total": 150,
    "page": 1,
    "size": 20,
    "records": [...]
  }
}
```

---

### 1. 用户模块 `/api/user`

#### 1.1 注册

```
POST /api/user/register
```

**请求体**：
```json
{
  "username": "zhangsan",        // 必填，3-20位
  "password": "123456",          // 必填，6-32位
  "nickname": "张三",            // 选填，默认"用户+随机6位数字"
  "email": "zhangsan@qq.com",    // 选填
  "phone": "13800138000",        // 选填
  "verifyCode": "123456"         // 选填，若传email则校验
}
```

**响应**：
```json
{ "code": 200, "message": "注册成功", "data": null }
```

**业务规则**：
- 用户名唯一性校验
- 邮箱唯一性校验（若传入）
- 验证码通过 Redis 校验（5 分钟有效期）
- 密码 BCrypt 加密存储
- 默认角色 `ROLE_USER`，状态正常

#### 1.2 登录

```
POST /api/user/login
```

**请求体**：
```json
{
  "username": "zhangsan",
  "password": "123456"
}
```

**响应**：
```json
{
  "code": 200,
  "data": {
    "accessToken": "eyJhbGciOi...",
    "refreshToken": "eyJhbGciOi...",
    "expiresIn": 7200000,
    "userInfo": {
      "id": "1234567890",
      "username": "zhangsan",
      "nickname": "张三",
      "avatar": "/api/uploads/avatars/...",
      "email": "zhangsan@qq.com",
      "role": "ROLE_USER",
      "points": 120,
      "continuousCheckInDays": 7,
      "totalStudyTime": 36000
    }
  }
}
```

**Token 策略**：
- Access Token：有效期 2 小时（`jwt.expiration: 7200000`）
- Refresh Token：有效期 7 天（`jwt.refresh-expiration: 604800000`）
- 登录后用户信息缓存到 Redis (`courseai:session:{userId}`)，有效期 2 小时
- 登录次数 +1，记录最后登录时间

#### 1.3 刷新 Token

```
POST /api/user/refresh?refreshToken=eyJ...
```

刷新时旧 Refresh Token 加入 Redis 黑名单，颁发全新的 Access Token + Refresh Token 对。

#### 1.4 登出

```
POST /api/user/logout
Header: Authorization: Bearer <token>
```

将当前 Access Token 加入 Redis 黑名单（TTL = Token 剩余有效期），黑名单中的 Token 无法通过 JWT 过滤器验证。

#### 1.5 获取个人信息

```
GET /api/user/profile
```

优先从 Redis 缓存读取，缓存未命中则查库并回写缓存。

#### 1.6 修改个人信息

```
PUT /api/user/profile
```

```json
{
  "nickname": "新昵称",
  "email": "new@qq.com",
  "phone": "13900000000",
  "intro": "个人简介",
  "gender": 1
}
```

修改后清除 Redis 用户缓存。

#### 1.7 上传头像

```
POST /api/user/avatar
Content-Type: multipart/form-data

file: <图片文件>
```

上传到本地 `{uploadDir}/avatars/{userId}/{uuid}.{ext}`，返回 URL 路径。

#### 1.8 修改密码

```
PUT /api/user/password
```

```json
{ "oldPassword": "123456", "newPassword": "654321" }
```

需验证旧密码正确性，新密码 BCrypt 加密后更新。

#### 1.9 发送验证码

```
POST /api/user/verify-code?email=xxx@qq.com
```

生成 6 位随机数字，存入 Redis（5 分钟），通过 Spring Mail 发送。若未配置邮件服务则仅打印日志。

#### 1.10 学习统计概览

```
GET /api/user/stats
```

```json
{
  "totalStudyTime": 36000,
  "loginCount": 42,
  "continuousCheckInDays": 7,
  "lastLoginTime": "2026-06-01 10:30:00"
}
```

---

### 2. 课程模块 `/api/course`

#### 2.1 课程列表

```
GET /api/course/list?page=1&size=20&categoryId=7&difficulty=2&keyword=Spring&orderBy=price&orderDir=ASC
```

**查询参数**：

| 参数 | 类型 | 必填 | 说明 |
|------|------|------|------|
| page | int | 否 | 页码，默认 1 |
| size | int | 否 | 每页条数，默认 20，最大 100 |
| categoryId | Long | 否 | 分类 ID |
| difficulty | int | 否 | 难度：1-初级 2-中级 3-高级 |
| keyword | String | 否 | 关键词搜索（标题 + 描述 LIKE） |
| orderBy | String | 否 | 排序字段：price/rating/students/createTime，默认 sort |
| orderDir | String | 否 | 排序方向：ASC/DESC，默认 DESC |

**响应**：
```json
{
  "data": {
    "total": 100,
    "page": 1,
    "size": 20,
    "records": [
      {
        "id": "10",
        "title": "Spring Boot 3 实战开发",
        "description": "从零开始学习...",
        "cover": "/api/uploads/...",
        "categoryName": "Java",
        "teacherName": "张教授",
        "price": 199.00,
        "originalPrice": 399.00,
        "difficulty": 2,
        "totalDuration": 36000,
        "totalStudents": 1280,
        "rating": 4.8,
        "tags": "Java,Spring Boot,后端开发",
        "purchased": false
      }
    ]
  }
}
```

课程列表结果缓存 10 分钟（key: `courseai:course:list:{queryHash}`）。

#### 2.2 课程详情

```
GET /api/course/detail/10
```

**响应**：
```json
{
  "data": {
    "id": "10",
    "title": "Spring Boot 3 实战开发",
    "description": "...",
    "objectives": "掌握Spring Boot 3核心概念\n学会构建RESTful API",
    "prerequisites": "Java基础",
    "categoryName": "Java",
    "teacherName": "张教授",
    "price": 199.00,
    "originalPrice": 399.00,
    "difficulty": 2,
    "totalDuration": 36000,
    "totalStudents": 1280,
    "rating": 4.8,
    "tags": "Java,Spring Boot",
    "purchased": true,
    "progress": 65,
    "lastChapterId": "22",
    "chapters": [
      {
        "id": "20",
        "title": "Spring Boot 概述与环境搭建",
        "description": "...",
        "videoUrl": "https://...",
        "duration": 1200,
        "sort": 1,
        "resourceUrl": "/api/uploads/...",
        "completed": true
      }
    ]
  }
}
```

详情缓存 30 分钟。若用户已登录，会额外查询购买状态和章节完成状态。

#### 2.3 课程分类

```
GET /api/course/categories       # 平铺列表
GET /api/course/categories/tree  # 树形结构（含subCategories嵌套）
```

#### 2.4 全文搜索

```
GET /api/course/search?keyword=Python机器学习&page=1&size=20
```

**搜索引擎架构**：

```
GET /search → CourseServiceImpl.searchCourses()
                  │
                  ├── Elasticsearch 正常 ──→ multi_match (title^3, description, tags, categoryName, teacherName)
                  │                         按 _score 降序
                  │
                  └── ES 异常 ──→ 自动回退 MySQL LIKE 查询 (无感降级)
```

ES 索引：`courseai_courses`，同步时机：
- 创建/更新课程 → 自动单条同步
- 删除课程 → 自动单条删除
- 手动全量同步 → `POST /api/admin/es/sync-all`

#### 2.5 我的课程

```
GET /api/course/my
```

返回当前用户已购买的课程列表（通过 `t_course_purchase` 关联查询，含 categories/course 多表 JOIN）。

#### 2.6 购买课程

```
POST /api/course/purchase/10
```

**业务流程**：
1. 校验是否已购买（防重复购买）
2. 校验课程状态（是否已下架）
3. 生成订单号（`CO` + 时间戳 + 6 位随机数）
4. 插入购买记录（直接标记为已支付，简化处理）
5. 更新课程学习人数 +1
6. 发放购课积分（每 ¥10 = 1 积分，type=2）
7. 清除课程详情缓存

#### 2.7 检查购买状态

```
GET /api/course/check-purchased/10
```

```json
{ "data": true }
```

---

### 3. 学习模块 `/api/learning`

#### 3.1 保存学习进度

```
POST /api/learning/progress/save
```

```json
{
  "courseId": 10,
  "chapterId": 20,
  "currentTime": 600,    // 当前播放位置(秒)
  "duration": 1200,      // 视频总时长(秒)
  "studyTime": 45        // 本次学习时长(秒)
}
```

**数据流**：

```
POST /progress/save
    │
    ├──→ Redis 缓存 (即时可读，2h 过期)
    │    Key: courseai:learning:progress:{userId}:{courseId}:{chapterId}
    │    Value: Hash {userId, courseId, chapterId, currentTime, progress, timestamp}
    │
    ├──→ RabbitMQ → progress.queue  → LearningProgressConsumer → MySQL t_learning_progress
    │              → record.queue    → 写入 t_learning_record
    │
    └──→ Redis ZSet (排行榜)
         Key: courseai:ranking:learning:daily:2026-06-01
         ZINCRBY userId studyTime
```

**进度计算**：`progress = min(100, currentTime * 100 / duration)`

#### 3.2 获取学习进度

```
GET /api/learning/progress/10                          # 课程整体进度
GET /api/learning/progress/10/20                       # 单章节进度（优先 Redis）
```

课程整体进度响应：
```json
{
  "courseId": 10,
  "progress": 65,
  "completedChapters": 13,
  "totalChapters": 20,
  "chapterProgresses": [...]
}
```

#### 3.3 签到系统

```
POST /api/learning/checkin              # 签到
GET  /api/learning/checkin/today        # 今日是否已签到
GET  /api/learning/checkin/days         # 连续签到天数
GET  /api/learning/checkin/calendar?year=2026&month=6  # 签到日历
```

**签到实现**：Redis Bitmap，key = `courseai:checkin:{userId}:{year}`，offset = 年内第几天 - 1。

**积分规则**：
- 基础签到：5 分
- 连续签到奖励：每天 +2 分，上限 +15 分
- 单次签到最高 20 分

**连续天数计算**：从当天往前遍历 Bitmap，遇到未签到位即停止。

#### 3.4 学习排行榜

```
GET /api/learning/ranking?type=daily|weekly|monthly
GET /api/learning/ranking/my
```

- **日榜**：Redis ZSet `courseai:ranking:learning:daily:{date}`，按学习时长排序
- **周榜/月榜**：从 MySQL `t_learning_record` 聚合查询

```json
[
  { "userId": "3", "nickname": "小明", "avatar": "...", "studyTime": 7200 },
  ...
]
```

#### 3.5 学习统计

```
GET /api/learning/stats/daily?days=7   # 近N天每日学习时长
GET /api/learning/history?page=1&size=20  # 学习历史记录
```

---

### 4. AI 问答模块 `/api/qa`

#### 架构概览

```
┌──────────────────────────────────────────────────────────┐
│                    前端 (Vue 3)                            │
│   EventSource / fetch                                    │
└──────────┬───────────────────────────────┬───────────────┘
           │ SSE (stream)                  │ HTTP (sync)
           ▼                               ▼
┌──────────────────────────────────────────────────────────┐
│              QaController (Spring Boot)                   │
│  /qa/stream  → SseEmitter                               │
│  /qa/chat    → 同步调用                                  │
└──────────┬───────────────────────────────┬───────────────┘
           │                               │
           ▼                               ▼
┌──────────────────────────────────────────────────────────┐
│              QaServiceImpl                                │
│  · 保存用户消息 (t_qa_message, role=user)                │
│  · 调用 RagClient                                        │
│  · 流式: token → SseEmitter.send()                      │
│  · 保存 AI 回复 (t_qa_message, role=assistant)          │
│  · 更新对话消息计数                                       │
└──────────┬───────────────────────────────────────────────┘
           │ HTTP (JSON / SSE Stream)
           ▼
┌──────────────────────────────────────────────────────────┐
│          RAG Python 服务 (FastAPI :8000)                  │
│  · /api/auth/login  (JWT 认证)                           │
│  · /api/qa/ask      (同步问答)                           │
│  · /api/qa/ask-stream (流式问答)                          │
│                                                          │
│  内部: Milvus向量检索 + BM25混合检索 + LLM生成           │
└──────────────────────────────────────────────────────────┘
```

#### 4.1 创建对话

```
POST /api/qa/conversation?courseId=10&title=Spring Boot问题
```

#### 4.2 获取对话列表

```
GET /api/qa/conversations?courseId=10   # 按课程筛选，不传则全部
```

#### 4.3 获取消息历史

```
GET /api/qa/messages/1
```

```json
{
  "data": [
    { "role": "user", "content": "什么是依赖注入？", "createTime": "..." },
    { "role": "assistant", "content": "依赖注入（DI）是...", "sources": "[...]", "tokens": 156 }
  ]
}
```

#### 4.4 流式问答 (SSE)

```
POST /api/qa/stream?conversationId=1&courseId=10&question=什么是依赖注入
Accept: text/event-stream
```

**SSE 事件格式**：

```
event: message
data: {"type":"token","content":"依赖"}

event: message
data: {"type":"token","content":"注入"}

...

event: message
data: {"type":"done","messageId":"123456"}
```

**并发控制**：同一用户同时只能有一个活跃的流式请求。通过 `ConcurrentHashMap<String> streamingUsers` 做用户级锁，新请求在旧请求完成前会收到 `"请等待上一个回答完成"` 错误。

#### 4.5 同步问答

```
POST /api/qa/chat?conversationId=1&courseId=10&question=什么是依赖注入
```

```json
{ "data": "依赖注入（Dependency Injection）是Spring框架的核心特性..." }
```

#### 4.6 获取来源引用

```
GET /api/qa/sources?question=什么是机器学习&courseId=11
```

返回 RAG 检索到的知识库片段来源。

#### 4.7 RAG 配置

```
GET /api/qa/rag-config
```

根据用户角色自动分配 RAG 服务账号（admin → 管理员权限，普通用户 → 共享权限），返回 RAG 服务 URL + JWT Token，供前端直接连接 RAG 服务。

#### 4.8 删除对话

```
DELETE /api/qa/conversation/1
```

校验对话归属权后，级联删除对话及所有关联消息。

---

### 5. 知识库模块 `/api/knowledge`

#### 5.1 上传文档

```
POST /api/knowledge/upload?courseId=10
Content-Type: multipart/form-data
file: <PDF/DOCX/PPTX/图片>
```

**处理流程**：

```
上传文件
  │
  ├──→ 保存到 {uploadDir}/knowledge/{courseId}/{uuid}_{filename}
  │
  ├──→ PDFBox 解析文本
  │
  ├──→ 存入 MySQL t_knowledge_document (status=0 处理中)
  │
  └──→ 异步线程处理:
       ├──→ 文本分块 (滑动窗口: chunkSize=512, overlap=64)
       ├──→ OpenAI Embedding (text-embedding-3-small, 1536维)
       ├──→ BM25 内存索引
       ├──→ Milvus 向量插入 (IVF_FLAT, IP内积)
       └──→ 更新 status=1 (完成) 或 status=2 (失败)
```

#### 5.2 文档列表 & 删除

```
GET    /api/knowledge/list?courseId=10
DELETE /api/knowledge/1
```

---

### 6. 优惠券模块 `/api/coupon`

#### 用户端

```
GET    /api/coupon/my                      # 我的优惠券列表
POST   /api/coupon/claim/{couponId}         # 领取优惠券
POST   /api/coupon/use?userCouponId=1&orderAmount=199  # 使用优惠券 (返回折扣金额)
GET    /api/coupon/available                # 可领取的优惠券（公开接口）
```

**使用优惠券响应**：
```json
{ "data": { "discount": 20.00 } }
```

#### 管理端 (ADMIN)

```
GET    /api/coupon/admin/list
POST   /api/coupon/admin/create
PUT    /api/coupon/admin/update
DELETE /api/coupon/admin/delete/{id}
```

---

### 7. 积分模块 `/api/points`

#### 积分获取规则

| 行为 | 积分 | 上限 | 类型编码 |
|------|------|------|----------|
| 每日签到 | 5 + 连续×2 | 20/天 | type=1 |
| 购买课程 | 价格/10 | 无上限 | type=2 |
| 完成章节 | 2/章 | 30天内不重复 | type=3 |
| 管理员调整 | 任意 | — | type=5 |

#### 用户端

```
GET    /api/points/earning-rules           # 积分规则列表
GET    /api/points/balance                 # 积分余额
GET    /api/points/products                # 可兑换商品
POST   /api/points/redeem                  # 兑换商品 {"productId": 1}
GET    /api/points/redemption-history      # 兑换历史 (分页)
GET    /api/points/props                   # 道具背包
GET    /api/points/props/equipped          # 已装备道具
POST   /api/points/props/equip/{id}        # 装备道具
POST   /api/points/props/unequip/{id}      # 卸下道具
```

#### 管理端 (ADMIN)

```
GET    /api/points/admin/products          # 全部商品
POST   /api/points/admin/product           # 创建商品
PUT    /api/points/admin/product           # 更新商品
DELETE /api/points/admin/product/{id}      # 删除商品
POST   /api/points/admin/award             # 手动调整积分 {"userId":3, "points":100, "remark":"活动奖励"}
GET    /api/points/admin/redemptions       # 全部兑换记录
```

---

### 8. B站导入模块 `/api/bilibili`

```
GET    /api/bilibili/search?keyword=SpringBoot&page=1&size=20    # 搜索 B 站视频
GET    /api/bilibili/video/BV1xx411c7mD                          # 获取视频详情
GET    /api/bilibili/collection/123456                            # 获取合集视频列表
POST   /api/bilibili/import/video          (ADMIN)               # 将视频导入为课程
POST   /api/bilibili/import/collection     (ADMIN)               # 将合集导入为课程
```

---

### 9. 订单模块 `/api/order`

```
GET    /api/order/my?page=1&size=50        # 我的订单
GET    /api/order/count                    # 订单总数
```

---

### 10. 管理后台 `/api/admin`

所有接口需要 `ROLE_ADMIN` 权限（类级别 `@PreAuthorize("hasRole('ADMIN')")`）。

#### 课程管理

```
GET    /api/admin/courses?page=1&size=20&keyword=&status=        # 课程列表
POST   /api/admin/course                                          # 创建课程
PUT    /api/admin/course                                          # 更新课程
DELETE /api/admin/course/{id}                                     # 删除课程
PUT    /api/admin/course/{id}/status?status=1                     # 上下架
```

课程变更后自动同步到 Elasticsearch。

#### 用户管理

```
GET    /api/admin/users?page=1&size=20&keyword=                   # 用户列表（密码脱敏）
PUT    /api/admin/user                                            # 编辑用户（不可改密码）
PUT    /api/admin/user/{id}/status?status=1                       # 启用/禁用
```

#### 数据统计

```
GET    /api/admin/stats/dashboard    # 仪表盘（总用户/总课程/今日活跃/总学习时长）
GET    /api/admin/stats/courses      # 课程统计（总数/已发布/草稿）
GET    /api/admin/stats/users        # 用户统计（总数/今日新增/本周新增）
GET    /api/admin/stats/qa           # 问答统计（总对话/总消息）
GET    /api/admin/stats/revenue      # 营收统计（总收入/总订单）
GET    /api/admin/stats/daily?startDate=2026-05-01&endDate=2026-06-01  # 每日数据
```

#### ES 同步

```
POST   /api/admin/es/sync-all        # 全量同步所有课程到 Elasticsearch
```

---

## 安全设计

### 认证流程

```
┌──────────┐     ┌──────────────┐     ┌──────────┐
│  客户端   │     │  Spring Boot │     │  Redis   │
└────┬─────┘     └──────┬───────┘     └────┬─────┘
     │                   │                  │
     │ POST /login       │                  │
     │──────────────────→│                  │
     │                   │ BCrypt.verify()  │
     │                   │ 生成 JWT         │
     │                   │ 缓存 session ───→│
     │   {accessToken,   │                  │
     │    refreshToken,   │                  │
     │    userInfo}       │                  │
     │←──────────────────│                  │
     │                   │                  │
     │ GET /user/profile  │                  │
     │ Authorization:     │                  │
     │ Bearer <token>     │                  │
     │──────────────────→│                  │
     │                   │ 校验签名+有效期   │
     │                   │ 查黑名单 ────────→│
     │                   │ 注入SecurityContext
     │   {userInfo}       │                  │
     │←──────────────────│                  │
     │                   │                  │
     │ POST /logout       │                  │
     │──────────────────→│                  │
     │                   │ Token→黑名单 ───→│
     │   登出成功         │  (TTL=剩余有效期)│
     │←──────────────────│                  │
```

### JWT Token 结构

**Access Token Payload**:
```json
{
  "sub": "zhangsan",
  "userId": 1234567890,
  "role": "ROLE_USER",
  "iat": 1716912000,
  "exp": 1716919200
}
```

**Refresh Token Payload**（额外含 `"type": "refresh"` 标识）。

**签名**：HMAC-SHA256，密钥通过 `JWT_SECRET` 环境变量配置（生产环境必须修改默认值）。

### 角色与权限

| 角色 | 常量 | 权限范围 |
|------|------|----------|
| 普通用户 | `ROLE_USER` | 个人信息、课程浏览、购买、学习、问答、积分、优惠券 |
| 教师 | `ROLE_TEACHER` | 同普通用户 + 未来扩展（课程创建等） |
| 管理员 | `ROLE_ADMIN` | 所有用户权限 + 课程管理 + 用户管理 + 数据统计 + ES 同步 + 积分/优惠券管理 |

### 公开路径（无需认证）

```
/user/register, /user/login, /user/refresh, /user/verify-code
/course/list, /course/detail/**, /course/categories, /course/search
/coupon/available
/learning/ranking
/image-proxy
/uploads/**, /public/**, /static/**, /error
/bilibili/search, /bilibili/video/**, /bilibili/collection/**
```

### 接口防护

- **CSRF**：禁用（无状态 JWT 无需 CSRF Token）
- **CORS**：`allowedOriginPatterns("*")`，允许所有方法，Credentials 开启
- **Session**：`SessionCreationPolicy.STATELESS`，不创建 HTTP Session
- **密码**：BCrypt 加密，数据库中不可逆
- **请求体验证**：Jakarta Validation (`@Valid`, `@NotBlank`, `@Size`, `@Email`)
- **SQL 注入防护**：MyBatis-Plus 参数化查询 + Druid SQL Wall 防火墙
- **上传限制**：单文件 50MB，总请求 100MB
- **流式问答频率控制**：单用户单并发（`ConcurrentHashMap` 去重）

---

## 核心业务流程

### 1. 课程购买流程

```
POST /api/course/purchase/{id}
  │
  ├── 1. 校验登录态 (JWT Filter)
  ├── 2. 查询是否已购买 (t_course_purchase)
  ├── 3. 查询课程状态 (已下架则拒绝)
  ├── 4. 生成订单号 ("CO" + timestamp + 6位随机)
  ├── 5. 开启事务 @Transactional
  │     ├── INSERT t_course_purchase (payStatus=1)
  │     ├── UPDATE t_course SET total_students = total_students + 1
  │     └── INSERT t_points_log (type=2, points=价格/10)
  └── 6. 清除 Redis 课程缓存
```

### 2. 学习进度保存流程

```
POST /api/learning/progress/save
  │
  ├── 1. 计算进度百分比 (currentTime / duration × 100)
  ├── 2. 写入 Redis Hash (即时可读，2h 过期)
  ├── 3. 发送 MQ 消息 (异步解耦)
  │     ├──→ progress.queue: 持久化学习进度
  │     └──→ record.queue: 写入学习记录
  ├── 4. 更新 Redis ZSet 排行榜
  │
  └── [MQ 消费者异步处理]
       ├── LearningProgressConsumer.handleProgress()
       │     ├── 查询已有进度
       │     ├── INSERT 或 UPDATE（进度取最大值）
       │     ├── 进度 ≥ 90% → 标记完成
       │     └── 首次完成 → 发放积分 (Redis 30天防重)
       │
       └── handleRecord()
             ├── studyTime > 0 → INSERT t_learning_record
             └── manual ACK
```

### 3. 签到流程

```
POST /api/learning/checkin
  │
  ├── 1. 计算当天在年份中的偏移 (dayOfYear - 1)
  ├── 2. Redis getBit(checkin:{userId}:{year}, offset)
  │     └── 已签到 → 拒绝 (CHECK_IN_REPEAT)
  ├── 3. Redis setBit(checkin:{userId}:{year}, offset, true)
  ├── 4. 计算连续签到天数 (遍历Bitmap直到遇0)
  ├── 5. 更新 t_user.continuous_check_in_days
  ├── 6. 发放积分 (5 + min(连续天数×2, 15))
  └── 7. 返回 {points, continuousDays}
```

### 4. 知识库文档处理流程

```
POST /api/knowledge/upload (async)
  │
  ├── 1. 保存文件到本地
  ├── 2. PDFBox 解析文本
  ├── 3. 截取前 10000 字符存 MySQL (status=0)
  │
  └── 4. 异步线程:
       ├── DocumentParserService.chunkText(text, 512, 64)
       │     ├── 按 \n\n 段落分割
       │     └── 滑动窗口拼接：满 512 字生成 chunk，保留 64 字重叠
       │
       ├── 逐 chunk 调用 EmbeddingService.embed()
       │     └── OpenAI text-embedding-3-small → 1536 维向量
       │
       ├── Bm25SearchService.indexDocument()
       │     └── 内存分词索引 (中文字/英文词)
       │
       ├── VectorStoreService.insertVectors()
       │     ├── 检查/创建 Milvus 集合 (courseai_knowledge)
       │     ├── 创建 IVF_FLAT 索引 (IP 内积, nlist=2048)
       │     └── 批量插入向量
       │
       └── 更新 status=1 (完成), 记录 chunkCount 和 vectorId
```

---

## Redis 缓存策略

### 缓存 Key 规范

所有 Key 使用 `courseai:` 前缀，分类管理：

| Key 模式 | 数据结构 | 用途 | TTL | 说明 |
|----------|----------|------|-----|------|
| `courseai:course:list:{hash}` | String(JSON) | 课程列表 | 10 min | 按查询条件 Hash 区分 |
| `courseai:course:detail:{id}` | String(JSON) | 课程详情 | 30 min | 含章节和分类信息 |
| `courseai:session:{userId}` | String(JSON) | 用户会话缓存 | 2 h | 登录时写入，修改/登出时清除 |
| `courseai:token:blacklist:{token}` | String | JWT 黑名单 | Token 剩余有效期 | 登出/刷新时加入 |
| `courseai:verify:{email}` | String | 邮箱验证码 | 5 min | |
| `courseai:learning:progress:{uid}:{cid}:{chid}` | Hash | 学习进度缓存 | 2 h | 即时回写，MQ 异步持久化 |
| `courseai:checkin:{uid}:{year}` | Bitmap | 签到记录 | 永久 | 每 bit 代表一天 |
| `courseai:ranking:learning:daily:{date}` | ZSet | 每日学习排行 | 2 days | score=学习秒数，member=userId |
| `courseai:ranking:learning:weekly` | ZSet | 每周学习排行 | — | 从 DB 聚合计算 |
| `courseai:ranking:learning:monthly` | ZSet | 每月学习排行 | — | 从 DB 聚合计算 |
| `courseai:qa:rate:{userId}` | String | 问答频率限制 | — | 功能预留 |
| `courseai:qa:history:{conversationId}` | — | 问答缓存 | — | 功能预留 |
| `courseai:points:product:list` | String(JSON) | 积分商品列表 | — | 功能预留 |
| `courseai:points:chapter:{uid}:{chid}` | String | 章节首次完成防重 | 30 days | |

### 缓存更新策略

- **Cache-Aside**：查询先读缓存，未命中查 DB 并写缓存；修改时先更新 DB 再删除缓存
- **课程购买** → 删除课程详情缓存
- **用户信息修改** → 删除 session 缓存
- **课程管理操作** → 删除相关列表缓存

---

## 消息队列架构

### 拓扑结构

```
                         courseai.learning.exchange
                         (Topic Exchange, durable)
                                   │
            ┌──────────────────────┼──────────────────────┐
            │                      │                      │
            ▼                      ▼                      ▼
   progress.queue            record.queue             log.queue
   (Durable, DLX)           (Durable, DLX)          (Durable)
            │                      │
            ▼                      ▼
  LearningProgressConsumer  handleRecord()
  · manual ack              · manual ack
  · 重试 3 次               · 重试 3 次
  · 死信队列                · 死信队列
```

### 配置参数

| 参数 | 值 | 说明 |
|------|-----|------|
| `acknowledge-mode` | manual | 手动确认，消费者处理成功才 ACK |
| `prefetch` | 10 | 每个消费者预取 10 条 |
| `concurrency` | 5 | 最小消费者线程数 |
| `max-concurrency` | 20 | 最大消费者线程数（弹性伸缩） |
| `retry.max-attempts` | 3 | 失败重试 3 次 |
| `retry.initial-interval` | 3s | 首次重试间隔 |
| `retry.multiplier` | 2.0 | 每次重试间隔翻倍（3s → 6s → 12s） |

### 消息格式

**进度消息** (Routing Key: `learning.progress`):
```json
{
  "userId": 3,
  "courseId": 10,
  "chapterId": 20,
  "currentTime": 600,
  "progress": 50,
  "studyTime": 45
}
```

---

## RAG 检索增强生成

### 整体架构

RAG（Retrieval-Augmented Generation）是本项目的核心 AI 能力，采用 **混合检索 + 外部 LLM** 架构：

```
┌─────────────────────────────────────────────────────────┐
│                     QaServiceImpl                        │
│                                                         │
│  用户提问 → 保存到 MySQL                                 │
│       │                                                 │
│       ▼                                                 │
│  RagClient (HTTP Client)                                │
│       │                                                 │
│       ▼                                                 │
│  Python RAG 服务 (:8000)                                │
│       │                                                 │
│       ├──→ Milvus 向量检索 (语义相似度)                  │
│       │      · 模型: text-embedding-3-small (1536维)    │
│       │      · 索引: IVF_FLAT + IP 内积                 │
│       │      · 搜索: nprobe=64, topK=5                  │
│       │                                                 │
│       ├──→ BM25 全文检索 (关键词匹配)                    │
│       │      · 中文逐字分词 + 英文空格分词                │
│       │      · K1=1.5, B=0.75                           │
│       │                                                 │
│       ├──→ 混合排序 (RRF / 加权融合)                     │
│       │                                                 │
│       └──→ LLM 生成 (GPT-4o / 兼容 API)                 │
│              · Prompt: 上下文 + 用户问题                  │
│              · max_tokens: 2048                         │
│              · temperature: 0.7                         │
│                                                         │
│  结果 ← SSE 流式返回 (token by token)                    │
└─────────────────────────────────────────────────────────┘
```

### Java 端 RAG 组件

#### EmbeddingService
- 实现 LangChain4j `EmbeddingModel` 接口
- 配置 API Key → 使用 OpenAI Embedding
- 未配置 → 自动降级为随机向量（开发/测试可用）

#### VectorStoreService
- 管理 Milvus 集合生命周期
- 自动创建集合 `courseai_knowledge`（5 个字段：id/doc_id/course_id/text/embedding）
- 向量索引：`IVF_FLAT` + `IP`（内积）度量的相似度计算

#### Bm25SearchService
- 纯 Java 内存实现，无外部依赖
- 支持中英文混合分词：中文逐字切分，英文按字母/数字分词
- 可替换为 ES BM25（生产建议）

---

## Elasticsearch 搜索引擎

### 索引设计

索引名：`courseai_courses`

**Mapping**：
```json
{
  "courseId": "long",
  "title": "text (boost=3)",
  "description": "text",
  "tags": "text",
  "categoryName": "text",
  "teacherName": "text",
  "price": "double",
  "difficulty": "integer",
  "rating": "double",
  "totalStudents": "integer"
}
```

### 搜索策略

- **查询类型**：`multi_match`，搜索 `title^3`, `description`, `tags`, `categoryName`, `teacherName`
- **排序**：按 `_score` 降序（相关性优先）
- **分页**：标准 `from` + `size`
- **降级策略**：ES 不可用时自动回退 MySQL `LIKE` 查询，对用户完全透明

### 同步时机

| 操作 | ES 同步 |
|------|---------|
| 创建课程 | 自动单条索引 |
| 更新课程 | 自动单条更新 |
| 删除课程 | 自动单条删除 |
| 上下架 | 自动更新 |
| 全量同步 | 手动触发 `POST /api/admin/es/sync-all` |

---

## 配置参考

### 完整环境变量

```bash
# ==================== 数据库 ====================
MYSQL_HOST=localhost
MYSQL_PORT=3306
MYSQL_USERNAME=root
MYSQL_PASSWORD=your_password

# ==================== Redis ====================
REDIS_HOST=localhost
REDIS_PORT=6379
REDIS_PASSWORD=

# ==================== RabbitMQ ====================
RABBITMQ_HOST=localhost
RABBITMQ_PORT=5672
RABBITMQ_USERNAME=guest
RABBITMQ_PASSWORD=guest

# ==================== Elasticsearch ====================
ES_URIS=http://localhost:9201
ES_USERNAME=
ES_PASSWORD=

# ==================== Milvus ====================
MILVUS_HOST=localhost
MILVUS_PORT=19530
MILVUS_USERNAME=
MILVUS_PASSWORD=

# ==================== MinIO ====================
MINIO_ENDPOINT=http://localhost:9000
MINIO_ACCESS_KEY=minioadmin
MINIO_SECRET_KEY=minioadmin

# ==================== JWT ====================
JWT_SECRET=your-256-bit-secret-key-here-change-in-production

# ==================== AI / LLM ====================
AI_PROVIDER=openai
AI_API_KEY=sk-your-api-key
AI_BASE_URL=https://api.openai.com
AI_MODEL=gpt-4o
AI_EMBEDDING_MODEL=text-embedding-3-small

# ==================== RAG 服务 ====================
RAG_ENDPOINT=http://localhost:8000/api

# ==================== 文件上传 ====================
UPLOAD_DIR=./uploads

# ==================== Spring Profile ====================
SPRING_PROFILES_ACTIVE=dev
```

### Spring Profiles

| Profile | 用途 |
|---------|------|
| `dev` (默认) | 本地开发，连接本地服务 |
| `docker` | Docker Compose 部署，服务名连接 |

---

## 快速开始

### 环境要求

- **JDK 17+**（推荐 Amazon Corretto 17）
- **Maven 3.8+**
- **Docker & Docker Compose**（基础设施）
- **MySQL 8.0**（如不用 Docker）
- **Redis 7.2**（如不用 Docker）

### 1. 克隆项目

```bash
git clone <repo-url>
cd courseai-qa
```

### 2. 启动基础设施

```bash
# 启动全部中间件
docker-compose up -d mysql redis rabbitmq elasticsearch etcd minio milvus

# 检查服务状态
docker-compose ps
```

### 3. 数据库初始化

Docker Compose 会自动执行 `sql/init.sql`，创建数据库表和初始数据：

- **管理员**：admin / admin123
- **教师**：teacher1 / admin123
- **学生**：student1 / admin123
- **预置课程**：Spring Boot 3 实战、Python 机器学习入门、深度学习与神经网络
- **预置分类**：计算机科学 → 编程语言 → Java/Python；人工智能 → 机器学习/深度学习

### 4. 配置环境变量

```bash
# 复制环境变量模板（按需修改）
export MYSQL_PASSWORD=root123
export JWT_SECRET=your-production-secret-key-min-256-bits
export AI_API_KEY=sk-your-openai-api-key
```

### 5. 编译运行

```bash
cd backend

# 编译（跳过测试）
mvn clean package -DskipTests

# 运行
java -jar target/courseai-qa-1.0.0.jar

# 或开发模式
mvn spring-boot:run
```

启动成功标志：

```
╔══════════════════════════════════════════╗
║    课讯智答 CourseAI Q&A  启动成功!       ║
║    http://localhost:8080/api              ║
╚══════════════════════════════════════════╝
```

### 6. 验证

```bash
# 测试公开接口
curl http://localhost:8080/api/course/list

# 测试登录
curl -X POST http://localhost:8080/api/user/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"admin123"}'

# 使用返回的 Token 访问受保护接口
curl http://localhost:8080/api/user/profile \
  -H "Authorization: Bearer <accessToken>"
```

---

## Docker 部署

### 一键部署全部服务

```bash
cd courseai-qa
docker-compose up -d
```

服务端口映射：

| 服务 | 端口 |
|------|------|
| 前端 (Nginx) | 80 |
| 后端 (Spring Boot) | 8080 |
| MySQL | 3306 |
| Redis | 6379 |
| RabbitMQ (管理面板) | 5672 (15672) |
| Elasticsearch | 9200 |
| Milvus | 19530 (9091 健康检查) |
| etcd | 2379 |
| MinIO (控制台) | 9000 (9001) |

### 仅部署后端（推荐开发用）

```bash
# 先启动基础设施
docker-compose up -d mysql redis rabbitmq elasticsearch

# 本地 IDE 运行后端（修改 application.yml 连接 localhost）
mvn spring-boot:run
```

### 后端 Docker 镜像说明

`Dockerfile.backend` 使用多阶段构建：
- **构建阶段**：`maven:3.9-amazoncorretto-17`，编译打包
- **运行阶段**：`amazoncorretto:17-alpine`，安装 Tesseract OCR + 中文语言包
- **JVM 参数**：`-Xms512m -Xmx1024m -XX:+UseG1GC`

---

## 开发指南

### 代码规范

- **包结构**：按业务模块分包（`module/user`, `module/course`...），每模块内含 controller/service/mapper/entity/dto/vo
- **命名**：驼峰命名，Service 接口 + ServiceImpl 实现，Mapper 继承 MyBatis-Plus BaseMapper
- **实体**：继承 `BaseEntity`，自动获得 id/createTime/updateTime/deleted
- **DTO**：接收前端参数，使用 Jakarta Validation 注解
- **VO**：返回给前端，使用 `@JsonSerialize(using = ToStringSerializer.class)` 处理 Long 精度
- **响应**：统一使用 `Result<T>` 封装，分页使用 `PageResult<T>`

### 添加新业务模块

1. 在 `module/` 下新建包（如 `module/forum/`）
2. 创建实体类继承 `BaseEntity`，标注 `@TableName`
3. 创建 Mapper 接口继承 `BaseMapper<Entity>`
4. 创建 Service 接口 + ServiceImpl 实现
5. 创建 Controller 标注 `@RestController` + `@RequestMapping`
6. 如需认证：默认除了显式配置的公开路径外均需认证
7. 如需 ADMIN 权限：Controller 类上加 `@PreAuthorize("hasRole('ADMIN')")`

### 异常处理

- **业务异常**：`throw new BusinessException(ResultCode.xxx)` 或 `new BusinessException(ResultCode.xxx, "自定义消息")`
- 全局异常处理器自动捕获并返回 `Result<T>` 格式
- 新增错误码：在 `ResultCode` 枚举中添加

### 缓存使用

```java
// 注入
@Autowired
private RedisUtils redisUtils;

// String 操作
redisUtils.set("key", "value", 10, TimeUnit.MINUTES);
String val = redisUtils.get("key");

// Hash 操作
redisUtils.hSet("key", "field", "value");
Map<Object, Object> map = redisUtils.hGetAll("key");

// Bitmap
redisUtils.setBit("key", offset, true);
redisUtils.getBit("key", offset);

// ZSet
redisUtils.zIncrementScore("key", "member", score);
redisUtils.zReverseRangeWithScores("key", 0, 49);
```

---

## 常见问题

### Q: ES 搜索返回空结果？

A: 检查 ES 服务是否正常运行（`curl http://localhost:9200`），确认课程数据已同步（`POST /api/admin/es/sync-all`）。ES 不可用时系统会自动回退到 MySQL 搜索。

### Q: Milvus 向量检索失败？

A: 检查 etcd → minio → milvus 启动顺序是否正确。Milvus 需要 etcd（元数据）和 MinIO（存储）都正常运行。Docker Compose 中已配置 `depends_on`。

### Q: 提示"未配置邮件服务"？

A: 验证码功能依赖 Spring Mail，本地开发时验证码仅打印在日志中，不影响注册流程。生产环境需配置 `spring.mail.*` 参数。

### Q: AI 问答不可用？

A: 确保 RAG Python 服务已启动（默认 `http://localhost:8000`）。如果不启动 RAG 服务，问答接口会返回"问答服务暂时不可用"。

### Q: Embedding 使用随机向量？

A: 日志中出现 "using random placeholder vectors" 表示未配置有效的 `AI_API_KEY`。开发测试阶段可用随机向量验证流程，生产环境必须配置真实 API Key。

### Q: Token 过期后如何刷新？

A: 前端应拦截 401 响应，自动调用 `/user/refresh?refreshToken=...` 获取新 Token。Refresh Token 有效期 7 天，过期后需重新登录。

### Q: 如何修改 Token 有效期？

A: `application.yml` 中修改 `jwt.expiration`（Access Token，默认 2h）和 `jwt.refresh-expiration`（Refresh Token，默认 7d）。

### Q: 上传文件大小超限？

A: 默认限制单文件 50MB，请求总大小 100MB。可在 `application.yml` 的 `spring.servlet.multipart` 中调整，需同步修改 Nginx 的 `client_max_body_size`。
