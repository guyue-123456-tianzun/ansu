# P3-2 · 规定出题、人工审核与发布

> 规格来源：`06-RAG学习模块详细设计` §7「生成流程 / 自动校验 / A/B 两卷 / 人工审核后发布」。
> 实现日期：2026-11-25。本轮用**规则模板**代替 LLM（`ansu-ai` 尚未接入），数据模型与审核流程按最终形态落地，后续换模型只改生成器。

## 1. 流程

```text
规定分块（P3-1）
   ↓ 选课程类型 + 题量
规则出题：数值填空 / 禁止行为 / 条款定位 三类模板混排
   ↓ 自动校验（硬失败丢弃，疑点打标）
A 卷 5 题 + B 卷 5 题（draft）
   ↓ 逐题人工审核（通过 / 驳回 / 编辑后重审）
发布（要求整卷全部通过；同课程同卷别的旧版自动退役）
   ↓
学习模块优先使用发布卷；某卷别没发布则回退内置题库
```

## 2. 出题规则

| 模板 | 取材 | 题干 | 干扰项 |
|---|---|---|---|
| 数值填空 | 含「秒/分钟/小时/W/mA/℃/分/次」的条款 | 把数值挖成 `____`，标注所属条号 | 同单位其它数值 + 简单倍数 |
| 禁止行为 | 含「禁止/不得/严禁」的条款 | 「下列哪项行为被明确禁止？」 | 条文里的「应做事项」 |
| 条款定位 | 任意有条号的块 | 引用开头 24 字，问出自哪一条 | 同文档其它条号 |

- 三类题**轮流出**，避免整卷都是同一种问法。
- 组装时按题号轮换选项位置（rotation 0–3），保证正确答案分布均匀。
- 每题都带 `source_quote`（原文子串）和 `source_chunk_ids`，审核时能直接对照条款。

## 3. 自动校验（对齐规格 §7.4 的可落地子集）

| 校验 | 处理 |
|---|---|
| 4 个选项、去重、非空 | 硬失败，丢弃 |
| 正确答案下标 0–3 | 硬失败，丢弃 |
| 无「以上都对 / 以上都不对」 | 硬失败，丢弃 |
| `source_quote` 归一化后是 chunk 子串 | 硬失败，丢弃 |
| 题干含「保证/绝对/必然/一定会」 | 打标「疑：绝对化表述」，待人工 |
| 正确项明显短于其它选项 | 打标「疑：正确项明显偏短」，待人工 |

> 自动校验通过 ≠ 可发布；`validation_status=passed` 只表示「自动检查无问题」，仍必须人工点通过变 `approved`。

## 4. 接口

```http
POST  /api/admin/quizzes/generate            { courseType, count, documentId? }  # 一次生成 A+B
GET   /api/admin/quizzes?status=draft
GET   /api/admin/quizzes/{id}
PATCH /api/admin/quizzes/questions/{id}      { stem, options[4], answerIndex, explanation }
POST  /api/admin/quizzes/questions/{id}/review { action: approved|rejected, note }
POST  /api/admin/quizzes/{id}/publish
POST  /api/admin/quizzes/{id}/retire
```

- 编辑题目会把状态重置为 `pending`，必须重新审核。
- 发布前置：题目 ≥5 且全部 `approved`；不满足返回 422 并说明还差几道。
- 发布时同 `course_type + variant` 的旧发布卷自动转 `retired`。

## 5. 学习模块接入

`LearningService.paperFor()`：

1. 先查 `quiz_paper`（`status=published` 且该卷别 5 题全部 `approved`）→ 用发布卷，`paper_source=rag`；
2. 没有则用内置题库，`paper_source=builtin`。

所以 A 卷发布、B 卷还是草稿时，第 1 次测验用规定库题目，重试仍然用内置 B 卷——不会因为半套试卷卡住学生。

## 6. 验证

单元测试 4 条（`QuestionGeneratorTest`）：候选可校验、轮换后正确答案文本不变、拒绝「以上都对」与重复选项、拒绝原文里不存在的引用。

端到端 14 项全过：

```
生成 A/B 两卷（各 5 题）        A/B 题目不重复，答案分布 0/1/2/3 都用到
每题都有原文引用                5/5
未审完不能发布                  422「还有 5 道题未通过审核」
A 卷发布成功                    学习任务 paper_source=rag、variant=A
按发布卷答案提交                score=100，解析里带「依据：第五条 …」
B 卷未发布 → 回退内置            paper_source=builtin、variant=B
退役 A 卷 → 回退内置             paper_source=builtin
```

界面（1440×960）：`docs/ui/screenshots-p3/quizzes/01-generated.png`（生成后）、`02-reviewed.png`（5/5 通过）、`03-published.png`（已发布，按钮变退役）；`scrollHeight=960`，无横向溢出。

## 7. 已知边界

- 规则模板不是大模型：问法集中、语义同义改写能力弱，适合先跑通闭环；接 `ansu-ai` 后替换 `QuestionGenerator` 即可。
- 未做难度配比、题干相似度去重（规格 §7.4 的 embedding 部分），同一次生成里靠「同原文只出一题」兜底。
- 「禁止行为」的干扰项来自其它条款的应做事项，个别读起来略生硬，需要审核时改。
- 出题只读**全部 ready 文档**，没有按课程类型过滤文档（文档暂未打课程标签）。
- 发布卷只影响学习模块，尚未回写到 RAG 问答的 prompt 引用。
