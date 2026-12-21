@echo off
rem Bento Hub 16 v0.4.0 - kompletan test (Faza 2 do kraja + Faze 3 i 4), oko 6 minuta.
rem Radi sam: premesta BentoBridge, ukljucuje ADB preko Wi-Fi-ja, testira radio stanice, instalira nobt APK,
rem testira sve ekrane online, gasi bridge za offline test, pa ga ponovo pali. Rezultati: folder out4.
if /i not "%~1"=="run" (
  start "Bento Hub 16 - Faza 4 test" cmd /k ""%~f0" run"
  exit /b 0
)
setlocal EnableExtensions EnableDelayedExpansion
cd /d "%~dp0"
set "OUT=%~dp0out4"
curl -s -m 3 -X POST http://127.0.0.1:47017/api/admin/quit >nul 2>&1
ping -n 4 127.0.0.1 >nul
if exist "%OUT%" rmdir /s /q "%OUT%" >nul 2>&1
if exist "%OUT%" set "OUT=%~dp0out4_%RANDOM%"
mkdir "%OUT%"
set "LOG=%OUT%\run_log.txt"
set "PKG=io.github.bentohub"
set "ACT=io.github.bentohub/.ui.MainActivity"
set "BR=%LOCALAPPDATA%\BentoBridge"
echo [Faza4] %date% %time% > "%LOG%"
echo.
echo  Bento Hub 16 v0.4.0 - test (~6 min). Ne diraj tablet.
echo.

echo [1/8] BentoBridge u stalnu lokaciju + autostart...
echo STEP 1 >> "%LOG%"
call "%~dp0BentoBridge_Instaliraj.bat" auto > "%OUT%\bridge_install.txt" 2>&1

echo [2/8] adb + Wi-Fi ADB...
echo STEP 2 >> "%LOG%"
call "%~dp0_adb.bat"
if not defined ADB (
  echo     adb nije pronadjen.
  goto :end
)
"%ADB%" start-server > "%OUT%\adb_server.txt" 2>&1
call "%~dp0adb_wifi.bat" auto > "%OUT%\adb_wifi.txt" 2>&1
set "IP=<lan-ip>"
if exist "%~dp0tablet_ip.txt" set /p IP=<"%~dp0tablet_ip.txt"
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

echo [3/8] Radio stanice (test sa PC-a)...
echo STEP 3 >> "%LOG%"
for /f "usebackq tokens=1,2 delims=|" %%A in ("%~dp0radio_kandidati.txt") do (
  curl -s -m 3 --http0.9 -A "stagefright/1.2 (Linux;Android 4.1.1)" -o NUL -w "%%{http_code} %%{content_type}" "%%B" > "%OUT%\r.tmp" 2>nul
  set "R="
  set /p R=<"%OUT%\r.tmp"
  echo %%A = !R! = %%B>> "%OUT%\radio_test.txt"
)

echo [4/8] Instalacija nobt APK-a...
echo STEP 4 >> "%LOG%"
"%ADB%" !SEL! install -r "%~dp0BentoHub16-nobt.apk" > "%OUT%\install.txt" 2>&1
findstr /c:"Success" "%OUT%\install.txt" >nul
if errorlevel 1 (
  echo     Instalacija nije uspela - vidi out4\install.txt
  goto :end
)

echo [5/8] Online test: svi ekrani...
echo STEP 5 >> "%LOG%"
"%ADB%" !SEL! logcat -c
"%ADB%" !SEL! shell input keyevent 82
"%ADB%" !SEL! shell am force-stop %PKG%
call :am --es screen hub --ez night false --ez nightclock false --ez briefing false --ez focusReset true
call :wait 22
call :shot 01_hub
call :am --ez briefing true
call :wait 3
call :shot 02_brifing
call :am --ez briefing false --es screen tasks
call :wait 7
call :shot 03_zadaci_gmail
call :am --es screen notes
call :wait 6
call :shot 04_beleske
call :am --es screen audio_pc
call :wait 6
call :shot 05_audio_pc
call :am --es screen audio_tab
call :wait 3
call :shot 06_audio_tab
call :am --es screen focus
call :wait 3
call :shot 07_fokus
call :am --es screen settings
call :wait 3
call :shot 08_podesavanja
call :am --ez nightclock true
call :wait 4
call :shot 09_nocni_sat
call :am --ez nightclock false --ez night true --es screen hub
call :wait 5
call :shot 10_hub_noc
call :am --ez night false --es screen audio_tab --es tabplay ambient
call :wait 6
call :shot 11_tab_ambijent
call :am --es tabplay radio:0
call :wait 14
call :shot 12_tab_radio
call :am --es tabplay stop --es screen hub
curl -s -m 3 http://127.0.0.1:47017/api/status > "%OUT%\bridge_status_online.txt" 2>&1
"%ADB%" !SEL! shell dumpsys meminfo %PKG% > "%OUT%\meminfo_online.txt" 2>&1

