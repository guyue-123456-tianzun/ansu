# ansu-ai 出题接入

> 目标：把 P3-2 的「规则模板出题」升级为「LLM 出题」，出题依据仍限定在 P3-1 解析出的规定条款，生成结果照旧走人工审核。
> 实现日期：2026-11-26。密钥已配置，GLM-4-Plus 实测可出题（约 26 秒 / 两卷 10 题）。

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

## 3. 真实 GLM 实测（2026-11-26）

密钥填入后重启侧车，`/ai/quiz/health` 返回 `status=ok`。用 `mode=ai` 生成 resistive 的 A/B 卷：

```
generator=glm-4-plus   ai_latency_ms=26234   question_count=5×2   fallback_reason=null
```

样题（A 卷，全部带原文引用）：

| 题 | 题干 | 正确项 | 难度 |
|---|---|---|---|
| Q1 | 宿舍内禁止使用的大功率阻性发热电器**不包括**以下哪一项？ | 电冰箱 | easy |
| Q2 | 宿舍夜间用电功率限制是多少？ | 400W | easy |
| Q3 | 关于吹风机的使用规定，以下哪项是正确的？ | 仅限洗漱时段使用 | medium |
| Q4 | 以下哪种行为被明确禁止？ | 使用热得快等大功率阻性电器 | medium |
| Q5 | 当发现插座发烫时，学生应该怎么做？ | 立即停止使用并报修 | medium |

B 卷 5 题完全不同（漏电 500mA、电气火灾处置、学习恢复、申诉 24 小时、信用 60 分），A/B 零重复。

### 实测中修的两个问题

1. **400 Invalid HTTP request**：Java `HttpClient` 默认尝试 h2c 升级，uvicorn 只支持 HTTP/1.1 直接拒收。
   修法：`HttpClient.newBuilder().version(HTTP_1_1)`。修完第一次真实调用耗时 19s 才拿到响应。
2. **一次只要 10 道容易差 1 道**：GLM 偶尔返回 9 道可用题（有 1 道引用或选项被校验丢弃），
   严格 `count×2` 就会整体回退。改成向侧车多要 2 道（`count×2+2`，上限 16）再取前 10。

### 否定题干打标

按规格 §7.4「无否定陷阱」，侧车对含「不包括 / 不属于 / 除外」的题干打标
`疑：否定题干，请人工确认`，Java 透传到 `validation_flags_json`，工作台显示黄色提示，
该题状态为 `pending`（必须人工确认后才算通过）。实测 A、B 卷各命中 1 题。

## 4. 其他验证

| 场景 | 结果 |
|---|---|
| 密钥为空 | 侧车 `/ai/quiz/health` = `missing_api_key`；出题 503，`auto` 回退规则并给原因 |
| mock 侧车 | `generator=glm-4-plus`、题目落库、引用校验通过（用于验证链路，已清理） |
| `mode=rule` | 不调侧车，直接规则生成 |

## 5. 如何运行

1. `.env` 填 `RAG_LLM_API_KEY`（已配置，`RAG_LLM_MODEL=glm-4-plus`）；
2. 启动侧车：`cd ansu-ai && .venv/Scripts/python.exe -m uvicorn app.main:app --port 8000 --env-file ../.env`；
3. 打开 `/admin/quizzes`，模式选「自动（AI 优先）」或「仅 AI」，点生成；约 25 秒出两卷。

## 6. 已知边界

- 只接了出题，`/ai/explain`、`/ai/briefing` 还没做（简报目前仍是 Java 模板）。
- 单次生成约 25 秒，页面是同步等待；没有后台任务与进度条。
- 没有重试与熔断：侧车失败直接回退；LLM 限流时表现为 `fallback_reason`。
- 一次最多发 16 个片段、请求 20 题；长规定只取前 300 个 chunk 作为候选池。
- AI 返回的题仍可能出现「正确项偏短」「干扰项生硬」，必须人工审核后才发布。
