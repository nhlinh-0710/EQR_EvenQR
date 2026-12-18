@echo off
chcp 65001 >nul
cd /d "%~dp0"
call npm run dev
if %ERRORLEVEL% NEQ 0 pause
