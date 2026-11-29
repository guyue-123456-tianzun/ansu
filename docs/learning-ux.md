# 学习页交互与无障碍优化

> 2026-11-28。目标：功能优先，视觉跟随；不改公共 API（后端零改动）。

## 1. 可量化目标

| 维度 | 目标 | 验收方式 |
|---|---|---|
| 间距 | 新增元素遵循 8px 网格（4/8/12/16/24） | 抽查 CSS：题号 gap 8、卡片 padding 16、按钮间距 10 |
| 字号 | 沿用现有 11/12/13/15/18，不新增字号 | CSS 审查 |
| 触控 | 题号按钮 44×44、选项最小高度 52px | Playwright `boundingBox()` |
| 焦点 | 键盘焦点 2px 实线 accent，offset 2px | Tab 后读 `outlineWidth=2px / solid` |
| 动效 | 选项 180ms、结果卡 240ms；`prefers-reduced-motion` 关闭 | 读 CSS transition/animation |
| 状态 | 默认 / hover / active / focus-visible / selected / disabled / loading | 逐项脚本或截图 |
| 断点 | 390 / 768 / 1280 无横向溢出；桌面最大宽 860 | `scrollWidth ≤ innerWidth` |
| 计时 | >120s 常规、≤120s 警示、≤60s 危险；0 自动交卷 | 快进时钟读 class |

## 2. 功能点

| # | 功能 | 预期行为 | 边界 | 优先级 | 验收 |
|---|---|---|---|---|---|
| 1 | 题号导航 | 5 个 44px 按钮，点击跳题；已答/当前/未答三态；`aria-current="step"` | 提交中禁止跳转 | P0 | 点第 3 个 → 题干变化、aria-current=step |
| 2 | 上一题 | 底部「上一题」，首题禁用 | 不影响已选答案 | P0 | 第 1 题按钮 disabled=true |
| 3 | 草稿恢复 | 答案与当前题存 localStorage，刷新后恢复 | 2 小时过期；A/B 卷或次数不匹配不恢复；JSON 损坏则清除 | P0 | 选 B 题→刷新→B 仍选中、题号不变 |
| 4 | 超时自动提交 | 倒计时归零自动提交一次，未答按 -1 计 | 已出结果/提交中不重复；0 答案也提交（0 分） | P0 | 时钟快进 601s → 结果页出现、complete 200 |
| 5 | 提交失败保留 | 失败提示，答案与题号不丢，可重试 | 网络错误/5xx | P0 | 拦截 complete 返 500 → 仍在答题页、选项保留 |
| 6 | 键盘操作 | 1–4 选项，←/→ 切题，Enter 下一步/提交 | 输入框、对话框内不拦截；焦点在选项上 Enter 只选中 | P1 | 按 2 选中 B；←→ 题号变化 |
| 7 | 无障碍语义 | `radiogroup` + `radio` + `aria-checked`；题号带中文 aria-label | 提交中 `disabled` | P1 | 读 aria-checked/aria-label |
| 8 | 结果筛选 | 「全部 / 只看错题 n」，无错题时禁用 | review 少于 2 条不显示 | P1 | 全错时两项均为 5，选后仍 5 |
| 9 | 退出确认 | 有作答时点关闭弹确认；草稿已保存 | 未作答直接返回 | P1 | 作答后点 × → dialog 出现 |
| 10 | 计时警示 | warn/danger 颜色与脉冲 | 减动效时关闭脉冲 | P2 | 剩余 109s 时 class 含 warn |
| 11 | 离开提醒 | 有作答时浏览器 beforeunload 提示 | 结果页不提示 | P2 | 刷新弹原生确认 |

## 3. 实测（Playwright 1.65，Edge headless）

```
题号数量        5
点击第 3 题     题干变化，aria-current=step
键盘 2          选项 B aria-checked=true
刷新后          Q3 + B 仍保留（草稿生效）
首题「上一题」  disabled=true
焦点环          .opt outline 2px solid
时钟 601s       complete 200（score 0），结果页出现
错题筛选        全部 5 / 只看错题 5
提交失败        complete 500 后仍在答题页，选项保留
768 宽度        无横向溢出；退出确认弹窗正常
```

截图：`docs/ui/screenshots-p3/learning/01-question.png`、`02-result.png`、`03-desktop.png`。

## 4. 实现要点

