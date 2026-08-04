# backend-java — 校园二手交易智能助手后端

> 负责人：A（本模块 README 作者）· Spring Boot 核心业务后端，端口 8080

承担全部确定性业务逻辑：智能提取、模糊搜索、议价状态机、价格评估、主动推送、认证与管理后台。AI 相关的语言生成（描述润色、议价话术）通过 `PythonAIClient` 转发至 Python AI 服务，本模块不直接调用大模型。

## 技术栈

Java 17、Spring Boot 3、MyBatis（注解式 Mapper）、MySQL 8、Spring Security 的 BCrypt 密码哈希（仅用加密工具，鉴权走自研 Token）、RestTemplate（跨语言调用）、Lombok。

## 目录结构

```
src/main/java/com/trade/
├── controller/   # 接口层：Item / Bargain / User(行为) / Auth / Admin / Message
├── service/      # 核心业务：Search / Extract / Evaluate / Push / UserBehavior /
│                 # BargainStateMachine(状态模式) + NegotiatingState/AcceptedState/RejectedState
│                 # ItemService / AuthService / AdminService / MessageService
├── util/         # LevenshteinUtil 编辑距离、SynonymLoader 同义词、AuthTokenUtil
├── config/       # CorsConfig、PythonAIClient(调用 Python)、GlobalExceptionHandler
├── entity/       # Item / BargainSession / BargainMessage / UserLog / User / Message
├── mapper/       # 注解 SQL（含动态 `<script>` 查询）
└── dto/          # 请求/响应对象 (24 个)
src/main/resources/
├── application.yml      # 端口、数据源、AI 服务地址（均支持环境变量覆盖）
└── synonym.properties   # 同义词词表
```

## 核心业务与算法

| 服务 | 职责 | 实现要点 |
| --- | --- | --- |
| `ExtractService` | 智能提取 | 五类关键词加权打分判类别；价格/成色正则；≥3 条样本才参与统计，独立数字下限 20 防误判 |
| `SearchService` | 模糊搜索 | `LevenshteinUtil` 手写编辑距离（阈值 `max(1, len/3)`）+ 词块距离判断 + `SynonymLoader` 同义词扩展；白名单排序字段防注入 |
| `BargainStateMachine` | 议价流程 | 状态模式：`NEGOTIATING → ACCEPTED / REJECTED`，非法转移抛异常；出价 ≤ 标价、还价 ≥ 当前协商价；成交用条件更新防「一物多卖」；卖家身份按 `item.seller_id` 校验 |
| `EvaluateService` | 价格评估 | 优先同类同成色**历史成交价**（议价会话 ACCEPTED 的最终价，样本 ≥3），不足降级为在售标价；单遍遍历算均值/标准差，参考区间 `[μ-σ, μ+σ]`，返回三档建议与数据来源（`basis`） |
| `PushService` | 主动推送 | 读 `user_log` 中收藏/浏览类目，按类目计数排序，新品上架时推送；已读状态存内存（Demo 简化） |
| `UserBehaviorService` | 行为记录 | 收藏/浏览落库（唯一键防重复），收藏原子切换防并发双击 |
| `AuthService` | 认证 | BCrypt 校验 + 内存 Token 会话；登录/注册/登出 |
| `AdminService` | 管理 | 平台统计、商品上下架/标记已售、用户角色管理、删除用户（级联清理） |
| `MessageService` | 站内信 | 私信发送/会话列表/混合聊天流（私信+议价合并为统一时间轴）+ 未读数；Java 侧按对方聚合会话，私信与议价消息按时间升序混合排列 |

## 接口概览

| 分组 | 前缀 | 主要接口 |
| --- | --- | --- |
| 商品 | `/api/items` | 列表搜索（关键词/类别/价格区间/排序/分页）、详情（含价格评估）、发布（自动提取）、智能提取 |
| 议价 | `/api/bargain/sessions` | 发起会话、查询、出价、还价、接受、拒绝、AI 话术 |
| 用户行为 | `/api/users/{id}/favorites` 等 | 收藏/浏览记录与列表 |
| 认证 | `/api/auth` | 注册、登录、登出、当前用户 |
| 消息 | `/api/messages` | 发送私信、会话列表、混合聊天（私信+议价统一时间轴）、未读数 |
| 管理 | `/api/admin` | 统计、商品管理、用户管理 |

完整契约见 [docs/API.md](../docs/API.md)。

## 本地启动

```bash
# 前提：MySQL 已初始化（database/schema.sql + init_data.sql），Python AI 服务已在 :8000 运行
cd backend-java
mvn spring-boot:run

# 或用环境变量覆盖默认配置
MYSQL_USER=root MYSQL_PASSWORD=root PYTHON_URL=http://localhost:8000 mvn spring-boot:run
```

默认连接 jdbc:mysql://localhost:3306/second_hand_trade（账号 root/root），均可在 application.yml 或环境变量中修改。

## 与 Python AI 服务的集成（降级契约）

`PythonAIClient` 负责调用 Python 服务的 `/polish`（描述润色）与 `/generate`（议价话术）：

- Python 服务不可达、超时或返回异常时，捕获并返回 `null`，`ItemService`/`BargainStateMachine` 走规则模板或原文兜底；
- 该契约保证 LLM 故障不阻塞核心交易链路，主流程恒可用；
- 配置项：`ai.service.base-url`（环境变量 `PYTHON_URL`，默认 `http://localhost:8000`）。

## 测试

单元/接口回归见 [docs/test_cases/test_report.md](../docs/test_cases/test_report.md)（智能提取 15 条、模糊搜索 10 条，均自动断言通过）；逻辑闭环修复项（成交价回流、卖家校验、并发防一物多卖、价格约束、必填兜底）的验证点见该报告第五节。
