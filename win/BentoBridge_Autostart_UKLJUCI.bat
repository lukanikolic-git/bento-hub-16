@echo off
rem Ukljucuje automatsko pokretanje BentoBridge-a pri prijavi na Windows (bez prozora, pythonw).
setlocal EnableExtensions
set "BR=%~dp0bridge"
set "PYW=%~dp0bridge\.venv\Scripts\pythonw.exe"
set "SCRIPT=%~dp0bridge\bento_bridge.py"
if not exist "%PYW%" (
  echo Prvo jednom pokreni PCBridge.bat da se instaliraju paketi.
  pause
  exit /b 1
)
powershell -NoProfile -ExecutionPolicy Bypass -Command "$w=New-Object -ComObject WScript.Shell; $l=$w.CreateShortcut([Environment]::GetFolderPath('Startup')+'\BentoBridge.lnk'); $l.TargetPath='%PYW%'; $l.Arguments=[char]34+'%SCRIPT%'+[char]34; $l.WorkingDirectory='%BR%'; $l.WindowStyle=7; $l.Description='BentoBridge za Bento Hub 16'; $l.Save()"
if errorlevel 1 (
  echo Precica nije napravljena. Javi developer-u.
  pause
  exit /b 1
)
start "" "%PYW%" "%SCRIPT%"
echo.
echo  Autostart UKLJUCEN. BentoBridge sada radi u pozadini (bez prozora)
echo  i pali se sam pri svakoj prijavi na Windows.
echo  Gasenje: BentoBridge_Zaustavi.bat   Iskljucivanje autostarta: BentoBridge_Autostart_ISKLJUCI.bat
echo.
pause
