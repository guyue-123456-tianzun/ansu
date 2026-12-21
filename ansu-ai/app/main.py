from fastapi import FastAPI

from app.routers import briefing, embed, explain, health, insight, qa, quiz, rerank

app = FastAPI(title="ansu-ai", version="0.1.0")
app.include_router(health.router, prefix="/ai")
app.include_router(quiz.router, prefix="/ai")
app.include_router(explain.router, prefix="/ai")
app.include_router(briefing.router, prefix="/ai")
app.include_router(insight.router, prefix="/ai")
app.include_router(qa.router, prefix="/ai")
app.include_router(embed.router, prefix="/ai")
app.include_router(rerank.router, prefix="/ai")


@app.get("/")
def root():
    return {"service": "ansu-ai", "docs": "/docs", "health": "/ai/health"}
