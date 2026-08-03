"""
LangChain LLM 客户端（langchain-openai 实现）

从环境变量 / .env 文件读取配置：
    LLM_BASE_URL   OpenAI 兼容接口地址，如 http://localhost:1234/v1（LM Studio）或云端兼容网关
    LLM_API_KEY    API Key（未配置时视为不可用，走降级）
    LLM_MODEL      模型名，如 qwen2.5-7b-instruct / gpt-4o-mini

约定：
    - 配置加载顺序：系统环境变量 > .env 文件（python-dotenv，不会覆盖已有环境变量）
    - 未配置 API Key / 配置缺失 / 调用异常时返回 None，由上层决定降级策略
    - LLM 调用统一通过 LangChain 组件（ChatOpenAI + PromptTemplate + 消息对象）完成
"""

import logging
import os
from pathlib import Path
from typing import Optional

from dotenv import load_dotenv
from langchain_core.messages import HumanMessage, SystemMessage
from langchain_openai import ChatOpenAI

logger = logging.getLogger("llm-client")

# ---------------------------------------------------------------- .env 加载
# 依次尝试加载：本目录 .env（ai-service-python/.env）→ 项目根 .env（SecondHandTradeAssistant/.env）
# override=False：已存在的系统环境变量优先，.env 仅作兜底
_ENV_CANDIDATES = [
    Path(__file__).resolve().parent / ".env",          # ai-service-python/.env
    Path(__file__).resolve().parent.parent / ".env",   # 项目根/.env
]
for _env_path in _ENV_CANDIDATES:
    if _env_path.exists():
        load_dotenv(dotenv_path=_env_path, override=False)
        logger.info("已加载 .env 配置：%s", _env_path)


def _read_env(name: str) -> str:
    """读取环境变量并去除首尾空白"""
    return os.environ.get(name, "").strip()


def _read_float_env(name: str, default: float) -> float:
    """读取浮点型环境变量，非法/缺失时回退默认值"""
    try:
        return float(_read_env(name) or default)
    except ValueError:
        return default


def _read_int_env(name: str, default: int) -> int:
    """读取整型环境变量，非法/缺失时回退默认值"""
    try:
        return int(_read_env(name) or default)
    except ValueError:
        return default


# LLM 实例缓存：按 temperature 维度复用 ChatOpenAI，避免每次请求重复建连
_llm_instances: dict[float, ChatOpenAI] = {}


def get_llm(temperature: Optional[float] = None) -> Optional[ChatOpenAI]:
    """
    根据环境变量构建（并缓存）LangChain ChatOpenAI 实例。

    :param temperature: 采样温度（默认取 LLM_TEMPERATURE 环境变量，缺省 0.7）
    :return: ChatOpenAI 实例；配置不完整时返回 None（上层降级）
    """
    if temperature is None:
        temperature = _read_float_env("LLM_TEMPERATURE", 0.7)

    base_url = _read_env("LLM_BASE_URL").rstrip("/")
    api_key = _read_env("LLM_API_KEY")
    model = _read_env("LLM_MODEL")

    if not base_url or not api_key or not model:
        logger.warning(
            "LLM 未完整配置（LLM_BASE_URL=%s, LLM_API_KEY=%s, LLM_MODEL=%s），返回 None 走降级；"
            "请在 ai-service-python/.env 中配置后重启服务",
            bool(base_url), bool(api_key), bool(model),
        )
        return None

    cached = _llm_instances.get(temperature)
    if cached is not None:
        return cached

    # langchain-openai：base_url 指向 OpenAI 兼容网关（含 /v1 前缀），超时放宽以兼容本地模型
    llm = ChatOpenAI(
        model=model,
        base_url=base_url,
        api_key=api_key,
        temperature=temperature,
        max_tokens=None,      # 通过 invoke 的生成参数按次控制，避免污染实例级默认
        timeout=60,
        max_retries=1,
    )
    _llm_instances[temperature] = llm
    return llm


def chat(
    prompt: str,
    system: str = "",
    max_tokens: Optional[int] = None,
    temperature: Optional[float] = None,
) -> Optional[str]:
    """
    调用 LLM 生成文本（LangChain ChatOpenAI）。

    :param prompt:      用户消息（必填）
    :param system:      系统提示词（可空）
    :param max_tokens:  最大生成 token 数（默认取 LLM_MAX_TOKENS，缺省 200）
    :param temperature: 采样温度（默认取 LLM_TEMPERATURE，缺省 0.7）
    :return: 生成文本；配置缺失或调用异常时返回 None
    """
    if max_tokens is None:
        max_tokens = _read_int_env("LLM_MAX_TOKENS", 200)
    if temperature is None:
        temperature = _read_float_env("LLM_TEMPERATURE", 0.7)

    llm = get_llm(temperature=temperature)
    if llm is None:
        return None

    # 组装消息（LangChain 消息组件）
    messages = []
    if system:
        messages.append(SystemMessage(content=system))
    messages.append(HumanMessage(content=prompt))

    try:
        # 按次覆盖生成参数：max_tokens 与 temperature 均由调用方控制
        response = llm.invoke(
            messages,
            max_tokens=max_tokens,
            temperature=temperature,
        )
        content = (response.content or "").strip()
        return content or None
    except Exception as exc:  # noqa: BLE001 —— 任何异常均降级处理
        logger.error("LLM 调用失败：%s", exc)
        return None
