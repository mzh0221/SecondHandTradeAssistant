# 系统设计文档（DESIGN.md）

> 课程大作业（课题 8）：校园二手交易智能助手 —— 总体架构设计、跨语言调用设计、核心算法选型理由。

## 一、总体架构

系统采用「Java 核心业务 + Python AI 增强 + Vue3 前端 + MySQL 存储」的跨语言分层架构：

- **backend-java**（Spring Boot，端口 8080）：承载商品、议价、用户行为等全部核心业务，自主实现六大核心算法；
- **ai-service-python**（FastAPI，端口 8000）：负责与 LLM 交互（描述润色、议价话术），Java 通过 `PythonAIClient` 调用（RestTemplate，原设计为 OpenFeign，为兼容 JDK 26 简化），前端也可直连；
- **frontend-vue**（Vue3，端口 3000）：用户界面，开发期经 vue.config.js 代理将 `/api` 转发至 Java 8080；
- **database**（MySQL 8）：`users / item / bargain_session / bargain_message / user_log` 五张表。

```mermaid
flowchart TB
    subgraph FE[frontend-vue · Vue3 3000]
        Home[HomeView 搜索/筛选/排序]
        Login[LoginView 登录/注册]
        Pub[PublishView 发布/智能提取]
        Det[DetailView 详情/收藏/议价]
        Mine[MineView 收藏/浏览/推送]
    end

    subgraph BE[backend-java · Spring Boot 8080]
        Ctrl[Controller 层]
        Svc[Service 层 ★核心算法]
        Svc --> S1[ExtractService 正则提取]
        Svc --> S2[SearchService 编辑距离+同义词]
        Svc --> S3[BargainStateMachine 议价状态机]
        Svc --> S4[EvaluateService 均值/标准差评估]
        Svc --> S5[PushService 收藏/浏览推送]
        Svc --> S6[AuthService 登录/BCrypt/Token]
        Feign[PythonAIClient RestTemplate]
    end

    subgraph AI[ai-service-python · FastAPI 8000]
        App[app.py 路由]
        Llm[llm_client.py LangChain ChatOpenAI]
        P[prompts.py 提示词]
    end

    subgraph LLM[OpenAI 兼容 LLM]
        Local[LM Studio 本地模型]
        Cloud[云端 API 网关]
    end

    subgraph DB[(MySQL 8 · second_hand_trade)]
        T1[(item)]
        T2[(bargain_session)]
        T3[(bargain_message)]
        T4[(user_log)]
        T5[(users)]
    end

    FE -- HTTP/JSON --> Ctrl
    Ctrl -- 调用 --> Svc
    Svc -- MyBatis --> DB
    Svc -- RestTemplate --> Feign
    Feign -- POST /polish,/generate --> App
    App -- 调用 --> Llm
    Llm -- /chat/completions --> LLM
    P -.模板填充.-> Llm
```

### 数据流简述

1. 前端发起搜索/发布/议价请求 → Java Controller 校验参数 → Service 执行核心算法（查询 DB 或调用 Python AI）。
2. 发布「智能提取」：Java `ExtractService` 用正则从口语描述中提取类别/价格/成色；Python `/polish` 可选润色文案。
3. 议价「AI 话术」：Java 将最近消息拼成 context，经 `PythonAIClient` 调 Python `/generate`；Python 侧 LLM 不可用时返回规则话术，保证功能不中断。
4. 详情「价格评估」：`EvaluateService` 优先按同类别（同成色优先）**历史成交价**（议价会话 ACCEPTED 的最终价）计算均值/标准差，样本不足时降级用同类别在售标价，给出参考区间与定价建议并标注数据来源。
5. 「主动推送」：浏览/收藏写入 `user_log`，新品上架时按用户历史偏好类别生成通知。

## 二、Java 调 Python 跨语言时序图

以「AI 议价话术生成」为例，展示完整的跨语言调用链路与降级路径：

