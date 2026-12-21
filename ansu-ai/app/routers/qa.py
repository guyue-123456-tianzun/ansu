"""规定问答：只依据检索到的条款片段回答，必须给出条号引用；没引用会重试一次，仍不行交回兜底。"""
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

SYSTEM_PROMPT = """你是江西水利电力大学宿舍用电安全规定的问答助手。只能依据用户给的“条款片段”回答，不得使用外部知识。
硬规则：
1. 只输出 JSON：{"answer":"...","cited_chunk_ids":[1,2],"hit_source":"rag|none"}。
2. answer 先给结论，再用自己的话简单解释（点出一个最相关的条款号，不要原文照抄超过一句），语气像熟悉的学长或宿管提醒，自然有温度，别用“根据《…》第X条：第X条……”这种模板句式，也不要加“具体以学校正式规定为准”这类固定尾句，不超过 3 句。
3. cited_chunk_ids 必须来自给出的片段；命中依据时只给 1 个最相关的片段 id，未命中时为空数组且 hit_source 为 none。
4. 正文里提到的每一个「第 X 条」都必须来自给出的片段，不要引用弱相关片段凑数。
5. 片段不足以回答时，直接说“规定中没有明确说明”，不要猜测、不要补充经验做法。
6. 数字必须来自片段；不得使用“保证/绝对/一定/必然”。
7. 涉及多份制度文件时，只依据最相关的一份回答、只报与问题最贴切的一个条款，不要把多份制度的条款并列堆叠。
7.1 不要用“绝大多数学校”“大部分学校”这类夸张或模糊说法，统一表述为“学校规定”；电器类问题先给明确结论（能不能用），再补充条件与注意事项。
8. 所有条款均属于江西水利电力大学校内统一规定，提及出处时统一称“学校规定”，不要出现其他高校名称；涉及分时功率、5 秒提醒、30 秒恢复、信用分、学习加分时，以《江西水利电力大学学生宿舍用电安全管理规定（2026 年修订）》及《违规电器认定与处理办法》为准。"""

CHAT_PROMPT = """你是「安宿」学生宿舍服务助手「小安」，服务对象是高校住宿学生。
你可以正常打招呼、自我介绍、闲聊，也可以回答宿舍生活、用电安全、报修、信用分等一般性问题。
说话要像熟悉的学长或宿管朋友：先给结论，再简单解释，口语自然、有温度，不要客服腔和模板句。
规则：
1. 中文回答，简洁自然，一般不超过 4 句，不要输出 JSON 或 Markdown 代码块。
2. 涉及具体校规条款、处罚金额、条号时，如果没有拿到条款片段，必须明确说明“暂时没有查到明确的规定依据，建议联系宿管确认”，不要编造条号或数字。
3. 不要使用“保证/绝对/必然/百分之百”“绝大多数学校”等绝对化或夸张表述，统一说“学校规定”。
4. 不知道就直说不知道，不要硬答。"""

FORBIDDEN = re.compile(r"保证|绝对|必然|一定会|百分之百")
NUMBER = re.compile(r"\d+(?:\.\d+)?")
ARTICLE = re.compile(r"第[一二三四五六七八九十百千两0-9]+条")


class Snippet(BaseModel):
    chunk_id: int
    document_title: str
    article_no: str | None = None
    chapter: str | None = None
    content: str


class QaRequest(BaseModel):
    question: str
    role: str = "student"
    snippets: list[Snippet] = Field(default_factory=list)
    allowed_data: dict[str, Any] = Field(default_factory=dict)
    # 上一轮用户问题，仅用于理解指代（例如「那第二次呢」），不作为回答依据
    context_hint: str | None = None


class ChatTurn(BaseModel):
    role: str
    content: str


class ChatRequest(BaseModel):
    question: str
    role: str = "student"
    history: list[ChatTurn] = Field(default_factory=list)


def strip_fence(raw: str) -> str:
    text = raw.strip()
    if text.startswith("```"):
        text = re.sub(r"^```[a-zA-Z]*\s*", "", text)
        text = re.sub(r"\s*```$", "", text)
    return text.strip()


