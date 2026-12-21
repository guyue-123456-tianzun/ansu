# /ai/qa 接入：小安问答（意图路由 + 过程轨迹 + 反馈闭环）

> 契约来源：`02-补充规格 §9.3 /ai/qa`（answer / intent / data_ref / hit_source）。
> 首次实现：2026-11-27；2026-12-21 重构：意图路由、SSE 阶段事件与停止生成、本宿舍状态、
> 多轮追问改写、引用版本/生效期/行内锚点、反馈闭环与知识缺口分析。学生与宿管都能问；
> 回答必须带条号依据，没有依据就直说。

## 1. 链路

```text
提问（可带 history 最近 6 轮）
  ↓ QaRouter 规则路由 → intent + 追问改写查询
  ├─ meta_capability  问候 / 你是谁 / 你能做什么 / 谢谢 / 再见 → 能力目录模板直答（不调模型）
  ├─ oos              不在服务范围（天气、写周报…）→ 四段式软拒绝（不调模型、零引用）
  ├─ account_status   本宿舍信用分 / 告警 / 锁定 / 报修 / 申诉 → 按 JWT 的 dormId 查库 + 模板 + 白名单深链
  ├─ regulation_qa    规定问答 → 检索（改写查询）→ 命中则调 /ai/qa（护栏）→ 失败/离线走条款摘录模板
  │                                  → 全部低于阈值则「未命中」归因模板（不调模型）
  └─ general          宿舍生活闲聊 → /ai/chat（带 history）；离线走本机兜底话术
  ↓ 写 qa_log（intent / slots_json 含 chunk_ids 与改写词 / hit_source / request_id）
  ↓ SSE：status（阶段+计时）→ meta（引用/来源/request_id/links/trace）→ delta（JSON 编码文本）→ done（总耗时）
  ↓ 完成后前端展示 复制 / 有帮助 / 没帮助（点踩可选原因）→ POST /api/qa/feedback → qa_feedback（V14）
```

## 2. 意图路由（`QaRouter`）

| 意图（`qa_log.intent`） | 触发规则（摘） | 处理 | `hit_source` |
|---|---|---|---|
| `meta_capability` | 整句问候/感谢/再见；包含「你是谁/你能做什么/能帮我什么/自我介绍…」 | `QaCatalog` 能力目录模板，寒暄与能力自述措辞不同 | `rule` |
| `account_status` | 含信用分/违规/告警/断电/跳闸/锁/报修/工单/申诉等主题词，且带「多少/还剩/为什么/进度/是不是/最近/现在…」或「我的+短句」；subtopic ∈ score/lock/alert/repair/appeal/默认汇总 | `DormStatusService.snapshot(principal.dormId())` + `QaReplies.account` 模板 + 深链 | `rule` |
| `regulation_qa` | `REGULATION_HINT` 词表（违规/电器/功率/跳闸/信用分/申诉/热得快/加湿器…） | 混合检索 → 阈值过滤 → `/ai/qa` 护栏；无命中 → `noHit` 归因模板；模型不可用或护栏不过 → 条款摘录兜底 | `rag` / `rule` / `fallback` |
| `general` | 含宿舍生活词（宿舍/食堂/洗澡/校园网…）但不属于上述 | `/ai/chat`（带 history）；侧车离线走本机话术 | `llm` / `rule` |
| `oos` | 其余（天气、写周报、写代码…） | 四段式软拒绝：复述实体 → 定性 → 支持域（同一份能力目录）→ 邀请换说法 | `rule` |

- **追问改写**：当前问题 ≤16 字且以「那…」开头或「…呢」结尾时，把上一轮用户问题拼到查询前面（如「热得快算违规吗？ 那吹风机呢？」），`qa_log.slots_json.rewritten_query` 留痕。
- **规则过滤收紧**：`filterRelevant` 不再「不过线也保留 top1」，没有一项满足 `score ≥ 8 且 (关键词覆盖 ≥ 1 或向量 ≥ 0.4)` 时进入未命中模板。
- **能力目录单一来源**：`QaCatalog` 同时驱动 `GET /api/qa/capabilities`（前端欢迎页/快捷问题）与后端能力自述、域外拒答的支持域，避免「说得到做不到」。

## 3. 本宿舍状态（账号态，只读）

- 只按 `principal.dormId()` 查询（不从请求体接收宿舍号），查不到或非学生身份时给出对应说明与入口链接。
- 数据：`dorm`（楼栋/房号/状态/信用分/累计违规/锁定截止）、最近一条 `alert_log`、`repair_ticket` 最近 3 条与进行中数量、最近一条 `appeal`。
- 回答是确定性模板，AI 不参与；「我为什么断电了」会带触发值/阈值/状态与 `/m/alerts/{id}` 深链。
- 前端仅放行白名单路径：`/m/alerts/{id}`、`/m/repairs`、`/m/home`、`/m/qa`、`/m/notifications`、`/admin/dashboard`、`/repair/workbench`、`/counselor/overview`。

