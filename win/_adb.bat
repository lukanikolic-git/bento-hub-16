@echo off
rem Pomocna: postavlja ADB (putanja do adb.exe) u okruzenje pozivaoca. Bez setlocal namerno.
set "ADB="
for %%X in (adb.exe) do set "ADB=%%~$PATH:X"
if not defined ADB if exist "%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe" set "ADB=%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe"
if not defined ADB if defined ANDROID_HOME if exist "%ANDROID_HOME%\platform-tools\adb.exe" set "ADB=%ANDROID_HOME%\platform-tools\adb.exe"
if not defined ADB if exist "C:\platform-tools\adb.exe" set "ADB=C:\platform-tools\adb.exe"
exit /b 0
