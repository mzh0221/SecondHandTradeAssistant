# 校园二手交易智能助手 API 接口契约（v1）

Base URL：`http://localhost:8080/api`（Java Spring Boot，端口 8080）
AI 服务：`http://localhost:8000`（Python FastAPI，由 Java 后端 `PythonAIClient` 调用或前端直接调用）
统一返回 JSON。Java 后端返回结构：`{ "code": 0, "message": "ok", "data": ... }`（code=0 成功）。

## 1. 商品 Item

### 1.1 查询商品列表（搜索 + 筛选 + 排序 + 分页）
`GET /api/items`
Query 参数（均可选）：
- `keyword`：模糊关键词（支持同义词，如 "自行车" 可命中 "单车"）
- `category`：类别精确匹配（数码电子/教材书籍/生活用品/运动户外/服饰箱包）
- `minPrice` / `maxPrice`：价格区间
- `sortBy`：`price` 或 `created_at`（默认 created_at）
- `sortOrder`：`asc` / `desc`（默认 desc）
- `page` / `size`：分页（默认 page=1, size=12）
返回 data：
```json
{
  "total": 50,
  "page": 1,
  "size": 12,
  "list": [
    {
      "id": 1, "name": "10.1寸安卓平板", "category": "数码电子",
      "itemCondition": "八成新", "price": 350.00,
      "description": "10.1寸安卓平板，3+32G配置...",
      "seller": "水杉学长", "status": "ON_SALE",
      "createdAt": "2026-05-06 00:00:00"
    }
  ]
}
```

### 1.2 商品详情（含价格评估）
`GET /api/items/{id}`
返回 data：商品字段同上（含 `sellerId`，卖家绑定账号时非空），另附：
```json
{
  "...item字段": "...",
  "evaluation": {
    "meanPrice": 123.4, "stdDev": 56.7,
    "referenceRange": [66.7, 180.1],
    "advice": "LOW|REASONABLE|HIGH",
    "adviceText": "定价低于同类均价，很划算",
    "sameCategoryCount": 12,
    "basis": "DEAL_PRICE|ON_SALE_PRICE|EMPTY",
    "basisText": "基于同类八成新商品的历史成交价"
  }
}
```
说明：`basis=DEAL_PRICE` 表示评估样本为议价会话中的**历史成交价**（ACCEPTED），`ON_SALE_PRICE` 表示样本不足时降级为同类别在售标价，`EMPTY` 表示暂无同类数据。

### 1.3 发布商品（自动提取）
`POST /api/items`（**需登录**）
Body：`{ "name": "必填", "description": "...", "category": "可选", "itemCondition": "可选", "price": 可选 }`
逻辑：description 非空时优先用 ExtractService 自动提取 category/price/itemCondition；body 中显式字段优先于提取结果。类别/成色/价格在"显式 + 提取"后仍缺失时返回 400。
**卖家身份**：`seller`/`sellerId` 一律以登录 Token 对应的用户为准（请求体中的 seller 字段被忽略），防止冒充他人发布。
返回：完整商品对象（含 id、sellerId）。

### 1.4 智能提取（发布页“智能提取”按钮）
`POST /api/items/extract`
Body：`{ "text": "出个10.1寸安卓平板，八成新，350块，追剧上网课都流畅" }`
返回 data：`{ "category": "数码电子", "price": 350.00, "itemCondition": "八成新", "keywords": ["安卓平板"] }`

## 2. 议价 Bargain（状态机：买家出价 → 卖家还价 → 成交确认）

状态：`NEGOTIATING`（议价中）→ `ACCEPTED`（成交）| `REJECTED`（结束）
消息 role：`OFFER`（买家出价）/ `COUNTER`（卖家还价）/ `ACCEPT`（卖家接受）/ `REJECT`（任一方拒绝）
鉴权约定：本组接口**全部要求登录**（`Authorization: Bearer {token}`），未登录返回 401。
**角色自动判定**：自议价并入联系商家（消息页聊天窗）后，前端不再需要选择“当前角色”，也不传 `buyerId` / `by` / `sender` 身份参数；买家/卖家身份一律由后端根据登录用户与该商品 `seller_id` 归属判定（买家侧操作校验 Token 与会话买家一致，卖家侧操作校验 Token 与商品 `sellerId` 一致，否则 403）。