## 4. 接口

```http
POST /api/qa            { "question": "热得快算违规吗？", "history": [{ "role": "user", "content": "…" }] }
POST /api/qa/stream     同上，SSE
GET  /api/qa/capabilities
POST /api/qa/feedback   { "request_id": "qa-…", "rating": "up" | "down" | "none", "reasons": ["依据不对"] }
```

`POST /api/qa` 与 SSE `meta` 的返回字段：

```json
{ "question": "…", "answer": "…", "hit_source": "rag|rule|fallback|llm", "intent": "regulation_qa",
  "citations": [{ "chunk_id": 60, "document_title": "…", "article_no": "第四条", "chapter": "…",
                  "chunk_no": 4, "snippet": "…", "version": "v1.0", "effective_from": "2026-11-25",
                  "effective_to": null, "expired": false, "anchor_index": 23 }],
  "links": [{ "label": "查看告警详情", "path": "/m/alerts/146" }],
  "model": "glm-4-flash", "latency_ms": 2470, "elapsed_ms": 2510,
  "request_id": "qa-xxxxxxxxxxxx", "trace": { "query": "…", "expanded_query": "…", "chunks": 5, "retried": false, "intent": "…" } }
```

### SSE 事件（`/api/qa/stream`）

| 事件 | data | 说明 |
|---|---|---|
| `status` | `{"phase":"retrieving|reading|thinking","label":"正在查规定库…","done":false,"elapsed_ms":0}` | 后端状态机驱动，文案集中；阶段从「正在…」到「已核对规定原文 / 模型不可用，改用条款摘录」 |
| `meta` | 同 `POST /api/qa` 的 meta 字段（含 `request_id`、`links`、`trace`） | 在正文前下发 |
| `delta` | **JSON 字符串**（如 `"根据《学"`） | 避免换行破坏 SSE 分行；规则/模板回答整段一次发出，不制造假流式延迟 |
| `done` | `{"request_id":"qa-…","elapsed_ms":812}` | 总耗时（含输出阶段） |
| `error` | 纯文本 | 流中断提示 |

- 取消：前端 `AbortController` 断开后，Spring 侧 `SseEmitter` 的 completion/error 回调置位 `cancelled`，输出循环尽快退出（模型调用无法中途打断，但不会再写流）。
- **安全配置修复**：`SecurityConfig` 放行 `DispatcherType.ASYNC / ERROR` 内部转发，否则 Spring Security 6 会在 SSE 完成时的 ASYNC 派发再次鉴权失败、异常断连。

## 5. 护栏与降级（保持不变）

| 检查 | 说明 |
|---|---|
| 引用合法 | `cited_chunk_ids` 必须是本次片段里的 id |
| 条号有据 | 正文里的每个「第 X 条」必须出现在**提供的片段**里 |
| 数字有据 | 回答里的数字必须来自片段或上下文数据（`allowed_data` 扩为 本宿舍状态/最近告警/工单数） |
| 无绝对化 | 保证/绝对/必然/百分之百 |
| 必须引用 | `hit_source=rag` 但没有引用 → 重试一次（`/ai/qa` 返回 `retried` 供过程面板展示）；仍无 → 422 交回兜底 |

- `/ai/qa` 新增 `context_hint`（上一轮用户问题，仅供理解指代，不作为回答依据）；`/ai/chat` 的 `history` 现在真正接上了。
- 检索的确定性查询改写（`跳闸 → 分闸/断电/恢复供电` 等）保持不变，改写结果写入 `trace.expanded_query` 与过程面板「查询改写」。

## 6. 引用与时效

- `RegulationService.search` 的命中项补充 `effective_from / effective_to`（`regulation_document` 表已有字段）。
- `citationsFor` 为每条引用计算 `anchor_index`（条号在回答中的结束下标，找不到为 `null`），前端 `AnswerBody` 在正文对应位置渲染可点击角标 `[1][2]`，点击展开依据卡并高亮。
- 依据卡展示 `版本 / 生效日期`；`effective_to` 早于今天标「已过期」。

## 7. 反馈与知识缺口

