"""文本向量：本地 bge-small-zh-v1.5（fastembed/ONNX），不依赖外部 API，单条约 50ms。"""
import os
import threading
import time

from fastapi import APIRouter, Header, HTTPException
from pydantic import BaseModel, Field

from app.routers.health import require_internal_token

router = APIRouter()

EMBED_MODEL = "bge-small-zh-v1.5"
HF_MODEL = "BAAI/bge-small-zh-v1.5"

_model = None
_lock = threading.Lock()


def get_model():
    """懒加载：首次请求时下载/加载模型，之后复用。"""
    global _model
    if _model is None:
        with _lock:
            if _model is None:
                from fastembed import TextEmbedding
                options = {}
                cache_dir = os.getenv("FASTEMBED_CACHE_DIR")
                if cache_dir:
                    options["cache_dir"] = cache_dir
                _model = TextEmbedding(HF_MODEL, **options)
    return _model


class EmbedRequest(BaseModel):
    texts: list[str] = Field(default_factory=list)


@router.post("/embed")
async def embed(body: EmbedRequest,
                x_internal_token: str | None = Header(default=None, alias="X-Internal-Token")):
    require_internal_token(x_internal_token)
    texts = [t.strip() for t in body.texts if t and t.strip()]
    if not texts:
        raise HTTPException(status_code=400, detail="texts 不能为空")
    if len(texts) > 32:
        raise HTTPException(status_code=400, detail="单次最多 32 条")
    for text in texts:
        if len(text) > 2000:
            raise HTTPException(status_code=400, detail="单条文本最多 2000 字")

    started = time.time()
    try:
        model = get_model()
        vectors = [vec.tolist() for vec in model.embed(texts)]
    except Exception as exc:
        raise HTTPException(status_code=503, detail=f"本地向量模型不可用：{type(exc).__name__}") from exc

    return {
        "code": 0,
        "data": {"model": EMBED_MODEL, "dim": len(vectors[0]), "vectors": vectors},
        "latency_ms": int((time.time() - started) * 1000),
    }


@router.get("/embed/health")
def embed_health(x_internal_token: str | None = Header(default=None, alias="X-Internal-Token")):
    require_internal_token(x_internal_token)
    return {"code": 0, "data": {"status": "ok", "model": EMBED_MODEL, "provider": "fastembed"}}
