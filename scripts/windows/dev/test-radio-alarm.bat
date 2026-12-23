@echo off
rem Bento Hub 16 - radio (PC and tablet), alarm and rotation test, about 8 minutes.
rem Reinstalls BentoBridge first (install-bridge.bat auto). Restores the tablet rotation at the end.
rem Results: ..\test-results\test-radio-alarm and ..\screenshots\test-radio-alarm when those folders
rem exist next to the scripts folder, otherwise test-radio-alarm\ next to this script.
if /i not "%~1"=="run" (
  start "Bento Hub 16 - radio and alarm test" cmd /k ""%~f0" run"
  exit /b 0
)
setlocal EnableExtensions EnableDelayedExpansion
cd /d "%~dp0"
set "HERE=%~dp0"
set "APKNAME=bento-hub-16-sr.apk"
curl -s -m 3 -X POST http://127.0.0.1:47017/api/admin/quit >nul 2>&1
ping -n 4 127.0.0.1 >nul
call :paths test-radio-alarm
set "RC=%HERE%radio-candidates.txt"
set "LOG=%OUT%\run_log.txt"
set "PKG=io.github.bentohub"
set "ACT=io.github.bentohub/.ui.MainActivity"
set "BR=%LOCALAPPDATA%\BentoBridge"
echo [test-radio-alarm] %date% %time% > "%LOG%"
echo.
echo  Bento Hub 16 - radio and alarm test, about 8 minutes. Do not touch the tablet.
echo.
if not defined APKDIR (
  echo  %APKNAME% not found next to this script, in ..\builds\ or in the repository build\ folder.
  goto :end
)

echo [1/9] Installing BentoBridge with autostart...
echo STEP 1 >> "%LOG%"
call "%TOOLS%install-bridge.bat" auto > "%OUT%\bridge_install.txt" 2>&1

echo [2/9] adb and Wi-Fi ADB...
echo STEP 2 >> "%LOG%"
call "%TOOLS%find-adb.bat" quiet
if not defined ADB (
  echo     adb not found.
  goto :end
)
"%ADB%" start-server > "%OUT%\adb_server.txt" 2>&1
call "%TOOLS%connect-tablet-wifi.bat" auto > "%OUT%\adb_wifi.txt" 2>&1
set "IP=0.0.0.0"
if exist "%TOOLS%tablet_ip.txt" set /p IP=<"%TOOLS%tablet_ip.txt"
set "SEL=-s !IP!:5555"
"%ADB%" !SEL! get-state > "%OUT%\state.txt" 2>&1
set "ST="
set /p ST=<"%OUT%\state.txt"
if /i not "!ST!"=="device" (
  set "SEL=-d"
  "%ADB%" -d get-state > "%OUT%\state.txt" 2>&1
  set "ST="
  set /p ST=<"%OUT%\state.txt"
)
if /i not "!ST!"=="device" (
  echo     Tablet not reachable: !ST!  - unplug and reconnect the USB cable, then run this again.
  goto :end
)
echo SEL=!SEL! >> "%LOG%"
"%ADB%" devices -l > "%OUT%\adb_devices.txt" 2>&1

echo [3/9] Radio stations, checked from the PC...
echo STEP 3 >> "%LOG%"
for /f "usebackq tokens=1,2 delims=|" %%A in ("%RC%") do (
  curl -s -m 2 --http0.9 -A "stagefright/1.2 (Linux;Android 4.1.1)" -o NUL -w "%%{http_code} %%{content_type}" "%%B" > "%OUT%\r.tmp" 2>nul
  set "R="
  set /p R=<"%OUT%\r.tmp"
  echo %%A = !R! = %%B>> "%OUT%\radio_test.txt"
)

echo [4/9] Installing the APK...
echo STEP 4 >> "%LOG%"
"%ADB%" !SEL! install -r "%APKDIR%%APKNAME%" > "%OUT%\install.txt" 2>&1
findstr /c:"Success" "%OUT%\install.txt" >nul
if errorlevel 1 (
  echo     Installation failed - see %OUT%\install.txt
  goto :end
)

echo [5/9] Landscape: all screens...
echo STEP 5 >> "%LOG%"
"%ADB%" !SEL! shell content query --uri content://settings/system > "%OUT%\rot_before.txt" 2>&1
set "AROT=1"
findstr /c:"name=accelerometer_rotation, value=0" "%OUT%\rot_before.txt" >nul
if not errorlevel 1 set "AROT=0"
echo AROT=!AROT! >> "%LOG%"
rem user_rotation on the reference tablet: 0 = portrait, 1 = landscape
call :rot 0 1
"%ADB%" !SEL! logcat -c
"%ADB%" !SEL! shell input keyevent 82
"%ADB%" !SEL! shell am force-stop %PKG%
call :am --es screen hub --ez night false --ez nightclock false --ez briefing false --ez focusReset true
call :wait 20
call :shot L1_hub
call :am --es screen tasks
call :wait 6
call :shot L2_tasks
call :am --es screen notes
call :wait 5
call :shot L3_notes
call :am --es screen audio_pc
call :wait 5
call :shot L4_audio_pc
call :am --es screen audio_tab
call :wait 3
call :shot L5_audio_tab
call :am --es screen focus
call :wait 3
call :shot L6_focus
call :am --es screen settings
call :wait 3
call :shot L7_settings
call :am --ez night true --es screen hub
call :wait 5
call :shot L8_hub_night
call :am --ez night false --ez nightclock true
call :wait 4
call :shot L9_night_clock
call :am --ez nightclock false