### 2.1 发起议价
`POST /api/bargain/sessions`
Body：`{ "itemId": 1, "offerPrice": 300 }`（买家身份取当前登录用户）
约束：出价须 ≤ 商品标价；同一买家对同一商品仅允许 1 个进行中的会话（重复发起返回 400）。
返回：`{ "sessionId": 1, "itemId": 1, "buyerId": 1, "sellerName": "水杉学长", "itemName": "10.1寸安卓平板", "currentPrice": 300, "status": "NEGOTIATING", "messages": [...] }`

### 2.2 查询会话（含消息列表）
`GET /api/bargain/sessions/{sessionId}`（仅买家本人可查）

### 2.3 买家出价
`POST /api/bargain/sessions/{sessionId}/offer`（仅买家本人）
Body：`{ "price": 280, "content": "学生党预算有限，280可以吗？" }`
约束：价格须在 `(0, 商品标价]` 区间。

### 2.4 卖家还价
`POST /api/bargain/sessions/{sessionId}/counter`（卖家身份：商品绑定账号时仅卖家本人，否则仅要求登录）
Body：`{ "price": 320, "content": "320吧，送保护套充电器" }`
约束：价格须在 `[当前协商价, 商品标价]` 区间（卖家不得越还越低）。

### 2.5 卖家接受（成交确认）
`POST /api/bargain/sessions/{sessionId}/accept`（仅卖家本人；买家无权对自己的议价直接成交）
Body：`{ "content": "成交！" }` → status 变 ACCEPTED，item.status 变 SOLD
并发防护：商品置 SOLD 采用条件更新（仅 ON_SALE 时生效），若商品已被其他买家成交则返回 400「商品已被其他买家成交或已下架」，从数据库层面杜绝"一物多卖"。

### 2.6 拒绝（结束议价）
`POST /api/bargain/sessions/{sessionId}/reject`
Body：`{ "content": "算了，不买了" }` → status 变 REJECTED（拒绝方由后端按登录用户自动判定为 BUYER/SELLER，并走对应归属校验）

### 2.7 AI 议价话术（可选，调用 Python 服务）
`POST /api/bargain/sessions/{sessionId}/ai-reply`
Body：`{ "context": "最近几条消息拼接文本" }`（说话方由后端自动判定；返回结果填入消息页留言框，可编辑后发送）
返回：`{ "content": "AI生成的话术" }`（Python 服务不可用时返回降级话术）

### 2.8 重新议价（删除旧会话，回到"未议价"状态）
`POST /api/bargain/sessions/reset`
Body：`{ "itemId": 1 }`（删除该商品上与当前登录用户相关的全部旧会话，含 REJECTED/ACCEPTED；仅限本人参与的会话，不影响其他买家）
用途：REJECTED 后点"重新议价"。若不删除后端旧会话，前端 5s 轮询会把 REJECTED 旧会话拉回，导致面板闪回"已结束"。成功后消息页议价面板回到发起表单，可重新发起议价。

## 3. 认证 Auth（用户登录）

### 3.0 登录态约定
- 登录/注册成功返回 `{ token, user }`；前端将 token 存入 localStorage，后续请求经 axios 拦截器自动携带请求头 `Authorization: Bearer {token}`。
- `GET /api/auth/me` 与 `POST /api/auth/logout` 依赖该请求头；业务接口沿用 `userId` 路径参数，后端按 Token 校验归属（requireSelf）：未登录返回 401，操作他人数据返回 403。
- 种子账号：`user1 / user2 / user3`（普通用户）、`admin`（管理员），密码均为 `123456`；也可自助注册。
- 50 条种子商品的卖家已全部落到这 4 个保留用户名下（水杉学长 14 / 梧桐学姐 14 / 砚湖边的猫 12 / 平台管理员 10），登录任意账号即可在“我的-我发布的”看到其发布记录。

