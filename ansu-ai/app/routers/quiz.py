"""基于规定的出题接口：调用 GLM 生成候选单选题，返回带原文引用的 JSON。

只做「生成 + 结构校验」，业务落库与人工审核在 Java 侧。
"""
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

SYSTEM_PROMPT = """你是高校宿舍用电安全出题专家。你只能依据“资料片段”出题，不得使用资料之外的知识。
硬规则：
1. 每题必须能在资料中找到依据，必须给出 source_chunk_id 和原文 source_quote（必须是资料片段中的原话）。
2. 不得编造条款号、数字、处罚；不得把“建议”写成“必须”。
3. 单选题 4 个选项，只有 1 个正确；不得使用“以上都对/以上都不对”。
4. 题干清晰、无歧义、无否定陷阱；选项长度相近，正确答案不要总是同一个位置。
5. 只输出 JSON，不要 Markdown、不要解释。格式：
{"questions":[{"stem":"...","options":["...","...","...","..."],"answer_index":0,
"explanation":"...","source_chunk_id":12,"source_quote":"...","difficulty":"easy|medium|hard","topic":"..."}]}
6. 面向学生，语气中性，不羞辱。
7. 难度配比：easy 约 40%、medium 约 40%、hard 约 20%；四类题型尽量覆盖不同条款。"""


class Clause(BaseModel):
    chunk_id: int
    article_no: str | None = None
    chapter: str | None = None
    content: str


class GenerateRequest(BaseModel):
    course_type: str = "general"
    count: int = Field(default=5, ge=3, le=16)
    clauses: list[Clause]
    exclude_stems: list[str] = Field(default_factory=list)


COURSE_NAMES = {
    "resistive": "阻性负载（发热/阻性识别/违规发热电器）",
    "overload": "总功率（分时功率限额/回路/错峰用电）",
    "safety": "漏电与温度（漏电保护/设备温度/触电急救/电池与消防）",
    "general": "综合（用电安全全部主题）",
}


def normalize(text: str | None) -> str:
    if not text:
        return ""
    return re.sub(r"[\s，。；：、“”‘’（）()《》]", "", text).lower()


def strip_fence(raw: str) -> str:
    text = raw.strip()
    if text.startswith("```"):
        text = re.sub(r"^```[a-zA-Z]*\s*", "", text)
        text = re.sub(r"\s*```$", "", text)
    return text.strip()


def parse_questions(raw: str) -> list[dict[str, Any]]:
    text = strip_fence(raw)
    try:
        data = json.loads(text)
    except json.JSONDecodeError:
        start, end = text.find("{"), text.rfind("}")
        if start < 0 or end < 0:
            raise
        data = json.loads(text[start:end + 1])
    if isinstance(data, dict):
        data = data.get("questions", [])
    return data if isinstance(data, list) else []


def validate(item: dict[str, Any], clauses: dict[int, Clause]) -> dict[str, Any] | None:
    try:
        stem = str(item["stem"]).strip()
        options = [str(o).strip() for o in item["options"]]
        answer = int(item["answer_index"])
        chunk_id = int(item["source_chunk_id"])
    except (KeyError, TypeError, ValueError):
        return None
    if len(options) != 4 or len(set(normalize(o) for o in options)) != 4:
        return None
    if not (0 <= answer <= 3) or not stem:
        return None
    if any("以上都" in o or "都正确" in o for o in options):
        return None
    if re.search(r"保证|绝对|必然|一定会", stem):
        return None
    clause = clauses.get(chunk_id)
    if clause is None:
        return None
    quote = str(item.get("source_quote", "")).strip()
    if not quote or normalize(quote) not in normalize(clause.content):
        return None
    flags: list[str] = []
    if re.search(r"不(包括|属于|正确|是|应)|除外|以下哪项不属于", stem):
        flags.append("疑：否定题干，请人工确认")
    difficulty = str(item.get("difficulty", "medium")).lower()
    if difficulty not in ("easy", "medium", "hard"):
        difficulty = "medium"
    return {
        "stem": stem,
        "options": options,
        "answer_index": answer,
        "explanation": str(item.get("explanation", "")).strip(),
        "source_chunk_id": chunk_id,
        "source_quote": quote,
        "difficulty": difficulty,
        "topic": str(item.get("topic", "")).strip()[:100],
        "article_no": clause.article_no,
        "flags": flags,
    }