echo [6/8] Offline test: gasim BentoBridge...
echo STEP 6 >> "%LOG%"
curl -s -m 3 -X POST http://127.0.0.1:47017/api/admin/quit >nul 2>&1
call :wait 24
call :am --es screen hub --ez weatherDirect true
call :wait 16
call :shot 13_offline_hub
call :am --es screen notes --es quick Bento-test-offline-red-cekanja-slobodno-obrisi
call :wait 5
call :shot 14_offline_beleske
call :am --es screen audio_tab --es tabplay radio:0
call :wait 12
call :shot 15_offline_tab_radio
call :am --es tabplay stop
echo     Palim BentoBridge ponovo...
powershell -NoProfile -Command "Start-Process -FilePath '%BR%\.venv\Scripts\pythonw.exe' -ArgumentList ([char]34+'%BR%\bento_bridge.py'+[char]34) -WorkingDirectory '%BR%' -WindowStyle Hidden"
call :wait 28
call :am --es screen notes
call :wait 8
call :shot 16_online_outbox
call :am --es screen hub --ez heap true
call :wait 3

echo [7/8] Debloat audit (samo lista, nista se ne gasi)...
echo STEP 7 >> "%LOG%"
"%ADB%" !SEL! shell pm list packages -3 > "%OUT%\pkgs_user.txt" 2>&1
"%ADB%" !SEL! shell pm list packages -d > "%OUT%\pkgs_disabled.txt" 2>&1
"%ADB%" !SEL! shell pm list packages > "%OUT%\pkgs_all.txt" 2>&1
"%ADB%" !SEL! shell pm > "%OUT%\pm_usage.txt" 2>&1
"%ADB%" !SEL! shell dumpsys meminfo > "%OUT%\meminfo_all.txt" 2>&1

echo [8/8] logcat + meminfo + bridge log...
echo STEP 8 >> "%LOG%"
"%ADB%" !SEL! shell dumpsys meminfo %PKG% > "%OUT%\meminfo_end.txt" 2>&1
"%ADB%" !SEL! shell dumpsys gfxinfo %PKG% > "%OUT%\gfxinfo.txt" 2>&1
"%ADB%" !SEL! logcat -d -v time > "%OUT%\logcat_full.txt" 2>&1
findstr /i /c:"BentoHub" /c:"BentoBridge" /c:"BentoWeather" /c:"AndroidRuntime" /c:"FATAL" /c:"OutOfMemory" /c:"MediaPlayer" /c:"AudioTrack" "%OUT%\logcat_full.txt" > "%OUT%\logcat_app.txt"
curl -s -m 3 http://127.0.0.1:47017/api/status > "%OUT%\bridge_status_end.txt" 2>&1
if exist "%BR%\bridge.log" copy /y "%BR%\bridge.log" "%OUT%\bridge.log" >nul
if exist "%BR%\pip_log.txt" copy /y "%BR%\pip_log.txt" "%OUT%\pip_log.txt" >nul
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

:shot
"%ADB%" !SEL! shell screencap -p /sdcard/bh_%1.png
"%ADB%" !SEL! pull /sdcard/bh_%1.png "%OUT%\%1.png" >nul 2>&1
"%ADB%" !SEL! shell rm /sdcard/bh_%1.png
echo     screenshot %1
exit /b 0

:wait
set /a "_n=%1+1"
ping -n !_n! 127.0.0.1 >nul
exit /b 0
