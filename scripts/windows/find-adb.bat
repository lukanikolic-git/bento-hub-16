@echo off
rem Bento Hub 16 - finds adb.exe and stores its path in the ADB variable of the calling script.
rem The other scripts call it with "quiet". Run it directly to check that adb can be found.
rem No setlocal on purpose: ADB must stay set for the caller.
set "ADB="
for %%X in (adb.exe) do set "ADB=%%~$PATH:X"
if not defined ADB if exist "%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe" set "ADB=%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe"
if not defined ADB if defined ANDROID_HOME if exist "%ANDROID_HOME%\platform-tools\adb.exe" set "ADB=%ANDROID_HOME%\platform-tools\adb.exe"
if not defined ADB if exist "C:\platform-tools\adb.exe" set "ADB=C:\platform-tools\adb.exe"
if /i "%~1"=="quiet" exit /b 0
echo.
if defined ADB echo  adb found: "%ADB%"
if not defined ADB echo  adb not found. Install Android SDK Platform-Tools and add its folder to PATH.
echo.
pause
exit /b 0
