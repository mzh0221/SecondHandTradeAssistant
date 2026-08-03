"""
校园二手交易智能助手 —— Python AI 增强服务（FastAPI + LangChain）

路由：
    GET  /health    健康检查
    POST /polish    商品描述润色
    POST /generate  议价话术生成

特性：
    - 启用 CORS，允许前端 Vue 与 Java 后端（8080）跨域调用
    - 统一返回 JSON
    - LLM 调用基于 LangChain（ChatOpenAI + PromptTemplate），配置见 ai-service-python/.env
    - LLM 不可用时优雅降级（润色返回原文，话术返回规则模板）

启动：
    python3 app.py            # 或
    uvicorn app:app --host 0.0.0.0 --port 8000
"""

import logging
from typing import Optional

import uvicorn
from fastapi import FastAPI, HTTPException
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel, Field

import llm_client  # LangChain LLM 客户端
import prompts     # LangChain PromptTemplate 模板

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s [%(levelname)s] %(name)s: %(message)s",
)
logger = logging.getLogger("ai-service")

app = FastAPI(
    title="校园二手交易智能助手 AI 服务",
    description="商品描述润色 / 议价话术生成（OpenAI 兼容 LLM，支持降级）",
    version="1.0.0",
)

# 启用 CORS：开发环境放开全部来源；credentials 必须关闭（与 allow_origins=["*"] 组合才合法）
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=False,
    allow_methods=["*"],
    allow_headers=["*"],
)


# ---------------------------------------------------------------- 请求模型
class PolishRequest(BaseModel):
    """描述润色请求"""

    text: str = Field(..., min_length=1, max_length=1000, description="待润色的商品描述")
    maxTokens: Optional[int] = Field(default=200, ge=1, le=2000, description="最大生成 token 数")


class GenerateRequest(BaseModel):
    """议价话术生成请求"""

    role: str = Field(..., description="BUYER（买家）或 SELLER（卖家）")
    context: str = Field(default="", max_length=2000, description="最近几条议价消息拼接的上下文")
    maxTokens: Optional[int] = Field(default=120, ge=1, le=2000, description="最大生成 token 数")


# ---------------------------------------------------------------- 降级逻辑
def _fallback_polish(text: str) -> str:
    """LLM 不可用时：清理多余空白后返回原文"""
    return " ".join(text.split())


def _fallback_bargain(role: str, context: str) -> str:
    """LLM 不可用时：基于角色生成规则话术"""
    if role == "SELLER":
        return "同学你好，这个价格稍微有点低了，咱俩再商量商量，可以小幅度让一点，东西成色真的不错。"
    return "学长/学姐你好，我是在校学生，预算有限，诚心想要，能不能再优惠一点？"


# ---------------------------------------------------------------- 路由
@app.get("/health")
def health() -> dict:
    """健康检查"""
    return {"status": "ok"}


@app.post("/polish")
def polish(req: PolishRequest) -> dict:
    """商品描述润色：LLM 可用时调用 LLM，否则返回原文"""
    prompt = prompts.POLISH_PROMPT.format(text=req.text)
    result = llm_client.chat(
        system=prompts.POLISH_SYSTEM,
        prompt=prompt,
        max_tokens=req.maxTokens,
    )
    return {"polished": result if result else _fallback_polish(req.text)}


@app.post("/generate")
def generate(req: GenerateRequest) -> dict:
    """议价话术生成：LLM 可用时调用 LLM，否则返回规则话术"""
    role = (req.role or "").strip().upper()
    if role not in ("BUYER", "SELLER"):
        raise HTTPException(status_code=400, detail="role 仅支持 BUYER 或 SELLER")
    template = (
        prompts.BARGAIN_BUYER_PROMPT if role == "BUYER" else prompts.BARGAIN_SELLER_PROMPT
    )
    prompt = template.format(context=req.context or "（暂无历史消息）")
    result = llm_client.chat(
        system=prompts.BARGAIN_SYSTEM,
        prompt=prompt,
        max_tokens=req.maxTokens,
    )
    return {"content": result if result else _fallback_bargain(role, req.context)}


if __name__ == "__main__":
    uvicorn.run(app, host="0.0.0.0", port=8000)