echo [6/9] Radio on the tablet, 14 stations, about 4 minutes...
echo STEP 6 >> "%LOG%"
"%ADB%" !SEL! logcat -d -v time > "%OUT%\logcat_landscape.txt" 2>&1
"%ADB%" !SEL! logcat -c
call :am --es screen audio_tab
call :radio 0
call :radio 1
call :radio 2
call :radio 3
call :radio 4
call :radio 5
call :radio 6
call :radio 7
call :radio 8
call :radio 9
call :radio 10
call :radio 11
call :radio 12
call :radio 13
call :shot R1_radio_list
call :am --es tabplay stop
"%ADB%" !SEL! logcat -d -v time > "%OUT%\radio_log.txt" 2>&1
echo     Alarm test - the system volume is not changed...
call :am --ez alarm true --ez alarmTest true
call :wait 10
call :shot A1_alarm
call :am --es tabplay stop --ez briefing false

echo [7/9] Portrait: all screens...
echo STEP 7 >> "%LOG%"
call :rot 0 0
call :wait 6
call :am --es screen hub
call :wait 5
call :shot P1_hub
call :am --es screen tasks
call :wait 5
call :shot P2_tasks
call :am --es screen notes
call :wait 4
call :shot P3_notes
call :am --es screen audio_pc
call :wait 4
call :shot P4_audio_pc
call :am --es screen audio_tab
call :wait 3
call :shot P5_audio_tab
call :am --es screen focus
call :wait 3
call :shot P6_focus
call :am --es screen settings
call :wait 3
call :shot P7_settings
call :am --es screen hub --ez heap true
call :wait 3
"%ADB%" !SEL! shell dumpsys meminfo %PKG% > "%OUT%\meminfo_portrait.txt" 2>&1

echo [8/9] Restoring the original rotation...
echo STEP 8 >> "%LOG%"
call :rot !AROT! 1
call :wait 5
call :am --es screen hub --ez heap true
call :wait 3

echo [9/9] logcat, meminfo and the BentoBridge log...
echo STEP 9 >> "%LOG%"
"%ADB%" !SEL! shell dumpsys meminfo %PKG% > "%OUT%\meminfo_end.txt" 2>&1
"%ADB%" !SEL! shell dumpsys gfxinfo %PKG% > "%OUT%\gfxinfo.txt" 2>&1
"%ADB%" !SEL! shell top -n 1 -m 8 > "%OUT%\top.txt" 2>&1
"%ADB%" !SEL! logcat -d -v time > "%OUT%\logcat_full.txt" 2>&1
findstr /i /c:"BentoHub" /c:"AndroidRuntime" /c:"FATAL" /c:"OutOfMemory" /c:"MediaPlayer" /c:"AudioTrack" "%OUT%\logcat_full.txt" > "%OUT%\logcat_app.txt"
curl -s -m 3 http://127.0.0.1:47017/api/status > "%OUT%\bridge_status_end.txt" 2>&1
if exist "%BR%\bridge.log" copy /y "%BR%\bridge.log" "%OUT%\bridge.log" >nul
echo DONE >> "%LOG%"
echo.
echo  Done. Results: %OUT%
echo        Screenshots: %SHOTS%

:end
echo END %date% %time% >> "%LOG%"
echo.
echo  You can close this window.
exit /b 0

:am
"%ADB%" !SEL! shell am start -n %ACT% %* >> "%OUT%\am_start.txt" 2>&1
exit /b 0

:rot
"%ADB%" !SEL! shell content insert --uri content://settings/system --bind name:s:accelerometer_rotation --bind value:i:%1 >> "%OUT%\rot.txt" 2>&1
"%ADB%" !SEL! shell content insert --uri content://settings/system --bind name:s:user_rotation --bind value:i:%2 >> "%OUT%\rot.txt" 2>&1
exit /b 0

:radio
call :am --es tabplay radio:%1
call :wait 17
echo     radio %1
exit /b 0

:shot
"%ADB%" !SEL! shell screencap -p /sdcard/bh_%1.png
"%ADB%" !SEL! pull /sdcard/bh_%1.png "%SHOTS%\%1.png" >nul 2>&1
"%ADB%" !SEL! shell rm /sdcard/bh_%1.png
echo     screenshot %1
exit /b 0

:wait
set /a "_n=%1+1"
ping -n !_n! 127.0.0.1 >nul
exit /b 0

:paths
rem Works in two layouts: the repository (scripts\windows\dev) and a local copy where the scripts
rem folder sits next to builds\, test-results\ and screenshots\. TOOLS is the folder that holds
rem find-adb.bat. HERE is set at the top because the script path is not reliable in a subroutine.
set "TOOLS=%HERE%"
if not exist "%TOOLS%find-adb.bat" set "TOOLS=%HERE%..\"
set "APKDIR="
for %%G in ("%HERE%" "%TOOLS%..\builds\" "%TOOLS%..\..\build\") do if not defined APKDIR if exist "%%~G%APKNAME%" set "APKDIR=%%~G"
set "OUTROOT=%HERE%"
if exist "%TOOLS%..\test-results\" set "OUTROOT=%TOOLS%..\test-results\"
set "OUT=%OUTROOT%%~1"
if exist "%OUT%" rmdir /s /q "%OUT%" >nul 2>&1
if exist "%OUT%" set "OUT=%OUTROOT%%~1_%RANDOM%"
mkdir "%OUT%"
set "SHOTS=%OUT%"
if exist "%TOOLS%..\screenshots\" set "SHOTS=%TOOLS%..\screenshots\%~1"
if not exist "%SHOTS%" mkdir "%SHOTS%"
exit /b 0
