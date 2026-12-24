@echo off
cd /d "%~dp0"
echo 正在停止 Docker 服务（mysql / ai / server）...
docker compose stop
echo 已停止。数据保留在 data\mysql 与命名卷中，再次运行「启动安宿-Docker.bat」即可恢复。
pause
