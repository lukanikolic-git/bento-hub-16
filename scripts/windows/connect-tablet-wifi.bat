@echo off
rem Bento Hub 16 - ADB over Wi-Fi (port 5555): install and test without a USB cable.
rem If the tablet already listens on port 5555 it just connects. USB is needed only the first time
rem and after the tablet restarts. Output: tablet_ip.txt next to this script (a valid IPv4 address only).
rem Usage: connect-tablet-wifi.bat [auto]   (auto = no pause; used by the other scripts)
setlocal EnableExtensions EnableDelayedExpansion
call "%~dp0find-adb.bat" quiet
if not defined ADB (
  echo adb not found. Install Android SDK Platform-Tools and add its folder to PATH.
  goto :end
)
set "IPF=%~dp0tablet_ip.txt"
set "TMPF=%TEMP%\bento_adb.txt"
set "IP="
if exist "%IPF%" set /p IP=<"%IPF%"
call :valid
if "!OK!"=="0" goto :usb

rem 1) try Wi-Fi directly
"%ADB%" connect !IP!:5555 > "%TMPF%" 2>&1
"%ADB%" -s !IP!:5555 get-state > "%TMPF%" 2>&1
set "ST="
set /p ST=<"%TMPF%"
if /i "!ST!"=="device" goto :ok

rem 2) over USB: read the tablet IP and enable tcpip mode
:usb
"%ADB%" kill-server >nul 2>&1
"%ADB%" start-server >nul 2>&1
"%ADB%" -d get-state > "%TMPF%" 2>&1
set "ST="
set /p ST=<"%TMPF%"
if /i not "!ST!"=="device" (
  echo Tablet not reachable over Wi-Fi or USB: !ST!
  goto :end
)
"%ADB%" -d shell getprop dhcp.wlan0.ipaddress > "%TMPF%" 2>&1
for /f "usebackq delims=" %%I in (`powershell -NoProfile -Command "(Get-Content '%TMPF%' -Raw).Trim()"`) do set "IP=%%I"
call :valid
if "!OK!"=="0" set /p IP=Enter the tablet IP address (Settings, Wi-Fi, Advanced): 
call :valid
if "!OK!"=="0" (
  echo Invalid IP address.
  goto :end
)
"%ADB%" -d tcpip 5555 >nul 2>&1
ping -n 6 127.0.0.1 >nul
"%ADB%" connect !IP!:5555 >nul 2>&1
"%ADB%" -s !IP!:5555 get-state > "%TMPF%" 2>&1
set "ST="
set /p ST=<"%TMPF%"
if /i not "!ST!"=="device" (
  echo Wi-Fi ADB failed: !ST!
  goto :end
)

:ok
echo !IP!> "%IPF%"
echo Connected over Wi-Fi: !IP!:5555
echo Note: after the tablet restarts, run this again with the USB cable connected.

:end
if /i not "%~1"=="auto" pause
exit /b 0

:valid
set "OK=0"
> "%TEMP%\bento_ipchk.txt" echo(!IP!
findstr /r /x "[0-9][0-9]*\.[0-9][0-9]*\.[0-9][0-9]*\.[0-9][0-9]*" "%TEMP%\bento_ipchk.txt" >nul
if not errorlevel 1 set "OK=1"
exit /b 0
