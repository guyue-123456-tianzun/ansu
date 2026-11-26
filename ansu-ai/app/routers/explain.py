"""告警三段式解释：模型生成 + 数字/禁用词护栏，失败由 Java 回退模板。"""
import json
import re
import time
from typing import Any

import httpx
from fastapi import APIRouter, Header, HTTPException
from pydantic import BaseModel, Field

from app.config import settings
from app.routers.health import require_internal_token

router = APIRouter()

SYSTEM_PROMPT = """你是高校宿舍用电安全的解释助手。只能依据给定的“告警事实”和“判定规则”写解释，不得使用外部知识。
硬规则：
1. 只输出 JSON：{"what":"...","why":"...","action":"..."}，不要 Markdown。
2. 所有数字必须来自输入；不得编造条款号、处罚金额、设备名称。
3. what：发生了什么（时间、功率变化、功率因数、持续时间），1-2 句；时间只写 HH:mm:ss，不要写日期。
4. why：逐条点出判定依据（功率因数下限、阶跃下限、持续下限、当前处置线），用 payload 里的数字，1-2 句。
5. action：必须覆盖三条路径——撤除后多久恢复、如何申诉、首次违规完成学习可提前恢复；若某条不适用可省略，1-2 句。
6. 语气中性、不羞辱、不使用“保证/绝对/一定/必然”。"""

FORBIDDEN = re.compile(r"保证|绝对|必然|一定会|百分之百")
NUMBER = re.compile(r"\d+(?:\.\d+)?")


class ExplainRequest(BaseModel):
    alert: dict[str, Any] = Field(default_factory=dict)
    snapshot: dict[str, Any] = Field(default_factory=dict)
    rule: dict[str, Any] = Field(default_factory=dict)
    facts: dict[str, Any] = Field(default_factory=dict)
    student_question: str | None = None


def strip_fence(raw: str) -> str:
    text = raw.strip()
    if text.startswith("```"):
        text = re.sub(r"^```[a-zA-Z]*\s*", "", text)
        text = re.sub(r"\s*```$", "", text)
    return text.strip()


@router.post("/explain")
async def explain(body: ExplainRequest,
                  x_internal_token: str | None = Header(default=None, alias="X-Internal-Token")):
    require_internal_token(x_internal_token)
    if not settings.llm_api_key:
        raise HTTPException(status_code=503, detail="RAG_LLM_API_KEY 未配置")

    payload = body.model_dump()
    user_prompt = (
        "告警事实与规则如下（JSON）：\n"
        + json.dumps(payload, ensure_ascii=False)
        + "\n\n请输出三段式解释 JSON。"
    )
    started = time.time()
    try:
        async with httpx.AsyncClient(timeout=httpx.Timeout(30.0, connect=10.0)) as client:
            response = await client.post(
                f"{settings.llm_base_url.rstrip('/')}/chat/completions",
                headers={"Authorization": f"Bearer {settings.llm_api_key}"},
                json={
                    "model": settings.llm_model,
                    "temperature": 0.3,
                    "messages": [
                        {"role": "system", "content": SYSTEM_PROMPT},
                        {"role": "user", "content": user_prompt},
                    ],
                },
            )
            response.raise_for_status()
            data = response.json()
    except httpx.HTTPStatusError as exc:
        raise HTTPException(status_code=502, detail=f"LLM 返回 {exc.response.status_code}") from exc
    except Exception as exc:
        raise HTTPException(status_code=502, detail=f"LLM 调用失败：{type(exc).__name__}") from exc

    raw = strip_fence(data["choices"][0]["message"]["content"])
    try:
        start, end = raw.find("{"), raw.rfind("}")
        parsed = json.loads(raw[start:end + 1])
    except Exception as exc:
        raise HTTPException(status_code=502, detail="LLM 输出不是合法 JSON") from exc

    what = str(parsed.get("what", "")).strip()
    why = str(parsed.get("why", "")).strip()
    action = str(parsed.get("action", "")).strip()
    if not what or not why or not action:
        raise HTTPException(status_code=502, detail="LLM 缺少三段式字段")

    text = what + why + action
    # 按数值比较：5 与 5.0 视为同一个数，避免把正常表达判成编造
    def values(chunk: str) -> set[float]:
        return {round(float(n), 3) for n in NUMBER.findall(chunk)}

    allowed = values(json.dumps(payload, ensure_ascii=False))
    invented = sorted({n for n in NUMBER.findall(text) if round(float(n), 3) not in allowed})
    guard = {
        "numbers_from_payload": len(invented) == 0,
        "invented_numbers": invented,
        "forbidden_words": bool(FORBIDDEN.search(text)),
    }
    if not guard["numbers_from_payload"] or guard["forbidden_words"]:
        # 护栏不过直接判失败，Java 回退模板，避免把编造数字展示给学生
        raise HTTPException(status_code=422, detail={"guard": guard, "what": what, "why": why, "action": action})

    return {
        "code": 0,
        "data": {
            "what": what,
            "why": why,
            "action": action,
            "rule_ref": body.rule.get("rule_ref"),
            "threshold_version": body.rule.get("threshold_version"),
            "guard": guard,
        },
        "gen_by": "llm",
        "model": settings.llm_model,
        "latency_ms": int((time.time() - started) * 1000),
    }
