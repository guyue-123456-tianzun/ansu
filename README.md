# 安宿 · 学生社区用电安全平台

> 学生 / 宿管双身份入口、分层处置、全站智能助手、实时负荷与完整处置闭环。
> 后端 Spring Boot + MySQL，前端 Vue 3 + Vite，AI 侧车可选。

**交付文档**：[项目设计文档](docs/项目设计文档.md)（为什么这样设计）｜[项目开发文档](docs/项目开发文档.md)（如何实现和部署）。

**项目级文档（先读）**：[项目进度与变更记录](docs/项目进度与变更记录.md)（动手前必读，改完需同步更新）｜[算法外置与边缘网关升级方案](docs/算法外置与边缘网关升级方案.md)｜[项目介绍 Word](docs/安宿AnSu项目介绍.docx)。

## 目录

```text
ansu/
├─ ansu-server/        Java 17 + Spring Boot 3.3
├─ ansu-ai/            Python 3.11 + FastAPI（health / RAG health）
├─ ansu-web/           Vue3 + Vite（登录 / 管理壳 / 学生壳）
├─ scripts/            smoke / reset
├─ docs/               运行手册（后续）
├─ docker-compose.yml  MySQL 8
└─ .env.example
```

## 前置环境

| 组件 | 版本 |
|---|---|
| JDK | 17+（推荐 21；本项目 17 可跑） |
| Maven | 3.9+ |
| Node | 20 LTS+ |
| Python | 3.11+ |
| MySQL | 8.0.16+（或 Docker） |

## 快速启动（当前默认：本机 MySQL 3306）

`.env` 已指向本机 MySQL `127.0.0.1:3306`；启动脚本会自动执行 `scripts/init-db.ps1` 建库建账号，后端启动时由 Flyway V1–V13 建 26 张表并写入 20 寝种子。

### 1) 确认 MySQL 服务

Windows 服务里确认 `MySQL80` 正在运行，或：

```bash
"C:/Program Files/MySQL/MySQL Server 8.0/bin/mysql" -h127.0.0.1 -P3306 -uansu -pansu -e "SELECT 1;"
```

## 登录入口

登录页只保留两个身份：

| 身份 | 进入方式 | 落点 |
|---|---|---|
| 学生 | 填写宿舍号（如 314） | `/m/home` |
| 宿管 | 直接进入 | `/admin/appeals` |

后端入口为 `POST /api/auth/role`；管理员/维修/辅导员账号仅用于后台接口，不在登录页展示。

## 一键启动（推荐）

前置：MySQL 已启动（3306）。交付包已预置后端 jar 与前端 dist，首次启动无需安装依赖。

在项目根**双击 `启动安宿.bat`**，或执行：

```bat
.\scripts\start-ansu.ps1
```

脚本会：

1. 检查 MySQL 3306，并幂等初始化数据库（建库 / 建账号 / 授权）；
2. 8080 没有服务时，启动后端（预置 jar；源码或配置有变更时自动重新打包）；
3. 检测到 `ansu-web/dist` 与源码版本一致时由后端直接托管（8080）；否则启动 Vite 开发服务 5173；
4. 等健康检查通过，自动打开浏览器（生产托管 `http://127.0.0.1:8080/`，开发模式 `http://127.0.0.1:5173/login`）；
5. 如果服务已在运行，只打开浏览器，不重复启动。

可选参数：

```bat
.\scripts\start-ansu.ps1 -WithAI     # 同时启动 AI 侧车 8000
.\scripts\start-ansu.ps1 -Rebuild    # 强制重新打包后端
.\scripts\start-ansu.ps1 -Stop       # 停止后端 / 前端 / AI
```

也可以双击 `停止安宿.bat`。日志在 `logs\`（`backend.out.log` / `backend.err.log`）。

### 手动启动（排错用）

后端：

```bash
cd ansu-server
mvn spring-boot:run
```

前端：

```bash
cd ansu-web
npm run dev
```

AI 侧车：

```bash
cd ansu-ai
source .venv/Scripts/activate
uvicorn app.main:app --host 127.0.0.1 --port 8000
```

打开 `http://127.0.0.1:5173/login`（生产托管直接从 `http://127.0.0.1:8080/` 进入），学生默认 314。

