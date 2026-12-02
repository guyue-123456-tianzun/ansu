# 登录页（正式账号）

> 2026-12-02。演示角色入口已移除，改为账号密码登录。

## 1. 交互

| 项 | 行为 |
|---|---|
| 账号 | `username`，自动聚焦，支持浏览器自动填充 |
| 密码 | `current-password`，可切换显示/隐藏 |
| 提交 | 两个字段都有效才启用；提交中 spinner，防重复点击 |
| 失败 | 后端统一返回「账号或密码错误」，表单内错误条，焦点移到错误条 |
| 成功 | 按角色跳转：学生 `/m/home`、宿管 `/admin/appeals`、维修 `/repair/workbench`、辅导员 `/counselor/overview`、管理员 `/admin/dashboard` |
| 忘记密码 | 文案提示联系管理员重置，不提供自助入口 |

## 2. 初始账号

首次部署由 Flyway `V9__formal_accounts.sql` 写入初始密码哈希：

| 账号 | 角色 |
|---|---|
| `student314` / `student315` | 学生（314/315 宿舍） |
| `manager01` | 宿管 |
| `admin01` | 管理员 |
| `counselor01` | 辅导员 |
| `repair01` / `repair02` / `repair03` | 维修工 |

初始密码：`Ansu@2026`。`guest01` 已停用。部署后应尽快在数据库中替换为各自密码。

## 3. 视觉

- 整页深蓝背景，静态电子轨迹与粒子（无动画）；
- 登录卡为白色磨砂玻璃 `rgba(255,255,255,.88)` + `blur`；
- 卡内文字使用低饱和深灰蓝，避免与背景光点抢视觉；
- 移动端隐藏左侧品牌区，保留登录卡。

## 4. 验证

```
/login              有 #username / #password，无 .role-cards
错误密码             401 + 表单错误条
admin01 登录         /admin/dashboard
student314 登录      /m/home
/api/auth/demo       已删除
/api/demo/*          已删除
axe                  0 违规
```
