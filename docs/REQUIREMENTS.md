# 需求规格说明书（REQUIREMENTS.md）

> 课程大作业（课题 8）：校园二手交易智能助手 —— 课题功能清单对照表、用户场景。

## 一、课题功能清单对照表

### 1.1 基本功能

| 编号 | 课题基本要求 | 系统实现 | 落地位置 | 完成情况 |
| --- | --- | --- | --- | --- |
| B1 | 商品发布（名称/类别/价格/成色/描述） | 发布页表单 + `POST /api/items`，支持「智能提取」自动填充 | `frontend-vue/views/PublishView.vue`、`ItemController` | ✅ |
| B2 | 商品信息展示（列表/详情） | 首页卡片列表、详情页（含图片位与评估建议） | `HomeView.vue`、`DetailView.vue`、`GET /api/items/{id}` | ✅ |
| B3 | 商品搜索 | 关键词模糊搜索（编辑距离+同义词） | `SearchService.java`、`GET /api/items?keyword=` | ✅ |
| B4 | 分类筛选 | 五类（数码电子/教材书籍/生活用品/运动户外/服饰箱包）精确筛选 | `GET /api/items?category=` | ✅ |
| B5 | 价格区间筛选 | minPrice/maxPrice 组合过滤 | `GET /api/items?minPrice=&maxPrice=` | ✅ |
| B6 | 排序 | 按价格、发布时间升降序 | `sortBy / sortOrder` | ✅ |
| B7 | 收藏功能 | 收藏/取消收藏、收藏列表 | `POST /api/users/{id}/favorites`、`GET .../favorites` | ✅ |
| B8 | 商品议价（聊天式） | 状态机驱动议价，已并入消息页聊天窗（详情页"联系卖家"→ 混合聊天流 + 议价面板），出价/还价/接受/拒绝，角色由登录态自动判定 | `BargainStateMachine.java`、`MessageView.vue`、`MessageService.chatWith` | ✅ |
| B9 | 数据清洗与预处理 | 校园论坛/群聊原始语料 → 规则清洗 → 入库 | `database/data_cleaning/`（raw_data.csv、cleaning_log.txt、cleaning_rules.md） | ✅ |
| B10 | 初始化数据 | 手工整理 ≥30 条商品记录 | `database/init_data.sql` | ✅ |

### 1.2 进阶/特色功能（课题 8 加分项）

| 编号 | 进阶要求 | 系统实现 | 落地位置 | 完成情况 |
| --- | --- | --- | --- | --- |
| A1 | 智能提取：口语描述自动解析类别/价格/成色 | 正则规则引擎 `ExtractService`，测试见 `test_extract.json` | `ExtractService.java`、`POST /api/items/extract` | ✅ |
| A2 | 模糊匹配 + 同义词 | 手写 Levenshtein 编辑距离 + `synonym.properties` 同义词组 | `LevenshteinUtil.java`、`SynonymLoader.java`、`SearchService.java` | ✅ |
| A3 | 议价状态机 | 状态模式管理议价流转，非法转移拦截 | `BargainStateMachine.java` | ✅ |
| A4 | 价格评估（均值/标准差） | 同类（同成色优先）**历史成交价**评估：成交价回流自议价会话，样本不足时降级用同类别在售价，输出参考区间与三档建议，附数据来源说明 | `EvaluateService.java`、`BargainSessionMapper.findDealPricesByCategory`、详情页评估卡片 | ✅ |
| A5 | 基于收藏/浏览的主动推送 | 长期记忆 user_log → 同类新品上架提醒，并入消息页「系统通知」（查看即已读） | `PushService.java`、`GET /api/users/{id}/recommendations`、`MessageView.vue` | ✅ |
| A6 | AI 描述润色 | Python FastAPI `/polish` + LLM，无 Key 时返回原文 | `ai-service-python/app.py`、`llm_client.py` | ✅ |
| A7 | AI 议价话术 | Python FastAPI `/generate`，LLM 不可用时规则话术降级 | `ai-service-python/app.py`、`prompts.py` | ✅ |
| A8 | 跨语言集成（Java ⇄ Python） | PythonAIClient（RestTemplate）调用 Python AI 服务，统一 JSON 契约 | `PythonAIClient.java`、`docs/API.md` §4 | ✅ |
| A9 | 浏览记录 | 浏览行为落库并可查询历史 | `POST /api/users/{id}/browse`、`GET .../browse` | ✅ |
| A10 | 推送消息中心（红点/未读数） | notifications 列表 + unread 计数 | `GET /api/users/{id}/notifications` | ✅ |
| A11 | 测试用例与统计报告 | 提取 10 条 + 搜索 10 条 + 准确率/召回率报告 | `docs/test_cases/` | ✅ |
| A12 | 从零部署文档 | JDK/Python/Node/MySQL 环境搭建与启动步骤 | `docs/DEPLOY.md`、一键启动脚本 `run.sh/run.bat` | ✅ |
| A13 | 用户登录（自选增强） | 注册/登录（BCrypt 密码哈希 + 内存 Token），路由守卫控制发布/我的页面，收藏与议价需登录 | `AuthService.java`、`AuthController.java`、`LoginView.vue`、`store/auth.js`、`POST /api/auth/*` | ✅ |
| A14 | 管理后台（自选增强） | 管理员角色（role=ADMIN）登录后可见「平台管理」：平台统计、商品上下架/标记已售、用户角色管理、删除用户 | `AdminController.java`、`AdminService.java`、`AdminView.vue`、`GET/PUT/DELETE /api/admin/*` | ✅ |