- 草稿 key：`ansu_learning_draft_<alertId>`，存 `answers/current/variant/attempt/savedAt`；
- 超时提交走 `submit(true)`，跳过「至少答一题」的 UI 守卫，后端仍校验 5 个答案；
- 键盘监听挂在 window，对话框打开时直接返回，避免和 Element Plus 冲突；
- 选项 `<button role="radio">` 自带键盘可达性，方向键由页面统一处理；
- 结果筛选只过滤渲染列表，不改 `result.review` 原始数据。

## 6. 知识点统计（结果页）

### 6.1 数据

`POST /api/student/learning/complete` 新增（兼容性追加，不改旧字段）：

```json
"topics": [
  { "topic": "判定依据", "total": 2, "correct": 0, "rate": 0.0, "level": "weak" },
  { "topic": "处置与激励", "total": 2, "correct": 1, "rate": 50.0, "level": "weak" },
  { "topic": "识别特征", "total": 1, "correct": 1, "rate": 100.0, "level": "mastered" }
]
```

- 每题 `review[].topic` 同时返回，用于题卡标签；
- 知识点按题组聚合（1–2 题/组），`total` 之和等于 5；
- `level`：≥80 `mastered`、≥60 `improving`、其余 `weak`；按 `rate` 升序，薄弱在前。

映射表在 `LearningService.TOPICS`，按 `课程:卷` 维护 5 道题的知识点，共 6 套。

### 6.2 展示

结果页在分数卡下方新增「知识点掌握」：

- 三行进度条，绿（已掌握）/ 黄（提升中）/ 红（薄弱）；
- 右侧显示 `正确/总数 · 百分比`，薄弱项附「薄弱」标签；
- 顶部 `n/m 已掌握`；底部「建议重点复习：…」列出 `weak` 知识点；
- 每题回顾卡片增加知识点 chip。

### 6.3 验收（Playwright）

```
行数            3（total 1/2/2，合计 5）
薄弱标签        2 个（0% 与 50%）
掌握计数        1/3 已掌握
复习提示        建议重点复习：判定依据、处置与激励
progressbar     aria-valuenow = 0 / 50 / 100
题目标签        5 个 .rv-topic
390 / 768       无横向溢出；无 pageerror
```

截图：`docs/ui/screenshots-p3/learning/04-topics.png`、`05-topics-768.png`。

## 7. 两次测验对比

### 7.1 数据

- `V7__learning_topics.sql` 给 `learning_record` 加 `topics_json`，提交时保存本次知识点快照；
- 第 2 次测验的 `complete` 额外返回：

```json
"previous": {
  "attempt_no": 1,
  "score": 40,
  "delta_score": 20,
  "topics": [ ... 上次的 topics ... ],
  "comparison": [
    { "topic": "处置与申诉", "before": 50.0, "now": 0.0, "delta": -50.0 },
    { "topic": "识别特征", "before": 100.0, "now": 100.0, "delta": 0.0 },
    { "topic": "判定依据", "before": 0.0, "now": 100.0, "delta": 100.0 }
  ]
}
```

- 知识点按课程固定 3 个维度（如 RES：识别特征 / 判定依据 / 处置与申诉），
  A/B 卷与内置/发布卷都用同一套维度，保证可比；
- 旧记录没有 `topics_json` 时只返回分数对比，`comparison` 为空并给提示。

### 7.2 展示

结果页在「知识点掌握」下方新增「和上次相比」：

- 右上角分数差：绿 `+20 分` / 红 `-` / 灰 `0 分`；
- 副标题「第 1 次 40 分 → 本次 60 分」；
- 每个知识点一行：`50% → 0%`，右侧 `-50pp` / `0pp` / `+100pp`，颜色随正负；
- 无快照时显示「上次测验没有保存知识点快照，只能对比总分」。

### 7.3 验收（Playwright）

```
第 1 次结果     无对比卡（previous=null）
第 2 次结果     +20 分；第 1 次 40 分 → 本次 60 分
对比行          3 行：处置与申诉 -50pp、识别特征 0pp、判定依据 +100pp
颜色            + 绿 / - 红 / 0 灰
390 / 768       无横向溢出，无 pageerror
```

截图：`docs/ui/screenshots-p3/learning/06-compare.png`、`07-compare-768.png`。

## 5. 已知边界

- 草稿只在本机浏览器，换设备不同步；后端没有草稿表。
- 自动提交以浏览器计时为准，页面被系统冻结时可能延迟。
- 没有逐题耗时统计；趋势只对比相邻两次，且旧记录缺快照时只有分数差。
- 知识点维度是固定映射，不随 AI 生成题目的 topic 变化；发布卷题目大改时需同步检查维度是否仍贴切。
- 未引入新依赖，未改后端接口与数据库结构。
