@echo off
rem BentoBridge: PC strana za Bento Hub 16 (Spotify / YouTube / lokalna muzika daljinski sa tableta).
rem Prvo pokretanje pravi Python okruzenje u bridge\.venv i instalira pakete (~1 min).
if /i not "%~1"=="run" (
  start "BentoBridge" cmd /k ""%~f0" run"
  exit /b 0
)
setlocal EnableExtensions
cd /d "%~dp0bridge"
set "VPY=%~dp0bridge\.venv\Scripts\python.exe"
if exist "%VPY%" goto :deps
echo Pravim Python okruzenje (jednom)...
py -3.12 -m venv .venv
if not exist "%VPY%" python -m venv .venv
if not exist "%VPY%" (
  echo Python venv nije napravljen. Javi developer-u.
  goto :eof
)
:deps
if exist ".venv\deps_ok.txt" goto :run
echo Instaliram pakete (jednom)...
"%VPY%" -m pip install -q --disable-pip-version-check --upgrade pip > pip_log.txt 2>&1
for /f "usebackq delims=" %%P in ("requirements.txt") do (
  echo     %%P
  "%VPY%" -m pip install -q --disable-pip-version-check %%P >> pip_log.txt 2>&1
)
echo ok > ".venv\deps_ok.txt"
:run
echo.
echo Ako Windows pita za Firewall: dozvoli "Private networks" (privatne mreze).
echo.
"%VPY%" bento_bridge.py
