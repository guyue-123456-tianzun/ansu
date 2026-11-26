# 报修工单与值班简报

> 规格来源：`02-补充规格 §3.5` 维修工单状态 `open → accepted → processing → done → closed`；`§4.4.7` 简报生成与四个章节。
> 实现日期：2026-11-26。本轮补齐 P1 的两个功能项：报修（学生提交 + 管理端流转）与简报（模板成文 + 预览/确认/导出）。

## 一、报修工单

### 1. 状态机

```text
open ──接单──> accepted ──开始处理──> processing ──完成──> done ──学生评价──> closed
```

- 只允许相邻流转，跳级返回 422（例如 `open` 直接点「完成」）。
- 接单时写入 `assignee_id` 与 `accepted_at`；完成时写 `resolved_at`；评价写 `rating`、`rating_comment`。
- 每次流转通过 outbox 给学生发通知（接单/处理中/已完成），新工单通知给全部宿管与管理员。

### 2. 接口

```http
POST  /api/student/repairs            { category: socket|trip|heat|other, description(5-500字) }
GET   /api/student/repairs
POST  /api/student/repairs/{id}/rate  { rating: 1-5, comment? }

GET   /api/manager/repairs?status=
GET   /api/manager/repairs/stats
POST  /api/manager/repairs/{id}/accept
POST  /api/manager/repairs/{id}/start
POST  /api/manager/repairs/{id}/done   { note? }
```

权限：学生接口只允许 `student`；管理端允许 `manager / admin / repair`（维修工也能接单）。

### 3. 页面

- 学生端 `/m/repairs`：分类胶囊 + 描述 + 提交；下面是「我的工单」，状态标签、处理人、完成后可打 1–5 星并关闭。
- 管理端 `/admin/repairs`：待接单/处理中/已完成统计 + 全部工单列表 + 接单/开始/完成按钮。
- 入口：学生首页「我的」面板与建议卡里的「我要报修 →」；管理端顶栏「报修工单」。

## 二、值班简报

### 1. 生成方式

Java 聚合 + 模板成文（`gen_by=tmpl`），四个章节固定：安全态势 / 违规与处置 / 申诉与学习 / 建议。

统计口径（日报按当天，周报按近 7 天）：

| 指标 | 来源 |
|---|---|
| 新增告警、紧急/警告/提示、已闭环、平均响应 | `alert_log`（`created_at` 在区间内，`resolved_at` 非空算闭环） |
| 锁定次数 | `action_log` 中 `dorm_locked` |
| 申诉通过/驳回/待复核 | `appeal`（按创建时间） |
| 学习通过与加分 | `learning_record.passed=1`、`credit_ledger.reason='learning'` |
| 平均/峰值功率 | `load_record` |
| 告警最多宿舍 | `alert_log` 按宿舍聚合取前 3 |

「建议」是按数据条件生成的：告警 ≥2 次的宿舍建议上门核查、有锁定提醒现场核实、有未闭环提示班次内处理、有申诉提示 24 小时时限；都没触发时给常规建议。

### 2. 幂等与状态

- 同一 `(date, type)` 已存在时：草稿 → 覆盖正文；已确认 → 直接返回（`reused=true`），不覆盖已通报内容；已归档 → 422。
- `POST /{id}/confirm` 把草稿置 `confirmed` 并写 `pushed_at`。
- 导出 `GET /{id}/download` 返回 `text/markdown` 附件。

### 3. 接口与页面

```http
GET  /api/admin/briefings?type=&limit=
GET  /api/admin/briefings/{id}
POST /api/admin/briefings/generate   { date?: yyyy-MM-dd, type: daily|weekly }
POST /api/admin/briefings/{id}/confirm
GET  /api/admin/briefings/{id}/download
```

页面 `/admin/briefings`：右上选类型与日期生成；左侧列表（草稿/已确认）；右侧 Markdown 预览（标题、二级标题、列表、引用、加粗），支持「确认简报」与「下载 .md」。

## 三、验证

保留接口 19 项全过：

```
报修：提交 open、学生访问管理端 403、接单写 assignee、跳级完成 422、
      开始处理、完成、学生 5 星关闭、统计正确、学生收到 3 条进度通知
简报：生成日报（四章节齐全、数字与 stats 一致）、生成周报、列表 2 份、
      确认后 status=confirmed、同日重复生成 reused=true 不覆盖、
      导出 text/markdown（882 字节）、学生访问 403
```

界面（生产包 + 无头 Edge）：学生端 390×844 无横向溢出，工单含「待评价」星级；管理端 1440×960 两页均 `scrollHeight=960`。
截图：`docs/ui/screenshots-p3/repair-brief/`。

## 四、已知边界

- 报修不含图片上传（表里有 `photo_url`，前端未接附件服务），也不含维修工排班/派单算法，接单人是当前操作者。
- 简报是模板成文，不是 AI 写作；章节固定、句子偏「报表体」。接 `ansu-ai` 后替换 `render()` 即可，`gen_by` 会变 `llm`。
- 简报没有定时生成（规格里 J6 是每天 07:30），目前由管理员手动点生成。
- 统计按自然日/近 7 天，不跟随 `demo_run_id` 隔离；重置演示会清空告警/申诉等，但报修工单与已生成简报不在重置范围内。