### 可选：改用 Docker MySQL

`docker-compose.yml` 已把宿主机端口设为 `3307`，不会和本机 3306 冲突。用 Docker 时把 `.env` 的 `DB_URL` 改成 `3307`、`DB_PASSWORD` 改成 `ansu` 即可。

## 在 VSCode 打开

1. VSCode → `File → Open Folder` → 选择 `ansu` 整个文件夹（不要只打开单个文件）。
2. 推荐扩展：
   - Extension Pack for Java
   - Vue - Official
   - Python
3. 终端在 VSCode 里打开时，默认目录是 `ansu`；按上面的步骤启动即可。

## Git

本地仓库已推送到 `https://github.com/guyue-123456-tianzun/ansu`（`main` 分支）。  
后续提交：

```bash
cd ansu
git add .
git commit -m "feat: ..."
git push
```

如果是 HTTPS，第一次 push 会让你登录/填 token；不要在聊天里发密码或 token。  
也可以在 VSCode 的“源代码管理”里点 `Publish Branch`，按提示登录。

## 冒烟

```bash
# 健康
curl -s http://127.0.0.1:8080/api/health | jq .

# 学生身份
curl -s -X POST http://127.0.0.1:8080/api/auth/role \
  -H 'Content-Type: application/json' \
  -d '{"role":"student","dormId":314}' | jq .

# 阈值（需带 token；管理员仍可用账号接口）
TOKEN=$(curl -s -X POST http://127.0.0.1:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"admin01","password":"Ansu@2026"}' | jq -r '.data.token')
curl -s http://127.0.0.1:8080/api/safety/thresholds \
  -H "Authorization: Bearer $TOKEN" | jq '.data.version'
```

## 已实现

- `V1__schema.sql`：23 表（16 核心 + 6 RAG + 1 刷新令牌）；V2–V13 增量迁移后共 26 表（V10 `event_signature`、V12 `event_read`、V13 `event_read_watermark`）
- `V2__seed.sql`：1 号楼、20 寝（含 314/315）、各角色初始账号
- `thresholds.yaml`：版本、时间带、白名单、信用、定时器（含 `night_limit_w: 400`）
- `POST /api/auth/role`：学生按宿舍、宿管按角色签发 12h JWT；`/api/auth/login` 保留给管理员/内部账号
- `GET /api/health`：DB + 阈值版本
- `GET /api/safety/thresholds`：返回当前阈值（需登录）
- Python `GET /ai/health`、`GET /ai/rag/health`
- **S2 第一段**：大屏三区、20 寝状态、60 分钟曲线、告警流
- `GET /api/dashboard/summary`、`/dorms`、`/load`、`/alerts`、`/alerts/{id}`
- `GET /api/student/overview`、`/student/alerts/{id}`：学生宿舍卡 + 证据 + 三段式
- 前端：管理大屏、学生宿舍卡、告警证据页；无演示注入/重置入口

## 分层处置（2026-12-01 起）

- **警告档**：阻性特征成立且功率在处置线（白天 500W / 夜间 400W）到 800W 之间 → 扣 5 分、告警、**不断电**，完成安全学习后清除
- **严重档**：≥800W → **立即分闸**、扣 30 分、通知学生与管理员；只有学习通过或申诉通过才恢复，不自动恢复
- **低信用整改**：警告扣分后信用分 <60 → 立即分闸、标记 `restore_mode=learning`，通知管理员；学习/申诉后恢复
- 数据：Flyway V8 增加 `alert_log.tier`、`dorm.restore_mode`；自动恢复任务跳过整改中的宿舍
- 详见 [docs/tiered-policy.md](docs/tiered-policy.md)

## S3 已完成

