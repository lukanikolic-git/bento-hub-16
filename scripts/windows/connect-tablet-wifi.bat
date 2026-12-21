@echo off
rem Bento Hub 16 - ADB preko Wi-Fi-ja (port 5555): instalacije i testovi bez USB kabla.
rem Ako tablet vec slusa na 5555, samo se poveze. USB je potreban samo prvi put i posle restarta tableta.
rem Izlaz: tablet_ip.txt (samo ispravna IPv4 adresa).
setlocal EnableExtensions EnableDelayedExpansion
call "%~dp0_adb.bat"
if not defined ADB (
  echo adb nije pronadjen.
  goto :end
)
set "IPF=%~dp0tablet_ip.txt"
set "TMPF=%TEMP%\bento_adb.txt"
set "IP="
if exist "%IPF%" set /p IP=<"%IPF%"
call :valid
if "!OK!"=="0" goto :usb

rem 1) probaj direktno Wi-Fi
"%ADB%" connect !IP!:5555 > "%TMPF%" 2>&1
"%ADB%" -s !IP!:5555 get-state > "%TMPF%" 2>&1
set "ST="
set /p ST=<"%TMPF%"
if /i "!ST!"=="device" goto :ok

rem 2) preko USB-a: procitaj IP i ukljuci tcpip
:usb
"%ADB%" kill-server >nul 2>&1
"%ADB%" start-server >nul 2>&1
"%ADB%" -d get-state > "%TMPF%" 2>&1
set "ST="
set /p ST=<"%TMPF%"
if /i not "!ST!"=="device" (
  echo Tablet nije dostupan ni preko Wi-Fi-ja ni preko USB-a: !ST!
  goto :end
)
"%ADB%" -d shell getprop dhcp.wlan0.ipaddress > "%TMPF%" 2>&1
for /f "usebackq delims=" %%I in (`powershell -NoProfile -Command "(Get-Content '%TMPF%' -Raw).Trim()"`) do set "IP=%%I"
call :valid
if "!OK!"=="0" set /p IP=Unesi IP adresu tableta (Podesavanja, Wi-Fi, napredno): 
call :valid
if "!OK!"=="0" (
  echo Neispravna IP adresa.
  goto :end
)
"%ADB%" -d tcpip 5555 >nul 2>&1
ping -n 6 127.0.0.1 >nul
"%ADB%" connect !IP!:5555 >nul 2>&1
"%ADB%" -s !IP!:5555 get-state > "%TMPF%" 2>&1
set "ST="
set /p ST=<"%TMPF%"
if /i not "!ST!"=="device" (
  echo Wi-Fi ADB nije uspeo: !ST!
  goto :end
)

:ok
echo !IP!> "%IPF%"
echo WIFI_OK !IP!:5555
echo Napomena: posle restarta tableta pokreni ponovo sa USB kablom.

:end
if /i not "%~1"=="auto" pause
exit /b 0

:valid
set "OK=0"
> "%TEMP%\bento_ipchk.txt" echo(!IP!
findstr /r /x "[0-9][0-9]*\.[0-9][0-9]*\.[0-9][0-9]*\.[0-9][0-9]*" "%TEMP%\bento_ipchk.txt" >nul
if not errorlevel 1 set "OK=1"
exit /b 0
