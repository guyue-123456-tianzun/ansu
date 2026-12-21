"""值班简报成文：只依据 Java 聚合好的统计数据，输出四章节 Markdown；护栏不过交回模板。"""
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

SYSTEM_PROMPT = """你是高校宿舍用电安全值班简报的撰写助手。只能使用用户给的统计数据，不得编造任何数字、宿舍号、人名或制度。
硬规则：
1. 只输出 JSON：{"content_md":"..."}，content_md 是 Markdown 正文，不要代码块。
2. 正文必须包含五个二级标题：## 一、安全态势、## 二、违规与处置、## 三、申诉与学习、## 四、建议、## 五、问答质量。
   问答质量段只使用 stats 里的 qa_* 数字（qa_hit_rate / qa_regulation_hit_rate 为百分比数值），没有 qa_total 时写“统计区间暂无提问记录”。
3. 所有数字必须来自输入，不得自行计算比率（闭环率已给出 closure_pct）；不得写“环比/同比/较昨日”等无依据对比。
4. 不要编造未给出的宿舍号；只能使用 top_dorms 里出现的宿舍。
5. 建议要贴合数据：告警集中、有锁定、有未闭环、有申诉待复核时分别给出对应提醒。
6. 宿舍号统一写成「314 宿舍」，不要写「314 室」；同一指标不在多个章节重复。
6. 语气客观、书面，300-500 字，面向值班交接。"""

FORBIDDEN = re.compile(r"保证|绝对|必然|一定会|百分之百|环比|同比|较昨日|较上周")
NUMBER = re.compile(r"\d+(?:\.\d+)?")
REQUIRED = ["一、安全态势", "二、违规与处置", "三、申诉与学习", "四、建议", "五、问答质量"]


class BriefingRequest(BaseModel):
    date: str
    type: str = "daily"
    building: str = "1 号楼"
    window: dict[str, Any] = Field(default_factory=dict)
    stats: dict[str, Any] = Field(default_factory=dict)
    top_dorms: list[dict[str, Any]] = Field(default_factory=list)


def strip_fence(raw: str) -> str:
    text = raw.strip()
    if text.startswith("```"):
        text = re.sub(r"^```[a-zA-Z]*\s*", "", text)
        text = re.sub(r"\s*```$", "", text)
    return text.strip()


def to_float_set(text: str) -> set[float]:
    values = set()
    for token in NUMBER.findall(text):
        try:
            values.add(round(float(token), 3))
        except ValueError:
            continue
    return values


@router.post("/briefing")
async def briefing(body: BriefingRequest,
                   x_internal_token: str | None = Header(default=None, alias="X-Internal-Token")):
    require_internal_token(x_internal_token)
    if not settings.llm_api_key:
        raise HTTPException(status_code=503, detail="RAG_LLM_API_KEY 未配置")

    payload = body.model_dump()
    user_prompt = (
        "请根据以下统计数据撰写值班简报（JSON）：\n"
        + json.dumps(payload, ensure_ascii=False)
        + "\n\n只输出 {\"content_md\":\"...\"}。"
    )

    started = time.time()
    try:
        async with httpx.AsyncClient(timeout=httpx.Timeout(60.0, connect=10.0)) as client:
            response = await client.post(
                f"{settings.llm_base_url.rstrip('/')}/chat/completions",
                headers={"Authorization": f"Bearer {settings.llm_api_key}"},
                json={
                    "model": settings.llm_model,
                    "temperature": 0.35,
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
        content_md = str(parsed.get("content_md", "")).strip()
    except Exception as exc:
        raise HTTPException(status_code=502, detail="LLM 输出不是合法 JSON") from exc

    problems: list[str] = []
    if not content_md:
        problems.append("content_md 为空")
    if not all(heading in content_md for heading in REQUIRED):
        problems.append("缺少四章节标题")
    if len(content_md) < 200:
        problems.append("正文过短")
    if len(content_md) > 4000:
        problems.append("正文过长")
    if FORBIDDEN.search(content_md):
        problems.append("含无依据表述")

    allowed = to_float_set(json.dumps(payload, ensure_ascii=False))
    invented = sorted({n for n in NUMBER.findall(content_md)
                       if round(float(n), 3) not in allowed})
    guard = {
        "numbers_from_payload": len(invented) == 0,
        "invented_numbers": invented,
        "forbidden_words": not FORBIDDEN.search(content_md),
        "sections_ok": all(heading in content_md for heading in REQUIRED),
    }
    if invented:
        problems.append("出现输入中没有的数字")
    if problems:
        raise HTTPException(status_code=422, detail={"guard": guard, "problems": problems,
                                                     "content_md": content_md[:1200]})

    return {
        "code": 0,
        "data": {"content_md": content_md, "guard": guard},
        "gen_by": "llm",
        "model": settings.llm_model,
        "latency_ms": int((time.time() - started) * 1000),
    }