- `POST /api/student/alerts/{id}/respond`：已撤除；普通档 30 秒低功率自动恢复，严重/整改档需学习或申诉
- `POST /api/student/appeals`、`GET /api/student/appeals`：申诉提交/进度
- `GET /api/manager/appeals`、`POST /api/manager/appeals/{id}/review`：宿管通过/驳回
- `GET /api/student/learning/task`、`POST /api/student/learning/complete`：材料 + 5 题 + 评分 + 恢复
- 前端：告警详情已撤除/申诉弹窗/安全学习；学习页；申诉工作台
- 验证：撤除恢复（信用保持）、申诉通过（信用回滚）、学习 100 分（信用 92→95）
- 恢复用电后当前功率回到 32W，不再出现“状态正常但 812W”
- 学生端响应式：手机单列；宽屏（≥900px）双列，不再只占中间 430px
- 信用分范围 0–100：基础 100，学习/无违规加分到 100 为止；界面显示“xx / 100”

## S4 已完成：第 3 次违规锁定 / 管理员解锁

- `DormLockService`：滚动 24h 窗口第 1/2/≥3 次违规分别 -8/-12/-20；第 3 次起 `status=locked`、`lock_until=+3h`
- 锁定中注入：只写 `load_record`，不建告警、不分闸、不扣分（urgent 漏电/温度仍走安全覆盖）
- 锁定中学习/撤除：`422 42201`「锁定中不能解锁」
- `POST /api/manager/dorms/{id}/unlock`：仅 `admin` 可调，必须带 `reason`，写 `action_log(admin_unlock)` 并通知学生
- 到期自动解锁：`AlertScheduler` 每 5 秒扫 `lock_until <= now`，恢复 `normal` 并记 `lock_expired`
- 前端：大屏新增「锁定」指标与锁定提示条 + 解锁按钮（仅 admin 可见）；学生端锁定态换深灰卡并显示剩余时间
- 详见 [docs/s4-lock.md](docs/s4-lock.md)

## S4 已完成：通知列表与已读

- `GET /api/notifications?limit=&unread=`：本人通知列表 + `unread_count`
- `PATCH /api/notifications/{id}`：标记已读，幂等；只能操作自己的通知（他人 404）
- `PATCH /api/notifications/read-all`：全部已读，返回更新条数
- `GET /api/dashboard/summary` 增加 `unread_notifications`，供大屏顶栏角标
- 前端 `/m/notifications`、`/admin/notifications` 共用一页：类型标签、未读圆点、相对时间、点击跳证据、全部已读
- 详见 [docs/s4-notify.md](docs/s4-notify.md)

## S4 已完成：30 秒恢复倒计时

- 撤除接口返回 `recover_at` / `recover_in_s`；overview / 详情 / dorms 输出 `recovery` 与 `recover_in_s`
- 恢复真正等满 `restore_s`（30s）：定时任务加时间闸，等待期每秒补 32W 记录，避免记录滚出窗口后卡在 `cut_off`
- 学生端详情与首页显示倒计时横幅 + 进度条，到点复查后显示「已恢复用电」；大屏左栏显示「恢复中 · Ns」
- 恢复不撤销本次违规与扣分（信用仍 92）
- 详见 [docs/s4-recovery.md](docs/s4-recovery.md)

## S4 已完成：学习 A/B 卷与月度加分上限

- 第 1 次出 A 卷，不及格返回逐题解析，重试出 B 卷（同蓝图、不同题目），再不过转宿管复核
- 每门课每自然月 +3，每月上限 6；同课同月重复通过不再加分
- `task` 返回 `paper_variant` / `credit_delta` / `month_credit`；`complete` 返回 `review`（逐题解析 + 依据）并写 `learning_record.paper_variant`
- 前端题卡显示 A/B 卷，结果页从一行分数改为逐题解析，页脚显示本月已加 X/6
- 详见 [docs/s4-learning.md](docs/s4-learning.md)

## 前端视觉（M1）

- 按 `docs/ui/mockups/` 的设计稿 v1 重做了 7 个页面（登录、学生首页、告警详情、学习、通知、管理大屏、申诉工作台）
- 管理端抽了共用壳 `AdminShell`，1440×960 一屏内不滚动
- 详见 [docs/ui/ui-changes.md](docs/ui/ui-changes.md) 的 M1 段，截图在 `docs/ui/screenshots-mockup/`

