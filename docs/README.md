# 校园二手交易智能助手（SecondHandTradeAssistant）

> 课程大作业（课题 8）· 四位同学协作完成 · Java + Python 跨语言架构 + LLM 增强

面向在校学生的二手交易平台，覆盖「发布 → 搜索 → 议价 → 成交 → 推送」完整业务闭环。核心业务算法全部自主实现：手写编辑距离模糊搜索、同义词扩展、正则智能提取、议价状态机、价格评估（基于历史成交价）、基于收藏/浏览的主动推送；Python AI 层接入 OpenAI 兼容大模型，提供描述润色与议价话术生成，无 Key 或调用失败时自动降级，不阻塞主链路。

## 小组分工

| 成员 | 负责模块 | 主要产出 |
| --- | --- | --- |
| A | backend-java | Spring Boot 后端全部代码、跨语言集成（PythonAIClient）、一键启动脚本 `run.sh`、前后端联调 |
| B | ai-service-python | FastAPI 服务、LangChain 接入 OpenAI 兼容网关、提示词设计、优雅降级策略、`.env.example` |
| C | frontend-vue | Vue3 全部页面（首页/登录/发布/详情/我的/消息/管理）、登录态与路由守卫、Axios 封装、议价聊天窗、站内信与系统通知 |
| D | database、docs | 建表脚本 `schema.sql`、种子数据与数据清洗（`raw_data.csv` → `init_data.sql`）、测试用例设计、全套课程文档 |

> 提交前请将上表替换为小组成员真实姓名与学号。

## 功能概览

| 模块 | 说明 | 对应课题要求 |
| --- | --- | --- |
| 智能发布 | 口语描述一键提取类别/价格/成色（正则规则引擎），可选 LLM 润色上架文案 | 基本② / 进阶④ |
| 模糊搜索 | 手写 Levenshtein 编辑距离 + 同义词扩展，搜「单车」可命中「自行车」 | 基本③ |
| 组合筛选 | 关键词 + 类别 + 价格区间 + 按价格/时间排序 + 分页 | 基本③④ |
| AI 议价 | 状态机驱动「出价 → 还价 → 成交/拒绝」，聊天窗展示，LLM 生成话术 | 进阶③ |
| 价格评估 | 基于同类商品历史成交价（样本不足时降级为在售标价）计算均值/标准差，给出参考区间与三档建议 | 进阶① |
| 主动推送 | 记录收藏/浏览作为长期记忆，同类新品上架时红点提醒 | 进阶② |
| 管理后台 | 平台统计、商品上下架、用户角色管理（role=ADMIN） | 加分项 |

## 技术栈

| 层 | 技术 |
| --- | --- |
| 后端 | Java 17、Spring Boot 3、MyBatis（注解 Mapper）、MySQL 8、RestTemplate |
| AI 层 | Python 3.10、FastAPI、LangChain（langchain-openai）、python-dotenv、uvicorn |
| 前端 | Vue 3、Element Plus、Vue Router、Axios |
| LLM | OpenAI 兼容接口（LM Studio 本地模型或任意云端兼容网关） |

## 环境要求

JDK 17+、Maven 3.6+、Python 3.10+、Node 18+、MySQL 8.x。Windows 使用 Git Bash 或直接运行 `run.bat`。详细从零搭建步骤见 [docs/DEPLOY.md](docs/DEPLOY.md)。

## 快速启动

```bash
# 方式一：一键启动（自动检查 MySQL -> 启动 Python -> 启动 Java -> 启动 Vue）
./run.sh            # macOS / Linux
run.bat             # Windows

# 方式二：分步启动（4 个终端）
# 1. 初始化数据库
mysql -uroot -p < database/schema.sql
mysql -uroot -p < database/init_data.sql

# 2. 启动 Python AI 服务（端口 8000，未配 LLM 时自动降级运行）
cd ai-service-python
python3 -m venv .venv && source .venv/bin/activate
pip install -r requirements.txt
python3 app.py

# 3. 启动 Java 后端（端口 8080，默认连 root/123456@localhost:3306/second_hand_trade）
cd ../backend-java
mvn spring-boot:run

# 4. 启动 Vue 前端（端口 3000）
cd ../frontend-vue
npm install && npm run serve
```

