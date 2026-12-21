@echo off
rem Bento Hub 16 - instalira BentoBridge (PC strana) u %LOCALAPPDATA%\BentoBridge:
rem kopira fajlove, pravi Python okruzenje, ukljucuje autostart (bez prozora) i pokrece ga.
rem Izvor se trazi automatski: repo (..\..\bridge), paket (bridge\ pored skripte) ili sam bridge folder.
rem Postojeci config.json u %LOCALAPPDATA%\BentoBridge se nikad ne prepisuje.
setlocal EnableExtensions
set "SRC="
if exist "%~dp0..\..\bridge\bento_bridge.py" set "SRC=%~dp0..\..\bridge"
if not defined SRC if exist "%~dp0bridge\bento_bridge.py" set "SRC=%~dp0bridge"
if not defined SRC if exist "%~dp0..\bridge\bento_bridge.py" set "SRC=%~dp0..\bridge"
if not defined SRC if exist "%~dp0bento_bridge.py" set "SRC=%~dp0."
if not defined SRC (
  echo GRESKA: bento_bridge.py nije pronadjen pored ove skripte.
  goto :end
)
set "DST=%LOCALAPPDATA%\BentoBridge"
set "PY=%DST%\.venv\Scripts\python.exe"
set "PYW=%DST%\.venv\Scripts\pythonw.exe"

echo [1/5] Gasim BentoBridge ako radi...
curl -s -m 3 -X POST http://127.0.0.1:47017/api/admin/quit >nul 2>&1
ping -n 4 127.0.0.1 >nul

echo [2/5] Kopiram fajlove u %DST% ...
if not exist "%DST%" mkdir "%DST%"
copy /y "%SRC%\*.py" "%DST%\" >nul
copy /y "%SRC%\requirements.txt" "%DST%\" >nul
copy /y "%SRC%\config.example.json" "%DST%\" >nul
if exist "%SRC%\config.json" if not exist "%DST%\config.json" copy /y "%SRC%\config.json" "%DST%\" >nul

echo [3/5] Python okruzenje...
if not exist "%PY%" py -3.12 -m venv "%DST%\.venv"
if not exist "%PY%" python -m venv "%DST%\.venv"
if not exist "%PY%" (
  echo     GRESKA: venv nije napravljen.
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

echo [4/5] Autostart precica (Startup, bez prozora)...
powershell -NoProfile -ExecutionPolicy Bypass -Command "$w=New-Object -ComObject WScript.Shell; $l=$w.CreateShortcut([Environment]::GetFolderPath('Startup')+'\BentoBridge.lnk'); $l.TargetPath='%PYW%'; $l.Arguments=[char]34+'%DST%\bento_bridge.py'+[char]34; $l.WorkingDirectory='%DST%'; $l.WindowStyle=7; $l.Description='BentoBridge za Bento Hub 16'; $l.Save()"

echo [5/5] Pokrecem BentoBridge u pozadini...
powershell -NoProfile -Command "Start-Process -FilePath '%PYW%' -ArgumentList ([char]34+'%DST%\bento_bridge.py'+[char]34) -WorkingDirectory '%DST%' -WindowStyle Hidden"
ping -n 6 127.0.0.1 >nul
curl -s -m 3 http://127.0.0.1:47017/api/status > "%DST%\last_status.txt" 2>&1
echo     Lokacija: %DST%
echo     Podesavanja: %DST%\config.json  (music_dir, gmail.app_password, gmail_allow_mark_read)

:end
if /i not "%~1"=="auto" pause
exit /b 0
