@echo off
rem Bento Hub 16 - disables BentoBridge autostart and stops the instance running in the background.
setlocal EnableExtensions
set "LNK=%APPDATA%\Microsoft\Windows\Start Menu\Programs\Startup\BentoBridge.lnk"
if exist "%LNK%" del "%LNK%"
curl -s -m 3 -X POST http://127.0.0.1:47017/api/admin/quit >nul 2>&1
echo.
echo  Autostart disabled and BentoBridge stopped.
echo.
pause
