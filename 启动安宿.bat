@echo off
setlocal
title AnSu Launcher
cd /d "%~dp0"
if not exist "logs" mkdir "logs"
echo [%date% %time%] launcher clicked > "logs\launcher.log"
echo cwd=%cd% >> "logs\launcher.log"
where powershell >> "logs\launcher.log" 2>&1
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\start-ansu.ps1" -NoPause %* >> "logs\launcher.log" 2>&1
set "CODE=%ERRORLEVEL%"
echo exit=%CODE% >> "logs\launcher.log"
type "logs\launcher.log"
echo.
if not "%CODE%"=="0" echo FAILED with exit code %CODE%.
pause
