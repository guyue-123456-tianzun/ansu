@echo off
setlocal
title AnSu DB Init
cd /d "%~dp0"
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\init-db.ps1" %*
if errorlevel 1 pause