```mermaid
sequenceDiagram
    autonumber
    participant V as Vue 前端(3000)
    participant J as Java 后端(8080)
    participant F as PythonAIClient(RestTemplate)
    participant P as Python FastAPI(8000)
    participant L as LLM(LM Studio/云端)
    participant DB as MySQL

    V->>J: POST /api/bargain/sessions/1/ai-reply
    Note over J: BargainController 接收<br/>{sender, context}
    J->>DB: 查询会话与最近消息<br/>SELECT * FROM bargain_message WHERE session_id=1
    DB-->>J: 返回消息流水
    J->>J: 拼接 context 文本
    J->>F: 调用 PythonAIClient.post("/generate")<br/>{role, context, maxTokens}
    F->>P: HTTP POST http://localhost:8000/generate
    P->>P: 读取 LLM_BASE_URL / LLM_API_KEY / LLM_MODEL
    alt 已配置且调用成功
        P->>L: POST {base}/chat/completions
        L-->>P: 200 {choices[0].message.content}
        P-->>F: 200 {"content": "AI生成的话术"}
    else 无 Key / 配置缺失 / 调用失败
        P->>P: llm_client 返回 None → 规则模板降级
        P-->>F: 200 {"content": "规则话术"}
    end
    F-->>J: 返回话术
    Note over J: AI 话术仅回显给前端，不入库<br/>用户确认后由 offer/counter 接口正常落库
    J-->>V: 200 {"code":0, "data":{"content":"..."}}
    V->>V: BargainChat 组件追加气泡渲染
```

说明：`llm_client.py` 在无 `LLM_API_KEY` 或任何异常时返回 `None`，`app.py` 据此返回规则话术/原文，因此 LLM 故障不会影响主流程（详见 [SUMMARY.md](SUMMARY.md) 的降级设计复盘）。

## 三、核心算法选型理由

### 3.1 编辑距离（Levenshtein）—— 模糊关键词匹配

- **算法**：`LevenshteinUtil.java` 手写动态规划，`dp[i][j] = min(删除/插入/替换)`，计算两字符串最小编辑距离，按 `1 - dist / max(len)` 归一化为相似度，低于阈值则命中。
- **选型理由**：
  1. 用户输入常带错别字/拼音输入误差（如「平版」「耳击」），子串匹配无法容忍；
  2. 数据量小（百级商品、短文本），O(n·m) 完全可接受，无需引入倒排索引或向量检索等重方案；
  3. 手写实现可完全控制匹配阈值与打分逻辑，便于课程答辩讲解复杂度与细节。

### 3.2 同义词扩展（SynonymLoader）—— 领域词汇归一

- **算法**：`synonym.properties` 配置「组词=同义词列表」（如 `自行车=单车,山地车,脚踏车`），查询时把关键词扩展为整组词做 OR 匹配。
- **选型理由**：编辑距离只解决「形近」，无法解决「义同」——「单车」与「自行车」编辑距离远大于阈值；校园场景口语词（平板=安卓平板/iPad、教材=课本/资料书）高频出现，配置式词典成本低、可解释、易维护，比训练 word2vec 更贴合课程项目的体量。

### 3.3 正则提取（ExtractService）—— 智能发布

- **算法**：对描述文本依次用正则抽取——价格 `(\d+(\.\d{1,2})?)\s*(块|元|rmb|¥)`、成色 `全新|九成新|八成新|七成新|六成新`、类别按关键词字典（平板/手机/电脑→数码电子，教材/课本/资料→教材书籍…），并支持「出个平板八成新350块」这类无空格口语。
- **选型理由**：二手发布场景字段固定（类别/价格/成色），规则可穷举且 100% 可控；相比调 LLM 提取，正则零成本、零延迟、结果稳定，适合作为默认通道；LLM 仅用于锦上添花的文案润色。

### 3.4 议价状态机（BargainStateMachine）—— 议价流程

- **算法**：状态 `NEGOTIATING → ACCEPTED | REJECTED`，事件 `OFFER / COUNTER / ACCEPT / REJECT`，用状态模式（state pattern）把每个状态的合法转移集中到独立类中，非法转移直接抛业务异常。
- **约束与并发防护**：
  1. 出价/还价均校验 `0 < 价格 ≤ 商品标价`，卖家还价另要求 `≥ 当前协商价`（卖家不得越还越低）；
  2. 同一买家对同一商品仅允许 1 个进行中的会话（`countActiveByItemAndBuyer`）；
  3. 成交（accept）时商品置 SOLD 采用**条件更新** `UPDATE item SET status='SOLD' WHERE id=? AND status='ON_SALE'`，影响行数为 0 说明商品已被其他买家成交/下架，本次接受失败并整体回滚——从数据库层面杜绝"一物多卖"（同一商品允许多人并发议价，但只允许一人成交）。
