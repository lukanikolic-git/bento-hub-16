@echo off
rem Bento Hub 16 - installs BentoBridge (the PC companion) to %LOCALAPPDATA%\BentoBridge:
rem copies the files, creates a Python environment, asks for the weather location, enables
rem autostart (hidden window) and starts it. The source folder is found automatically: the
rem repository (..\..\src\bridge), a release package (bridge\ next to this script) or the
rem bridge folder itself. An existing config.json in %LOCALAPPDATA%\BentoBridge is never overwritten.
rem Usage: install-bridge.bat [auto]   (auto = no questions and no pause; used by the test scripts)
setlocal EnableExtensions
set "SRC="
if exist "%~dp0..\..\src\bridge\bento_bridge.py" set "SRC=%~dp0..\..\src\bridge"
if not defined SRC if exist "%~dp0bridge\bento_bridge.py" set "SRC=%~dp0bridge"
if not defined SRC if exist "%~dp0..\bridge\bento_bridge.py" set "SRC=%~dp0..\bridge"
if not defined SRC if exist "%~dp0bento_bridge.py" set "SRC=%~dp0."
if not defined SRC (
  echo ERROR: bento_bridge.py not found next to this script.
  goto :end
)
set "DST=%LOCALAPPDATA%\BentoBridge"
set "PY=%DST%\.venv\Scripts\python.exe"
set "PYW=%DST%\.venv\Scripts\pythonw.exe"

echo [1/6] Stopping BentoBridge if it is running...
curl -s -m 3 -X POST http://127.0.0.1:47017/api/admin/quit >nul 2>&1
ping -n 4 127.0.0.1 >nul

echo [2/6] Copying files to %DST% ...
if not exist "%DST%" mkdir "%DST%"
copy /y "%SRC%\*.py" "%DST%\" >nul
copy /y "%SRC%\requirements.txt" "%DST%\" >nul
copy /y "%SRC%\config.example.json" "%DST%\" >nul
if exist "%SRC%\config.json" if not exist "%DST%\config.json" copy /y "%SRC%\config.json" "%DST%\" >nul

echo [3/6] Python environment...
if not exist "%PY%" py -3.12 -m venv "%DST%\.venv" >nul 2>&1
if not exist "%PY%" python -m venv "%DST%\.venv"
if not exist "%PY%" (
  echo     ERROR: could not create the Python environment. Install Python 3 from python.org and run this again.
  goto :end
)
if not exist "%DST%\.venv\deps_ok.txt" (
  "%PY%" -m pip install -q --disable-pip-version-check --upgrade pip > "%DST%\pip_log.txt" 2>&1
  for /f "usebackq delims=" %%P in ("%DST%\requirements.txt") do (
    echo     %%P
    "%PY%" -m pip install -q --disable-pip-version-check %%P >> "%DST%\pip_log.txt" 2>&1
  )
  echo ok > "%DST%\.venv\deps_ok.txt"
)

echo [4/6] Weather location...
"%PY%" "%DST%\bento_config.py" show-location > "%TEMP%\bento_location.txt" 2>&1
if not errorlevel 1 (
  type "%TEMP%\bento_location.txt"
  goto :autostart
)
if /i "%~1"=="auto" goto :autostart
echo     Weather is shown only when a location is set. Press Enter to skip.
set "CITY="
set /p "CITY=    City: "
if not defined CITY goto :nolocation
set "CITY=%CITY:"=%"
"%PY%" "%DST%\bento_config.py" set-location "%CITY%"
if not errorlevel 1 goto :autostart
:nolocation
echo     No location set. To set it later, run:
echo     "%PY%" "%DST%\bento_config.py" set-location "City"

:autostart
echo [5/6] Autostart shortcut (Startup folder, hidden window)...
powershell -NoProfile -ExecutionPolicy Bypass -Command "$w=New-Object -ComObject WScript.Shell; $l=$w.CreateShortcut([Environment]::GetFolderPath('Startup')+'\BentoBridge.lnk'); $l.TargetPath='%PYW%'; $l.Arguments=[char]34+'%DST%\bento_bridge.py'+[char]34; $l.WorkingDirectory='%DST%'; $l.WindowStyle=7; $l.Description='BentoBridge for Bento Hub 16'; $l.Save()"

echo [6/6] Starting BentoBridge in the background...
powershell -NoProfile -Command "Start-Process -FilePath '%PYW%' -ArgumentList ([char]34+'%DST%\bento_bridge.py'+[char]34) -WorkingDirectory '%DST%' -WindowStyle Hidden"
ping -n 6 127.0.0.1 >nul
curl -s -m 3 http://127.0.0.1:47017/api/status > "%DST%\last_status.txt" 2>&1
if errorlevel 1 echo     BentoBridge did not answer yet. Details: %DST%\bridge.log
if not errorlevel 1 echo     BentoBridge is running.
echo     Installed to: %DST%
echo     Settings: %DST%\config.json  (vault_path, music_dir, location, gmail, calendar_ics)

:end
if /i not "%~1"=="auto" pause
exit /b 0