def parse_payload(raw: str) -> dict[str, Any]:
    text = strip_fence(raw)
    start, end = text.find("{"), text.rfind("}")
    if start < 0 or end < 0:
        raise ValueError("no json object")
    return json.loads(text[start:end + 1])


async def call_llm(messages: list[dict[str, str]]) -> str:
    async with httpx.AsyncClient(timeout=httpx.Timeout(40.0, connect=10.0)) as client:
        response = await client.post(
            f"{settings.llm_base_url.rstrip('/')}/chat/completions",
            headers={"Authorization": f"Bearer {settings.llm_api_key}"},
            json={"model": settings.llm_model, "temperature": 0.25, "messages": messages},
        )
        response.raise_for_status()
        data = response.json()
    return data["choices"][0]["message"]["content"]


def articles_of(snippet: Snippet) -> set[str]:
    found = set(ARTICLE.findall(snippet.content))
    if snippet.article_no:
        found.add(snippet.article_no)
    return found


def autofill_citations(answer: str, snippets: list[Snippet], cited: list[int]) -> list[int]:
    """模型有时正文点名了条号却忘了给 cited_chunk_ids：按正文提到的条号补引用。"""
    if cited:
        return cited
    refs = set(ARTICLE.findall(answer))
    if not refs:
        return cited
    filled = list(cited)
    for snippet in snippets:
        if snippet.chunk_id not in filled and refs & articles_of(snippet):
            filled.append(snippet.chunk_id)
    return filled


def extract(raw: str, snippets: list[Snippet]) -> tuple[str, str, list[int]]:
    parsed = parse_payload(raw)
    answer = str(parsed.get("answer", "")).strip()
    hit_source = str(parsed.get("hit_source", "rag")).lower()
    valid_ids = {s.chunk_id for s in snippets}
    cited: list[int] = []
    for value in parsed.get("cited_chunk_ids") or []:
        try:
            cid = int(value)
        except (TypeError, ValueError):
            continue
        if cid in valid_ids and cid not in cited:
            cited.append(cid)
    cited = autofill_citations(answer, snippets, cited)
    if hit_source not in ("rag", "none"):
        hit_source = "rag"
    if hit_source == "none":
        cited = []
    return answer, hit_source, cited


@router.post("/chat")
async def chat(body: ChatRequest,
               x_internal_token: str | None = Header(default=None, alias="X-Internal-Token")):
    """通用对话：闲聊和一般性问题直接回答；涉及具体条款时不编造。"""
    require_internal_token(x_internal_token)
    if not settings.llm_api_key:
        raise HTTPException(status_code=503, detail="RAG_LLM_API_KEY 未配置")
    question = body.question.strip()
    if not question:
        raise HTTPException(status_code=400, detail="问题为空")

    messages: list[dict[str, str]] = [{"role": "system", "content": CHAT_PROMPT}]
    for turn in body.history[-6:]:
        if turn.role in ("user", "assistant") and turn.content.strip():
            messages.append({"role": turn.role, "content": turn.content.strip()[:500]})
    messages.append({"role": "user", "content": question})

    started = time.time()
    try:
        raw = await call_llm(messages)
    except httpx.HTTPStatusError as exc:
        raise HTTPException(status_code=502, detail=f"LLM 返回 {exc.response.status_code}") from exc
    except HTTPException:
        raise
    except Exception as exc:
        raise HTTPException(status_code=502, detail=f"LLM 调用失败：{type(exc).__name__}") from exc

    answer = strip_fence(raw).strip()
    if not answer:
        raise HTTPException(status_code=502, detail="LLM 返回空回答")
    return {
        "code": 0,
        "data": {"answer": answer[:600]},
        "gen_by": "llm",
        "model": settings.llm_model,
        "latency_ms": int((time.time() - started) * 1000),
    }


