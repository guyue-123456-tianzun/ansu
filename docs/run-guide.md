# 运行配置说明（AnSu · 安宿）

> 目标：换一台机器，按本文从零把项目跑起来。
> 实测环境：Windows 11 + Git Bash，JDK 17、Maven 3.10、Node 18+、Python 3.12、MySQL 8.0。

## 0. 项目是什么

宿舍用电安全闭环系统：

```
Vue 3 前端（学生端 / 管理端 / 维修工 / 辅导员）
        │  /api
Spring Boot 后端（判定、告警、申诉、工单、简报、规定与出题）
        │  /ai（内网令牌）
Python AI 侧车（GLM 出题/解释/简报/问答 + 本地向量与重排）
        │
      MySQL 8
```

- 后端：`:8080`
- AI 侧车：`:8000`（可选，不启动时自动降级为模板/关键词）
- 前端：开发 `:5173`，预览 `:4173`

## 1. 目录结构

```
01-源代码/
  ansu-server/     Spring Boot 后端（Maven）
  ansu-web/        Vue 3 前端（Vite）
  ansu-ai/         Python AI 侧车（FastAPI）
  docs/            设计与实现文档（24 篇）
  scripts/         启动/截图等辅助脚本
  .env.example     环境变量模板
02-sql/            数据库结构 + 基础种子数据
03-运行配置说明.md  本文
04-演示视频/        1–3 分钟演示视频
05-答辩PPT/         答辩幻灯片
```

## 2. 环境准备

| 组件 | 版本 | 检查命令 |
|---|---|---|
| JDK | 17 | `java -version` |
| Maven | 3.9+ | `mvn -v` |
| Node.js | 18+ | `node -v` |
| Python | 3.12 | `python -V` |
| MySQL | 8.0 | `mysql --version` |

> Python 3.13 未验证；`fastembed`/`onnxruntime` 在 3.12 上可用。

## 3. 数据库

### 3.1 建库与账号（需要 root）

```sql
CREATE DATABASE ansu CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER 'ansu'@'localhost' IDENTIFIED BY 'ansu';
GRANT ALL PRIVILEGES ON ansu.* TO 'ansu'@'localhost';
FLUSH PRIVILEGES;
```

### 3.2 初始化（推荐：Flyway 自动）

后端启动时会自动执行 `ansu-server/src/main/resources/db/migration/V1~V6`，
建表 + 写入楼栋/20 间宿舍/六角色演示账号，无需手工导入。

### 3.3 手动导入（可选，审阅用）

`02-sql/ansu-schema.sql` 是运行库导出的表结构，`ansu-seed.sql` 是基础种子数据：

```bash
mysql -uansu -pansu ansu < 02-sql/ansu-schema.sql
mysql -uansu -pansu ansu < 02-sql/ansu-seed.sql
```

> 手动导入后建议不要再让 Flyway 跑 V1/V2，否则会因表/主键已存在报错；
> 二选一即可，答辩演示用 3.2 更稳。

## 4. 配置 .env

在 `01-源代码/` 根目录：

```bash
cp .env.example .env
```

最少改这几项：

```ini
DB_USER=ansu
DB_PASSWORD=ansu
JWT_SECRET=换成至少 32 位随机串
RAG_LLM_API_KEY=你的智谱 Key   # 不填也能跑，AI 功能自动降级
```

- `RAG_LLM_API_KEY` 为空时：出题走规则、解释/简报走模板、问答走关键词检索；
- 上传文件默认落 `./data/uploads`，可用 `STORAGE_ROOT` 改。

## 5. 启动

### 5.1 后端（先启动）

```bash
cd 01-源代码/ansu-server
mvn -q package -DskipTests
java -jar target/ansu-server-0.1.0.jar --spring.profiles.active=demo --server.port=8080
```

首次启动会跑 Flyway，约 10 秒；看到 `Started AnsuApplication` 即可。

### 5.2 AI 侧车（可选）

```bash
cd 01-源代码/ansu-ai
python -m venv .venv
# Windows Git Bash:
./.venv/Scripts/python.exe -m pip install -r requirements.txt
# 需要本地向量/重排时再装：
# ./.venv/Scripts/python.exe -m pip install -r requirements-rag.txt -r requirements-vector.txt
./.venv/Scripts/python.exe -m uvicorn app.main:app --host 127.0.0.1 --port 8000 --env-file ../.env
```

