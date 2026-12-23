@echo off
rem Bento Hub 16 - installs or updates the app on the tablet (adb install -r keeps the app data).
rem Usage: install-app.bat en or sr  (default: sr)
rem Looks for bento-hub-16-LANG.apk next to this script, in ..\builds\ and in the repository build\ folder.
rem The tablet can be connected over USB or Wi-Fi (run connect-tablet-wifi.bat first).
setlocal EnableExtensions EnableDelayedExpansion
set "LANGCODE=sr"
if /i "%~1"=="en" set "LANGCODE=en"
set "APKNAME=bento-hub-16-%LANGCODE%.apk"
set "APK="
for %%G in ("%~dp0" "%~dp0..\builds\" "%~dp0..\..\build\") do if not defined APK if exist "%%~G%APKNAME%" set "APK=%%~G%APKNAME%"
if not defined APK (
  echo ERROR: %APKNAME% not found. Download it from GitHub Releases and put it next to this script.
  goto :end
)
call "%~dp0find-adb.bat" quiet
if not defined ADB (
  echo ERROR: adb not found. Install Android SDK Platform-Tools and add its folder to PATH.
  goto :end
)
"%ADB%" start-server >nul 2>&1
set "SEL=-d"
set "IP="
if exist "%~dp0tablet_ip.txt" set /p IP=<"%~dp0tablet_ip.txt"
if defined IP (
  "%ADB%" connect !IP!:5555 >nul 2>&1
  "%ADB%" -s !IP!:5555 get-state > "%TEMP%\bento_state.txt" 2>&1
  set "ST="
  set /p ST=<"%TEMP%\bento_state.txt"
  if /i "!ST!"=="device" set "SEL=-s !IP!:5555"
)
echo Installing !APK! ...
"%ADB%" !SEL! install -r "!APK!" > "%TEMP%\bento_install.txt" 2>&1
findstr /c:"Success" "%TEMP%\bento_install.txt" >nul
if errorlevel 1 (
  type "%TEMP%\bento_install.txt"
  echo ERROR: installation failed. Check the USB cable or run connect-tablet-wifi.bat.
  goto :end
)
"%ADB%" !SEL! shell am start -n io.github.bentohub/.ui.MainActivity >nul 2>&1
echo Done: Bento Hub 16 is installed and running.

:end
echo.
pause
exit /b 0
