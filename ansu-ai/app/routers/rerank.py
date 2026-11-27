"""重排：本地 bge-reranker-v2-m3-int8（fastembed/ONNX），对召回候选做精排。"""
import os
import threading
import time

from fastapi import APIRouter, Header, HTTPException
from pydantic import BaseModel, Field

from app.routers.health import require_internal_token

router = APIRouter()

RERANK_MODEL = "bge-reranker-v2-m3-int8"
HF_MODEL = "BAAI/bge-reranker-v2-m3-int8"

_model = None
_lock = threading.Lock()


def get_model():
    global _model
    if _model is None:
        with _lock:
            if _model is None:
                from fastembed.rerank.cross_encoder import TextCrossEncoder
                options = {}
                cache_dir = os.getenv("FASTEMBED_CACHE_DIR")
                if cache_dir:
                    options["cache_dir"] = cache_dir
                _model = TextCrossEncoder(HF_MODEL, **options)
    return _model


class Document(BaseModel):
    id: str
    text: str


class RerankRequest(BaseModel):
    query: str
    documents: list[Document] = Field(default_factory=list)
    top_k: int = 0


@router.post("/rerank")
async def rerank(body: RerankRequest,
                 x_internal_token: str | None = Header(default=None, alias="X-Internal-Token")):
    require_internal_token(x_internal_token)
    query = body.query.strip()
    if not query:
        raise HTTPException(status_code=400, detail="query 不能为空")
    documents = [d for d in body.documents if d.text and d.text.strip()]
    if not documents:
        raise HTTPException(status_code=400, detail="documents 不能为空")
    if len(documents) > 20:
        raise HTTPException(status_code=400, detail="单次最多 20 条")

    started = time.time()
    try:
        model = get_model()
        scores = list(model.rerank(query, [d.text[:1000] for d in documents]))
    except Exception as exc:
        raise HTTPException(status_code=503, detail=f"重排模型不可用：{type(exc).__name__}") from exc

    results = [{"id": d.id, "score": round(float(s), 4)} for d, s in zip(documents, scores)]
    results.sort(key=lambda item: item["score"], reverse=True)
    top_k = body.top_k if body.top_k > 0 else len(results)
    return {
        "code": 0,
        "data": {"model": RERANK_MODEL, "results": results[:top_k]},
        "latency_ms": int((time.time() - started) * 1000),
    }


@router.get("/rerank/health")
def rerank_health(x_internal_token: str | None = Header(default=None, alias="X-Internal-Token")):
    require_internal_token(x_internal_token)
    return {"code": 0, "data": {"status": "ok", "model": RERANK_MODEL, "loaded": _model is not None}}
