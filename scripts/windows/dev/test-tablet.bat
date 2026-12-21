@echo off
rem Bento Hub 16 v0.9.1 - BRZ vizuelni test Bento + Mocha + Liquid + Tokyo Night + budilnik, oko 2-3 minuta.
rem Ne dira BentoBridge i ne testira radio. Ne upisuje nista u podesavanja aplikacije (preview_mode).
rem Na kraju vraca rotaciju tableta kako je bila. Rezultati: REZULTATI_TESTOVA\test-tablet (ili test-tablet\ pored skripte), slike u SLIKEAPLIKACIJE_SKLONITI\test-tablet.
if /i not "%~1"=="run" (
  start "Bento Hub 16 - test tableta" cmd /k ""%~f0" run"
  exit /b 0
)
setlocal EnableExtensions EnableDelayedExpansion
cd /d "%~dp0"
set "HERE=%~dp0"
call :paths test-tablet
set "LOG=%OUT%\run_log.txt"
set "PKG=io.github.bentohub"
set "ACT=io.github.bentohub/.ui.MainActivity"
echo [test-tablet] %date% %time% > "%LOG%"
echo.
echo  Bento Hub 16 v0.9.1 - test tema, UI, budilnika i memorije (CUJE SE ZVUK) (~4 min). Ne diraj tablet.
echo.

echo [1/7] adb + Wi-Fi ADB (ako Wi-Fi pukne, ukljuci USB kabl)...
echo STEP 1 >> "%LOG%"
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


echo [2/7] Instalacija nobt APK-a (install -r, podaci ostaju)...
echo STEP 2 >> "%LOG%"
"%ADB%" !SEL! install -r "%APKDIR%BentoHub16-nobt.apk" > "%OUT%\install.txt" 2>&1
findstr /c:"Success" "%OUT%\install.txt" >nul
if errorlevel 1 (
  echo     Instalacija nije uspela - vidi %OUT%\install.txt
  goto :end
)

"%ADB%" !SEL! shell ls -l /system/xbin/su /system/bin/su /sbin/su > "%OUT%\root_provera.txt" 2>&1
echo [3/7] Horizontalno: Bento Alabaster i Bento Graphite, svih 6 ekrana...
echo STEP 3 >> "%LOG%"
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
call :am --es preview_mode alabaster --es screen hub
call :wait 14
call :shot BA_hub
call :am --es screen tasks
call :wait 6
call :shot BA_zadaci
call :am --es screen notes
call :wait 3
call :shot BA_beleske
call :am --es screen audio_tab
call :wait 3
call :shot BA_audio
call :am --es screen focus
call :wait 3
call :shot BA_fokus
call :am --es screen settings
call :wait 3
call :shot BA_podesavanja
call :am --es preview_mode graphite --es screen hub
call :wait 6
call :shot BG_hub
call :am --es screen tasks
call :wait 3
call :shot BG_zadaci
call :am --es screen notes
call :wait 3
call :shot BG_beleske
call :am --es screen audio_tab
call :wait 3
call :shot BG_audio
call :am --es screen focus
call :wait 3
call :shot BG_fokus
call :am --es screen settings
call :wait 3
call :shot BG_podesavanja

echo [4/7] Uspravno: Alabaster i Graphite (HUB, AUDIO, ZADACI, PODESAVANJA)...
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
call :shot PA_zadaci
call :am --es screen settings
call :wait 3
call :shot PA_podesavanja
call :am --es preview_mode graphite --es screen hub
call :wait 6
call :shot PG_hub
call :am --es screen audio_tab
call :wait 3
call :shot PG_audio
call :am --es screen tasks
call :wait 3
call :shot PG_zadaci
call :am --es screen settings
call :wait 3
call :shot PG_podesavanja

echo [5/7] Night Amber, Mocha, Liquid, Tokyo Night, budilnik i brifing...
echo STEP 5 >> "%LOG%"
call :rot 0 1
call :wait 5
call :am --es preview_mode night
call :wait 5
call :shot N_nocni_sat
call :am --es preview_mode mocha --ez nightclock false --es screen hub
call :wait 5
call :shot M_mocha_hub
call :am --es preview_mode light --es screen hub
call :wait 5
call :shot Q_liquid_hub
echo     Tokyo Night (i3/Wayland stil, ziva pozadina) + CPU dok se animira...
call :am --es preview_mode tokyo --es screen hub
call :wait 6
call :shot T_tokyo_hub
"%ADB%" !SEL! shell top -n 1 -m 8 > "%OUT%\top_tokyo.txt" 2>&1
call :am --es screen audio
call :wait 3
call :shot T_tokyo_audio
call :am --es screen tasks
call :wait 3
call :shot T_tokyo_zadaci
call :am --es screen settings
call :wait 3
call :shot T_tokyo_podesavanja
echo     budilnik: Digitalni bip 5 s na trenutnoj jacini muzike (treba da se CUJE), pa Ugasi...
call :am --es screen hub --ez alarm true --ez alarmTest true --ei alarm_src -11
call :wait 5
call :shot A_budilnik_zvoni
call :am --ez alarm_stop true
call :wait 2
call :am --ei tone_preview 0
call :wait 5
call :am --es preview_mode light --ez briefing true
call :wait 4
call :shot B_brifing
echo     cuvar ekrana (svetli, tamni) i fontovi (Manrope, JetBrains Mono NFM)...
call :am --ez briefing false --es preview_mode alabaster --ez nightclock true
call :wait 5
call :shot S_cuvar_svetli
call :am --ez nightclock false --es preview_mode graphite
call :wait 4
call :am --ez nightclock true
call :wait 5
call :shot S_cuvar_tamni
call :am --ez nightclock false --es preview_font manrope --es preview_mode alabaster --es screen hub
call :wait 6
call :shot F_manrope_hub
call :am --es preview_font jetbrains --es preview_mode graphite --es screen hub
call :wait 6
call :shot F_jetbrains_hub
call :am --es preview_font off --es preview_mode alabaster --es screen settings
call :wait 5
call :shot F_inter_podesavanja
call :am --ez briefing false --es preview_font off --es preview_mode off --es screen hub --ez heap true
call :wait 4
"%ADB%" !SEL! shell dumpsys meminfo %PKG% > "%OUT%\meminfo_end.txt" 2>&1
"%ADB%" !SEL! shell dumpsys gfxinfo %PKG% > "%OUT%\gfxinfo.txt" 2>&1
"%ADB%" !SEL! shell top -n 1 -m 8 > "%OUT%\top.txt" 2>&1

echo [6/7] Vracam rotaciju kako je bila...
echo STEP 6 >> "%LOG%"
call :rot !AROT! 1

echo [7/7] logcat + BentoBridge status (samo citanje)...
echo STEP 7 >> "%LOG%"
"%ADB%" !SEL! logcat -d -v time > "%OUT%\logcat_full.txt" 2>&1
findstr /i /c:"BentoHub" /c:"FATAL" /c:"AndroidRuntime" /c:"recycled bitmap" /c:"OutOfMemory" /c:"OpenGLRenderer" /c:"alarm" "%OUT%\logcat_full.txt" > "%OUT%\logcat_app.txt"
findstr /i /c:"FATAL" /c:"recycled bitmap" /c:"OutOfMemory" "%OUT%\logcat_full.txt" > "%OUT%\greske.txt"
curl -s -m 3 http://127.0.0.1:47017/api/status > "%OUT%\bridge_status.txt" 2>&1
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