- **卖家身份**：`item.seller_id` 关联 `users`（发布时由登录 Token 绑定，请求体 seller 字段被忽略）；商品绑定账号后，还价/以 SELLER 拒绝接口校验当前用户 = 卖家，返回 403 防冒充；种子数据未映射账号的商品保持可模拟（仅要求登录）。
- **选型理由**：
  1. 议价是典型的状态驱动流程，用 if-else 堆叠会导致转移条件散落、易出现非法状态（如已成交还能再出价）；
  2. 状态模式使「当前状态 → 事件 → 下一状态」一目了然，便于测试用例覆盖与答辩讲解；
  3. 后续扩展（如超时自动关闭、卖家二次确认）只需新增状态/事件，符合开闭原则。

### 3.5 均值/标准差价格评估（EvaluateService）

- **算法**：课题进阶①要求对比"同类商品**历史成交价**"，故样本按以下优先级选取（数据来源写入 `evaluation.basis`）：
  1. 同类别同成色**历史成交价**（议价会话 `status=ACCEPTED` 的最终成交价，样本 ≥ 3）；
  2. 同类别历史成交价（样本 ≥ 3）；
  3. 同类别同成色在售标价（样本 ≥ 3）；
  4. 同类别在售标价（兜底，非空即用）。
  其中样本量阈值 `MIN_SAMPLE=3`：低于该量级时统计离散度过大，放宽到更大样本池。
  对样本计算均值 μ 与标准差 σ，参考区间 `[μ-σ, μ+σ]`，依据商品价与 μ 的关系给出 `LOW（低于区间）/ REASONABLE（区间内）/ HIGH（高于区间）` 三档建议。
- **选型理由**：
  1. 简单统计即可刻画「同类价格中枢与离散度」，教学意义强且无黑箱；
  2. 正态经验（约 68% 数据落在 μ±σ）可作为定价参考的直观解释；
  3. 不引入机器学习模型，避免小样本过拟合与可解释性差的问题；
  4. 成交价优先于在售标价：成交价是真实成交的供需均衡，比卖家标价更能反映市场行情，且使「议价成交 → 价格评估」形成数据闭环。

### 3.6 基于收藏/浏览的主动推送（PushService）

- **算法**：浏览/收藏写 `user_log`（`uk_user_item_action` 唯一键天然去重）；按用户历史行为统计偏好类别 TopN，新品上架（`item.status=ON_SALE` 且 `created_at` 新）命中偏好时生成 `notification` 记录（红点提醒），理由形如「因为您收藏过同类[数码电子]商品」。
- **选型理由**：基于规则的协同过滤（类目级记忆）实现简单、可解释；无需用户画像/矩阵分解即可支撑课程演示「收藏后同类新品上架收到提醒」的场景，且符合题目对「长期记忆」的要求。

### 3.7 用户认证（AuthService）—— 登录/注册

- **方案**：密码 BCrypt 加盐哈希存储（`spring-security-crypto` 独立加密模块，不引入完整 Spring Security 框架）；登录成功签发 UUID Token，服务端内存 `Map<token, Session{userId, expireAt}>` 维护会话（TTL 24h、单会话——新登录自动淘汰旧 token、过期惰性清理）；前端 axios 拦截器自动携带 `Authorization: Bearer {token}`，路由守卫控制「发布/我的」页面访问，业务接口按 `userId` 路径参数校验 token 归属（requireSelf）防止越权。
- **角色体系**：`users.role` 字段区分 `USER`（普通用户）与 `ADMIN`（管理员）；管理端接口（`/api/admin/*`）在 Controller 层统一校验 `getAdminByToken`，普通用户/未登录返回 403；前端导航栏按 `auth.isAdmin` 动态显示「平台管理」入口，路由守卫拦截非管理员访问。
- **选型理由**：BCrypt 内置随机盐与自适应强度，抗彩虹表优于 SHA/MD5 类方案；Token 方案无状态传输、实现轻量；内存令牌表为课程 Demo 简化（重启失效，生产建议 Redis/JWT，见 SUMMARY 改进方向）。业务接口保留 `userId` 路径参数便于演示，同时由 requireSelf 校验 token 归属防止越权。
