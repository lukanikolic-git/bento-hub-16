@echo off
rem Bento Hub 16 - BentoBridge u prozoru (za razvoj i proveru). Za svakodnevno koriscenje: install-bridge.bat.
rem Prvo pokretanje pravi Python okruzenje u bridge\.venv i instalira pakete (~1 min).
if /i not "%~1"=="run" (
  start "BentoBridge" cmd /k ""%~f0" run"
  exit /b 0
)
setlocal EnableExtensions
set "BR=%~dp0..\..\bridge"
if not exist "%BR%\bento_bridge.py" set "BR=%~dp0bridge"
if not exist "%BR%\bento_bridge.py" set "BR=%~dp0..\bridge"
cd /d "%BR%"
set "VPY=%BR%\.venv\Scripts\python.exe"
if exist "%VPY%" goto :deps
echo Pravim Python okruzenje (jednom)...
py -3.12 -m venv .venv
if not exist "%VPY%" python -m venv .venv
if not exist "%VPY%" (
  echo Python venv nije napravljen. Instaliraj Python 3 sa python.org i pokreni ponovo.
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
