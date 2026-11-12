# S4-1 · 第 3 次违规锁定 / 管理员解锁

> 规格来源：`02-补充规格-数据模型与接口契约.md` §3.1 寝室状态机、§3.4 信用分；`04-原文对账` X05。
> 实现日期：2026-11-12。

## 1. 规则

| 场景 | 行为 |
|---|---|
| 滚动 24h 内第 1 次违规 | 分闸 `cut_off`，信用 -8 |
| 第 2 次 | 分闸 `cut_off`，信用 -12 |
| 第 3 次及以后 | 分闸后立即 `locked`，`lock_until = now + 3h`，信用 -20 |
| 锁定中再来功率违规 | 只写 `load_record`，不判、不分闸、不扣分 |
| 锁定中 urgent 漏电/温度 | 仍告警 + 通知管理员（安全覆盖，不被锁定吞掉） |
| 锁定中学习 / 撤除 | `422 / 42201`，学习不能绕过锁定 |
| 管理员解锁 | 仅 `admin`；必须填原因；写 `action_log` 并通知学生 |
| 3h 到期 | 自动恢复 `normal`，记 `lock_expired` 并通知学生 |

计数口径：`credit_ledger` 中 `reason='violation'` 且 `created_at >= now-24h` 的行数，**不含本次**，所以第 3 次命中 `seq=3`。这样“重置演示”后自然回到 0。

## 2. 代码

| 文件 | 作用 |
|---|---|
| `dorm/DormLockService.java`（新） | 24h 计次、分档扣分、转锁定、到期解锁、管理员解锁、通知 |
| `dorm/DormAdminController.java`（新） | `POST /api/manager/dorms/{id}/unlock`，只放行 admin |
| `alert/AlertScheduler.java` | 分闸改调 `applyViolation`；新增每 5s 的 `expireLocks` |
| `alert/AlertService.java` | `createAlert(..., alertType)`；锁定中的 urgent 不把状态改回 `warned` |
| `demo/DemoService.java` | 注入前读锁定态，锁定中抑制功率告警并返回 `suppressed_by_lock` |
| `learning/LearningService.java` | 锁定中提交 → 422 |
| `common/GlobalExceptionHandler.java`（新） | `ResponseStatusException` → 统一 `{code,message}` |
| `config/SecurityConfig.java` | `/error` 放行（修 4xx 被兜成 401 的 bug） |
| `TimeUtil.toLocal` | JdbcTemplate 的时间列兼容 `LocalDateTime` / `Timestamp` |

## 3. 接口

```http
POST /api/manager/dorms/314/unlock
Authorization: Bearer <admin token>
{ "reason": "现场核实为误判" }

200 { "code":0, "data":{ "dorm_id":314, "status":"normal", "unlocked_at":"...", "unlocked_by":"管理员 01", "reason":"..." } }
403 非 admin；422 当前不是锁定态
```

注入接口在锁定中返回：

```json
{ "locked": true, "suppressed_by_lock": true, "alert_id": null,
  "message": "宿舍锁定中：本次负荷仅记录，未判定、未分闸、未扣分" }
```

## 4. 顺带修掉的旧 bug

**所有 4xx 都返回 401。** 控制器抛 `ResponseStatusException(422/403/400)` 后，异常被转发到 `/error`，而 `/error` 也在 `anyRequest().authenticated()` 里，无状态 JWT 在错误转发时没有认证信息 → 统一回 `40101 未登录`。

修法：`/error` 加进 `permitAll`，并加 `GlobalExceptionHandler` 把 `ResponseStatusException` 直接转成约定结构，不再走错误转发。

影响面：之前前端拿到的“已撤除/学习/申诉失败”提示其实都是 401 文案；修完后 422 的 `message` 才能透出。

## 5. 验证

`ansu-server` 打包后用 `java -jar` 起 demo profile，接口脚本 17 项全过：

```
PASS 第 1 次：状态 cut_off  credit=92
PASS 第 2 次：状态 cut_off  credit=80
PASS 第 3 次：状态 locked   credit=60  lock_until=+3h
PASS 锁定中注入被抑制        suppressed=true alert=null
PASS 锁定中状态/分数未变
PASS 锁定中学习被拒（422）
PASS 锁定中撤除被拒（422）
PASS 宿管不能解锁（403）
PASS 管理员解锁成功 + lock_until 清空
PASS 非锁定态再解锁被拒（422）
PASS 第 4 次：再次锁定且扣 20（seq≥3 每次都锁）
```

到期解锁：把 `lock_until` 改成过去时间，5 秒内 `status=normal`、`action_log` 出现 `lock_expired`、学生收到「锁定已到期」通知。

界面（`vite preview` 生产包 + Edge 无头）：

- `docs/ui/screenshots-s4/student-home/375/locked.png`
- `docs/ui/screenshots-s4/admin-dashboard/1024/locked.png`
- `docs/ui/screenshots-s4/admin-dashboard/1440/locked.png`
- `docs/ui/screenshots-s4/admin-dashboard/1440/unlock-dialog.png`
- `docs/ui/screenshots-s4/admin-dashboard/1440/after-unlock.png`
- 指标：`docs/ui/s4-lock-metrics.json`

## 6. 已知边界

- 1024 宽 + 锁定提示 + 3 条告警时页面会滚动（内容自然高度），左侧 20 寝仍是 470px 内滚动，不参与撑高。
- 告警详情页的「安全学习」按钮在锁定中仍可点，由后端 422 拦截并提示；后续可在详情接口带 `dorm_status` 做按钮前置禁用。
- 锁定中 urgent 漏电/温度的分支已实现，但当前演示设备（kettle/hair dryer/PC）都走功率通道，没有造漏电数据的入口，尚未端到端验证。
