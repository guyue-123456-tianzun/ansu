# 数据分析页：问答质量与运营指标

> 实现日期：2026-11-27；2026-12-21 按 `spec-analytics-upgrade.md` 改进（口径修正、下钻联动、导出、AI 洞察摘要、简报问答段、演示数据）。
> 指标口径集中在 `AnalyticsService` / `QaLibraryService` 的 SQL 里，页面只做展示。

## 1. 接口

均需 `manager` / `admin` 角色（否则 403），返回统一 `Result<T>`。

| 接口 | 说明 |
|---|---|
| `GET /api/admin/analytics/overview?days=7\|30` | KPI、按天趋势、命中来源、耗时分布、意图分布、环比、目标线、运营概览；`days >= 30` 取 30，否则 7 |
| `GET /api/admin/analytics/qa-library` | 提问总库：`keyword`、`source`、`article`（仅匹配 `citations_json`）、`intent`、`rating`、`cited`、`days`（7/30，0=全部）、`date`、`sort`（`time_desc`/`time_asc`/`latency_desc`/`latency_asc`）、`page`、`size` |
| `GET /api/admin/analytics/qa-library/export` | 与列表同筛选参数 + `include_asker=0\|1`、`include_answer=0\|1`；流式 CSV（UTF-8 BOM），单次封顶 `ansu.analytics.export-max-rows`（默认 10000），截断时响应头 `X-Export-Truncated: true` |
| `GET /api/admin/analytics/confusion?days=7\|30` | 高频疑问规定（SQL `JSON_TABLE` 聚合，TOP 10，含 `down_count`/`down_rate`/`sample`）、未命中数、重复提问榜（归一化后 TOP 8） |
| `GET /api/admin/analytics/knowledge-gaps?days=7\|30` | `unmatched`（未命中规定问题）、`oos`（域外问题）、`downvoted`、`reasons`、`feedback`；条目含展示用 `question` 与下钻用完整原文 `match_key` |
| `GET /api/admin/analytics/insight?days=7\|30` | AI 洞察摘要：只读 `qa_insight_cache`；无缓存时写 `pending` 并触发后台异步生成，立即返回 `status: "pending"` |
| `POST /api/admin/analytics/insight/regenerate?days=7\|30` | 手动重新生成：60 秒限流（429 + `retryAfterSeconds`），生成中返回 202 |

`overview` 的 `qa` 字段：`total`、`rag`、`rule_cited`、`rule_miss`、`fallback`、`chat`（`hit_source='llm'` 条数）、`rule`、`hit_rate`、`regulation_total`、`regulation_hit_rate`、`avg_ms`、`p95_ms`、`latency_unknown`、`llm`（`llm_ok` 成功次数，兼容旧字段）、`feedback{up,down}`、`intents[]`、`daily[]`（`total`、`rag`、`hit_rate`、`regulation_hit_rate`）、`buckets[]`、`bucket_unknown`、`prev{total,hit_rate,regulation_hit_rate,avg_ms,p95_ms}`、`targets{hit_rate_target,p95_target_ms}`、`recent[]`（保留兼容，页面不渲染）。

## 2. 口径

| 指标 | 定义 |
|---|---|
| 引用判定 | `citations_json` 非 NULL、`JSON_TYPE = 'ARRAY'` 且 `JSON_LENGTH > 0` |
| 来源五档 | `rag` 依据条款；`rule_cited` 速查已回答（`hit_source='rule'` 且带引用）；`rule_miss` 未命中（`hit_source='rule'` 且无引用）；`fallback` 兜底回答；`llm` 通用回答 |
| 整体命中率 | `rag / total × 100`（保留 1 位小数；无提问为 `null`，页面显示"—"） |
| 规定类提问 | `intent IN ('regulation_qa','regulation')` |
| 规定命中率 | 规定类提问中 `hit_source='rag'` 或 `rule_cited` 的条数 / 规定类提问数；分母 0 为 `null` |
| 未命中 | `hit_source='rule' AND intent IN ('regulation_qa','regulation') AND 无引用`；`confusion.unanswered` 与 `knowledge-gaps.unmatched` 同一口径 |
| 平均耗时 | 非 NULL `latency_ms` 的均值，SQL `AVG`；无数据为 `null`；`latency_unknown` 单列 |
| P95 耗时 | 非 NULL 耗时的第 `GREATEST(1, CEIL(n × 0.95))` 小值（`ROW_NUMBER()` 窗口函数） |
| 耗时分布 | `<2s`、`2–5s`、`5–10s`、`>10s` 仅统计非 NULL；NULL 计入 `bucket_unknown`，页面不画柱 |
| 每日趋势 | 缺失日期补 0；当日 `total=0` 时 `hit_rate` / `regulation_hit_rate` 为 `null`（折线断开） |
| 环比 | 上一周期 = 紧邻的等长窗口；基线为 0 或 `null` 时页面显示"— · 无对比数据"；比率用百分点（pp），量级用百分比 |
| 目标线 | `ansu.analytics.hit-rate-target`（默认 70，%）、`ansu.analytics.p95-target-ms`（默认 5000） |
| 告警闭环率 | 窗口内 `resolved_at` 非空 / 新增告警；无告警时为 `null`（页面显示"—"） |
| 申诉通过率 | 窗口内 `approved` / 申诉总数（无申诉 0） |
| 试卷 / 简报 / 报修 | 全量存量（不受时间窗口限制），页面标注"全量存量"；报修另给「待处理」 |
| 点踩时间 | `qa_feedback.created_at/updated_at` 由 Java 按 Asia/Shanghai 写入（2026-12-21 前用 SQL `NOW(3)`，历史行不回填，本地库时区不一致时旧数据可能偏 8 小时） |
| 重复提问 | 归一化（全角转半角、小写、只保留字母数字）后同文本 ≥2 次，取每组最新一条原文，TOP 8 |