## P3-1 已完成：规定上传 / 解析分块 / 检索

- 支持 pdf / docx / txt / md，≤30MB，SHA-256 去重；解析失败落 `failed` 并保留错误信息
- 按「第 X 章 / 第 X 条」分块（目标 600 字、上限 900），块号取块内首条，PDF 保留页码
- `GET /api/admin/regulations/search` 中文 bigram + 覆盖率打分，跨文档检索，命中位置回填条号
- 空库启动自动导入内置样例规定；前端新增 `/admin/regulations`（列表 / 检索 / 分块详情 / 重建 / 归档）
- 详见 [docs/p3-rag-upload.md](docs/p3-rag-upload.md)

## P3-2 已完成：出题、审核与发布

- 规则出题（数值填空 / 禁止行为 / 条款定位三类混排），一次生成 A/B 两卷，每题带原文引用
- 自动校验对齐规格 §7.4 可落地子集：选项数/去重/答案范围/引用子串/绝对化与长度疑点
- 逐题审核（通过 / 驳回 / 编辑后重审），整卷全部通过才能发布；同课程同卷别旧版自动退役
- 学习模块优先使用发布卷（`paper_source=rag`），卷别未发布时回退内置题库（`builtin`）
- 前端 `/admin/quizzes` 出题工作台：生成、逐题审核、编辑、发布/退役
- 详见 [docs/p3-rag-quiz.md](docs/p3-rag-quiz.md)

## 通知 outbox 与分页

- 通知统一以 `pending` 入队（5 个写入点全部改走 `NotificationOutbox`），派发器每 5s 扫描并置 `sent`
- 失败按 `2^retry × 30s` 退避、最多 3 次，超限置 `failed`（先判超限再派发，避免耗尽重试的记录被成功投递）
- `GET /api/notifications` 支持 `beforeId` 游标分页，返回 `has_more` / `next_cursor`；前端「加载更多」+「待推送」标记
- 详见 [docs/notify-outbox.md](docs/notify-outbox.md)

## 报修工单与值班简报

- 报修状态机 `open → accepted → processing → done → closed`，跳级返回 422；接单写 assignee、完成写 resolved_at、学生评分后关闭
- 学生端 `/m/repairs` 提交与评价，管理端 `/admin/repairs` 接单/处理/完成，每次流转走 outbox 通知
- 简报按日报/周报聚合告警、锁定、申诉、学习、功率与高发宿舍，模板生成四章节 Markdown，支持预览、确认、下载
- 同日重复生成：草稿覆盖、已确认返回 `reused=true` 不覆盖
- 详见 [docs/repair-brief.md](docs/repair-brief.md)

## ansu-ai 出题接入

- 侧车新增 `POST /ai/quiz/generate`：GLM-4-Plus、只发 top16 片段、返回带 `source_chunk_id/source_quote` 的候选题，侧车先做结构校验
- Java 新增 `AiClient`，出题支持 `mode=auto|ai|rule`：auto 先试 AI，失败或题量不足回退规则模板并返回 `fallback_reason`
- 试卷记录引擎（`model` 字段）：`glm-4-plus` 或 `rule-template`；审核/发布/A/B 卷替换逻辑不变
- 已用真实 GLM-4-Plus 跑通：约 26 秒生成 A/B 两卷；修了 Java 默认 h2c 被 uvicorn 拒收（强制 HTTP/1.1）与「少 1 道就整体回退」两个问题
- 否定题干（不包括/除外）自动打标，交人工确认后才算通过
- 详见 [docs/ai-quiz.md](docs/ai-quiz.md)

## 告警解释接入 AI

- 新增 `/ai/explain` 三段式解释：模型只依据告警事实与规则，护栏校验数字来源与禁用词，不过则回退模板
- Java 按告警缓存解释（首次 ~2.7s，再次 0.1s），详情页显示「AI 生成 / 模板」来源标记
- 修了两个护栏误杀：`5` 与 `5.0` 数值比较、模型自算的阶跃值需显式提供
- 详见 [docs/ai-explain.md](docs/ai-explain.md)

