@echo off
rem Bento Hub 16 - stops BentoBridge running in the background (autostart stays enabled for the next sign-in).
curl -s -m 3 -X POST http://127.0.0.1:47017/api/admin/quit >nul 2>&1
if errorlevel 1 (
  echo  BentoBridge was not running.
) else (
  echo  BentoBridge stopped.
)
echo.
pause