启动后访问 `http://localhost:3000`，健康检查：`curl http://localhost:8000/health`（Python）与 `curl http://localhost:8080/api/items?size=1`（Java）。

**内置账号（密码均为 `123456`）**

| 用户名 | 角色 | 说明 |
| --- | --- | --- |
| `user1` | 普通用户 | 水杉学长，种子商品中绑定为卖家 |
| `user2` | 普通用户 | 梧桐学姐 |
| `user3` | 普通用户 | 砚湖边的猫 |
| `admin` | 管理员 | 登录后导航栏出现「平台管理」 |

## 运行效果截图

按 PDF 要求，README 附运行效果截图（首页、商品详情含价格评估、议价聊天窗、管理后台）。截图已整理在 [docs/screenshots/](docs/screenshots/)，截图清单与命名规范见该目录下 `README.md`。

## 常见问题

**Q1：`mysql: command not found`**
未安装 MySQL 或未加入 PATH。macOS 执行 `brew install mysql && brew services start mysql`，Windows 安装 MySQL 8 并勾选加入 PATH。

**Q2：Java 后端报 `Access denied for user 'root'`**
数据库密码不是默认的 `123456`。用环境变量覆盖：`MYSQL_USER=root MYSQL_PASSWORD=你的密码 mvn spring-boot:run`，或在 `application.yml` 中修改默认值。

**Q3：AI 润色/话术返回固定模板，没有 AI 效果**
LLM 未配置或网关不可达（服务自动降级，属正常行为）。按 [ai-service-python/README.md](ai-service-python/README.md) 配置 `.env` 中 `LLM_BASE_URL / LLM_API_KEY / LLM_MODEL` 三项后重启 Python 服务。

**Q4：议价时提示「仅卖家本人可进行该操作」**
种子数据中 `seller_id` 已映射账号的商品，还价/拒绝必须用卖家本人账号（如 `user1`）登录；未映射账号的种子商品不受限，登录任意账号即可模拟。

**Q5：端口被占用**
3000/8000/8080 任一被占用时启动失败。`lsof -i :端口` 查看占用进程并结束，或修改 `vue.config.js`（前端）/`application.yml`（后端）/uvicorn 命令（AI）。

## 文档索引

| 文档 | 内容 | 对应 PDF 等级 |
| --- | --- | --- |
| [docs/REQUIREMENTS.md](docs/REQUIREMENTS.md) | 功能需求清单对照表、用户场景 | 中等 |
| [docs/DESIGN.md](docs/DESIGN.md) | 架构图、时序图、数据库设计、算法选型理由 | 中等 |
| [docs/API.md](docs/API.md) | 全部 REST 接口契约 | 附加 |
| [docs/DEPLOY.md](docs/DEPLOY.md) | 从零环境搭建与部署 | 良好 |
| [docs/ANALYSIS.md](docs/ANALYSIS.md) | 需求分析、边界情况、非功能约束 | 良好 |
| [docs/SUMMARY.md](docs/SUMMARY.md) | 踩坑复盘与改进方向 | 优秀 |
| [docs/test_cases/](docs/test_cases/) | 提取/搜索测试用例与准确率报告 | 基础 |
| [database/data_cleaning/](database/data_cleaning/) | 原始语料、清洗规则与清洗日志 | 良好 |

各模块独立说明：后端见 [backend-java/README.md](backend-java/README.md)，AI 服务见 [ai-service-python/README.md](ai-service-python/README.md)，前端见 [frontend-vue/README.md](frontend-vue/README.md)，数据库见 [database/README.md](database/README.md)。
