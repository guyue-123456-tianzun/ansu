# 无障碍与读屏交互检查

> 2026-11-29。方法：axe-core 4.14.1（WCAG A/AA）+ 浏览器可访问性树 + 键盘走查。
> 说明：这是读屏「会读到什么」的自动化等价检查；Narrator/NVDA 的真人听感仍需 5 分钟手测。

## 1. 范围

- 19 个页面：登录、学生（首页/报修/问答/通知/告警/学习）、宿管（大屏/工单/申诉/出题/分析/凭证/简报/规定/通知）、维修工、辅导员、访客；
- 宽度：移动页 390×844，管理页 1440×900；
- 检查项：axe 全部 WCAG A/AA 规则、可访问名称（按钮/链接/输入框）、焦点顺序、动态焦点、对话框焦点、快捷键。

## 2. 首轮结果（修复前）

| 规则 | 影响 | 节点 | 说明 |
|---|---|---|---|
| color-contrast | serious | 256 | `--faint #8a99ad` 在浅底上只有 2.6–2.9:1 |
| label | critical | 2 | 登录宿舍号、简报日期输入未关联 label |
| select-name | critical | 4 | 出题 3 个下拉、简报类型下拉无名称 |
| aria-required-children | critical | 1 | 学习题号容器用了 `tablist`，子元素不是 `tab` |
| scrollable-region-focusable | serious | 2 | 告警详情、规定分块的滚动区不可聚焦 |
| label-content-name-mismatch | serious | 1 | 通知按钮 aria-label 未包含可见数字 |

另有：登录单选组方向键无效、学习提交后焦点丢失、加载文案不播报。

## 3. 修复

| 问题 | 处理 |
|---|---|
| 对比度 | `--faint` → `#5a6a7f`（4.8–5.5:1），`--muted` → `#55657a`；移除筛选计数 opacity |
| 表单名称 | 登录加 `for/id`；出题三个下拉、简报类型/日期加 `aria-label` |
| 题号语义 | `tablist` 改 `group`，保留 `aria-current`；题号按钮仍有中文 aria-label |
| 滚动区 | 告警详情、规定分块加 `tabindex="0"` 与 `aria-label` |
| 通知按钮 | aria-label 改为「通知，n 条未读」，与可见数字一致 |
| 出题筛选 | `tablist/tab` 改为 `group + aria-pressed`（避免不完整的 tab 键盘契约） |
| 登录单选组 | 支持 ←/→/↑/↓/Home/End，焦点跟随选中项 |
| 学习结果 | 提交后焦点移到结果卡（`tabindex=-1`），读屏会从分数开始读 |
| 加载状态 | 学习、报修加载文案加 `role="status" aria-live="polite"` |

## 4. 复测结果

| 项 | 结果 |
|---|---|
| axe 违规 | **0 条 / 19 页** |
| 空名称按钮/链接/输入 | **0** |
| 登录方向键 | End → 访客（选中+聚焦）；Home → 学生（选中+聚焦） |
| 出题筛选 | `role=group`，aria-pressed `true/false/false`，无残留 tab |
| 对话框 | 发布确认打开后焦点在按钮上，Esc 可关闭 |
| 学习提交 | 焦点落到 `SECTION.result-card` |
| 对比度 | 全部 ≥4.5:1（普通文字） |

## 5. 仍需人工确认

- 用 Narrator 或 NVDA 实际听一遍：登录 → 报修 → 学习 → 出题确认框；
- Safari + VoiceOver（本次只测 Edge/Chromium）；
- 读屏对 `role="timer"` 的默认处理（当前 `aria-live=off`，不会每秒打断）；
- 视觉上次要文字变深了一档，需要产品确认是否接受（对比度换来的）。
