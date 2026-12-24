@echo off
setlocal
title AnSu Docker Launcher
cd /d "%~dp0"

docker info >nul 2>&1
if errorlevel 1 (
  echo [错误] Docker Desktop 未启动，请先打开 Docker Desktop 并等待引擎就绪后重试。
  pause
  exit /b 1
)

echo [1/3] 构建并启动 Docker 服务（mysql / ai / server）...
docker compose up -d --build
if errorlevel 1 (
  echo [错误] docker compose up 失败，请查看上方输出。
  pause
  exit /b 1
)

echo [2/3] 等待后端就绪（http://127.0.0.1:8081/api/health）...
set "READY="
for /l %%i in (1,1,60) do (
  curl -s -f -o nul --max-time 2 http://127.0.0.1:8081/api/health && set "READY=1" && goto :ready
  %SystemRoot%\System32\PING.EXE -n 3 127.0.0.1 >nul
)
:ready
if defined READY (
  echo [3/3] 启动成功：http://127.0.0.1:8081/login
  start "" "http://127.0.0.1:8081/login"
) else (
  echo [警告] 后端暂未就绪，请执行 docker compose logs server 查看日志。
)
echo.
echo 提示：本机终端启动的页面仍在 http://127.0.0.1:8080，两套互不影响。
pause
