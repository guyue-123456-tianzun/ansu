# 文档

## 项目级状态与方案（2026-12-18 新增，先读）

> **工作约定**：所有 agent 开始工作前先读 [项目进度与变更记录.md](项目进度与变更记录.md)；**每次修改项目文件后，必须同步更新该文档**（记录最新进度、已完成事项、关键决定、待办事项与相关文件变更）。**zip 仅在用户明确要求时处理**（`AnSu-安宿.zip`、`安宿智电.zip` 均为旧快照）；当前产品阶段为**软件演示版**（模拟遥测 + 模拟分闸，不接真实继电器与强电），对外表述须区分“已实现 / 原型验证 / 规划方案”。

- [项目进度与变更记录.md](项目进度与变更记录.md)：最新进度、已完成事项、关键决定、待办事项、文件变更清单
- [算法外置与边缘网关升级方案.md](算法外置与边缘网关升级方案.md)：算法外置 + 边缘网关低成本升级方案、现行识别口径、成本对比、风险与待办（硬件待验证）
- [安宿AnSu项目介绍.docx](安宿AnSu项目介绍.docx)：面向非专业读者的项目介绍（Word，2026-12-18 更新版，8 章）

## 交付文档（v2.0，与当前代码对齐）

- [项目设计文档.md](项目设计文档.md)：背景、范围、架构、模块、流程、数据模型、接口概要、非功能需求、风险
- [项目开发文档.md](项目开发文档.md)：环境、代码结构、模块开发、关键实现、接口调用、表结构、部署、测试、维护

## 过程与专项文档

- [design/README.md](design/README.md)：设计文档索引
- [design/05-全量版范围与RAG学习方案.md](design/05-全量版范围与RAG学习方案.md)：全量版总方案
- [design/06-RAG学习模块详细设计.md](design/06-RAG学习模块详细设计.md)：RAG 专项
- [design/02-补充规格-数据模型与接口契约.md](design/02-补充规格-数据模型与接口契约.md)：核心表/接口契约
- [design/04-原文对账与修订记录.md](design/04-原文对账与修订记录.md)：原文冲突与裁决

- [ui/README.md](ui/README.md)：前端视觉优化 R0 审计、基线截图与待确认项

- [s4-lock.md](s4-lock.md)：S4-1 第 3 次违规锁定 / 管理员解锁（规则、接口、验证）
- [s4-notify.md](s4-notify.md)：S4-2 通知列表与已读（接口、前端行为、验证）
- [s4-recovery.md](s4-recovery.md)：S4-3 30 秒恢复倒计时与状态提示
- [s4-learning.md](s4-learning.md)：S4-4 学习 A/B 卷与月度加分上限
- [p3-rag-upload.md](p3-rag-upload.md)：P3-1 规定上传 / 解析分块 / 关键词检索
- [p3-rag-quiz.md](p3-rag-quiz.md)：P3-2 规则出题 / 人工审核 / 发布卷替换内置题库
- [notify-outbox.md](notify-outbox.md)：通知 outbox 派发与重试、游标分页
- [repair-brief.md](repair-brief.md)：报修工单状态机与值班简报生成/确认/导出
- [repair-photo.md](repair-photo.md)：报修图片上传（StorageService + 本地存储）
- [auto-dispatch.md](auto-dispatch.md)：报修自动派单（类别技能 + 在手单量负载）
- [role-workbenches.md](role-workbenches.md)：维修工工作台、辅导员工作台
- [provenance.md](provenance.md)：数据凭证面板（规则版本、模型、分块、迁移）
- [learning-ux.md](learning-ux.md)：学习页交互优化（题号导航、草稿、超时、无障碍）
- [quiz-workbench.md](quiz-workbench.md)：出题工作台（筛选、批量审核、发布守卫）
- [login-page.md](login-page.md)：登录页（角色说明、校验、状态与移动端）
- [regression-report.md](regression-report.md)：全站回归（22 路由 / 22 接口 / 9 步主链路）
- [a11y-report.md](a11y-report.md)：无障碍与读屏交互（axe 19 页 / 键盘 / 焦点）
- [ai-quiz.md](ai-quiz.md)：ansu-ai 出题接入（LLM 优先、规则回退）
- [ai-explain.md](ai-explain.md)：/ai/explain 三段式解释（护栏 + 缓存 + 模板兜底）
- [ai-briefing.md](ai-briefing.md)：/ai/briefing 简报成文（护栏 + 模板兜底）
- [ai-qa.md](ai-qa.md)：/ai/qa 规定问答（检索 + 引用护栏 + qa_log）
- [vector-retrieval.md](vector-retrieval.md)：本地向量模型与混合检索（bge-small-zh）
- [analytics.md](analytics.md)：数据分析页（问答命中率/耗时、运营指标）
- [retrieval-rewrite-rerank.md](retrieval-rewrite-rerank.md)：查询改写（已启用）与 cross-encoder 重排（默认关）
- [schedule-quiz-quality.md](schedule-quiz-quality.md)：简报定时生成、出题去重/配比/答案分布
- [ui/screenshots-s4/](ui/screenshots-s4/)：锁定态、解锁弹窗、通知页与恢复倒计时截图
