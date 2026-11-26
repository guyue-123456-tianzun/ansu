# /ai/briefing 接入：简报由模型成文

> 契约来源：`02-补充规格 §9.4 /ai/briefing`（content_md + guard，gen_by / latency）。
> 实现日期：2026-11-27。统计仍由 Java 聚合，模型只负责组织语言；护栏不过或侧车不可用时回退模板。

## 1. 侧车接口

```http
POST /ai/briefing
X-Internal-Token: <INTERNAL_TOKEN>

{
  "date": "2026-11-27", "type": "daily", "building": "1 号楼",
  "window": { "start": "2026-11-27 00:00", "end": "2026-11-28 00:00" },
  "stats": { "alerts_total": 1, "urgent": 0, "warn": 1, "info": 0, "closed": 1,
             "closure_pct": 100, "avg_response_s": 5.0, "locks": 0,
             "appeals_total": 0, "appeals_approved": 0, "appeals_rejected": 0, "appeals_pending": 0,
             "learning_passed": 0, "learning_credit": 0,
             "avg_power_w": 520, "peak_power_w": 812 },
  "top_dorms": [ { "room_no": "314", "count": 1 } ]
}
```

```json
{ "code": 0,
  "data": { "content_md": "## 一、安全态势\n…",
            "guard": { "numbers_from_payload": true, "invented_numbers": [], 
                       "forbidden_words": true, "sections_ok": true } },
  "gen_by": "llm", "model": "glm-4-plus", "latency_ms": 4836 }
```

护栏（任一不过就 422，Java 回退模板）：

| 检查 | 说明 |
|---|---|
| 四章节齐全 | 一、安全态势 / 二、违规与处置 / 三、申诉与学习 / 四、建议 |
| 数字来源 | 正文数字必须能在 payload 中找到（按数值比较，`100` 与 `100.0` 等价） |
| 禁用表述 | 保证/绝对/必然/百分之百、**环比/同比/较昨日/较上周**（统计里没有这些口径） |
| 长度 | 200–4000 字 |

Prompt 还要求：宿舍号统一写「314 宿舍」、同一指标不在多个章节重复、建议必须贴合数据条件。

## 2. Java 侧

`BriefingService.generate()` 顺序调整为：

1. 先查同 `(date, type)` 的简报：**已确认直接返回**（`reused=true`），不调模型、不覆盖；
2. 聚合统计（`collect`），组装 payload（只给数字 + top3 宿舍，不给原始告警明细）；
3. 调 `AiClient.briefing()`：成功 → `gen_by=llm`，记录 `model / latency_ms / guard_json`；
4. 失败 → 现有 `render()` 模板，`gen_by=tmpl`；
5. 草稿存在则更新正文与引擎字段，否则插入。

`detail` 返回 `model`、`latency_ms`，简报中心在标题旁显示「AI 生成 · glm-4-plus · 6.7s」或「模板生成」。

## 3. 实测

| 场景 | 结果 |
|---|---|
| 侧车直调（手工 payload） | 4.8s，四章节齐全，护栏通过 |
| Java 生成日报 2026-11-27（1 条告警） | **6.7s**，`gen_by=llm`、`model=glm-4-plus`，正文 4 节 |
| 停止侧车后生成周报 | **0.08s** 回退模板，`gen_by=tmpl`，数字仍来自数据库 |
| 已确认的 2026-11-26 日报 | 再点生成返回 `reused=true`，正文未被覆盖 |

AI 日报正文（节选）：

> **一、安全态势**：2026-11-27 1 号楼宿舍用电安全态势总体平稳，共收到用电安全告警 1 条，均为警告级别，无紧急告警。平均响应时间为 5.0 秒，告警闭环率为 100%。宿舍平均用电功率为 520 瓦，峰值功率达 812 瓦。
> **二、违规与处置**：本日共发生 1 起用电安全违规行为，涉及 314 宿舍。所有违规均已及时处理并完成闭环，未实施宿舍断电锁定措施。
> **四、建议**：鉴于 314 宿舍出现用电告警，建议加强对该宿舍的用电安全巡查……

截图：`docs/ui/screenshots-p3/ai-briefing/01-briefing-ai.png`。

## 4. 联调中修的问题

1. **措辞**：首版把「314 宿舍」写成「314 室」，且在第二、四章重复「闭环率 100%」。在 prompt 里加了「统一写 314 宿舍、同一指标不重复」后重生成，文案正常。
2. **默认日期**：简报页日期输入用 `toISOString()`，凌晨 00:13 会显示成前一天（UTC）。改成取本地年月日。

## 5. 已知边界

- 模型只拿到聚合数字与 top3 宿舍，写不出「哪个宿舍做了什么」的细节；需要细节时要扩 payload，同时要补护栏允许的宿舍集合。
- 没有趋势对比能力（环比/同比被护栏禁掉），因为统计里没算前一周期。
- 生成是同步的，5–7 秒；页面按钮有 loading，但没有后台任务与进度。
- 没有定时生成（规格 J6 的 07:30 定时未做），仍需管理员手动点。
- 模型可能仍会写套话（「继续保持」），属于文风问题，审核时可以删。
