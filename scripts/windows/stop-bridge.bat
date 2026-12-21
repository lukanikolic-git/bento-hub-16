@echo off
rem Bento Hub 16 - gasi BentoBridge koji radi u pozadini (autostart ostaje ukljucen za sledecu prijavu).
curl -s -X POST http://127.0.0.1:47017/api/admin/quit >nul 2>&1
if errorlevel 1 (
  echo  BentoBridge nije radio.
) else (
  echo  BentoBridge ugasen.
)
echo.
pause