### 3.1 注册
`POST /api/auth/register`
Body：`{ "username": "3~20位字母数字下划线", "name": "昵称(可空)", "password": "6~32位" }`
返回 data：`{ "token": "...", "user": { "id": 4, "username": "...", "name": "...", "avatar": null } }`（注册成功即自动登录）

### 3.2 登录
`POST /api/auth/login`
Body：`{ "username": "...", "password": "..." }`
成功返回同注册；失败返回 `{ code: 401, message: "用户名或密码错误" }`

### 3.3 当前用户
`GET /api/auth/me`  Header：`Authorization: Bearer {token}`
返回 data：用户对象；token 无效返回 `{ code: 401, message: "登录已失效，请重新登录" }`

### 3.4 登出
`POST /api/auth/logout`  Header：`Authorization: Bearer {token}`
返回 data：`true`（销毁服务端 token）

### 3.5 管理端接口（仅管理员 role=ADMIN，均需 `Authorization: Bearer {adminToken}`）
- `GET /api/admin/stats` → 平台统计：`{ itemTotal, itemOnSale, itemSold, itemOff, userTotal, adminCount, categoryCount }`
- `GET /api/admin/items` → 全部商品（含已售/下架）
- `PUT /api/admin/items/{id}/status` Body：`{ "status": "ON_SALE|OFF|SOLD" }` → 商品上架/下架/标记已售
- `GET /api/admin/users` → 全部用户（含角色）
- `PUT /api/admin/users/{id}/role` Body：`{ "role": "USER|ADMIN" }` → 设置角色
- `DELETE /api/admin/users/{id}` → 删除用户（不能删除当前登录管理员）
权限校验失败返回 `{ code: 403, message: "无管理员权限" }`

## 4. 用户行为（收藏 / 浏览 / 推送）

### 4.1 收藏 / 取消收藏
`POST /api/users/{userId}/favorites`  Body：`{ "itemId": 1 }` → `{ "favorited": true }`（再次调用取消）

### 4.2 收藏列表
`GET /api/users/{userId}/favorites` → `{ "list": [item...] }`

### 4.3 记录浏览
`POST /api/users/{userId}/browse`  Body：`{ "itemId": 1 }` → `{ "ok": true }`

### 4.4 浏览记录
`GET /api/users/{userId}/browse` → `{ "list": [item...] }`

### 4.5 主动推送（长期记忆：收藏/浏览类别的同类新上架）
`GET /api/users/{userId}/recommendations` → `{ "list": [ { "item": {...}, "reason": "因为您收藏过同类[数码电子]商品" } ] }`

### 4.6 推送消息（红点，已并入消息页"系统通知"）
`GET /api/users/{userId}/notifications?markRead=true`
返回：`{ "list": [{ "id":1, "itemId":2, "content":"您关注的[数码电子]有新品上架：...", "read": false, "createdAt": "..." }], "unread": 3 }`
Query 参数 `markRead`（可选，默认 `true`）：`true` 为消息页查看（先标记已读再返回，与站内信"打开即已读"一致）；`false` 为导航栏未读统计（只读不标记，避免轮询误吞新推送红点）。已读状态为后端内存维护（重启清零）。

### 4.7 我发布的商品（我的页-“我发布的”，含已售/下架）
`GET /api/users/{userId}/published` → `{ "list": [item...] }`（按发布时间倒序，返回当前用户 `seller_id` 绑定的全部商品，含状态字段）

### 4.8 我购买的商品（我的页-“我购买的”，议价成交记录）
`GET /api/users/{userId}/purchased` → `{ "list": [item...] }`（返回该买家 `bargain_session` 中状态为 ACCEPTED 的成交商品，按成交时间倒序）

## 5. 站内信 Message（用户间私信，含议价混合聊天流）

鉴权约定：本组接口**全部要求登录**（`Authorization: Bearer {token}`），发送方一律为当前登录用户；未登录返回 401。
场景：买家在商品详情页点“联系卖家”直接发起（携带 itemId），或直接在“消息”页选择会话；卖家删除时其消息级联清理。

