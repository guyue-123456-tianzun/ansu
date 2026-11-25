# S4-4 · 学习 A/B 卷与月度加分上限

> 规格来源：`06-RAG学习模块详细设计` §「A/B 两卷、同一蓝图」「不及格换 B 卷重试」；`02-补充规格 §3.4` 信用分「完成学习 +3，每课每自然月一次，每月最多 +6」。
> 实现日期：2026-11-25。

## 1. 规则

| 场景 | 行为 |
|---|---|
| 第 1 次测验 | 出 **A 卷**（5 题） |
| 不及格（< 80） | 返回逐题解析，可点「用 B 卷再试一次」 |
| 第 2 次测验 | 出 **B 卷**（同蓝图、不同题目） |
| B 卷仍不及格 | 转宿管复核，不再提供第 3 次 |
| 通过 | 首次违规恢复用电；按月度规则加分 |
| 加分 | 每门课每自然月 +3，每月上限 6；同课同月重复通过不再加分 |
| 记录 | `learning_record.paper_variant` 存 A/B，可追溯每次用的哪套卷 |

题目分布也做了均衡：A/B 卷正确答案不再全挤在 A，覆盖 0–3 四个位置。

## 2. 接口变化

`GET /api/student/learning/task?alert_id=`

```json
{
  "course_id": "L-RES-01",
  "attempt_no": 1,
  "paper_variant": "A",
  "credit_delta": 3,
  "month_credit": { "awarded": 0, "cap": 6, "remaining": 6 },
  "questions": [ { "no": 1, "type": "single", "stem": "…", "options": ["…"] } ]
}
```

`POST /api/student/learning/complete` 返回新增：

```json
{
  "score": 0, "passed": false, "attempt_no": 1, "paper_variant": "A",
  "next_action": "retry",
  "review": [
    { "no": 1, "stem": "…", "chosen": 3, "correct": 0,
      "chosen_text": "台灯", "correct_text": "热得快", "is_correct": false,
      "explanation": "热得快是纯阻性发热元件…", "citation": "为什么" }
  ],
  "month_credit": { "awarded": 3, "cap": 6, "remaining": 3 }
}
```

## 3. 前端

- 题卡加「A 卷 / B 卷」标签；页脚显示「本月已加 X/6」。
- 结果页从一行分数升级为**逐题解析**：题号、正确/错误、正确答案、你的选择、解释、依据（对应学习材料的段落标题）。
- 误导性的 toast 去掉了（结果卡本身已经说清楚了）。
- 未通过按钮文案改为「用 B 卷再试一次」。

## 4. 代码

| 文件 | 改动 |
|---|---|
| `learning/LearningService.java` | `Course` 增加 `paperA/paperB`；`Question` 增加 `explanation/citation`；`task` 按 attempt 选卷并返回 `month_credit`；`complete` 按卷判分、写 `paper_variant`、返回 `review`；新增 `monthCredit()` |
| `views/student/LearningView.vue` | 卷别标签、逐题解析、月度进度、按钮文案 |
| 题库 | 3 门课 × A/B 各 5 题，共 30 题，答案位置打散 |

## 5. 验证

接口 12 项全过：

```
PASS 首次任务为 A 卷            variant=A attempt=1
PASS 返回本月加分进度            0/6
PASS A 卷全错 0 分
PASS 返回逐题解析                5 条，含正确答案与解释
PASS 错题可重试                  next=retry
PASS 重试切到 B 卷               variant=B attempt=2
PASS A/B 题目不重复              5 + 5 无重叠
PASS B 卷通过 100 分
PASS 首次通过 +3                 credit 92→95
PASS 本月进度更新为 3/6
PASS 学习记录留存变体            B:100 A:0
PASS 同课同月不重复加分            delta=0，仍 3/6
```

月度上限（把另一门课补到 3 分后额度用满）：

```
任务里 month_credit = { awarded: 6, cap: 6, remaining: 0 }
额度用满后再通过    delta=0，不再加分
```

界面（390×844，生产包）：

- `docs/ui/screenshots-s4/learning-ab/01-a-paper.png`：A 卷 + 本月 0/6
- `02-a-failed-review.png`：0 分 + 5 条错题解析（正确/你的选择/解释/依据）
- `03-b-paper.png`：重试后 B 卷、题目已换
- 指标：`ui-metrics.json`（无横向溢出，控制台仅 favicon 404）

## 6. 已知边界

- 题库仍是代码内置（3 门课 × 2 卷）；`quiz_paper/quiz_question` 表留给 P3 RAG 出题，届时改为读库。
- 月度加分按「宿舍」累计（与信用分同口径），不是按学生个人。
- B 卷不及格直接转复核，没有再给第三次机会（规格如此）。
