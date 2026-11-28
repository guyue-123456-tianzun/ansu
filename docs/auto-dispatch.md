# 自动派单：按类别 + 负载分配

> 实现日期：2026-11-28。报修从「广播给宿管、人工接单」改为「创建即派给维修工」。

## 1. 规则

1. **候选人**：`role='repair'` 且 `active` 的账号；
2. **技能匹配**：`skills` 字段（逗号分隔）包含工单类别；`skills` 为空视为全能；
3. **排序**：在手单量（`accepted` + `processing`）升序 → 从未接单优先 → 最久没接单（`MAX(accepted_at)` 升序）→ id；
4. **降级**：技能无人匹配 → 任意维修工；没有维修工 → 宿管；仍无人 → 保持 `open`，退回原来的“广播给宿管”逻辑；
5. **幂等**：只对 `status='open'` 生效，重复派单返回 409。

## 2. 数据

`V6__repair_dispatch.sql`：

```sql
ALTER TABLE user_account ADD COLUMN skills VARCHAR(64) NULL AFTER status;
UPDATE user_account SET skills='socket,trip,heat,other' WHERE username='repair01';
INSERT ... ('repair02','维修 02','socket,trip'), ('repair03','维修 03','heat,other');
```

类别与技能同名：`socket`（插座）、`trip`（跳闸）、`heat`（发热）、`other`（其他）。

## 3. 接口与通知

- 学生创建工单 → `RepairService.create()` 内直接调用 `DispatchService.dispatch()`；
- 管理端对遗留 `open` 工单可手动触发：`POST /api/manager/repairs/{id}/dispatch`；
- 派单成功发两条站内通知：维修工「新的报修工单」（含宿舍与类别）、学生「报修已派单」；
- 失败才走原逻辑：给所有宿管/管理员发「新的报修工单」，由人工接单。

## 4. 定时兜底扫描（不用人工点）

`DispatchScheduler` 每 10 秒扫一次 `status='open'` 的工单（最多 20 条），逐条走同一套派单逻辑：

- 建单时派不出去（当时没人、技能都不匹配）的工单，会在维修工上线/空出手后**自动被接走**；
- 仍无人可用时保持 `open`，不报错、不刷日志（只有派出成功才打 INFO）；
- 可配：`REPAIR_DISPATCH_SCAN_ENABLED`、`REPAIR_DISPATCH_SCAN_MS`（默认 10000）、`REPAIR_DISPATCH_INITIAL_DELAY_MS`（默认 5000）；
- 管理端的「自动派单」按钮改名为「立即派单」，用于不想等下一个扫描周期的场景。

## 5. 实测

连续创建 4 单（socket / socket / heat / other）：

| 工单 | 类别 | 派给 | 原因 |
|---|---|---|---|
| 11 | socket | 维修 01 | 全能、在手 0 |
| 12 | socket | 维修 02 | 01 在手 1，02 在手 0 |
| 13 | heat | 维修 03 | 01 在手 1，03 在手 0 |
| 14 | other | 维修 01 | 三人各 1 单，01 最久没接单 |

再补 other / socket / heat 三单后，在手单量变成 **2 / 2 / 2**。
手动派单：`POST /manager/repairs/2/dispatch` → 200 派给维修 01；重复调用 → 409。

截图：`docs/ui/screenshots-p3/dispatch/01-auto-dispatch.png`。

## 6. 联调中修的两个问题

1. **`load` 是 MySQL 关键字**：`AS load` 直接语法错误（500），改别名 `open_load`。
2. **宿管抢单**：首版把宿管也放进候选，宿管在手 0 单，于是 other 类工单派给了宿管。
   改为只从维修工里选，没有维修工才退回宿管。

## 7. 已知边界

- 技能是静态标签，没有熟练度、排班、地理距离；
- 负载只算 `accepted` + `processing`，`done` 未评价的不计；
- 没有优先级/超时重派，紧急工单也会按普通规则排队；
- 与通知 outbox 同事务入队，派单后立刻能看到通知，但实际推送仍靠 outbox 轮询。
- 扫描周期 10 秒意味着「有维修工空出手」到「工单被接」最多有 10 秒延迟；紧急工单不适合等。
