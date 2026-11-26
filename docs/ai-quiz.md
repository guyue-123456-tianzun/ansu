# ansu-ai 出题接入

> 目标：把 P3-2 的「规则模板出题」升级为「LLM 出题」，出题依据仍限定在 P3-1 解析出的规定条款，生成结果照旧走人工审核。
> 实现日期：2026-11-26。当前 **GLM 密钥未配置**，链路已通但默认回退规则生成。

## 1. 侧车接口

```http
POST /ai/quiz/generate
X-Internal-Token: <INTERNAL_TOKEN>

{
  "course_type": "resistive",
  "count": 10,
  "clauses": [
    { "chunk_id": 4, "article_no": "第四条", "chapter": "第二章 用电行为规范",
      "content": "第四条 宿舍内禁止使用热得快、电炉……" }
  ]
}
```

返回：

```json
{ "code": 0, "data": {
  "gen_by": "llm", "model": "glm-4-plus", "latency_ms": 6420,
  "requested": 10, "accepted": 9, "dropped": 1,
  "questions": [{ "stem": "…", "options": ["…"], "answer_index": 0,
                  "explanation": "…", "source_chunk_id": 4, "source_quote": "…",
                  "difficulty": "medium", "topic": "禁止行为" }] } }
```

侧车侧校验（不合格直接丢）：4 个选项且去重、答案 0–3、无「以上都」、无绝对化表述、
`source_quote` 归一化后必须是该 chunk 的子串、`source_chunk_id` 必须在本次片段集合内。

Prompt 按 `06-RAG §7.3` 精简：只发 top 16 个片段、要求只输出 JSON、答案位置分散、语气中性。
温度 0.4，超时 60s。密钥只存在侧车环境变量 `RAG_LLM_API_KEY`，不进 Java、不打日志。

## 2. Java 侧

`com.ansu.ai.AiClient`：

- `POST {ansu.ai.base-url}/ai/quiz/generate`，带 `X-Internal-Token`，超时 `ansu.ai.quiz-timeout-ms`（默认 60s）；
- 任何异常（超时、非 200、返回 0 题）都返回 `Optional.empty()`，并 warn 一行（不打印密钥）。

`QuizService.generate` 增加 `mode`：

| mode | 行为 |
|---|---|
| `auto`（默认） | 先试 AI；AI 不可用或题目不足 `count×2` 时回退规则模板，响应带 `fallback_reason` |
| `ai` | 只用 AI，失败返回 503 并说明原因 |
| `rule` | 只用规则模板（离线演示） |

响应新增 `generator`（`glm-4-plus` 或 `rule-template`）、`ai_latency_ms`、`fallback_reason`；
试卷 `model` 字段记录引擎，标题写「AI 生成 / 规则生成」，工作台按 `model` 显示。

人工审核、发布、A/B 卷替换逻辑完全复用 P3-2，没有改动。

## 3. 当前状态与验证

| 场景 | 结果 |
|---|---|
| 真实侧车、密钥为空 | `/ai/quiz/health` 返回 `missing_api_key`；出题 503「RAG_LLM_API_KEY 未配置」 |
| `mode=auto` | 生成成功，`generator=rule-template`，`fallback_reason=AI 侧车不可用或未配置密钥，回退模板` |
| mock 侧车返回 10 题 | `generator=glm-4-plus`、`ai_latency_ms=1234`，试卷标题「AI 生成」、`model=glm-4-plus`、题目落库并通过引用校验 |
| 真实侧车恢复 | 回到 `missing_api_key`，未留下 mock 试卷 |

## 4. 如何真正用 GLM 出题

1. 在项目根 `.env` 填 `RAG_LLM_API_KEY=你的智谱 Key`（`RAG_LLM_MODEL` 默认 `glm-4-plus`）；
2. 重启侧车：`cd ansu-ai && .venv/Scripts/python.exe -m uvicorn app.main:app --port 8000 --env-file ../.env`；
3. 打开 `/admin/quizzes`，模式选「自动（AI 优先）」，点生成；响应里 `generator` 会是 `glm-4-plus`。

## 5. 已知边界

- 只接了出题，`/ai/explain`、`/ai/briefing` 还没做（简报目前仍是 Java 模板）。
- 没有重试与熔断：侧车失败直接回退；LLM 限流时表现为 `fallback_reason`。
- 一次最多发 16 个片段、请求 20 题；长规定只取前 300 个 chunk 作为候选池。
- AI 返回的题仍可能出现「正确项偏短」「干扰项生硬」，必须人工审核后才发布。