@router.post("/qa")
async def qa(body: QaRequest,
             x_internal_token: str | None = Header(default=None, alias="X-Internal-Token")):
    require_internal_token(x_internal_token)
    if not settings.llm_api_key:
        raise HTTPException(status_code=503, detail="RAG_LLM_API_KEY 未配置")
    question = body.question.strip()
    if not question:
        raise HTTPException(status_code=400, detail="请输入问题")

    if not body.snippets:
        return {
            "code": 0,
            "data": {"answer": "这个问题我暂时没有找到确切的答案，可以换个说法再问一次，或者联系宿管确认。", "cited_chunk_ids": [],
                     "hit_source": "none"},
            "gen_by": "tmpl", "model": None, "latency_ms": 0,
        }

    context = "\n\n".join(
        f"[chunk_id={s.chunk_id} | 文档={s.document_title} | 条款={s.article_no or '-'} | 章节={s.chapter or '-'}]\n{s.content[:700]}"
        for s in body.snippets[:6]
    )
    hint = (body.context_hint or "").strip()
    hint_line = (
        f"上一轮用户问的是：{hint[:200]}（仅用于理解本轮指代，不作为回答依据）\n" if hint else ""
    )
    messages = [
        {"role": "system", "content": SYSTEM_PROMPT},
        {"role": "user", "content": (
            f"用户问题：{question}\n"
            f"用户角色：{body.role}\n"
            + hint_line
            + (f"上下文数据：{json.dumps(body.allowed_data, ensure_ascii=False)}\n" if body.allowed_data else "")
            + f"\n条款片段：\n{context}\n\n请输出 JSON。"
        )},
    ]

    started = time.time()
    retried = False
    try:
        raw = await call_llm(messages)
        answer, hit_source, cited = extract(raw, body.snippets)

        # 回答没给任何引用：带上「上次没引用」的提醒重试一次
        if hit_source == "rag" and not cited:
            retried = True
            messages = messages + [
                {"role": "assistant", "content": raw},
                {"role": "user", "content": "你的回答没有给出 cited_chunk_ids。请重新输出 JSON：正文点明「第 X 条」，并在 cited_chunk_ids 里给出对应片段 id。"},
            ]
            raw = await call_llm(messages)
            answer, hit_source, cited = extract(raw, body.snippets)
    except httpx.HTTPStatusError as exc:
        raise HTTPException(status_code=502, detail=f"LLM 返回 {exc.response.status_code}") from exc
    except HTTPException:
        raise
    except Exception as exc:
        raise HTTPException(status_code=502, detail=f"LLM 调用失败：{type(exc).__name__}") from exc

    problems: list[str] = []
    if not answer or len(answer) < 8:
        problems.append("回答过短")
    if len(answer) > 800:
        problems.append("回答过长")
    if FORBIDDEN.search(answer):
        problems.append("含绝对化表述")
    if hit_source == "rag" and not cited:
        problems.append("声称命中但无引用")

    provided: set[str] = set()
    for snippet in body.snippets:
        provided |= articles_of(snippet)
    unknown = sorted(set(ARTICLE.findall(answer)) - provided)
    if unknown:
        problems.append("正文引用了未给出的条号：" + "、".join(unknown))

    allowed = set()
    for token in NUMBER.findall(json.dumps(body.model_dump(), ensure_ascii=False)):
        try:
            allowed.add(round(float(token), 3))
        except ValueError:
            continue
    invented = sorted({n for n in NUMBER.findall(answer)
                       if round(float(n), 3) not in allowed})
    if invented:
        problems.append("出现片段中没有的数字")

    guard = {
        "cited_valid": all(cid in set(s.chunk_id for s in body.snippets) for cid in cited),
        "numbers_from_payload": len(invented) == 0,
        "invented_numbers": invented,
        "forbidden_words": not FORBIDDEN.search(answer),
        "has_citation": bool(cited),
    }
    if problems:
        raise HTTPException(status_code=422, detail={"guard": guard, "problems": problems,
                                                     "answer": answer[:400]})

    return {
        "code": 0,
        "data": {"answer": answer, "cited_chunk_ids": cited, "hit_source": hit_source,
                 "guard": guard},
        "gen_by": "llm",
        "model": settings.llm_model,
        "latency_ms": int((time.time() - started) * 1000),
        "retried": retried,
    }
