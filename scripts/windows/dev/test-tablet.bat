@echo off
rem Bento Hub 16 - quick visual test: Bento, Mocha, Liquid and Tokyo Night themes, alarm, screensaver
rem and fonts (about 4 minutes, plays sound). Does not touch BentoBridge or the radio and writes nothing
rem to the app settings (preview_mode). Restores the tablet rotation at the end.
rem Results: ..\test-results\test-tablet and ..\screenshots\test-tablet when those folders exist next to
rem the scripts folder, otherwise test-tablet\ next to this script.
if /i not "%~1"=="run" (
  start "Bento Hub 16 - tablet test" cmd /k ""%~f0" run"
  exit /b 0
)
setlocal EnableExtensions EnableDelayedExpansion
cd /d "%~dp0"
set "HERE=%~dp0"
set "APKNAME=bento-hub-16-sr.apk"
call :paths test-tablet
set "LOG=%OUT%\run_log.txt"
set "PKG=io.github.bentohub"
set "ACT=io.github.bentohub/.ui.MainActivity"
echo [test-tablet] %date% %time% > "%LOG%"
echo.
echo  Bento Hub 16 - themes, UI, alarm and memory test. Plays sound, about 4 minutes. Do not touch the tablet.
echo.
if not defined APKDIR (
  echo  %APKNAME% not found next to this script, in ..\builds\ or in the repository build\ folder.
  goto :end
)

echo [1/7] adb and Wi-Fi ADB. If Wi-Fi fails, connect the USB cable...
echo STEP 1 >> "%LOG%"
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

echo [2/7] Installing the APK. App data is kept...
echo STEP 2 >> "%LOG%"
"%ADB%" !SEL! install -r "%APKDIR%%APKNAME%" > "%OUT%\install.txt" 2>&1
findstr /c:"Success" "%OUT%\install.txt" >nul
if errorlevel 1 (
  echo     Installation failed - see %OUT%\install.txt
  goto :end
)

"%ADB%" !SEL! shell ls -l /system/xbin/su /system/bin/su /sbin/su > "%OUT%\root_check.txt" 2>&1
echo [3/7] Landscape: Bento Alabaster and Bento Graphite, all 6 screens...
echo STEP 3 >> "%LOG%"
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
call :am --es preview_mode alabaster --es screen hub
call :wait 14
call :shot BA_hub
call :am --es screen tasks
call :wait 6
call :shot BA_tasks
call :am --es screen notes
call :wait 3
call :shot BA_notes
call :am --es screen audio_tab
call :wait 3
call :shot BA_audio
call :am --es screen focus
call :wait 3
call :shot BA_focus
call :am --es screen settings
call :wait 3
call :shot BA_settings
call :am --es preview_mode graphite --es screen hub
call :wait 6
call :shot BG_hub
call :am --es screen tasks
call :wait 3
call :shot BG_tasks
call :am --es screen notes
call :wait 3
call :shot BG_notes
call :am --es screen audio_tab
call :wait 3
call :shot BG_audio
call :am --es screen focus
call :wait 3
call :shot BG_focus
call :am --es screen settings
call :wait 3
call :shot BG_settings

echo [4/7] Portrait: Alabaster and Graphite - hub, audio, tasks, settings...
echo STEP 4 >> "%LOG%"
call :rot 0 0
call :wait 6
call :am --es preview_mode alabaster --es screen hub
call :wait 6
call :shot PA_hub
call :am --es screen audio_tab
call :wait 3
call :shot PA_audio
call :am --es screen tasks
call :wait 3
call :shot PA_tasks
call :am --es screen settings
call :wait 3
call :shot PA_settings
call :am --es preview_mode graphite --es screen hub
call :wait 6
call :shot PG_hub
call :am --es screen audio_tab
call :wait 3
call :shot PG_audio
call :am --es screen tasks
call :wait 3
call :shot PG_tasks
call :am --es screen settings
call :wait 3
call :shot PG_settings

echo [5/7] Night Amber, Mocha, Liquid, Tokyo Night, alarm and briefing...
echo STEP 5 >> "%LOG%"
call :rot 0 1
call :wait 5
call :am --es preview_mode night
call :wait 5
call :shot N_night_clock
call :am --es preview_mode mocha --ez nightclock false --es screen hub
call :wait 5
call :shot M_mocha_hub
call :am --es preview_mode light --es screen hub
call :wait 5
call :shot Q_liquid_hub
echo     Tokyo Night with the animated background, CPU sampled while it animates...
call :am --es preview_mode tokyo --es screen hub
call :wait 6
call :shot T_tokyo_hub
"%ADB%" !SEL! shell top -n 1 -m 8 > "%OUT%\top_tokyo.txt" 2>&1
call :am --es screen audio
call :wait 3
call :shot T_tokyo_audio
call :am --es screen tasks
call :wait 3
call :shot T_tokyo_tasks
call :am --es screen settings
call :wait 3
call :shot T_tokyo_settings
echo     Alarm: digital beep for 5 s at the current music volume - it should be audible - then stop...
call :am --es screen hub --ez alarm true --ez alarmTest true --ei alarm_src -11
call :wait 5
call :shot A_alarm_ringing
call :am --ez alarm_stop true
call :wait 2
call :am --ei tone_preview 0
call :wait 5
call :am --es preview_mode light --ez briefing true
call :wait 4
call :shot B_briefing
echo     Screensaver - light and dark - and fonts - Manrope, JetBrains Mono NFM...
call :am --ez briefing false --es preview_mode alabaster --ez nightclock true
call :wait 5
call :shot S_screensaver_light
call :am --ez nightclock false --es preview_mode graphite
call :wait 4
call :am --ez nightclock true
call :wait 5
call :shot S_screensaver_dark
call :am --ez nightclock false --es preview_font manrope --es preview_mode alabaster --es screen hub
call :wait 6
call :shot F_manrope_hub
call :am --es preview_font jetbrains --es preview_mode graphite --es screen hub
call :wait 6
call :shot F_jetbrains_hub
call :am --es preview_font off --es preview_mode alabaster --es screen settings
call :wait 5
call :shot F_inter_settings
call :am --ez briefing false --es preview_font off --es preview_mode off --es screen hub --ez heap true
call :wait 4
"%ADB%" !SEL! shell dumpsys meminfo %PKG% > "%OUT%\meminfo_end.txt" 2>&1
"%ADB%" !SEL! shell dumpsys gfxinfo %PKG% > "%OUT%\gfxinfo.txt" 2>&1
"%ADB%" !SEL! shell top -n 1 -m 8 > "%OUT%\top.txt" 2>&1

echo [6/7] Restoring the original rotation...
echo STEP 6 >> "%LOG%"
call :rot !AROT! 1

echo [7/7] logcat and BentoBridge status - read only...
echo STEP 7 >> "%LOG%"
"%ADB%" !SEL! logcat -d -v time > "%OUT%\logcat_full.txt" 2>&1
findstr /i /c:"BentoHub" /c:"FATAL" /c:"AndroidRuntime" /c:"recycled bitmap" /c:"OutOfMemory" /c:"OpenGLRenderer" /c:"alarm" "%OUT%\logcat_full.txt" > "%OUT%\logcat_app.txt"
findstr /i /c:"FATAL" /c:"recycled bitmap" /c:"OutOfMemory" "%OUT%\logcat_full.txt" > "%OUT%\errors.txt"
curl -s -m 3 http://127.0.0.1:47017/api/status > "%OUT%\bridge_status.txt" 2>&1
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
