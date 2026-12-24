<div align="center">

# 安宿 AnSu · 高校宿舍用电安全共治平台

**从"识别一次违规"到"完成一次安全教育"的完整闭环。**

![Java](https://img.shields.io/badge/Java-17-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3.5-6DB33F)
![Vue](https://img.shields.io/badge/Vue-3.5-42b883)
![MySQL](https://img.shields.io/badge/MySQL-8.0-4479A1)
![Flyway](https://img.shields.io/badge/Flyway-V1--V16-CC0200)
![Python](https://img.shields.io/badge/Python-3.12%20(optional)-3776AB)
![Stage](https://img.shields.io/badge/stage-demo%20%C2%B7%20simulated-blue)

[项目介绍 Word](docs/安宿AnSu项目介绍.docx) · [设计文档](docs/项目设计文档.md) · [开发文档](docs/项目开发文档.md) · [算法外置与边缘网关方案](docs/算法外置与边缘网关升级方案.md) · [进度与变更记录](docs/项目进度与变更记录.md)

</div>

---

## 📑 目录

- [这是什么](#-这是什么)
- [界面预览](#-界面预览)
- [核心功能](#-核心功能)
- [系统架构](#-系统架构)
- [快速开始](#-快速开始)
- [项目结构](#-项目结构)
- [文档导航](#-文档导航)
- [测试与验证](#-测试与验证)
- [路线图](#-路线图)
- [边界声明](#-边界声明)
- [团队与致谢](#-团队与致谢)
- [许可](#-许可)

---

## 📖 这是什么

安宿（AnSu）是面向高校学生社区的**宿舍用电安全共治平台**。针对高校宿舍**违规电器识别难、总功率误报多、处置缺少证据链**的难题，项目提出"**智能电表软件化**"思路：把恶性负载识别与处置逻辑从电表固件解耦、上移到软件层，在不更换电表、不触碰强电的前提下构建用电安全治理闭环。

- **多维特征联合判别**——利用用电功率、功率因数、负荷跃迁与持续时间等数据特征联合判定，识别阻性违规电器，并区分"多台正常设备叠加"与"违规用电"；每条告警固化 8 点功率证据与判定依据。
- **AI 辅助**——校规问答、学习出题与值班简报由 AI 侧车生成，但**护栏校验数字来源**，对不上就回退模板，且**不参与任何判定**。
- **证据链与闭环**——以触发记录、特征签名与时间线呈现证据，支撑预警、申诉、学习与宿管复核：提醒 → 解释 → 处置 → 申诉 → 学习 → 恢复 → 复盘，全流程在线留痕；信用分、分层处置、24 小时内第 3 次违规锁定，一整套规则都在 `thresholds.yaml` 里版本化管理。
- **能外置**——识别规则与阈值全部在软件侧，为"算法外置、边缘网关低成本升级老旧限电表"留好了接口（见 [延伸方案](docs/算法外置与边缘网关升级方案.md)，当前为方案阶段，未接真实硬件）。

> **当前阶段：软件演示版。** 遥测数据为模拟源（20 间宿舍），"分闸"为软件状态模拟，不控制真实继电器、不触碰强电。真实电表接入与边缘网关属于规划/方案，详见文末 [边界声明](#-边界声明)。

---

## 🖼️ 界面预览

> 截图由 `main`（`f82aa5f`，2026-12-19）实际运行后自动截取；版本留痕与校验值见 [`docs/ui/screenshots-readme/MANIFEST.md`](docs/ui/screenshots-readme/MANIFEST.md)。

| 管理端 · 安全大屏 | 学生端 · 宿舍首页 |
|---|---|
| ![安全大屏](docs/ui/screenshots-readme/04-admin-dashboard.png) | ![学生首页](docs/ui/screenshots-readme/02-student-home.png) |
| **管理端 · 告警详情（功率证据 + 事件签名）** | **学生端 · 告警详情** |
| ![管理端告警详情](docs/ui/screenshots-readme/05-admin-alert-detail.png) | ![学生端告警详情](docs/ui/screenshots-readme/06-student-alert-detail.png) |
| **学生端 · 规定问答** | **全站智能助手「小安」** |
| ![规定问答](docs/ui/screenshots-readme/08-student-qa.png) | ![智能助手](docs/ui/screenshots-readme/09-assistant.png) |
| **学生端 · 安全学习** | **管理端 · 规定库** |
| ![安全学习](docs/ui/screenshots-readme/07-student-learning.png) | ![规定库](docs/ui/screenshots-readme/11-admin-regulations.png) |
| **登录入口** | **学生端 · 窄屏适配** |
| ![登录页](docs/ui/screenshots-readme/01-login.png) | ![窄屏首页](docs/ui/screenshots-readme/03-student-home-mobile.png) |

同一目录下还有申诉工作台（`10-admin-appeals.png`）、出题工作台（`12-admin-quiz.png`）、数据分析（`13-admin-analytics.png`）、简报中心（`14-admin-briefings.png`）；更早阶段的截图与设计稿见 [`docs/ui/`](docs/ui/)。

---

## ✨ 核心功能

### 1. 负荷事件识别（项目的心脏）

不依赖硬件厂商的"恶性负载算法"，在软件侧用三个电表就能读到的标量做联合判定：

| 特征 | 默认判据 | 含义 |
|---|---|---|
| 新增负荷 ΔP | ≥ 300 W | 只认"最近约 5 秒的阶跃"，正常电器陆续开启不会累加误判 |
| 功率因数 PF | ≥ 0.95 | 电阻性负载的典型特征 |
| 持续时间 | ≥ 3 s | 瞬时毛刺不触发 |
| 同签名累计 | 10 秒内同签名 ΔP 之和 + 本次 ≥ 800 W | 小功率违规电器多次/多台叠加也能识别 |

- **只认 `resistive_like`**（PF ≥ 0.985）转阻性告警；`pc_like`（0.90–0.985）与 `motor_like`（< 0.90）只记事件签名，不误伤电脑和吹风机。
- **电机类疑似（待复核，2026.12.3 起）**：`PF < 0.90` 的电机/感性类负荷按「稳态功率 + 持续时长」判疑似——稳态 ≥ 600 W 且 ≥ 15 s 且功率平稳（波动 ≤ 10%）→ 疑似大功率电机类（如吹风机）；稳态 ≥ 300 W 且 ≥ 60 s → 疑似长时电机类（如洗衣机）。只生成 `motor` 告警（`tier=notice`、**待复核**），**不自动分闸、不扣分**；它不是「吹风机/洗衣机识别」，破壁机、吸尘器等也可能命中，需宿管人工复核。
- **总功率兜底优先**：夜间（23:00–06:00）≥ 2500 W、洗漱（19:00–23:00）≥ 3000 W、其余 ≥ 2800 W 时先走 `overload` 过载通知，不按违规分闸（按 2.5mm² + C16 普通插座回路连续容量估算，空调专线不计入）。
- 所有阈值集中在 [`thresholds.yaml`](ansu-server/src/main/resources/thresholds.yaml)（当前 `version: 2026.12.3`），改规则不用改代码。

### 2. 分层处置与信用分

| 档位 | 触发 | 处置 | 恢复 |
|---|---|---|---|
| 警告 `warning` | 阻性特征成立，功率在处置线（白天 500 W / 夜间 400 W）到 800 W 之间 | 扣 5 分、告警、**不断电** | 通过安全学习后消除 |
| 严重 `severe` | 阻性特征成立，ΔP ≥ 800 W | **立即模拟分闸**、扣 30 分、通知学生与管理员 | 学习通过或申诉通过才恢复 |
| 低信用整改 `minor` | 警告扣分后信用分 < 60 | 立即分闸、进入整改 | 学习或申诉恢复 |
| 电机类疑似 `motor`（待复核） | PF < 0.90 且稳态 ≥ 600 W 持续 ≥ 15 s（功率平稳），或稳态 ≥ 300 W 持续 ≥ 60 s | 只告警**待复核**，**不分闸、不扣分** | 宿管/管理员人工复核后标记已处置或按校规处理 |

- 信用分 0–100：基础 100，违规扣分、安全学习通过可加分（每门课每自然月 +3、每月上限 6），申诉通过回滚扣分。
- 24 小时内第 3 次违规 → `locked` 锁定 3 小时，期间不建新告警、不扣分，到期自动解锁；管理员可带理由手动解锁（写 `action_log`）。

> 细则见 [docs/tiered-policy.md](docs/tiered-policy.md)、[docs/s4-lock.md](docs/s4-lock.md)。

### 3. 证据链、申诉与安全学习

- 每条告警固化 **8 点功率曲线快照 + 判定依据 + 事件签名**，学生端可以逐条核对。
- 学生可**撤除负载**、**提交申诉**（宿管/管理员在申诉工作台审核，通过则回滚扣分并恢复），或**完成安全学习**（3 段材料 + 5 道题）。
- 学习不及格出 **B 卷重试**，通过后逐题解析；每门课每自然月 +3 分、每月上限 6 分。
- **30 秒恢复倒计时**：撤除后等满恢复窗口，按低功率条件自动回到 `normal`。

### 4. 大模型只做"解释、问答、出题、简报"

AI 侧车（`ansu-ai`）是**可选组件**，不启动/无密钥时自动降级为规则与模板，**不参与任何判定**：

| 能力 | 说明 | 降级 |
|---|---|---|
| 规定问答 | 条款检索（0.65 向量 + 0.35 关键词混合）+ 引用护栏；无关问题直说"没找到依据" | 关键词检索 + 模板 |
| 告警解释 | 只依据告警事实与规则生成三段式解释，数字来源校验 | 模板 |
| 值班简报 | 按日/周聚合告警、锁定、申诉、学习，输出四章节 Markdown | 模板 |
| 智能出题 | 依据规定条文生成 A/B 两卷候选题，逐题人工审核后才能发布 | 规则出题 |
| 全站助手（小安） | 登录后所有角色页可用：意图路由（规定问答 / 本宿舍状态 / 能力自述 / 域外拒答 / 通用对话）、SSE 分阶段过程轨迹与停止生成、条款引用（版本/生效期/行内角标）、赞踩反馈 | 规则模板 + 关键词检索 |

- 本地向量模型 `bge-small-zh-v1.5`（fastembed/ONNX）；cross-encoder 重排代码就绪、默认关闭。
- 小安回答支持复制 / 有帮助 / 没帮助与点踩原因（`qa_feedback`，V14），`qa_log.intent` 记录真实意图；运营分析新增「知识缺口与反馈」面板，汇总未命中的规定问题、域外问题与点踩样本。
- 所有 AI 产物落库记录 `model / latency_ms / guard_json`，出题工作台支持逐题通过/驳回/编辑、批量审核。

### 5. 工单、简报与运营

- **报修工单**：`open → accepted → processing → done → closed` 严格状态机；创建即按技能与在手单量**自动派单**，10 秒兜底扫描；支持拍照上传（≤5 MB）。
- **值班简报**：每天 07:30 自动生成前一日日报、周一 07:35 生成周报，支持预览、确认、下载；已确认不覆盖。
- **通知中心**：outbox 派发 + 失败退避重试（最多 3 次）、游标分页、未读计数。
- **运营分析**：问答总量、命中率、平均/P95 耗时、来源分布、近 7/30 天趋势、知识缺口与反馈。
- **多角色工作台**：学生端、宿管/管理员端、维修工（只看自己的单）、辅导员（只读概览）。

### 6. 工程与体验

- 无障碍：axe-core WCAG A/AA 扫描 19 个页面 0 违规（[docs/a11y-report.md](docs/a11y-report.md)）。
- 全站回归：6 个角色 × 22 条路由 × 3 档宽度、22 个接口、9 步主链路全部通过（[docs/regression-report.md](docs/regression-report.md)）。
- 数据凭证接口：`GET /api/admin/provenance` 返回规则版本、模型、分块向量化与迁移记录，回答"数字从哪来"（前端独立页面入口目前重定向到数据分析页）。

---

## 🏗️ 系统架构

```text
┌──────────────────────────────────────────────────────────────────┐
│  前端  ansu-web（Vue 3 + Vite + TypeScript + Pinia + ECharts）   │
│  学生端 /m/*  ·  宿管·管理 /admin/*  ·  维修 /repair/*  ·  辅导员  │
│  ·  全站智能助手（SSE 流式）  ·  Element Plus 按需引入            │
└───────────────────────────┬──────────────────────────────────────┘
                            │  /api  （JWT · 12h）
┌───────────────────────────▼──────────────────────────────────────┐
│  业务后端  ansu-server（Spring Boot 3.3 + JdbcTemplate + Flyway） │
│  遥测采样 → LoadEvaluator（每 2s 评估）→ SafetyEngine（规则）      │
│  → EventSignatureService（标量签名/累计）→ AlertService（证据快照）│
│  申诉 · 学习 · 信用分 · 锁定 · 报修派单 · 简报 · 规定/出题 · 通知  │
└──────────┬───────────────────────────────┬───────────────────────┘
           │ JDBC                          │ HTTP + X-Internal-Token
┌──────────▼──────────┐        ┌───────────▼──────────────────────┐
│  MySQL 8（28 张表）  │        │  AI 侧车  ansu-ai（FastAPI，可选）│
│  Flyway V1–V16      │        │  GLM 出题/解释/简报/问答 · bge-small│
│  20 间宿舍种子数据   │        │  失败自动降级到模板/关键词检索     │
└─────────────────────┘        └──────────────────────────────────┘
```

### 技术栈

| 层 | 技术 | 版本 |
|---|---|---|
| 后端 | Java · Spring Boot · Spring Security · JdbcTemplate · MyBatis-Plus · JJWT · Flyway | Java 17 / Boot 3.3.5 / Flyway V1–V16 |
| 数据库 | MySQL（utf8mb4，`docker-compose.yml` 提供 8.0 镜像） | 8.0.16+ |
| 前端 | Vue · Vite · TypeScript · Pinia · Vue Router · Element Plus · ECharts | Vue 3.5 / Vite 5.4 |
| AI 侧车（可选） | Python · FastAPI · Uvicorn · 智谱 GLM · fastembed（bge-small-zh-v1.5） | Python 3.12（3.13 未验证） |
| 测试/回归 | JUnit 5、`scripts/regression/`（Python API 冒烟 + Node/Playwright 路由回归） | — |

---

## 🚀 快速开始

### 环境要求

| 组件 | 版本 | 是否必需 |
|---|---|---|
| JDK | 17+ | 必需 |
| Maven | 3.9+ | 首次构建必需（脚本会自动打包后端） |
| Node.js | 18+（推荐 20 LTS） | 首次构建前端必需 |
| MySQL | 8.0.16+ | 必需（本机 3306 或 Docker 3307） |
| Python | 3.12 | 可选（仅 AI 侧车需要） |

### 方式一：一键启动（Windows，推荐）

1. 确保 MySQL 80 服务已启动、端口 3306 可连；
2. **双击 `启动安宿.bat`**，或：

```powershell
.\scripts\start-ansu.ps1              # 默认
.\scripts\start-ansu.ps1 -WithAI      # 同时启动 AI 侧车（8000）
.\scripts\start-ansu.ps1 -Rebuild     # 强制重新打包后端
.\scripts\start-ansu.ps1 -Stop        # 停止全部服务
```

脚本会依次完成：

1. 首次运行由 `.env.example` 生成 `.env`（**请先把 `MYSQL_ROOT_PASSWORD` 改成本机 MySQL root 密码**）；
2. `scripts/init-db.ps1` 幂等建库 / 建账号 / 授权；
3. 启动后端 8080（无 jar 或源码变更时自动 `mvn package`）；
4. 前端：`dist` 版本与源码一致时由后端直接托管（8080），否则自动 `npm install` 并启动 Vite 5173；
5. 等待健康检查通过后打开浏览器。

日志在 `logs/`（`backend.out.log` / `web.out.log` / `ai.out.log` / `mvn-package.log`）。停止也可双击 `停止安宿.bat`。

### 方式二：手动启动（排错 / 非 Windows）

```bash
# 0) 准备数据库（任选其一）
#    a. 本机 MySQL 3306：按 .env.example 建库建账号
#    b. Docker MySQL（宿主机 3307，不冲突）：
docker compose up -d mysql
#    并在 .env 中把 DB_URL 端口改为 3307

# 1) 后端 8080（首次启动由 Flyway 建 28 张表并写入 20 间宿舍种子）
cd ansu-server
mvn -q package -DskipTests
java -jar target/ansu-server-0.1.0.jar --server.port=8080

# 2) 前端 5173（另开终端）
cd ansu-web
npm install
npm run dev

# 3) AI 侧车 8000（可选，另开终端）
cd ansu-ai
python -m venv .venv
.venv/Scripts/pip install -r requirements.txt
.venv/Scripts/python -m uvicorn app.main:app --host 127.0.0.1 --port 8000
```

> 依赖较重的 RAG 解析/向量组件（PyMuPDF、fastembed 等）在 `requirements-rag.txt`，按需安装；未安装时侧车自动退回关键词检索。

### 方式三：Docker 整套运行（可选，可与方式一同时开着）

Docker Desktop 启动后，双击 `启动安宿-Docker.bat`，或：

```powershell
docker compose up -d --build
```

- 访问 **http://127.0.0.1:8081/login**，页面、接口与 AI 侧车全部跑在容器里。
- 与本机启动完全隔离，可同时运行：本机占 3306 / 8080 / 8000，Docker 用 3307 / 8081 / 容器内网 `ai:8000`；数据库与数据卷各自独立。
- 容器：`ansu-mysql`（数据在 `./data/mysql`）、`ansu-server`（后端 jar + 前端 `dist`）、`ansu-ai`（向量目录在命名卷）。
- `.env` 不用改：compose 只取其中的 `JWT_SECRET`、`INTERNAL_TOKEN`、`RAG_LLM_API_KEY` 等传给容器，数据库地址固定为容器内 `mysql:3306`。
- 停止：双击 `停止安宿-Docker.bat` 或 `docker compose stop`；查看日志：`docker compose logs -f server`。
- 镜像直接使用现成的 `ansu-server/target/ansu-server-0.1.0.jar` 与 `ansu-web/dist`；改过源码后先重新打包（本机启动一次或 `mvn package` / `npm run build`），再执行 `docker compose up -d --build`。
- 重置 Docker 数据：`docker compose down -v` 并删除 `data/mysql`（不影响本机 MySQL）。

### 访问与登录

打开 **http://127.0.0.1:8080/login**（开发模式为 5173，生产预览 `npm run preview` 为 4173）。

| 身份 | 进入方式 | 进入后 |
|---|---|---|
| 学生 | 下拉选择宿舍（1 号楼 101–405） | 学生首页 `/m/home` |
| 宿管 | 直接进入 | 安全大屏 `/admin/dashboard` |

后端接口为 `POST /api/auth/role`。管理员、维修工、辅导员账号保留在数据库与内部接口中，不在登录页展示（初始密码见 `V9__formal_accounts.sql`，部署后请修改）。

### 演示数据

- 宿管登录后，安全大屏右上角 **「+ 注入测试数据」** 或 `POST /api/admin/test/inject`（需宿管/管理员 token）：
  `{"dormId":314,"scenario":"heater"}`，`scenario` 可选 `normal / heater / two_heaters / mixed / motor / washer`。
  其中 `motor`（1800W / PF 0.82 / 约 20 s）与 `washer`（400W / PF 0.80 / 约 70 s）会触发「疑似电机类（待复核）」告警。
- 注入时会同时写入一份**合成波形演示数据**（`waveform_snippet.source=synthetic`，10 kHz 模拟，**不参与判定**）：生成告警后自动挂到该告警上，告警详情页显示「波形 / V-I（合成演示）」面板；旧告警或未注入场景保持「未采集」。
- 导入 7 天负荷曲线与告警/申诉/报修/通知/简报等演示数据：`.\scripts\demo-data.ps1`（可重复执行）。
- 冒烟：

```bash
curl -s http://127.0.0.1:8080/api/health
curl -s -X POST http://127.0.0.1:8080/api/auth/role \
  -H 'Content-Type: application/json' -d '{"role":"student","dormId":314}'
```

### 配置说明

配置全部走环境变量，模板见 [`.env.example`](.env.example)：

| 变量 | 默认值 | 说明 |
|---|---|---|
| `DB_URL` / `DB_USER` / `DB_PASSWORD` | 本机 3306 / `ansu` / `ansu` | 数据库连接 |
| `MYSQL_ROOT_PASSWORD` | `CHANGE_ME` | 仅 `init-db.ps1` 建库用，**必须修改** |
| `JWT_SECRET` | 开发占位值 | 至少 32 字节，生产请替换 |
| `TELEMETRY_ENABLED` | `true` | 接真实表后设 `false` |
| `TELEMETRY_TICK_MS` / `TELEMETRY_EVALUATE_MS` | 5000 / 2000 | 模拟采样周期 / 评估周期（基线窗口 5 秒目前硬编码） |
| `AI_BASE_URL` / `INTERNAL_TOKEN` | `http://127.0.0.1:8000` / 开发值 | 后端调用 AI 侧车 |
| `RAG_ENABLED` / `RAG_LLM_MODE` / `RAG_LLM_MODEL` | `true` / `api` / `glm-4-flash` | RAG 问答与出题；不填 Key 自动降级 |
| `RAG_LLM_API_KEY` | 空 | 智谱 API Key（免费 `glm-4-flash` 即可跑） |
| `RAG_RERANK_ENABLED` | `false` | 本地 cross-encoder 重排（模型较大，按需开启） |
| `STORAGE_ROOT` | `./data/uploads` | 报修图片本地存储目录 |

---

## 📁 项目结构

```text
ansu/
├─ ansu-server/                 Spring Boot 3 后端（:8080）
│  ├─ src/main/java/com/ansu/
│  │  ├─ telemetry/             模拟遥测、LoadEvaluator、EventSignatureService、演示注入
│  │  ├─ safety/                SafetyEngine、ThresholdService（thresholds.yaml）
│  │  ├─ alert/                 告警、证据快照、恢复/锁定调度
│  │  ├─ dorm/ appeal/          宿舍状态、信用分、违规锁定、申诉
│  │  ├─ learning/ quiz/        安全学习、A/B 卷、出题与审核发布
│  │  ├─ regulation/ qa/        规定库上传/分块/检索、规定问答
│  │  ├─ repair/ notify/        工单状态机、自动派单、通知 outbox
│  │  ├─ briefing/ analytics/   值班简报（定时）、运营分析
│  │  ├─ ai/                    AI 侧车客户端（超时/降级）
│  │  ├─ auth/ dashboard/ student/ manager 角色接口
│  │  └─ counselor/ provenance/ storage/  辅导员、数据凭证、文件存储
│  └─ src/main/resources/
│     ├─ db/migration/          Flyway V1–V16（28 张表）
│     ├─ thresholds.yaml        阈值与规则唯一来源（2026.12.3）
│     └─ regulations/           内置样例规定（演示用，可自行上传替换）
├─ ansu-web/                    Vue 3 前端（Vite）
│  ├─ src/views/                admin/(宿管·管理) student/(学生) repair/ counselor/
│  ├─ src/components/           AdminShell、AdminTabs、AssistantWidget、Mascot
│  └─ src/styles/tokens.css     设计 token（间距/字号/颜色/对比度）
├─ ansu-ai/                     Python FastAPI AI 侧车（:8000，可选）
│  └─ app/routers/              quiz / explain / briefing / qa / embed / rerank / health
├─ prototype/waveform/          10 kHz 波形签名合成波形原型（研究用，未上线）
├─ scripts/                     一键启动、建库、演示数据、回归脚本
├─ docs/                        全部设计与过程文档（见下）
├─ docker-compose.yml           MySQL 8（宿主机 3307）
└─ .env.example
```

---

## 📚 文档导航

| 想了解 | 看这里 |
|---|---|
| **动手前必读**（先读再改，改完要更新） | [docs/项目进度与变更记录.md](docs/项目进度与变更记录.md) |
| 面向非专业读者的一页介绍 | [docs/安宿AnSu项目介绍.docx](docs/安宿AnSu项目介绍.docx) |
| 为什么这样设计 | [docs/项目设计文档.md](docs/项目设计文档.md) |
| 如何实现与部署 | [docs/项目开发文档.md](docs/项目开发文档.md) |
| 算法外置 + 边缘网关 + 成本对比（方案） | [docs/算法外置与边缘网关升级方案.md](docs/算法外置与边缘网关升级方案.md) |
| 识别规则与事件签名 | [docs/tiered-policy.md](docs/tiered-policy.md) · [docs/event-signature-and-socket.md](docs/event-signature-and-socket.md) · [docs/vector-retrieval.md](docs/vector-retrieval.md) |
| 各模块专项记录（AI、工单、简报、无障碍、回归等 20+ 篇） | [docs/README.md](docs/README.md) |
| 界面截图与设计稿 | [docs/ui/](docs/ui/) |

---

## 🧪 测试与验证

| 项 | 状态 | 说明 |
|---|---|---|
| 单元测试 | 5 个测试类 | `SafetyEngineTest`、`EventSignatureServiceTest`、`NotificationRetryTest`、`QuestionGeneratorTest`、`RegulationChunkerTest` |
| 全站回归 | 通过 | 6 角色 × 22 路由、22 接口、9 步主链路（[报告](docs/regression-report.md)） |
| 无障碍 | 通过 | axe-core WCAG A/AA，19 页 0 违规（[报告](docs/a11y-report.md)） |
| 数据库 | 通过 | MySQL 8.0 实测执行 Flyway V1–V16，28 表 + 20 寝种子 |
| 后端运行 | 通过 | JDK 17 `mvn package` + `java -jar`，`/api/health` 返回 `db: ok` |
| 前端构建 | 通过 | `npm run build` 成功 |

> 以上验证记录来自 2026-12-18 的构建与运行检查（`main` 分支）；最新状态以 [进度与变更记录](docs/项目进度与变更记录.md) 为准。

```bash
# 后端单元测试
cd ansu-server && mvn test

# 回归脚本（需先启动服务；路由回归需 Playwright + Edge）
python scripts/regression/api_smoke.py
node scripts/regression/smoke.mjs
```

---

## 🗺️ 路线图

**已实现（演示版）**

- [x] 模拟遥测（20 间宿舍）+ 标量事件签名识别 + 同签名累计 + 分时总功率兜底
- [x] 警告 / 严重 / 低信用整改三档处置，信用分、24h 第 3 次违规锁定与解锁
- [x] 证据快照、撤除、30 秒恢复、申诉、安全学习（A/B 卷 + 月度上限）
- [x] 规定上传/分块/向量检索/问答、AI 出题与审核发布、告警解释、值班简报
- [x] 工单状态机、自动派单、报修拍照、通知 outbox、运营分析
- [x] 多角色工作台（学生 / 宿管 / 管理员 / 维修 / 辅导员）
- [x] 兼容性/无障碍/回归验证

**下一步**

- [ ] `LoadEvaluator` 基线窗口可配置化（当前 5 秒硬编码），校准 1 秒采样
- [ ] 白名单 / PFC 排除接入实时判定主链路（目前仅配置预留）
- [ ] 真实硬件与现场核验：电表型号、协议（DL/T 645 / Modbus / 私有）、上报粒度、远程拉闸能力
- [ ] 波形签名实测标定（`prototype/waveform` 目前为合成波形）

**远期方案（尚未实现，详见方案文档）**

- [ ] 算法外置：边缘网关汇聚原表通信口数据做楼栋侧识别，老旧限电表不换表升级为"准智能电表"；若原表可远程拉闸，100 间/栋硬件粗估 600–1500 元（约换表的 1%–4%）；若需每间加磁保持继电器，中位仍省 40%–60%
- [ ] 混合负载/多设备同时接入的波形级复核、分路/插座级计量
- [ ] 学校 CAS / 企业微信等真实身份对接

---

## ⚠️ 边界声明

- **本仓库是软件演示版**：遥测由 `TelemetryService` 模拟生成，"分闸"仅更新软件状态（`cut_off`），**不会**驱动任何真实继电器或断路器。
- **外置边缘网关、采集终端、10 kHz 波形签名、真实分闸**等均为方案或原型，**不是当前已实现能力**；告警详情里的「波形 / V-I」面板当前是**合成演示数据**（`waveform_snippet.source=synthetic`），仅用于展示，不参与判定。成本数字为粗估，取决于原表协议、现场施工与认证，以实际报价为准。
- **识别限制度**：单宿舍总表只能按"最近约 5 秒的新增阶跃 + 合成功率因数"判断；多台设备在同一窗口同时接入时会合并为一个 ΔP 与合成 PF，可能命中、漏判或误判。彻底区分需要更细粒度计量或波形特征。
- **AI 不参与判定**：大模型只用于解释、问答、出题与简报，全部带护栏与降级路径；不填 API Key 也能完整运行。
- **数据与隐私**：只采集判定所需电气量，不做摄像头、人脸或行为画像；演示账号密码仅用于本地演示。

---

## 🤝 团队与致谢

- **项目组**：胡斯凯（组长）· 崔栩豪 · 宋文静
- 感谢指导老师与参与试用反馈的同学；仓库自带的样例规定仅作检索演示素材，实际使用请上传本校正式规定。

## 📄 许可

本项目为高校宿舍用电安全方向的实践作品，仓库暂未附加开源许可证。欢迎学习与交流；如需转载、引用或用于其他用途，请先联系作者。

