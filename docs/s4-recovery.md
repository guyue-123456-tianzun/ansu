# S4-3 · 30 秒恢复倒计时与状态提示

> 规格来源：`02-补充规格 §3.1` 寝室状态机（cut_off | 30s 功率回落 | normal）、`thresholds.yaml` `resistive.restore_s: 30`。
> 实现日期：2026-11-12。

## 1. 规则

| 阶段 | 行为 |
|---|---|
| 分闸 `cut_off` | 学生页显示「已模拟分闸」，此时**没有**倒计时（还没撤除） |
| 学生点「已撤除」 | 立即记 `action_log(student_removed)`，返回 `recover_at = now + 30s` |
| 等待期 | 每秒补一条 32W 负荷记录，宿舍保持 `cut_off`，前端按 `recover_at` 倒计时 |
| 满 30s | 定时任务确认「最近 30s 均 < 50W」→ `normal`，写 `action_log(auto_recover)` |
| 恢复后 | 不撤销本次违规与扣分（信用保持 92，`violation_count` 保持 1） |

## 2. 为什么改了两处

**改 1：真正等 30 秒。** 原来 `forceLowPower` 一次性写入过去 30 秒的低功率记录，`recoverCutOff` 下一秒就判定恢复 —— 学生点完「已撤除」几乎立刻恢复，30 秒规则形同虚设。现在恢复条件加了一条：`now >= student_removed.ts + restore_s`。

**改 2：等待期补记录。** 只加时间闸会掉进另一个坑：撤销那一刻写入的记录会随窗口滚动离开「最近 30 秒」，`powers.size() >= 25` 永远不成立，宿舍卡死在 `cut_off`（实测 32 秒时仍是 cut_off）。所以等待期内定时任务每秒补一条 32W 记录，窗口自然满足条件，恢复也能如期发生。

## 3. 接口变化

`POST /api/student/alerts/{id}/respond`（`cut_off` 时）：

```json
{ "alert_id": 68, "dorm_status": "recovering", "message": "已撤除，30 秒内恢复用电",
  "recover_in_s": 30, "recover_at": "2026-11-12T18:45:34+08:00" }
```

`GET /api/student/overview` 新增 `recovery`（仅 `cut_off` 且已撤除时非空）：

```json
"recovery": { "alert_id": 68, "started_at": "...", "recover_at": "...", "remaining_s": 23 }
```

`GET /api/student/alerts/{id}` 新增 `dorm_status` 与同样的 `recovery`。
`GET /api/dorms` 每条新增 `recover_at`、`recover_in_s`（大屏左栏用）。

## 4. 前端

- **告警详情**：撤除后出现蓝色倒计时条「已撤除，28 秒后恢复用电」+ 进度条；到 0 变「正在确认恢复…」，1.6 秒后复查接口，确认恢复则显示绿条「已恢复用电 · 本次违规与扣分仍保留」。分闸撤除不再弹 toast，避免和横幅重复。
- **学生首页**：同样横幅（`recovery` 来自 overview，页面本身每秒轮询）；顶部状态卡保持「已模拟分闸」，恢复后变「用电正常」、功率 32W。
- **管理大屏**：左栏寝室行在恢复期显示「恢复中 · 25s」，不再是笼统的「分闸」。

## 5. 代码

| 文件 | 改动 |
|---|---|
| `alert/AlertScheduler.java` | 恢复加时间闸 + 等待期补 32W 记录；注入 `ThresholdService` |
| `dashboard/QueryService.java` | `recoveryInfo()`、`restoreSeconds()`；dorms/overview/alertDetail 输出恢复信息 |
| `student/StudentController.java` | 撤除响应返回 `recover_at` / `recover_in_s` |
| `views/student/AlertDetailView.vue` | 本地倒计时、进度条、恢复确认与「已恢复用电」提示 |
| `views/student/HomeView.vue` | overview 倒计时横幅 |
| `views/admin/DashboardView.vue` | 左栏「恢复中 · Ns」 |

## 6. 验证

接口（8 项全过）：

```
PASS 分闸后无恢复倒计时          status=cut_off recovery=null
PASS 撤除返回 recover_at         in=30s status=recovering
PASS 3s 后仍在倒计时（未秒恢复）  remaining=26
PASS 大屏 dorms 带 recover_in_s   recover_in_s=26
PASS 13s 时仍在分闸              remaining=16
PASS 32s 后已恢复 normal          用时=32s
PASS 恢复后不撤销违规/扣分        count=1 credit=92
PASS 详情接口带 dorm_status      dorm_status=normal
```

界面（生产包 + 无头 Edge，375/1024）：

- 详情倒计时 28s、进度 7%；首页倒计时 23s、进度 23%
- 大屏左栏「314 32W 恢复中 · 25s」、指标「分闸 1」
- 35s 后详情显示「已恢复用电」，首页 hero 变「用电正常」、功率 32W
- 截图 `docs/ui/screenshots-s4/recovery/`，指标 `docs/ui/s4-recovery-metrics.json`

## 7. 已知边界

- 倒计时以服务端 `recover_at` 为准，浏览器本地时钟偏移过大时会提前/延后，最多 1–2 秒误差（定时任务 1s 一轮）。
- 恢复期每秒写一条 32W 记录，一次恢复 30 条，演示库可忽略；接真实数据时这段逻辑应换成真实遥测。
- 申诉/学习路径的恢复不经过 30 秒等待（规格里它们是「立即恢复」）。