## 3. 页面（`/admin/analytics`）

单页三区 + 页头锚点条「总览 · 质量诊断 · 明细检索」：

- **总览**：KPI ×5（问答总量、整体命中率、规定命中率、平均耗时、P95 耗时；含环比与目标阈值着色）→ AI 洞察摘要卡 → 问答量与命中率折线（整体 + 规定命中率、目标线 MarkLine、零提问日断点、点击某日下钻）｜命中来源 5 档（点击下钻）→ 意图分布｜耗时分布｜运营概览。
- **质量诊断**：高频疑问规定（ECharts 横向条形，点击按条款筛选总库，高度按条数自适应，tooltip 动态文本统一 HTML 转义）｜重复提问榜（点击按问题筛选）→ 知识缺口与反馈 三列（条目可点击定位总库；未命中条目提供「去规定库处理 →」跳转 `/admin/regulations?q=…`，规定库自动预填并检索）。
- **明细检索**：提问总库——搜索（300ms 防抖）、来源 / 意图 / 反馈 / 引用 / 时间 / 排序筛选、筛选 chip、页码跳转、每页 20/50、行展开（键盘可操作，显示回答、引用依据、反馈）、URL 同步（`days/kw/source/intent/rating/cited/article/ldays/date/sort/page/size`）、复制链接、导出 CSV 弹窗。
- **实时刷新**：每 10 秒静默刷新 overview / confusion / gaps / library；总库在展开行、未提交输入、加载中、鼠标悬浮表格或翻页时暂停轮询；静默刷新不重置展开行，发现新记录提示"列表已更新（+N）"。
- **导出**：弹窗显示筛选摘要与预计行数；「包含提问人姓名」「包含回答全文」默认不勾（提问人默认编号 `学生01…`，原文手机号 / 证件号 / 长数字 / 房号正则脱敏）；CSV 做公式注入前缀；服务端日志记录操作人、角色、筛选、行数、两个选项。图表卡片 PNG 导出固定深色背景 `#0f2238`。
- **响应式**：≥1180 两列网格；680–1180 单列；≤680 总库变卡片式列表、工具栏纵向、锚点横向滚动；图表容器用 `ResizeObserver` 自适应。

## 4. AI 洞察摘要

- 缓存表 `qa_insight_cache`（V17 迁移创建）：`(window_days, stat_date)` 唯一键，`status(pending/ready)`、`content`、`gen_by(ai|template)`、`model`、`guard_json`、`ai_attempts`、`generated_at`。
- 流程：页面 `GET /insight` 读缓存；无行时 `INSERT IGNORE pending` 并提交后台线程（进程内单飞锁 `days:date`），`pending` 超过 60 秒视为失效可重新触发。生成：汇总 `overview + confusion + knowledge-gaps` 快照 → 调 `ansu-ai` 新路由 `POST /ai/analytics-insight` → 输出经 `InsightGuard` 校验（纯文本、≤200 字、禁止 `< > # \` | [ ] *`、禁词、数字必须在快照白名单内）→ 通过用模型文本（`gen_by=ai`），否则用 `InsightTemplate` 规则模板摘要（`gen_by=template`）。每个（窗口, 日期）自动生成一次；手动重新生成 60 秒限流、每日模型尝试上限 `ansu.ai.insight-max-attempts-per-day`（默认 5）。
- 发给模型的内容：聚合数字、来源分布、上一周期与 pp 差值、TOP 5 条款（标题 + 条号 + 次数 + 点踩数）、点踩原因 TOP 5、截断到 60 字的高频未命中 / 域外问题原文（用 `<student_question>` 标签包裹并声明仅作数据引用）；不含提问人姓名、用户 ID、宿舍号、完整回答。
- 前端：卡片用文本插值渲染（不解析 Markdown / HTML），显示"生成于 HH:mm · 模型摘要 / 自动摘要"；支持"重新生成"与 60 秒冷却倒计时；模型不可用、超时或不通过护栏时自动落到模板摘要，页面其余数据不受影响。
- 输入侧：`ansu-ai/app/routers/insight.py`（无 `RAG_LLM_API_KEY` 返回 503，由 Java 侧回退模板）。

