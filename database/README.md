# database — 校园二手交易智能助手数据库

> 负责人：D（本模块 README 作者）· MySQL 8.x，库名 `second_hand_trade`，字符集 utf8mb4

覆盖数据建模、种子数据整理与清洗，是「发布 → 搜索 → 议价 → 成交 → 推送」闭环的存储底座。全部建表与数据脚本可在全新 MySQL 上直接执行，无手工步骤。

## 目录结构

```
database/
├── schema.sql            # 建库建表 + 种子账号（可重复执行，自动 DROP 重建）
├── init_data.sql         # 50 条商品种子数据（含卖家账号映射 UPDATE）
└── data_cleaning/
    ├── raw_data.csv      # 原始语料（53 条，来源已脱敏）
    ├── cleaning_rules.md # 清洗规则（判重/口语清洗/价格格式化/成色归一/类别映射）
    └── cleaning_log.txt  # 清洗过程日志 + 人工复核记录
```

## 表设计

| 表 | 作用 | 关键字段与约束 |
| --- | --- | --- |
| `users` | 登录账号体系 | `username` 唯一；`password_hash` 为 BCrypt 哈希；`role` 区分 USER/ADMIN |
| `item` | 商品 | `category`（5 类）、`item_condition`（5 档成色）、`price` DECIMAL(10,2)；`seller_id` 外键关联 users（可空，种子商品部分映射）；`status`：ON_SALE/SOLD/OFF；索引：category/price/created_at/seller_id |
| `bargain_session` | 议价会话（状态机） | `status`：NEGOTIATING/ACCEPTED/REJECTED；`current_price` 记录当前协商价（成交后即历史成交价，供价格评估回流）；外键 item_id/buyer_id 级联删除 |
| `bargain_message` | 议价消息流水 | `sender` BUYER/SELLER；`role` OFFER/COUNTER/ACCEPT/REJECT；每条出价/还价/接受/拒绝落一条 |
| `user_log` | 行为日志（长期记忆） | `action_type` FAVORITE/BROWSE；唯一键 `(user_id, item_id, action_type)` 防重复记录 |

表间关系：`item.seller_id → users.id`；`bargain_session.item_id → item.id`、`bargain_session.buyer_id → users.id`；`bargain_message.session_id → bargain_session.id`；`user_log.user_id → users.id`、`user_log.item_id → item.id`。议价会话/消息/日志均级联删除，保证管理端删用户或商品时数据自洽。

## 数据来源与清洗

原始语料来自南林校园二手 QQ 群、跳蚤论坛与毕业季转让信息（2026-04 ~ 2026-05 收集，已脱敏），共 53 条，经清洗后入库 50 条。清洗要点（详见 `data_cleaning/cleaning_rules.md`）：

- **判重**：以「商品名 + 价格 + 关键配置词」三元组指纹去重，同一条被多人转发仅保留最早；
- **口语清洗**：删除「出个 / 甩卖 / V我 / 懂的来」等无信息量词；
- **价格格式化**：`350块 / ¥85 / 85元` 统一为数字金额（元，保留 2 位小数）；
- **成色归一**：口语描述映射到 `全新/九成新/八成新/七成新/六成新` 标准词表；
- **类别映射**：口语类别映射到 `数码电子/教材书籍/生活用品/运动户外/服饰箱包` 五类；
- **人工复核**：50 条全部经 2 名成员复核通过，记录在 `cleaning_log.txt`。

## 导入步骤

```bash
# 方式一：脚本内自动初始化（run.sh 会检查库是否存在，不存在则执行）
bash run.sh

# 方式二：手动执行
mysql -uroot -p < database/schema.sql      # 建库建表 + 种子账号（幂等，会重建表）
mysql -uroot -p < database/init_data.sql   # 50 条商品数据
```

注意：`schema.sql` 会 DROP 后重建全部表，重复执行会清空数据，仅用于首次初始化或重置环境。

## 种子账号

密码统一为 `123456`（BCrypt 哈希存储，明文不出现在代码中）：

| 用户名 | 昵称 | 角色 |
| --- | --- | --- |
| `user1` | 水杉学长 | USER（种子商品中绑定为卖家） |
| `user2` | 梧桐学姐 | USER |
| `user3` | 砚湖边的猫 | USER |
| `admin` | 平台管理员 | ADMIN |

种子商品的卖家账号映射在 `init_data.sql` 末尾通过 `UPDATE item SET seller_id = (SELECT id FROM users WHERE name = item.seller) WHERE seller IN (...)` 完成，昵称未匹配账号的种子商品 `seller_id` 保持 NULL（演示时可模拟卖家还价）。