> 首次问答会加载本地向量模型（约 1 秒）；模型不存在时自动退回关键词检索。

### 5.3 前端

开发模式（推荐调试）：

```bash
cd 01-源代码/ansu-web
npm install
npm run dev -- --port 5173
```

生产预览（推荐演示，构建一次即可）：

```bash
cd 01-源代码/ansu-web
npm install
npm run build
npx vite preview --port 4173
```

> Vite 已配置 `/api` 与 `/uploads` 代理到 `127.0.0.1:8080`，无需额外 CORS。

### 5.4 一键脚本（Windows）

源码根目录提供 `run-server.ps1`、`run-ai.ps1`、`run-web.ps1`，在 PowerShell 中分别执行即可；
脚本会检查端口并复用已安装依赖。

## 6. 访问与演示账号

打开 `http://127.0.0.1:4173/login`（或 5173），登录页直接切换角色：

| 角色 | 落点 |
|---|---|
| 学生（314 宿舍） | `/m/home` |
| 宿管 01 | `/admin/appeals` |
| 管理员 01 | `/admin/dashboard` |
| 维修 01 | `/repair/workbench` |
| 辅导员 01 | `/counselor/overview` |
| 评委访客 | `/admin/dashboard`（只读） |

没有密码：调用 `POST /api/auth/demo` 按角色签发 12 小时 JWT。

## 7. 健康检查

```bash
curl http://127.0.0.1:8080/api/health
curl -H "X-Internal-Token: dev-internal-token" http://127.0.0.1:8000/ai/health
curl -I http://127.0.0.1:4173/login
```

三个都返回 200 即可开始演示。

## 8. 演示数据操作

```bash
# 重置（清空告警/申诉/学习/信用，保留规定与试卷）
curl -X POST http://127.0.0.1:8080/api/demo/reset \
  -H "Authorization: Bearer <admin>" -H 'Content-Type: application/json' \
  -d '{"confirm":"RESET-DEMO"}'

# 切场景：normal / violation / appeal / night
curl -X POST http://127.0.0.1:8080/api/demo/switch \
  -H "Authorization: Bearer <admin>" -H 'Content-Type: application/json' \
  -d '{"scene":"violation","seed":20261110}'

# 注入 800W 阻性负载（5 秒后模拟分闸）
curl -X POST http://127.0.0.1:8080/api/demo/inject \
  -H "Authorization: Bearer <admin>" -H 'Content-Type: application/json' \
  -d '{"dormId":314,"device":"kettle_800","durationS":8,"scene":"violation"}'
```

设备可选：`kettle_800`（812W 阻性）、`hair_dryer_1800`（1800W PF0.8，不判阻性）、`pc_1200`。

## 9. 常见问题

| 现象 | 原因 / 处理 |
|---|---|
| 8080 被占用 | `netstat -ano | grep 8080`，结束后重启；或改 `--server.port` |
| 启动报 Flyway 校验失败 | 数据库里已有旧结构：删库重建，或 `flyway repair` 后再启动 |
| 中文乱码 | 建库必须 `utf8mb4`；JDBC URL 已带 `characterEncoding=utf8` |
| AI 相关报「侧车不可用」 | 正常降级：检查 8000 端口与 `RAG_LLM_API_KEY`；不影响主流程 |
| 上传图片 404（开发模式） | 确认 Vite 代理含 `/uploads`，且后端 `data/uploads` 有文件 |
| 首页时间差 8 小时 | 服务器时区需 `Asia/Shanghai`，JDBC `serverTimezone=UTC` 保持不变 |
| 登录后白屏 | 前端构建产物与路由版本不一致，重新 `npm run build` |

## 10. 构建交付物

```bash
# 后端
cd ansu-server && mvn -q package -DskipTests

# 前端
cd ansu-web && npm ci && npm run build

# 侧车依赖清单
cd ansu-ai && pip freeze > requirements-lock.txt
```

## 11. 验证清单（交付前）

- [ ] 三个服务 200
- [ ] 学生 314 能登录并看到首页
- [ ] 注入 kettle 后 5 秒分闸、30 秒恢复
- [ ] 告警详情显示三段式（有 Key 时标「AI 生成」）
- [ ] 宿管能审批申诉，信用分回滚
- [ ] 维修工能看到派给自己的工单并完成
- [ ] 规定问答能返回带条号的回答
- [ ] 简报能生成并确认
- [ ] 数据分析与数据凭证数字一致