## 5. 简报联动

- `BriefingService.collect()` 增加 `qa_total`、`qa_hit_rate`、`qa_regulation_hit_rate`、`qa_rag/rule_cited/rule_miss/fallback/llm`、`qa_up`、`qa_down`、`qa_top_gap`、`qa_top_reason`；模板渲染新增「五、问答质量」段（含洞察文字，优先取 `stat_date = 简报日期` 的 7 天洞察缓存，否则规则模板即时生成）。
- AI 简报提示词与章节校验同步增加「五、问答质量」，数字白名单加入 `qa_*`。

## 6. 演示数据

`scripts/demo-data.sql`（沿用 `scripts/demo-data.ps1` 导入）：

- 清理：`DELETE FROM qa_log WHERE request_id LIKE 'demo-%'`（`qa_feedback` 经外键级联删除），再写入；可重复执行。
- 写入约 290 条 `qa_log`（近 30 天，每天 10 条，**2 天前留空**用于验证折线断点；覆盖 5 种意图、五档来源、带/不带引用的 `rule`、约 8% 的 `latency_ms` 为 NULL）与约 70 条 `qa_feedback`（踩 32 / 赞 38，点踩原因覆盖 4 类）。

## 7. 实测（2026-12-21，导入演示数据后）

```
近 7 天   总量 60   rag 18  速查已回答 8  未命中 28  兜底 2  通用 4
          整体命中率 30.0%   规定命中率 59.1%（规定类提问 44）  avg 2179ms  P95 6920ms  耗时未知 5
          上一周期：总量 70 / 整体 32.9% / 规定 65.4%（页面环比 -14.3%、-2.9pp、-6.3pp）
          每日：12-19 无提问 → hit_rate=null 断点
近 30 天  总量 290  整体 32.1%  规定 63.2%  上一周期为空 → 环比统一显示“— · 无对比数据”
高频(7天) 共 60 条提问 · 未命中 12 条（无引用）＝知识缺口 unmatched 合计 12（口径一致）
          被引用最多：《用电安全管理规定》第七条 4 次（点踩 1，点踩率 25.0%）
          重复提问 TOP3：晚归怎么算 ×4、宿舍路由器可以一直开着吗 ×3、手机充电器算违规吗 ×3
AI 洞察   未启动 ansu-ai（无 Key）→ genBy=template：“近 7 天共 60 次提问，整体命中率 30%（较上期 -2.9pp）…”
导出      CSV 默认 290 行，BOM + 表头 10 列，提问人脱敏为 学生01…；include_asker/include_answer=1 时含姓名与回答
重新生成  首次 202 generating，60 秒内再次 429 retryAfterSeconds=60；学生角色访问 overview/export/insight 均 403
简报      生成昨日日报：含「五、问答质量」段与「洞察：」行
页面      1440×1000 与 390×844 无横向溢出；无 console 错误；下钻筛选/URL 同步/重置/展开行 12 秒不被轮询收起/PNG 与 CSV 下载 均通过
```

诊断：高未命中率（规定未命中率约 41%）来自演示数据故意混入的未命中模板，不代表真实问答质量。

## 8. 已知边界

- 时间窗口只支持近 7 天 / 近 30 天两档，没有任意区间；总库另有"全部时间 / 近 7 天 / 近 30 天 / 单日（从折线图下钻）"。
- 命中率只反映"是否给出引用"，不校验引用是否真的回答了问题；人工审核仍必要。
- 2026-12-21 之前的点踩反馈时间由 MySQL `NOW(3)` 写入，未回填；本地库时区非 Asia/Shanghai 时旧数据窗口可能偏移。
- 导出脱敏不自动识别姓名（只做手机号 / 证件号 / 长数字 / 房号正则与提问人列编号），敏感场景请保持「包含提问人姓名」不勾选。
- `explain`、`briefing`、`quiz` 没有类似 `qa_log` 的调用日志表，页面只统计问答。
- AI 洞察的缓存与单飞在单实例进程内；多实例部署需换分布式锁（当前单机部署不受影响）。
- 简报的洞察快照按简报日期取 7 天缓存，缓存生成后不会随数据变化自动更新（每日一次）。