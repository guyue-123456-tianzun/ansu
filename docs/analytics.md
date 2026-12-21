# 数据分析页：问答质量与运营指标

> 实现日期：2026-11-27。指标口径集中在 `AnalyticsService`，页面只做展示。

## 1. 接口

```http
GET /api/admin/analytics/overview?days=7|30   # 宿管 / 管理员，默认 7
```

```json
{ "window_days": 7,
  "qa": { "total": 30, "rag": 18, "fallback": 8, "rule": 4,
          "hit_rate": 60.0, "avg_ms": 2745, "p95_ms": 4770, "llm": 18,
          "daily": [ { "date": "2026-11-21", "total": 0, "rag": 0, "hit_rate": 0.0 }, … ],
          "buckets": [ { "label": "< 2s", "count": 14 }, … ],
          "recent": [ { "question": "跳闸了怎么办？", "hit_source": "rag",
                        "latency_ms": 2108, "cited": 1, "llm_ok": true,
                        "created_at": "2026-11-27T17:21:53+08:00" } ] },
  "ops": { "alerts": 2, "alerts_closed": 2, "closure_rate": 100.0,
           "appeals": 0, "appeals_approved": 0, "appeal_rate": 0.0,
           "papers": 8, "published_papers": 1,
           "briefings": 4, "repairs": 4, "repairs_open": 2 } }
```

## 2. 口径

| 指标 | 定义 |
|---|---|
| 命中率 | `hit_source='rag'` 的提问 / 全部提问；兜底与未找到都算未命中 |
| 平均耗时 | `AVG(latency_ms)`，含检索 + 模型调用 |
| P95 耗时 | 把区间内耗时排序后取 95 分位（Java 计算，MySQL 无 percentile 函数） |
| 来源分布 | rag（依据条款）/ fallback（模型失败后引用最高分）/ rule（检索无结果） |
| 耗时分布 | `<2s`、`2–5s`、`5–10s`、`>10s` 四档 |
| 告警闭环率 | 区间内 `resolved_at` 非空 / 新增告警 |
| 申诉通过率 | 区间内 `approved` / 申诉总数 |
| 试卷 / 简报 / 报修 | 全量计数（不受 7 天窗口限制），报修另给「待处理」 |

近 7 天按天聚合，缺失日期补 0，前端不用自己对齐。

## 3. 页面

`/admin/analytics`，顶栏「数据分析」进入：

- 时间窗口：右上角「近 7 天 / 近 30 天」切换，后端按 `days` 重新聚合；
- 四个 KPI：问答总量（LLM 次数）、命中率、平均耗时、P95；
- 双轴折线：问答量（左轴，条）+ 命中率（右轴，%）；
- 命中来源：三条横向进度条 + 占比，附口径说明；
- 耗时分布：四档柱状；
- 运营概览：闭环率、申诉通过率、试卷（已发布）、简报/报修；
- 最近提问：15 条，含来源、引用数、耗时（>5s 标黄）。

截图：`docs/ui/screenshots-p3/analytics/01-analytics.png`。

## 4. 实测（2026-11-27）

```
窗口 7 天   总量 30   rag 18   命中率 60.0%
平均 2745ms  P95 4770ms
耗时分布    <2s 14 | 2–5s 16 | 5–10s 0 | >10s 0
运营        告警 2（闭环 100%）、申诉 0、试卷 8（发布 1）、简报 4、报修 4（待处理 2）
```

界面 1440×1000 无横向溢出，15 行问答记录正常渲染。

## 5. 已知边界

- 窗口只支持 7/30 天两档，没有任意区间与导出。
- 命中率只反映「是否给出引用」，不校验引用是否真的回答了问题；人工审核仍必要。
- 早期联调（护栏反复、模型漏引用）的低质量问答也计入统计，所以 60% 偏低；正式使用会回升。
- `explain`、`briefing`、`quiz` 没有类似 qa_log 的调用日志表，页面只统计了问答。
- 运营指标里的试卷/简报/报修是全量，告警/申诉是 7 天窗口，卡片上已注明。

## 6. 2026-12-21 增补：知识缺口与反馈

- 「命中来源」四档：依据条款 `rag` / 兜底回答 `fallback` / 规则·模板回答 `rule` / 通用回答 `llm`（旧标签「未找到依据」不再代表全部 `rule`，规定类未命中改由 `intent=regulation_qa AND hit_source=rule` 单独统计）。
- `GET /api/admin/analytics/overview` 的 `qa` 新增 `chat`、`feedback {up, down}`、`intents[]`（各意图提问量）。
- 新增 `GET /api/admin/analytics/knowledge-gaps?days=30`：`unmatched[]`（规定问题未命中，可补同义词/补规定）、`oos[]`（域外问题，校准能力边界）、`downvoted[]` 与 `reasons[]`（点踩样本与原因分布）、`feedback`。
- 数据分析页新增「知识缺口与反馈」卡片（三列清单 + 原因汇总），每 10 秒与提问总库一起刷新；提问总库新增 `llm` 来源筛选，展开行显示意图。
- 提问总库 `unanswered` 口径收紧为「规定类 + rule」，能力自述 / 域外拒答 / 本宿舍状态等模板回答不再被算作「未命中」。
