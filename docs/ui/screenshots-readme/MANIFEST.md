# README 截图清单（留痕）

> 本目录是 GitHub 根 `README.md`「界面预览」使用的截图。**界面更新后请重拍并同步本文件**，让后续协作者/智能体知道图片对应哪个版本。

## 版本信息

| 项 | 值 |
|---|---|
| 截图时间 | 2026-12-19 14:06–14:09（Asia/Shanghai） |
| 代码版本 | `main` 分支 `f82aa5f8797b6b6d9a6852248232dd5d191de1ee`（2026-12-19 13:55 提交） |
| 运行方式 | `main` 源码 `npm run build` 重建 `ansu-web/dist`（stamp `202612191405`），`scripts/start-ansu.ps1` 自动重建后端 jar；后端 8080 托管生产包，本机 MySQL 3306 |
| 登录账号 | 学生 `student314`（314 宿舍）、宿管 `manager01`，经 `/api/auth/login` 取 token 写入 localStorage（`ansu_token` / `ansu_user`） |
| 截图工具 | `playwright-core` + 本机 Chrome headless（`scripts/readme-screenshots.mjs`），页面无 JS 报错 |
| 数据说明 | 本地演示库数据（314 宿舍、告警 #144 为 2026-12-06 的阻性警告档记录） |
| 已知限制 | 截图时本机未安装 `ansu-ai/.venv`，AI 侧车未启动；08/09 两张为规则兜底回答路径，不是大模型生成结果 |

## 文件清单

| 文件 | 页面 / 路由 | 角色 | 视口 | 内容 | 大小 | SHA-256（前 16 位） |
|---|---|---|---|---|---|---|
| `01-login.png` | `/login` | 未登录 | 1440x900 | 登录页：学生 / 宿管双身份入口 | 1027 KB | `72e3d2030c640a82` |
| `02-student-home.png` | `/m/home` | 学生（student314 / 314 宿舍） | 1440x900 | 学生端首页（314 宿舍）：当前功率、告警卡、近 30 分钟负荷、信用分与快捷入口 | 829 KB | `7c57b41e4ea7a10d` |
| `03-student-home-mobile.png` | `/m/home` | 学生（student314 / 314 宿舍） | 390x844 | 学生端首页窄屏适配 | 260 KB | `dc1896c439740353` |
| `04-admin-dashboard.png` | `/admin/dashboard` | 宿管（manager01） | 1600x900 | 管理端「安全大屏」：楼层态势、风险构成、60 分钟负荷曲线、最近事件签名 | 526 KB | `9c2e4aeb64d6c748` |
| `05-admin-alert-detail.png` | `/admin/alerts/144` | 宿管（manager01） | 1440x900 | 管理端告警详情（#144）：功率证据曲线、事件签名、判定说明与处置入口 | 487 KB | `10f21ec128754ad1` |
| `06-student-alert-detail.png` | `/m/alerts/144` | 学生（student314 / 314 宿舍） | 1440x900 | 学生端告警详情（#144）：功率证据、事件签名、判定说明与时间线 | 725 KB | `d3341df964d2bee1` |
| `07-student-learning.png` | `/m/learning/144` | 学生（student314 / 314 宿舍） | 1440x900 | 学生端安全学习：A 卷 5 题（题干 / 选项 / 提示 / 侧栏任务详情） | 865 KB | `cbd13d6229cedf97` |
| `08-student-qa.png` | `/m/qa` | 学生（student314 / 314 宿舍） | 1440x900 | 学生端「问规定」：提问「热得快算违规电器吗？」的条款回答与依据卡片（规则兜底路径） | 981 KB | `dc34d6b0316e28e1` |
| `09-assistant.png` | `/m/home` | 学生（student314 / 314 宿舍） | 1440x900 | 全站智能助手「小安」展开态：依据条款回答（规则兜底路径） | 827 KB | `d86e1830dda55643` |
| `10-admin-appeals.png` | `/admin/appeals` | 宿管（manager01） | 1440x900 | 管理端申诉工作台 | 462 KB | `52f1a1beb3968706` |
| `11-admin-regulations.png` | `/admin/regulations` | 宿管（manager01） | 1440x900 | 管理端规定库：文档列表、条款检索、分块详情 | 500 KB | `cc28d211d00e88ad` |
| `12-admin-quiz.png` | `/admin/quizzes` | 宿管（manager01） | 1440x900 | 管理端出题工作台 | 406 KB | `b1c407412061edbf` |
| `13-admin-analytics.png` | `/admin/analytics` | 宿管（manager01） | 1440x900 | 管理端数据分析 | 436 KB | `830fc6fa9ccad9d6` |
| `14-admin-briefings.png` | `/admin/briefings` | 宿管（manager01） | 1440x900 | 管理端简报中心 | 467 KB | `a370d78adadf2225` |

## 如何重拍

1. 启动 `main` 服务（`scripts/start-ansu.ps1 -NoBrowser`，确保 8080 返回 200）；
2. 在临时目录安装驱动（不写入项目依赖）：`npm install playwright-core --registry=https://registry.npmmirror.com`；
3. 在仓库根目录执行：`node scripts/readme-screenshots.mjs <playwright-core 所在 node_modules 路径>`（默认输出本目录，可用 `SHOTS=04,08` 只重拍部分）；
4. 检查图片后，更新本文件顶部的「截图时间 / 代码版本」与文件清单中的大小、哈希，并同步 README 引用。

