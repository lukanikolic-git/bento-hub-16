@echo off
rem Bento Hub 16 - iskljucuje automatsko pokretanje i gasi BentoBridge koji radi u pozadini.
setlocal EnableExtensions
set "LNK=%APPDATA%\Microsoft\Windows\Start Menu\Programs\Startup\BentoBridge.lnk"
if exist "%LNK%" del "%LNK%"
curl -s -X POST http://127.0.0.1:47017/api/admin/quit >nul 2>&1
echo.
echo  Autostart ISKLJUCEN i BentoBridge ugasen.
echo.
pause
