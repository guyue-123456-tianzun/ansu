import os
from dataclasses import dataclass
from pathlib import Path


def _load_env_file() -> None:
    """自动读取 ansu-ai/.env（其次项目根 .env）；已存在的环境变量优先，不覆盖。"""
    here = Path(__file__).resolve()
    for candidate in (here.parent.parent / ".env", here.parent.parent.parent / ".env"):
        if not candidate.is_file():
            continue
        try:
            for raw in candidate.read_text(encoding="utf-8").splitlines():
                line = raw.strip()
                if not line or line.startswith("#") or "=" not in line:
                    continue
                key, value = line.split("=", 1)
                key = key.strip()
                value = value.strip().strip('"').strip("'")
                if key and key not in os.environ:
                    os.environ[key] = value
        except OSError:
            pass
        break


_load_env_file()


@dataclass(frozen=True)
class Settings:
    internal_token: str
    llm_mode: str
    llm_model: str
    llm_base_url: str
    llm_api_key: str
    rag_enabled: bool
    rag_chroma_dir: str
    rag_top_k: int
    rag_score_threshold: float


def load_settings() -> Settings:
    return Settings(
        internal_token=os.getenv("INTERNAL_TOKEN", "dev-internal-token"),
        llm_mode=os.getenv("RAG_LLM_MODE", "api"),
        llm_model=os.getenv("RAG_LLM_MODEL", "glm-4-flash"),
        llm_base_url=os.getenv("RAG_LLM_BASE_URL", "https://open.bigmodel.cn/api/paas/v4"),
        llm_api_key=os.getenv("RAG_LLM_API_KEY", ""),
        rag_enabled=os.getenv("RAG_ENABLED", "true").lower() == "true",
        rag_chroma_dir=os.getenv("RAG_CHROMA_DIR", "data/chroma"),
        rag_top_k=int(os.getenv("RAG_TOP_K", "6")),
        rag_score_threshold=float(os.getenv("RAG_SCORE_THRESHOLD", "0.35")),
    )


settings = load_settings()