## 二、用户场景

### 场景 1：发布闲置（含智能提取 + AI 润色）

> 大三学生小林收拾宿舍，想把一部 10.1 寸安卓平板卖掉。

1. 小林打开发布页，输入「出个平板八成新350块，追剧上网课都流畅」，点击 **智能提取**；
2. 系统正则提取出：类别=数码电子、价格=350.00、成色=八成新，自动填充表单；
3. 小林点击「AI 润色」，Python 服务生成上架文案「10.1 寸安卓平板，八成新，追剧上网课流畅，350 元出，可小刀」；
4. 发布成功，商品进入首页列表。

### 场景 2：搜索 + 筛选 + 价格评估

> 新生小周想买辆代步车。

1. 小周在首页输入「单车」（系统同义词扩展命中「自行车/山地车」类商品）；
2. 追加筛选：类别=运动户外、价格区间 100~300 元、按价格升序；
3. 点开一辆山地车详情，系统基于同类别历史成交价评估：「同类均价 220 元，参考区间 [180, 260]，该定价合理」（并标注数据来源：历史成交价/在售标价）；
4. 小周点击收藏，系统记录 user_log。

### 场景 3：AI 议价聊天

> 小周对山地车 260 元的标价不满意。

1. 小周在商品详情页点击「联系卖家」，进入消息页聊天窗（会话自动关联该商品），输入期望价格 200 元点击「发起议价」，聊天流出现「出价 ¥200」消息；
2. 卖家在消息页同一聊天窗中回复还价 240 元；小周点击「AI 话术」：
   - Python `/generate` 调用 LLM 生成买家话术「学长好，我是大一新生，预算有限，220 能拿下吗？诚心想要」；
   - LLM 未配置时自动降级为规则话术，不影响聊天流程；
3. 双方最终在 225 元达成一致，卖家点击「接受并成交」，状态机流转 `NEGOTIATING → ACCEPTED`，商品自动标记 SOLD；买家无权对自己的议价直接成交。

### 场景 4：主动推送

> 小周收藏过山地车（运动户外类）。

1. 次日卖家新上架一辆九成新公路自行车；
2. `PushService` 命中用户历史偏好类别，生成通知「您关注的[运动户外]有新品上架：九成新公路自行车 280 元」；
3. 小周登录「我的」页面看到红点与未读数提醒。

## 三、非功能需求

| 类型 | 要求 |
| --- | --- |
| 性能 | 列表查询 P95 < 300ms（百级数据量）；AI 话术 LLM 超时 60s 内，超时/失败自动降级 |
| 可用性 | LLM 服务不可用时，润色/话术降级为规则结果，核心交易链路不中断 |
| 兼容性 | Java 17 / Python 3.10+ / Node 18+ / MySQL 8；中文编码 utf8mb4 全链路 |
| 安全 | 议价状态非法转移拦截；卖家身份绑定账号（seller_id）后仅本人可还价/拒绝；成交采用条件更新防"一物多卖"；收藏/浏览唯一键防重复 |
| 可维护性 | 算法集中 Service 层、状态机状态模式、提示词独立 prompts.py、接口契约 API.md |