### 5.1 发送消息
`POST /api/messages`
Body：`{ "receiverId": 5, "content": "你好，平板还在吗？", "itemId": 22 }`（itemId 可选，来自详情页联系卖家，用于把私信挂到商品上下文）
约束：content 非空且 ≤500 字；不能给自己发；接收方必须存在。返回：完整消息 `{ "id", "senderId", "receiverId", "content", "itemId", "isRead", "createdAt" }`

### 5.2 会话列表
`GET /api/messages/conversations`
返回 data：`[{ "otherId": 1, "otherName": "水杉学长", "lastContent": "...", "lastTime": "...", "unread": 2, "itemId": 21, "itemName": "床上折叠小桌子", "itemPrice": 25, "itemStatus": "ON_SALE" }]`（按最后消息时间倒序；item* 字段来自会话中最近一条带 itemId 的消息，供聊天窗展示“关于”上下文与议价面板开关）

### 5.3 与某人的混合聊天视图（私信 + 议价，自动标记已读）
`GET /api/messages/with/{userId}?itemId=21`
Query 参数 `itemId`（可选）：来自详情页“联系卖家”，用于合并该商品的议价消息与议价面板状态。
返回 data：
```json
{
  "messages": [
    { "id": 1, "type": "CHAT", "sender": "ME|OTHER", "content": "你好", "createdAt": "..." },
    { "id": 5, "type": "BARGAIN", "sender": "BUYER|SELLER", "role": "OFFER|COUNTER|ACCEPT|REJECT", "price": 300, "content": "300吧", "createdAt": "..." }
  ],
  "bargain": { "sessionId": 6, "status": "NEGOTIATING", "currentPrice": 300, "role": "BUYER|SELLER" }
}
```
说明：messages 为私信与议价消息按时间升序的合并流；`bargain.role` 为当前登录用户在该议价会话中的角色（后端按商品 `seller_id` 自动判定），bargain 为 null 表示尚未发起议价。调用后对方发来的私信未读自动标记为已读。

### 5.4 未读总数（导航栏红点）
`GET /api/messages/unread-count` → `{ "unread": 3 }`

## 6. Python AI 服务（FastAPI，端口 8000）

### 6.1 健康检查
`GET /health` → `{ "status": "ok" }`

### 6.2 描述润色
`POST /polish`  Body：`{ "text": "..." }` → `{ "polished": "..." }`

### 6.3 议价话术生成
`POST /generate`  Body：`{ "role": "BUYER|SELLER", "context": "...", "maxTokens": 120 }` → `{ "content": "..." }`
说明：`llm_client.py` 基于 LangChain（langchain-openai `ChatOpenAI`）调用，支持本地 LM Studio（`http://localhost:1234/v1`）或云端 OpenAI 兼容 API，配置写入 `ai-service-python/.env`（模板见 `.env.example`）；无 Key 时走规则模板降级。

## 7. 前端路由（Vue3）

- `/` 首页：搜索栏 + 分类筛选 + 商品列表（卡片式，仿南林官网布局）
- `/login` 登录/注册页：登录、注册两 Tab，成功后跳回原页面或「我的」
- `/publish` 发布页（需登录）：表单 + “智能提取”按钮
- `/detail/:id` 详情页：商品信息 + 价格评估提示 + 收藏（需登录）+ “联系卖家”入口（需登录，携带商品上下文进入消息页聊天窗，聊天窗内直接议价）
- `/mine` 我的（需登录）：我发布的 / 我购买的 / 收藏列表 / 浏览记录
- `/messages` 消息（需登录）：左侧会话列表（含置顶"系统通知"，展示收藏/浏览类目的新品推荐，未读角标）+ 右侧聊天窗（私信与议价消息统一时间轴，底部议价面板支持发起/出价/还价/接受/拒绝/AI 话术，无"当前角色"选择，身份由后端自动判定），支持从详情页"联系卖家"直达会话
