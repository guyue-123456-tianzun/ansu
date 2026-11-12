# S4-2 · 通知列表与已读

> 规格来源：`02-补充规格 §4.1` 端点 23/24、`§7 通知 outbox`；页面清单「通知：已读、全部已读」。
> 实现日期：2026-11-12。

## 1. 接口

```http
GET /api/notifications?limit=20&unread=true
Authorization: Bearer <任意登录角色>

200 {
  "unread_count": 2,
  "items": [
    {
      "id": 120, "type": "alert",
      "title": "疑似阻性负载 812W",
      "body": "314 宿舍检测到功率阶跃，5 秒内未撤除将模拟分闸。",
      "ref_type": "alert", "ref_id": 63,
      "status": "sent", "read": false, "read_at": null,
      "created_at": "2026-11-12T18:26:03+08:00"
    }
  ]
}
```

```http
PATCH /api/notifications/63
200 { "id":63, "read":true, "read_at":"...", "unread_count":1 }
404 通知不存在或不属于当前账号
```

```http
PATCH /api/notifications/read-all
200 { "updated": 2, "unread_count": 0 }
```

- 幂等：重复 PATCH 同一条，`read_at` 保持首次时间，返回同样的 `unread_count`。
- 越权：只能读写自己的通知；拿别人的 id 返回 404（不暴露存在性）。
- `unread` 只理解 `true`；不传或 `false` 返回全部。
- 未读数口径与 `/api/student/overview` 的 `unread_notifications` 一致（`read_at IS NULL`）。

## 2. 代码

| 文件 | 作用 |
|---|---|
| `notify/NotificationService.java`（新） | 列表、未读数、单条已读、全部已读 |
| `notify/NotificationController.java`（新） | 三个端点，登录即可用，按 `principal.id()` 过滤 |
| `dashboard/DashboardController.java` | `summary` 增加 `unread_notifications`，给大屏角标 |
| `ansu-web/src/views/NotificationView.vue`（新） | 两端口共用的通知页 |
| `ansu-web/src/router/index.ts` | `/m/notifications`、`/admin/notifications` |
| `ansu-web/src/views/student/HomeView.vue` | 顶部「未读 N →」入口 |
| `ansu-web/src/views/admin/DashboardView.vue` | 顶栏「通知 N」按钮（红点角标） |
| `utils/labels.ts` | `notificationTypeText` 类型字典 |

## 3. 前端行为

- 未读条目左侧 3px 蓝边 + 右上红点；类型标签按 alert/appeal/learning/system 配色。
- 点条目：先 `PATCH` 已读（失败不阻塞跳转），再按 `ref_type === 'alert'` 跳到 `/m/alerts/{ref_id}`（仅学生角色跳转，管理员留在列表）。
- 「全部已读」按钮在未读为 0 时禁用；执行中显示「处理中…」。
- 空态、错误态（带重试）齐备；桌面 `max-width: 900px` 居中，移动端全宽。

## 4. 验证

接口脚本（11 项全过）：

```
PASS 学生通知列表            items=2 unread=2
PASS 首条含标题/正文/时间     alert | 已模拟分闸
PASS 未读数与 overview 一致
PASS 标记已读                unread=1
PASS 重复标记幂等            read_at 不变
PASS 他人通知不可标记（404）
PASS 全部已读                updated=1
PASS 未读过滤为空
PASS 管理员收到锁定待处理通知
PASS 学生收到已锁定通知
PASS 大屏 summary 带未读数    unread=1
```

界面（`vite preview` 生产包 + Edge 无头）：

- 学生端 375：`docs/ui/screenshots-s4/notifications/student/home-entry.png`、`list.png`、`all-read.png`、`jump-alert.png`
- 管理端 1440：`docs/ui/screenshots-s4/notifications/admin/list.png`
- 自动化断言：`/m/notifications` 2 条未读 → 点击跳 `/m/alerts/63` → 全部已读后「0 条未读」且按钮禁用；大屏顶栏「通知 1」，管理端列表出现「宿舍锁定待处理」
- 指标：`docs/ui/s4-notify-metrics.json`（无横向溢出、无 <40px 触控目标）

## 5. 未做

- outbox 重试（`status='pending'` → 30s 扫描 → `sent`）：当前所有通知直接写 `sent`，P0 站内信无需重试；接短信/微信推送时再补。
- 通知分页：现在一次最多 50 条，够演示；接真实数据后加 `before_id` 游标。
- 已读时间回写 `action_log`：规格未要求，暂不写。
