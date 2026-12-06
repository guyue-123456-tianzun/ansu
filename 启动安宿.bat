@echo off
setlocal
title AnSu Launcher
cd /d "%~dp0"
if not exist "logs" mkdir "logs"
echo [%date% %time%] launcher clicked > "logs\launcher.log"
echo cwd=%cd% >> "logs\launcher.log"
where powershell >> "logs\launcher.log" 2>&1
rem -WithAI：一键启动时同时拉起 AI 侧车（8000）；venv 不存在会自动跳过
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\start-ansu.ps1" -NoPause -WithAI %* >> "logs\launcher.log" 2>&1
set "CODE=%ERRORLEVEL%"
echo exit=%CODE% >> "logs\launcher.log"
type "logs\launcher.log"
echo.
if not "%CODE%"=="0" echo FAILED with exit code %CODE%.
pause