## 简报成文接入 AI

- `/ai/briefing`：只喂聚合统计与 top3 宿舍，输出四章节 Markdown；护栏校验数字来源、禁用「环比/同比」等无依据表述
- Java 先生成 AI 稿，失败回退模板；`gen_by/model/latency_ms/guard_json` 落库，已确认的简报不覆盖
- 实测日报 6.7s、侧车停止时 0.08s 回退模板；截图 `docs/ui/screenshots-p3/ai-briefing/`
- 详见 [docs/ai-briefing.md](docs/ai-briefing.md)

## 全站智能助手

- 登录后所有角色页统一挂载（学生 / 宿管 / 维修 / 辅导员 / 管理员），登录页隐藏
- 原创机器人 SVG（`Mascot.vue`）+ 文本问答，走 `/api/qa/stream`（SSE）逐段输出并显示光标；失败自动回退 `/api/qa`
- 回答带条款引用、可展开原文
- 首屏三张示例卡（违规判定 / 断电恢复 / 报修流程），顶栏「新对话 / 全屏 / 收起」是文字按钮
- 顶栏「全屏」调用浏览器全屏 API，让**整个系统**进入全屏展示；Esc 退出全屏，再按一次收起面板
- 桌面默认展开，移动端收起在底栏上方；关闭状态记在 localStorage，不反复打扰
- 组件：`ansu-web/src/components/AssistantWidget.vue`、`Mascot.vue`
- 截图：`docs/ui/screenshots-p3/assistant/07-assistant-live-dashboard.png`、`08-assistant-live-mobile.png`
- 设计/验收清单：[docs/assistant-widget-spec.md](docs/assistant-widget-spec.md)

## 规定问答接入 AI

- `/ai/qa`：检索 4 条条款 → 模型只依据片段作答 → 引用/条号/数字护栏 → 不通过回退模板
- 检索改为稀有词加权（IDF），解决「宿舍」泛词把弱相关条款顶上前面的问题
- 页面 `/m/qa` 对话式问答，回答带「依据条款 / 兜底 / 未找到依据」标记与依据卡片
- 实测：违规判定 2.5s、申诉 5.2s（含重试）、无关问题直说没检索到
- 详见 [docs/ai-qa.md](docs/ai-qa.md)

## 检索向量化

- 用本地 `bge-small-zh-v1.5`（fastembed/ONNX，512 维，77ms/条）替代 embedding-3 API（3.4s/条）
- 分块入库即写向量，启动自动补齐历史分块；检索按 0.65 语义 + 0.35 关键词混合打分
- 「跳闸了怎么办」从召回标题块变为命中第十条，问答能答出「30 秒恢复」；检索 0.36s、问答 2.1s
- 详见 [docs/vector-retrieval.md](docs/vector-retrieval.md)

## 数据分析

- `/admin/analytics`：问答总量、命中率、平均/P95 耗时、近 7 天双轴曲线、来源与耗时分布、最近提问
- 口径集中在 `AnalyticsService`：命中率 = 有引用回答 / 全部提问；P95 由 Java 排序取分位
- 详见 [docs/analytics.md](docs/analytics.md)

### 多设备叠加怎么判

违规电器识别看**新增负荷阶跃**（最近约 5 秒的功率增量），不是看宿舍总功率：

- 正常电器陆续接入，总功率累计到 1200W：没有单个 ≥500W 的阶跃 → 不判违规；
- 两台 350W 在同一采样周期启动：新增 700W → 警告档，不断电；
- 两台 400W 同时启动：新增 800W → 严重档，立即分闸；
- 先后接入两台 250W：每次阶跃 250W，不足 500W → 不判违规（总功率 500W 仍在回路容量内）；
- 总功率超过 1500W（夜间 400W、洗衣时段 2000W）→ **回路过载提示**，和违规电器识别分开。

边界：单台 800W 的电脑电源也可能形成 800W 阶跃；要区分“电脑”和“热得快”需要插座级计量/负荷指纹，单宿舍总表做不到。