- `qa_feedback`（`V14__qa_feedback.sql`）：`request_id + user_id` 唯一；`rating ∈ {up, down}`，点踩原因最多 120 字；`rating=none` 撤销删除。
- 只能反馈自己的提问：按 `qa_log.request_id` 反查归属，非本人 403，不存在 404。`qa_log` 新增 `idx_qa_request`。
- 运营分析：
  - `GET /api/admin/analytics/overview` 的 `qa` 新增 `chat`（`hit_source='llm'` 计数）、`feedback {up, down}`、`intents[]`；
  - `GET /api/admin/analytics/knowledge-gaps?days=30` 返回 `unmatched[]`（`intent='regulation_qa' AND hit_source='rule'`）、`oos[]`、`downvoted[]`、`reasons[]`、`feedback`；前端数据分析页新增「知识缺口与反馈」卡片。
  - `qa-library` 支持 `source=llm` 筛选并返回 `intent`；`confusion.unanswered` 只统计「规定类 + rule」的行。

## 8. 前端（`ansu-web`）

| 文件 | 作用 |
|---|---|
| `composables/useQaStream.ts` | SSE 解析（status/meta/delta/done）+ `AbortController` 取消；浮窗与 `/m/qa` 共用 |
| `composables/useQaCatalog.ts` | 拉取 `/qa/capabilities`，失败回退内置默认值 |
| `components/assistant/ProcessTrace.vue` | 阶段轨迹：加载中显示「阶段 + 用时 Ns」，完成后折叠为「已完成 · 用时 Ns ›」，展开可见各阶段、意图、查询改写、命中片段数、模型、是否重试；模板/秒回不显示完成头 |
| `components/assistant/AnswerBody.vue` | 正文 + 行内引用角标 + 流式光标 |
| `components/assistant/MessageActions.vue` | 复制 / 有帮助 / 没帮助 + 点踩原因 chips（依据不对 / 答非所问 / 没有引用 / 回答不完整） |
| `components/AssistantWidget.vue`、`views/student/QaView.vue` | 输入区：textarea 自适应、Enter 发送 / Shift+Enter 换行、输入法组合期不误发、生成中停止键且输入不锁死、有文本态/聚焦态；多引用依据卡（版本/生效期/过期）；深链按钮；免责声明「内容由 AI 生成，仅供参考；判定与处置以系统记录和规定原文为准」 |

## 9. 实测（2026-12-21，本机 MySQL 8 + JDK 17，AI 侧车未启动）

| 输入 | 意图 | 来源 | 结果 / 耗时 |
|---|---|---|---|
| 你好 | meta_capability | rule | 能力目录问候模板，≈6–11ms |
| 你能帮我什么 | meta_capability | rule | 与问候措辞不同，≈0ms |
| 今天天气怎么样？ / 帮我写一份周报 | oos | rule | 四段式软拒绝，零引用，≈0–3ms |
| 我的信用分还剩多少？ | account_status | rule | 「本宿舍（1 号楼 314）当前信用分 100 分，累计违规 2 次」，≈10ms |
| 我为什么断电了 | account_status | rule | 最近告警（总功率超限 / 800W / 阈值 400W）+ `/m/alerts/146`、`/m/repairs`，≈6ms |
| 我的报修进度 / 我的申诉有结果了吗 | account_status | rule | 工单状态列表 / 申诉状态 + 深链 |
| 热得快算违规吗？ | regulation_qa | fallback（侧车离线） | 引用第四条，带 version=v1.0、effective_from=2026-11-25、anchor_index=23；约 86–143ms |
| 跳闸了怎么办？ | regulation_qa | fallback | 改写 `跳闸了怎么办？ 分闸 断电 恢复供电`，命中第十条 |
| 那吹风机呢？（带历史） | regulation_qa | fallback | 查询改写为「热得快算违规吗？ 那吹风机呢？」，命中第四条 |
| 你好（SSE） | meta_capability | rule | 3 个事件：meta → delta（整段含换行）→ done，8ms |
| 热得快算违规吗？（SSE） | regulation_qa | fallback | 40 个事件：status×3 → meta → delta×35（4 字/18ms）→ done，合计约 0.7s |
| 反馈 | — | — | 赞 200；改踩带原因 200；他人反馈 403；不存在的 request_id 404；撤销（none）200 |

## 10. 已知边界

- 意图路由是确定性规则：词表外的说法可能被分到 `general` 或 `oos`；「规定类 + 只看关键词命中一个泛词」仍可能召回到弱相关条款（阈值已收紧为没有一项过线即未命中）。后续可从「知识缺口」面板反推补同义词/补规定。
- 规定问答的「真 token 流」未做：为保留「先护栏后输出」的约束，网络层仍是阶段事件 + 全文通过护栏后分段输出（4 字/18ms）；模板直答不延迟。
- 模型调用无法中途打断：点击停止只停止输出与前端展示，侧车请求会在后台跑完（qa_log 仍会记录该轮）。
- `history` 仅在前端会话内有效（刷新即清），不做服务端持久化；改写仅用于检索与 `context_hint`，事实依据仍只来自本轮片段。
- 旧数据兼容：2026-12-21 之前的 `qa_log.intent` 为 `'regulation'`，不计入新的 `unmatched` 统计。