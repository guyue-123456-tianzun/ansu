# 安宿 · 前端视觉设计稿 v1

> 基于 `docs/ui-system-prompt.md` 的 token 与页面清单重做的一版高保真设计稿。
> 只做视觉表达，不改业务语义、状态机、接口与权限；所有数值为演示数据。
> 本目录是独立设计稿，**未改动 `ansu-web/src`**。

## 页面清单

| # | 页面 | 尺寸 | 文件 |
|---|---|---|---|
| 00 | 设计总览板 | 1600 × 1160 | `png/00-overview.png` |
| 01 | 登录 / 演示身份 | 1440 × 900 | `png/01-login.png` |
| 02 | 管理安全大屏 | 1440 × 960 | `png/02-admin-dashboard.png` |
| 03 | 学生宿舍卡 | 390 × 844 | `png/03-student-home.png` |
| 04 | 告警证据页 | 390 × 844 | `png/04-alert-detail.png` |
| 05 | 申诉工作台 | 1440 × 960 | `png/05-appeals.png` |
| 06 | 安全学习 | 390 × 844 | `png/06-learning.png` |
| 07 | 通知列表 | 390 × 844 | `png/07-notifications.png` |

对应可编辑源文件为同名的 `00-overview.html` – `07-notifications.html`，共享 `mock.css`。

## 设计取向

- **清晰、克制、可信**：信息优先，状态同时用「颜色 + 文字 + 图标」表达。
- **品牌升级**：深海军蓝 `#0b2545` + 主操作蓝 `#1d4ed8`，登录页改为品牌叙事 + 表单双栏。
- **大屏**：6 个 KPI（含锁定）、三栏布局、阈值线标注、分闸/触发节点、闭环链路条、告警流统计。
- **学生端**：深色功率 Hero + 恢复倒计时；证据页用「发生了什么 / 为什么判定 / 现在可以做什么」三段式。
- **申诉**：左侧队列 + 右侧详情复核，通过后回滚信用。
- **通知**：未读圆点、类型图标、相对时间、点击跳证据。

## 重新渲染

```bash
cd docs/ui/mockups
EDGE="/c/Program Files (x86)/Microsoft/Edge/Application/msedge.exe"
"$EDGE" --headless=new --disable-gpu --hide-scrollbars \
  --force-device-scale-factor=1 --window-size=1440,900 \
  --screenshot="$(pwd -W)/png/01-login.png" \
  "file:///$(pwd -W)/01-login.html"
```

移动端把 `--window-size` 改为 `390,844`，总览板为 `1600,1160`。

## 后续

- 若确认方向，可按页面逐步落到 Vue：先 token / 全局壳，再 P0（登录、大屏、宿舍卡、证据页），最后 P1（申诉、学习）。
- 落地时保持 `docs/ui-system-prompt.md` 的约束：每轮一个页面、可回滚、`npm run build` 通过。

## 2026-12 新 UI 方案

- `ansu-command-center.html`：可交互设计稿，支持「指挥中心 / 工作台」两种模式切换。
- `ansu-command-center.png`：深色指挥中心截图。
- `ansu-workbench.png`：浅色工作台截图。
- 结构：左侧分组导航 + 顶部状态 + 今日待办/告警流 + 楼层剖面/趋势 + 风险构成/楼层排行/签名 + 底部指标。
