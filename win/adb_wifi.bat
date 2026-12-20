@echo off
rem Ukljucuje ADB preko Wi-Fi-ja (port 5555) da bi buduce instalacije radile bez USB kabla.
rem Tablet mora jednom biti na USB-u. NAPOMENA: posle restarta tableta ovo se resetuje - pokreni ponovo sa USB-om.
setlocal EnableExtensions EnableDelayedExpansion
call "%~dp0_adb.bat"
if not defined ADB (
  echo adb nije pronadjen.
  goto :end
)
set "IPF=%~dp0tablet_ip.txt"
set "TMPF=%TEMP%\bento_ip.txt"
"%ADB%" -d get-state > "%TMPF%" 2>&1
set "ST="
set /p ST=<"%TMPF%"
if /i not "!ST!"=="device" (
  echo Tablet nije na USB-u - probam postojecu Wi-Fi vezu.
  goto :connect
)
"%ADB%" -d shell getprop dhcp.wlan0.ipaddress > "%TMPF%" 2>&1
for /f "usebackq delims=" %%I in (`powershell -NoProfile -Command "(Get-Content '%TMPF%' -Raw).Trim()"`) do set "IP=%%I"
if "!IP!"=="" set "IP=<lan-ip>"
echo !IP!> "%IPF%"
echo Tablet IP: !IP!
"%ADB%" -d tcpip 5555
ping -n 6 127.0.0.1 >nul

:connect
if exist "%IPF%" set /p IP=<"%IPF%"
if "!IP!"=="" set "IP=<lan-ip>"
"%ADB%" connect !IP!:5555
"%ADB%" devices -l
echo.
echo Wi-Fi ADB: !IP!:5555  (posle restarta tableta pokreni ponovo sa USB kablom)

:end
if /i not "%~1"=="auto" pause
exit /b 0
