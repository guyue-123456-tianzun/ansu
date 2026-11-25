# 通知 outbox 与游标分页

> 规格来源：`02-补充规格 §7 通知 outbox`（写通知与状态迁移同事务、pending → sent、30s 扫描、2^retry×30s 退避、最多 3 次）。
> 实现日期：2026-11-25。

## 1. 写入：业务侧只入队

新增 `NotificationOutbox.enqueue(...)`，所有通知统一以 `status='pending'`、`retry_count=0`、`next_retry_at=now` 落库，并沿用各处的幂等键（`INSERT IGNORE`）。

覆盖的 5 个写入点：

| 位置 | 场景 |
|---|---|
| `AlertService` | 疑似阻性负载提醒 |
| `AlertScheduler` | 已模拟分闸 |
| `DormLockService` | 宿舍锁定 / 管理员待处理 / 已解锁 / 锁定到期 |
| `AppealService` | 申诉通过 / 驳回结果 |

## 2. 派发：定时扫 outbox

`NotificationDispatcher` 每 5 秒（`ansu.notify.dispatch-ms`，演示 5s、生产可设 30s）执行：

1. 先把 `status='pending' AND retry_count >= 3` 的直接置 `failed`（避免耗尽重试的记录又被成功投递一次）；
2. 取 `pending` 且 `next_retry_at <= now` 的记录（每次最多 50 条）；
3. 调用 `NotificationSender.send()`：成功 → `sent` 并清空 `next_retry_at`；
4. 失败 → `retry_count+1`，按 `2^retry × 30s` 写新的 `next_retry_at`；到第 3 次直接 `failed`。

发送器是接口：当前 `StationNotificationSender` 只做站内确认（P0 不发短信/微信），后续加实现即可。

## 3. 读取：游标分页

```http
GET /api/notifications?limit=20&unread=true&beforeId=231
```

```json
{
  "unread_count": 3,
  "items": [ { "id": 230, "status": "sent", "...": "..." } ],
  "has_more": true,
  "next_cursor": 211
}
```

- 游标是**上一页最后一条的 id**，下一页用 `beforeId` 继续，不用 offset，不会因为新通知插入而重复/漏读。
- `limit` 默认 20、上限 50；多取 1 条判断 `has_more`。
- 前端通知页底部「加载更多」，追加时按 id 去重；`status='pending'` 的条目显示「待推送」小标。

## 4. 验证

单元测试 4 条（`NotificationRetryTest`）：退避 60/120/240 秒、越界夹紧、`nextAttempt` 计算、第 3 次放弃。

端到端 8 项全过：

```
通知入队后为 pending        注入后 0.4s 查询，状态 pending
派发后全部 sent             6s 后 2 条通知均为 sent
第一页 5 条 + 游标           has_more=true，next_cursor=231
第二页不重复                 与第一页 0 重叠，id 均小于游标
末页 has_more=false          共 3 页
超过 3 次重试判 failed       手工插 retry_count=3 的 pending → 5s 内转 failed
全部已读                     unread_count=0
```

界面（390×844）：`docs/ui/screenshots-p3/notify-outbox/01-page1.png`（20 条 + 加载更多）、`02-page2.png`（26 条，按钮消失）。

## 5. 已知边界

- 站内投递不会失败，所以「失败 → 退避重试」这条分支没有真实触发源，靠单测覆盖退避计算、靠 `retry_count=3` 用例覆盖放弃逻辑；接短信/微信后才有真实失败。
- 只做向后翻页，没有「回到最新」；新通知进来时首屏不会自动刷新（学生首页 1.5s 轮询未读数，进入通知页时是一次性拉取）。
- outbox 不做批量去重（幂等键已保证同一业务事件不重复），也没有死信表，`failed` 记录只在列表里可见。