## 无障碍

- axe-core WCAG A/AA 扫 19 页：0 违规、0 空名称
- 修复：对比度 token、表单 label、题号语义、滚动区焦点、登录方向键、结果页焦点
- 详见 [docs/a11y-report.md](docs/a11y-report.md)

## 初始数据与电表采样

- 启动时自动补齐 20 间宿舍最近 60 分钟负荷，避免大屏曲线空白
- 未接真实电表时由 `TelemetryService` 每 5 秒采样；接表后设 `TELEMETRY_ENABLED=false`
- 大屏每 3 秒刷新；学生首页当前功率 1.5 秒、负荷曲线 3 秒刷新，纵轴自适应放大正常用电波动
- 曲线为空时提示最后采样时间，不再只写「暂无数据」
- 采样开关：`ansu.telemetry.enabled`

## 全站回归

- 22 条路由 × 6 角色、22 个接口、9 步主链路，全部通过
- 修复： favicon 404、访客可见管理操作（已只读化）
- 脚本在 `scripts/regression/`，报告 [docs/regression-report.md](docs/regression-report.md)

## 登录页

- 整页深蓝电子背景 + 白色磨砂登录卡
- 学生 / 宿管双身份入口；不展示管理员/维修/辅导员，也不出现“演示”字样
- 宿舍号校验、身份卡键盘切换、错误条与焦点管理
- 提交 spinner；失败用全站统一错误条（含重试、焦点移到横幅）；2px 焦点环；≤1080 移动品牌
- 详见 [docs/login-page.md](docs/login-page.md)

## 出题工作台

- 试卷按 全部/草稿/已发布 筛选并显示数量
- 未审完时发布按钮禁用；审完弹确认后才发布
- 「全部通过」批量审核（二次确认）；编辑中切换试卷会拦截
- 详见 [docs/quiz-workbench.md](docs/quiz-workbench.md)

## 学生首页

- 桌面端补齐：近 30 分钟负荷（网格 + 回路阈值线）、最近告警、本月用电对比（近 7 天柱状）、快捷入口、最近学习、全宽用电贴士
- 今日用电不足 0.1 kWh 时按 Wh 显示，避免「0.0 kWh」的空感受
- 告警历史走 `GET /api/student/alerts?limit=4`
- 详见 [docs/ui/screenshots-p3/home](docs/ui/screenshots-p3/home)

## 学习页交互

- 题号导航（44px，已答/当前/未答）、上一题、结果页「只看错题」
- 答案草稿本地保存，刷新恢复（2 小时过期，按 A/B 卷隔离）
- 倒计时归零自动交卷；提交失败保留答案
- 键盘 1–4 选项、←/→ 切题、Enter 继续；radiogroup + 2px 焦点环
- 结果页知识点统计：按题组聚合正确率，薄弱项标红并给出复习建议
- 第 2 次测验显示「和上次相比」：分数差 + 各知识点 pp 变化（红降绿升）
- 详见 [docs/learning-ux.md](docs/learning-ux.md)

## 角色端与数据凭证

- 维修工工作台 `/repair/workbench`：只看自己的工单，开始/完成带归属校验（别人的工单 403）
- 辅导员工作台 `/counselor/overview`：重点宿舍、未闭环告警、待复核申诉、学习通过，只读
- 数据凭证 `/admin/provenance`：数量、规则版本、模型、分块向量化、迁移记录，回答「数字从哪来」
- 当前使用本地身份入口；CAS/企业微信登录待接入真实 IdP
- 详见 [docs/role-workbenches.md](docs/role-workbenches.md)、[docs/provenance.md](docs/provenance.md)

## 自动派单

- 创建工单即派：按类别匹配维修工技能，再按在手单量/最久未接单排序
- 技能无人匹配 → 任意维修工 → 宿管；都没有才退回广播人工接单
- 另有 10 秒兜底扫描：建单没派出去的工单，维修工空出手后自动接，无需人工点
- 实测 6 单后三人各 2 单；全员不可用时工单保持待接单，恢复后 12 秒内自动派出
- 详见 [docs/auto-dispatch.md](docs/auto-dispatch.md)

