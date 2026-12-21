@echo off
rem Bento Hub 16 - test: domaci radio (PC + tablet), budilnik, rotacija (uspravno). Oko 8 minuta.
rem Rezultati: REZULTATI_TESTOVA\test-radio-alarm (ili test-radio-alarm\ pored skripte). Na kraju vraca rotaciju tableta kako je bila.
if /i not "%~1"=="run" (
  start "Bento Hub 16 - test radija i budilnika" cmd /k ""%~f0" run"
  exit /b 0
)
setlocal EnableExtensions EnableDelayedExpansion
cd /d "%~dp0"
set "HERE=%~dp0"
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
echo  Bento Hub 16 v0.5.4 - test (~8 min). Ne diraj tablet.
echo.

echo [1/9] BentoBridge u stalnu lokaciju + autostart...
echo STEP 1 >> "%LOG%"
call "%TOOLS%install-bridge.bat" auto > "%OUT%\bridge_install.txt" 2>&1

echo [2/9] adb + Wi-Fi ADB...
echo STEP 2 >> "%LOG%"
call "%TOOLS%_adb.bat"
if not defined ADB (
  echo     adb nije pronadjen.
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
  echo     Tablet nije dostupan: !ST!  - izvuci i vrati USB kabl, pa pokreni ponovo.
  goto :end
)
echo SEL=!SEL! >> "%LOG%"
"%ADB%" devices -l > "%OUT%\adb_devices.txt" 2>&1

echo [3/9] Radio stanice (test sa PC-a)...
echo STEP 3 >> "%LOG%"
for /f "usebackq tokens=1,2 delims=|" %%A in ("%RC%") do (
  curl -s -m 2 --http0.9 -A "stagefright/1.2 (Linux;Android 4.1.1)" -o NUL -w "%%{http_code} %%{content_type}" "%%B" > "%OUT%\r.tmp" 2>nul
  set "R="
  set /p R=<"%OUT%\r.tmp"
  echo %%A = !R! = %%B>> "%OUT%\radio_test.txt"
)

echo [4/9] Instalacija nobt APK-a...
echo STEP 4 >> "%LOG%"
"%ADB%" !SEL! install -r "%APKDIR%BentoHub16-nobt.apk" > "%OUT%\install.txt" 2>&1
findstr /c:"Success" "%OUT%\install.txt" >nul
if errorlevel 1 (
  echo     Instalacija nije uspela - vidi %OUT%\install.txt
  goto :end
)

echo [5/9] Horizontalno: svi ekrani...
echo STEP 5 >> "%LOG%"
"%ADB%" !SEL! shell content query --uri content://settings/system > "%OUT%\rot_before.txt" 2>&1
set "AROT=1"
findstr /c:"name=accelerometer_rotation, value=0" "%OUT%\rot_before.txt" >nul
if not errorlevel 1 set "AROT=0"
echo AROT=!AROT! >> "%LOG%"
rem Na CMX Aquila: user_rotation 0 = uspravno, 1 = horizontalno
call :rot 0 1
"%ADB%" !SEL! logcat -c
"%ADB%" !SEL! shell input keyevent 82
"%ADB%" !SEL! shell am force-stop %PKG%
call :am --es screen hub --ez night false --ez nightclock false --ez briefing false --ez focusReset true
call :wait 20
call :shot L1_hub
call :am --es screen tasks
call :wait 6
call :shot L2_zadaci
call :am --es screen notes
call :wait 5
call :shot L3_beleske
call :am --es screen audio_pc
call :wait 5
call :shot L4_audio_pc
call :am --es screen audio_tab
call :wait 3
call :shot L5_audio_tab
call :am --es screen focus
call :wait 3
call :shot L6_fokus
call :am --es screen settings
call :wait 3
call :shot L7_podesavanja
call :am --ez night true --es screen hub
call :wait 5
call :shot L8_hub_noc
call :am --ez night false --ez nightclock true
call :wait 4
call :shot L9_nocni_sat
call :am --ez nightclock false

echo [6/9] Domaci radio na tabletu (14 stanica, ~4 min)...
echo STEP 6 >> "%LOG%"
"%ADB%" !SEL! logcat -d -v time > "%OUT%\logcat_horizontalno.txt" 2>&1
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
call :shot R1_radio_lista
call :am --es tabplay stop
"%ADB%" !SEL! logcat -d -v time > "%OUT%\radio_log.txt" 2>&1
echo     budilnik (test, bez promene jacine)
call :am --ez alarm true --ez alarmTest true
call :wait 10
call :shot A1_budilnik
call :am --es tabplay stop --ez briefing false

echo [7/9] Uspravno: svi ekrani...
echo STEP 7 >> "%LOG%"
call :rot 0 0
call :wait 6
call :am --es screen hub
call :wait 5
call :shot P1_hub
call :am --es screen tasks
call :wait 5
call :shot P2_zadaci
call :am --es screen notes
call :wait 4
call :shot P3_beleske
call :am --es screen audio_pc
call :wait 4
call :shot P4_audio_pc
call :am --es screen audio_tab
call :wait 3
call :shot P5_audio_tab
call :am --es screen focus
call :wait 3
call :shot P6_fokus
call :am --es screen settings
call :wait 3
call :shot P7_podesavanja
call :am --es screen hub --ez heap true
call :wait 3
"%ADB%" !SEL! shell dumpsys meminfo %PKG% > "%OUT%\meminfo_portrait.txt" 2>&1

echo [8/9] Vracam rotaciju kako je bila...
echo STEP 8 >> "%LOG%"
call :rot !AROT! 1
call :wait 5
call :am --es screen hub --ez heap true
call :wait 3

echo [9/9] logcat + meminfo + bridge log...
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
echo  GOTOVO. Javi developer-u da je test zavrsen.

:end
echo END %date% %time% >> "%LOG%"
echo.
echo  Mozes da zatvoris ovaj prozor.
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
rem Radi u oba rasporeda: repo (scripts\windows\dev) i licni folder (SKRIPTE_MOJ_PC pored APK\, REZULTATI_TESTOVA\,
rem SLIKEAPLIKACIJE_SKLONITI\). HERE je postavljen na vrhu (u potprogramu %%~dp0 nije pouzdan).
set "TOOLS=%HERE%"
if not exist "%TOOLS%_adb.bat" set "TOOLS=%HERE%..\"
set "APKDIR="
for %%D in ("%HERE%" "%HERE%..\APK\" "%HERE%..\..\..\build\") do if not defined APKDIR if exist "%%~DBentoHub16-nobt.apk" set "APKDIR=%%~D"
set "OUTROOT=%HERE%"
if exist "%HERE%..\REZULTATI_TESTOVA\" set "OUTROOT=%HERE%..\REZULTATI_TESTOVA\"
set "OUT=%OUTROOT%%~1"
if exist "%OUT%" rmdir /s /q "%OUT%" >nul 2>&1
if exist "%OUT%" set "OUT=%OUTROOT%%~1_%RANDOM%"
mkdir "%OUT%"
set "SHOTS=%OUT%"
if exist "%HERE%..\SLIKEAPLIKACIJE_SKLONITI\" set "SHOTS=%HERE%..\SLIKEAPLIKACIJE_SKLONITI\%~1"
if not exist "%SHOTS%" mkdir "%SHOTS%"
exit /b 0
