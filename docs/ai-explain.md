# /ai/explain 接入：告警三段式由模型生成

> 契约来源：`02-补充规格 §9.2 /ai/explain`（what / why / action + rule_ref + threshold_version + gen_by）。
> 实现日期：2026-11-26。默认 AI 生成，护栏不过或侧车不可用时回退模板，学生侧无感。

## 1. 侧车接口

```http
POST /ai/explain
X-Internal-Token: <INTERNAL_TOKEN>

{
  "alert":  { "id": 97, "level": "urgent", "type": "resistive", "ts": "23:31:34", "action": "warn_then_cut" },
  "snapshot": { "points": 8, "before_s": 300, "after_s": 300 },
  "rule":   { "rule_ref": "resistive_ge_cutoff_for_3s", "threshold_version": "2026.11.1",
              "pf_min": 0.95, "step_min_w": 300, "duration_min_s": 3, "cutoff_w": 400, "restore_s": 30 },
  "facts":  { "before_w": 32, "trigger_w": 812, "step_w": 780, "threshold_w": 400,
              "pf": 0.998, "duration_s": 5.0, "response_s": 5.0 }
}
```

```json
{ "code": 0,
  "data": { "what": "…", "why": "…", "action": "…",
            "rule_ref": "…", "threshold_version": "…",
            "guard": { "numbers_from_payload": true, "invented_numbers": [], "forbidden_words": false } },
  "gen_by": "llm", "model": "glm-4-plus", "latency_ms": 2667 }
```

Prompt 要点：只依据 payload；`what` 时间只写 HH:mm:ss；`why` 逐条点出 PF/阶跃/持续/处置线；
`action` 覆盖撤除恢复、申诉、首次学习三条路径；只输出 JSON。

护栏：响应里出现的数字必须能在 payload 中找到（**按数值比较**，`5` 与 `5.0` 视为同一个数），
且不得出现「保证/绝对/必然/一定会/百分之百」。不过护栏直接 422，由 Java 回退模板——
宁可给模板，也不把编造数字展示给学生。

## 2. Java 侧

- `AiClient.explain(payload)`：30s 超时，非 200、护栏不过、超时都返回 `Optional.empty()`。
- `QueryService.buildExplain()`：
  1. 先查进程内缓存 `Map<alertId, explain>`（告警内容不会变，命中直接返回）；
  2. 未命中则组装 payload 调侧车；成功写缓存并标 `gen_by=llm`，附 `model`、`latency_ms`；
  3. 失败回退原有模板，标 `gen_by=tmpl`（模板不缓存，成本可忽略）。
- 前端详情页在「判定说明」右侧显示 `AI 生成` / `模板` 小标，学生能看出这段解释的来源。

## 3. 实测（alert 97，resistive，812W / 400W 处置线）

| 调用 | 耗时 | 结果 |
|---|---|---|
| 首次打开详情 | 2.67s | `gen_by=llm`，三段齐全，护栏通过 |
| 再次打开 | 0.095s | 命中缓存，不调模型 |

生成文案：

> **发生了什么**：宿舍在 23:31:34 检测到功率从 32W 跃升至 812W，功率因数为 0.998，持续 5 秒。
> **为什么**：功率因数 0.998 高于下限 0.95，功率阶跃 780W 超过下限 300W，持续时间 5 秒超过下限 3 秒，触发 400W 处置线。
> **现在可以做什么**：撤除后 30 秒可恢复；如有疑问可向宿舍管理部门申诉；首次违规完成安全学习后可提前恢复供电。

截图：`docs/ui/screenshots-p3/ai-explain/01-explain-ai.png`。

## 4. 联调中修的两个护栏问题

1. **`5` vs `5.0` 被误判**：模型写「持续 5 秒」，payload 里是 `duration_s: 5.0`，字符串比较判成编造数字。
   改为把两边都转成 float 再比。
2. **模型自己算 `812−32=780W`**：这是合理推导，但 780 不在 payload 里，护栏误杀。
   改为在 `facts` 里显式给 `step_w`，既让模型有依据，也让护栏可验证。

顺带把 `alert.ts` 从 ISO 改成 `HH:mm:ss`，否则模型会把「2026-11-26T23:31:34」原样抄进 what。

## 5. 已知边界

- 缓存是**进程内**的，重启即失效；多实例部署需要换 Redis 或落库，否则每个实例各调一次模型。
- 缓存没有 TTL：告警事实不变所以没问题，但如果以后允许改判/补证，需要按版本号失效。
- payload 目前按 resistive 规则写死（`rule_ref`、`pf_min`、`step_w` 等）；接漏电/温度告警时要按 type 分支组装。
- 首次打开详情多 2–3 秒；页面只有「加载中」文字，没有骨架屏。
- 模板兜底文案仍是旧的固定句，不会因为 AI 失败而变差，但也不会提到具体阶跃值之外的细节。
