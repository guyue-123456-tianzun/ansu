# 角色端：维修工工作台与辅导员工作台

> 实现日期：2026-11-28。补齐 P1 里的两个独立端，登录后按角色落到各自页面。
> CAS / 企业微信登录没有做：需要真实 IdP 或企业微信 CorpID/Secret，演示环境无法对接，仍用 `/api/auth/demo` 切换角色。

## 1. 维修工工作台 `/repair/workbench`

登录选「维修工」后直接进入，只看到派给自己的工单。

接口：

```http
GET  /api/repair/tickets          # assignee = 当前用户，accepted/processing/done
POST /api/repair/{id}/start       # accepted → processing
POST /api/repair/{id}/done        # processing → done，可带 note
```

- `start` / `done` 增加**归属校验**：`role='repair'` 时工单的 `assignee_id` 必须等于当前用户，否则 403；
  宿管/管理员不受限，仍可代为处理（沿用 `/api/manager/repairs/{id}/start|done`）。
- 列表带宿舍号、类别、状态、学生姓名、描述、照片；处理中优先排序。
- 页面顶部分「待开始 / 处理中 / 已完成」计数与筛选，操作按钮随状态变化；
  照片可点开看原图；右上角显示当前账号与「切换角色」，移动端标题不再挤成多行。

实测：

| 用例 | 结果 |
|---|---|
| 维修 01 查看工单 | 3 条（都是派给自己的） |
| 开始处理自己的 #15 | 200，状态变 processing |
| 完成 #15 | 200，状态变 done，学生收到通知 |
| 开始别人的 #12 | **403「这不是你的工单」** |

截图：`docs/ui/screenshots-p3/repair-worker/01-worker.png`。

## 2. 辅导员工作台 `/counselor/overview`

只读视角，聚焦「需要关注」的宿舍：

```http
GET /api/counselor/overview     # counselor / manager / admin
```

- **重点宿舍**：`credit_score < 80` 或 `violation_count > 0`，按信用分升序、违规次数降序，最多 12 条；
  每行带未闭环告警数、在办报修数、是否锁定；
- **统计**：重点宿舍数、未闭环告警、待复核申诉、学习通过次数（`score >= 80`，学习记录表没有时间列，所以是累计值）；
- 页面明确标注「只读，处置仍由宿管/管理员执行」。

截图：`docs/ui/screenshots-p3/counselor/01-counselor.png`。

## 3. 登录后的落点

| 角色 | 页面 |
|---|---|
| student | `/m/home` |
| manager | `/admin/appeals` |
| admin / guest | `/admin/dashboard` |
| repair | `/repair/workbench` |
| counselor | `/counselor/overview` |

管理端顶栏右侧的用户块可点击，打开账号菜单（通知中心、切换角色）；支持 Enter/↓ 打开、↑/↓ 切换、Esc 关闭并回到触发按钮。

## 4. 已知边界

- 维修工不能拒单/转单，只能开始与完成；派单完全由系统决定。
- 辅导员端没有任何写操作（不能发通知、不能解除锁定），避免与宿管职责重叠。
- 维修工端没有排班、地理位置、工时统计。
- 所有角色仍共用演示登录，没有真实密码体系；生产要接 CAS / 企业微信 OAuth。
