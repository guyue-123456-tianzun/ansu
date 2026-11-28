# 数据凭证面板 `/admin/provenance`

> 实现日期：2026-11-28。回答答辩常问的一句：「这些数字和结论是怎么来的？」

## 1. 接口

```http
GET /api/admin/provenance      # manager / admin
```

返回：

| 字段 | 含义 |
|---|---|
| `generated_at` | 本次快照时间 |
| `rule_version` | 阈值配置版本（如 `2026.11.1`），与告警落库的 `rule_version` 同源 |
| `counts` | 告警、申诉、试卷、简报、报修、问答日志、规定文档、分块的数量 |
| `documents[]` | 每份规定的标题、版本、状态、分块数、已向量化数、向量模型、导入时间 |
| `ai` | 对话模型、向量模型（含维度）、重排模型与启用状态、护栏清单 |
| `migrations[]` | 最近 8 条 Flyway 迁移（版本、描述、执行时间） |

## 2. 数据来源与口径

- 数量统计：直接 `COUNT(*)` 数据库表，不做缓存；
- 规则版本：`ThresholdService.version()`，与判定/解释用的是同一个配置；
- 模型名称：来自部署配置（`ansu.ai.chat-model` 等），**不实时探测**侧车；
- 分块/向量：`regulation_chunk` 聚合，`embedded < chunks` 会标黄；
- 迁移：`flyway_schema_history`，能看到每次结构调整的时间。

页面分三块：8 个数量卡、规则与模型（含护栏标签）、迁移记录、规定文档表。
从数据分析页的「数据凭证」按钮进入。

截图：`docs/ui/screenshots-p3/provenance/01-provenance.png`。

## 3. 已知边界

- 模型名是配置值：如果在 `.env` 里换了模型而没改 `AI_CHAT_MODEL`，这里会显示旧值。
- 只统计「有多少」，不含质量指标；问答命中率、耗时在数据分析页。
- 没有导出（PDF/CSV），也没有历史快照对比。
- 迁移记录只显示最近 8 条。