async def call_llm(messages: list[dict[str, str]]) -> str:
    async with httpx.AsyncClient(timeout=httpx.Timeout(60.0, connect=10.0)) as client:
        response = await client.post(
            f"{settings.llm_base_url.rstrip('/')}/chat/completions",
            headers={"Authorization": f"Bearer {settings.llm_api_key}"},
            json={"model": settings.llm_model, "temperature": 0.4, "messages": messages},
        )
        response.raise_for_status()
        data = response.json()
    return data["choices"][0]["message"]["content"]


@router.post("/quiz/generate")
async def generate_quiz(body: GenerateRequest,
                        x_internal_token: str | None = Header(default=None, alias="X-Internal-Token")):
    require_internal_token(x_internal_token)
    if not settings.llm_api_key:
        raise HTTPException(status_code=503, detail="RAG_LLM_API_KEY 未配置")
    if not body.clauses:
        raise HTTPException(status_code=400, detail="clauses 不能为空")

    clauses = {c.chunk_id: c for c in body.clauses}
    payload_clauses = "\n\n".join(
        f"[chunk_id={c.chunk_id} | 条款={c.article_no or '-'} | 章节={c.chapter or '-'}]\n{c.content[:700]}"
        for c in body.clauses[:16]
    )
    exclude_text = ""
    if body.exclude_stems:
        recent = body.exclude_stems[-30:]
        exclude_text = "\n近期已出过的题干（请换角度、换条款出题，不要重复）：\n" + "\n".join(f"- {s}" for s in recent)
    course_name = COURSE_NAMES.get(body.course_type, body.course_type)
    user_prompt = (
        f"课程类型：{course_name}\n"
        f"题量：{body.count} 道单选题\n"
        f"资料片段：\n{payload_clauses}\n"
        f"{exclude_text}\n\n"
        f"请围绕课程类型从资料片段中挑选不同条款，生成 {body.count} 道候选单选题，"
        f"尽量覆盖不同题型（数字/时限、禁止行为、设备识别、场景应用），只输出 JSON。"
    )

    messages = [
        {"role": "system", "content": SYSTEM_PROMPT},
        {"role": "user", "content": user_prompt},
    ]
    started = time.time()
    try:
        raw = await call_llm(messages)
        try:
            items = parse_questions(raw)
        except Exception:
            # 模型偶尔输出非 JSON：提醒一次再重试
            raw = await call_llm(messages + [
                {"role": "assistant", "content": raw},
                {"role": "user", "content": '只输出 JSON 对象，不要 Markdown 或解释；格式 {"questions":[...]}'},
            ])
            items = parse_questions(raw)
    except httpx.HTTPStatusError as exc:
        raise HTTPException(status_code=502, detail=f"LLM 返回 {exc.response.status_code}") from exc
    except HTTPException:
        raise
    except Exception as exc:
        raise HTTPException(status_code=502, detail=f"LLM 调用失败：{type(exc).__name__}") from exc

    accepted: list[dict[str, Any]] = []
    seen: set[str] = set()
    excluded = {normalize(s) for s in body.exclude_stems}
    for item in items:
        checked = validate(item, clauses)
        if checked is None:
            continue
        key = normalize(checked["stem"])
        if key in seen or key in excluded:
            continue
        seen.add(key)
        accepted.append(checked)
        if len(accepted) >= body.count:
            break

    return {
        "code": 0,
        "data": {
            "gen_by": "llm",
            "model": settings.llm_model,
            "latency_ms": int((time.time() - started) * 1000),
            "requested": body.count,
            "accepted": len(accepted),
            "dropped": max(0, len(items) - len(accepted)),
            "questions": accepted,
        },
    }


@router.get("/quiz/health")
def quiz_health(x_internal_token: str | None = Header(default=None, alias="X-Internal-Token")):
    require_internal_token(x_internal_token)
    return {
        "code": 0,
        "data": {
            "status": "ok" if settings.llm_api_key else "missing_api_key",
            "model": settings.llm_model,
            "base_url": settings.llm_base_url,
        },
    }
