# ai-service-python — 校园二手交易智能助手 AI 增强层

> 负责人：B（本模块 README 作者）· FastAPI 服务，端口 8000

项目的 LLM 语言生成层，只做两件事：**商品描述润色**与**议价话术生成**。所有确定性业务（提取、搜索、评估、推送、状态机）都在 Java 后端完成，本服务不参与任何业务决策；LLM 未配置或调用失败时自动降级，不影响主链路。

## 技术栈

Python 3.10、FastAPI、uvicorn、LangChain（`langchain-openai` 的 `ChatOpenAI` + `PromptTemplate`）、python-dotenv、pydantic。

## 目录结构

```
ai-service-python/
├── app.py            # FastAPI 入口：路由 /health /polish /generate，CORS
├── llm_client.py     # ChatOpenAI 客户端：读 .env 配置、统一超时/异常兜底、返回 None 走降级
├── prompts.py        # 中文提示词模板（买家话术/卖家话术/描述润色）
├── requirements.txt
├── .env.example      # 环境变量模板（复制为 .env 使用）
└── .env              # 本地配置（gitignore，勿提交）
```

## 功能与接口

| 接口 | 方法 | 作用 | 调用方 |
| --- | --- | --- | --- |
| `/health` | GET | 健康检查，返回 `{"status":"ok"}` | 部署探活 |
| `/polish` | POST | 把口语描述润色为简洁上架文案，保留真实信息不夸大 | Java `PythonAIClient`（发布页「AI 润色」） |
| `/generate` | POST | 按角色（BUYER/SELLER）+ 议价上下文生成 60 字内话术 | Java `PythonAIClient`（议价窗「AI 帮我说话」） |

调用示例：

```bash
curl -X POST http://localhost:8000/polish -H "Content-Type: application/json" \
  -d '{"description":"出个平板八成新350块追剧上网课都流畅"}'

curl -X POST http://localhost:8000/generate -H "Content-Type: application/json" \
  -d '{"role":"BUYER","context":"卖家报价260元，买家出价230元"}'
```

## LLM 配置

复制 `.env.example` 为 `.env`（或直接导出环境变量，环境变量优先级更高）：

```ini
LLM_BASE_URL=http://localhost:1234/v1   # OpenAI 兼容网关地址，注意带 /v1
LLM_API_KEY=sk-xxx                      # API Key，非空才启用 LLM
LLM_MODEL=qwen2.5-7b-instruct           # 模型名
# 可选
LLM_TEMPERATURE=0.7
LLM_MAX_TOKENS=200
```

常见网关：

| 场景 | LLM_BASE_URL | LLM_MODEL 示例 |
| --- | --- | --- |
| 本地 LM Studio | `http://localhost:1234/v1` | 本地下载的模型名 |
| OpenAI | `https://api.openai.com/v1` | `gpt-4o-mini` |
| DeepSeek | `https://api.deepseek.com/v1` | `deepseek-chat` |
| 通义千问兼容模式 | `https://dashscope.aliyuncs.com/compatible-mode/v1` | `qwen-plus` |

## 启动

```bash
cd ai-service-python
python3 -m venv .venv && source .venv/bin/activate   # Windows: .venv\Scripts\activate
pip install -r requirements.txt
python3 app.py                                        # 或 uvicorn app:app --port 8000
```

启动日志会打印 `LLM 已完整配置` 或 `LLM 未完整配置(...)`，据此判断是否启用了大模型。改完 `.env` 需重启服务（配置仅在启动时加载一次）。

## 降级策略

`llm_client.chat()` 捕获一切异常（缺 Key、网络不可达、超时、网关报错）并返回 `None`：

- `/polish` 降级为返回原文；
- `/generate` 降级为返回 `app.py` 内置的规则模板话术（按买家/卖家两套固定话术兜底）；
- 接口恒返回 200，Java 侧无感知，核心交易链路零中断。

设计原则：LLM 是**可插拔增强**而非依赖项，保证答辩现场无网/无 Key 也能完整演示全部功能。

## 与 Java 后端的约定

- 请求/响应均为 JSON，字段用驼峰命名（`description` / `role` / `context` / `result`）；
- Java 侧 `PythonAIClient` 配置 `PYTHON_URL` 指向本服务，默认 `http://localhost:8000`；
- 前端不直接调用本服务，统一经 Java 后端转发（`vue.config.js` 中 `/ai` 代理仅为备用）。
