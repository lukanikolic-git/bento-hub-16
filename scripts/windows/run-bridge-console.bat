@echo off
rem Bento Hub 16 - runs BentoBridge in a console window (for development and troubleshooting).
rem For everyday use run install-bridge.bat instead. The first run creates a Python environment
rem in the bridge folder (.venv) and installs the packages (about 1 minute).
if /i not "%~1"=="run" (
  start "BentoBridge" cmd /k ""%~f0" run"
  exit /b 0
)
setlocal EnableExtensions
set "BR=%~dp0..\..\src\bridge"
if not exist "%BR%\bento_bridge.py" set "BR=%~dp0bridge"
if not exist "%BR%\bento_bridge.py" set "BR=%~dp0..\bridge"
if not exist "%BR%\bento_bridge.py" (
  echo bento_bridge.py not found. Run this script from the repository or the release package.
  goto :eof
)
cd /d "%BR%"
set "VPY=%BR%\.venv\Scripts\python.exe"
if exist "%VPY%" goto :deps
echo Creating the Python environment (once)...
py -3.12 -m venv .venv >nul 2>&1
if not exist "%VPY%" python -m venv .venv
if not exist "%VPY%" (
  echo Could not create the Python environment. Install Python 3 from python.org and run this again.
  goto :eof
)
:deps
if exist ".venv\deps_ok.txt" goto :run
echo Installing packages (once)...
"%VPY%" -m pip install -q --disable-pip-version-check --upgrade pip > pip_log.txt 2>&1
for /f "usebackq delims=" %%P in ("requirements.txt") do (
  echo     %%P
  "%VPY%" -m pip install -q --disable-pip-version-check %%P >> pip_log.txt 2>&1
)
echo ok > ".venv\deps_ok.txt"
:run
echo.
echo If Windows asks about the firewall, allow access on "Private networks".
echo.
"%VPY%" bento_config.py show-location >nul 2>&1
if errorlevel 1 echo Weather is off: no location set. Run: "%VPY%" bento_config.py set-location "City"
"%VPY%" bento_bridge.py