## 报修图片

- `StorageService` 抽象 + `LocalStorageService`：`data/uploads/repairs/yyyyMM/uuid.png`，对外 `/uploads/**`
- 学生端可拍照/选图、预览、移除；管理端列表显示缩略图；单张 ≤5MB、仅 jpg/png/webp
- 重传替换旧文件；非本宿舍、已开始处理的工单拒绝补图
- 详见 [docs/repair-photo.md](docs/repair-photo.md)

## 查询改写与重排

- 查询改写已启用：跳闸→分闸/断电/恢复，被发现→违规/处置/扣分；关键词与 embedding 同时受益
- 「被发现了会怎么处理」从泛答变为「5 秒撤除→分闸→扣分」；「跳闸」稳定命中第十一条 30 秒恢复
- cross-encoder 重排（bge-reranker-v2-m3-int8）代码就绪，模型下载过慢，`RAG_RERANK_ENABLED` 默认关
- 详见 [docs/retrieval-rewrite-rerank.md](docs/retrieval-rewrite-rerank.md)

## 定时简报与出题质量

- 简报每天 07:30 生成前一日日报、周一 07:35 生成周报；已确认不覆盖，失败只记日志
- 出题：题干 bigram 去重（Jaccard ≥ 0.75）、难度 4:4:2 配比并交错排布、答案按题号轮转
- 模型输出非 JSON 时自动提醒重试一次
- 详见 [docs/schedule-quiz-quality.md](docs/schedule-quiz-quality.md)

## 下一批

1. `LoadEvaluator` 基线窗口可配置化（当前 5 秒硬编码），并验证 1 秒采样
2. 白名单 / PFC 排除接入实时判定主链路
3. 真实硬件 / 边缘网关方案现场核验

详见 [docs/项目进度与变更记录.md](docs/项目进度与变更记录.md) 待办清单。

## 当前验证状态

| 项 | 状态 | 说明 |
|---|---|---|
| SQL 26 表 | **通过** | 本机 MySQL 8.0 实际执行；Flyway V1–V13 成功 |
| `thresholds.yaml` | 通过 | PyYAML 解析成功；version=2026.12.1，night_limit=400 |
| Python health | 通过 | `/ai/health` 200；无令牌 401；`/ai/rag/health` 200 |
| 前端 | 通过 | `npm run build` 成功 |
| 鉴权 | 通过 | 学生 314 拿 JWT；admin 拿 JWT；无 token 访问阈值 401 |
| Java | **编译/打包/运行通过** | JDK17；`mvn package` 与 `java -jar` 已验证；`/api/health` 返回 ok |
| MySQL/Flyway | **通过** | 本机 MySQL 8.0（3306）；Flyway 应用 V1–V13（26 表）；20 寝 + 阈值版本已入库 |
| S2 主链路 | **通过** | 20 寝/曲线正常；注入 800W → 5 秒 cut_off；信用 100→92；学生证据 8 点；重置后恢复 20 正常/100 分 |
| S3 申诉/学习/恢复 | **通过** | 撤除/申诉/学习均恢复；恢复后功率 32W；申诉信用回 100；学习信用 92→95；重置后 100 分、0 未读 |

## 注意

- 学生按宿舍号进入，宿管直接进入；底层管理员账号仍保留在数据库。
- `GET /api/health` 的 `python` 字段暂为 `not_checked`；下一批接入 AI 健康检查。
- 本机若只有 JDK 17 / 无 Maven / 无 Docker，先安装再启动。
- 前端已按需引入：Element Plus 全局只注册 `ElButton`，其余组件在页面内引入；ECharts 走 `echarts/core`。全量 JS 约 926 KB、CSS 约 100 KB，首屏（登录）约 600 KB JS。新增组件时记得同时引入 `element-plus/es/components/<name>/style/css`。
- 想看生产包效果用 `npm run preview`（端口 4173，已配 `/api` 代理），不要用 dev server 的体积数据判断性能。
