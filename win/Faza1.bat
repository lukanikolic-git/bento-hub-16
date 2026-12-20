@echo off
rem Bento Hub 16 - Faza 1: dijagnostika PC + tableta, instalacija, test ekrana, logcat, meminfo.
rem Rezultati idu u folder "out" pored ove skripte. Traje oko 3 minuta.
if /i not "%~1"=="run" (
  start "Bento Hub 16 - Faza 1" cmd /k ""%~f0" run"
  exit /b 0
)
setlocal EnableExtensions EnableDelayedExpansion
cd /d "%~dp0"
set "OUT=%~dp0out"
if exist "%OUT%" rmdir /s /q "%OUT%"
mkdir "%OUT%"
set "LOG=%OUT%\run_log.txt"
set "PKG=io.github.bentohub"
set "ACT=io.github.bentohub/.ui.MainActivity"
echo [Bento Hub 16 - Faza 1] %date% %time% > "%LOG%"
echo.
echo  Bento Hub 16 - Faza 1 test. Ne diraj tablet ~3 minuta.
echo.

echo STEP [1/6] >> "%LOG%"
echo [1/6] Provera alata na PC-u...
call :pctools > "%OUT%\pc_tools.txt" 2>&1

echo STEP [2/6] >> "%LOG%"
echo [2/6] Trazim adb...
set "ADB="
for %%X in (adb.exe) do set "ADB=%%~$PATH:X"
if not defined ADB if exist "%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe" set "ADB=%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe"
if not defined ADB if defined ANDROID_HOME if exist "%ANDROID_HOME%\platform-tools\adb.exe" set "ADB=%ANDROID_HOME%\platform-tools\adb.exe"
if not defined ADB if defined ANDROID_SDK_ROOT if exist "%ANDROID_SDK_ROOT%\platform-tools\adb.exe" set "ADB=%ANDROID_SDK_ROOT%\platform-tools\adb.exe"
if not defined ADB if exist "C:\platform-tools\adb.exe" set "ADB=C:\platform-tools\adb.exe"
if not defined ADB if exist "C:\Android\platform-tools\adb.exe" set "ADB=C:\Android\platform-tools\adb.exe"
if not defined ADB for /f "delims=" %%F in ('dir /s /b "%USERPROFILE%\Downloads\adb.exe" 2^>nul') do if not defined ADB set "ADB=%%F"
if not defined ADB for /f "delims=" %%F in ('dir /s /b "%USERPROFILE%\.antigravity\adb.exe" 2^>nul') do if not defined ADB set "ADB=%%F"
if not defined ADB (
  echo ADB_NOT_FOUND >> "%LOG%"
  echo     adb nije pronadjen. Javi developer-u.
  goto :end
)
echo ADB=%ADB% >> "%LOG%"
"%ADB%" version > "%OUT%\adb_version.txt" 2>&1
"%ADB%" start-server >> "%LOG%" 2>&1
"%ADB%" devices -l > "%OUT%\adb_devices.txt" 2>&1
"%ADB%" get-state > "%OUT%\state.txt" 2>&1
set "STATE="
set /p STATE=<"%OUT%\state.txt"
echo STATE=!STATE! >> "%LOG%"
if /i not "!STATE!"=="device" (
  echo     Tablet nije spreman: !STATE!
  echo     Ukljuci USB debugging i prihvati RSA dijalog na tabletu, pa pokreni ponovo.
  goto :end
)

echo STEP [3/6] >> "%LOG%"
echo [3/6] Dijagnostika tableta...
call :devinfo > "%OUT%\device.txt" 2>&1
"%ADB%" shell dumpsys window > "%OUT%\dumpsys_window.txt" 2>&1

echo STEP [4/6] >> "%LOG%"
echo [4/6] Instalacija APK-a...
"%ADB%" install -r "%~dp0BentoHub16.apk" > "%OUT%\install.txt" 2>&1
findstr /c:"Success" "%OUT%\install.txt" >nul
if errorlevel 1 (
  echo INSTALL_FAILED >> "%LOG%"
  echo     Instalacija nije uspela. Javi developer-u.
  goto :end
)
echo INSTALL_OK >> "%LOG%"

echo STEP [5/6] >> "%LOG%"
echo [5/6] Test ekrana + screenshotovi...
"%ADB%" logcat -c
"%ADB%" shell am force-stop %PKG%
"%ADB%" shell am start -n %ACT% --es screen hub --ez night false --ez focusReset true > "%OUT%\am_start.txt" 2>&1
call :wait 9
call :shot 01_hub
"%ADB%" shell dumpsys meminfo %PKG% > "%OUT%\meminfo_start.txt" 2>&1
call :go notes 3
call :shot 02_beleske
call :go audio 3
call :shot 03_audio
call :go focus 3
call :shot 04_fokus
call :go settings 3
call :shot 05_settings
"%ADB%" shell am start -n %ACT% --es screen hub --ez night true >> "%OUT%\am_start.txt" 2>&1
call :wait 4
call :shot 06_hub_noc
"%ADB%" shell am start -n %ACT% --es screen focus --ez focus true >> "%OUT%\am_start.txt" 2>&1
call :wait 4
call :shot 07_fokus_noc_radi
"%ADB%" shell am start -n %ACT% --es screen settings --ez night false --ez focusReset true >> "%OUT%\am_start.txt" 2>&1
call :wait 3
call :shot 08_settings_dan
echo     Cekam 95 s da proverim auto-povratak u HUB...
call :wait 95
call :shot 09_posle_90s
"%ADB%" shell am start -n %ACT% --ez heap true >> "%OUT%\am_start.txt" 2>&1
call :wait 2

echo STEP [6/6] >> "%LOG%"
echo [6/6] meminfo + logcat...
"%ADB%" shell dumpsys meminfo %PKG% > "%OUT%\meminfo_end.txt" 2>&1
"%ADB%" shell dumpsys gfxinfo %PKG% > "%OUT%\gfxinfo.txt" 2>&1
"%ADB%" logcat -d -v time > "%OUT%\logcat_full.txt" 2>&1
findstr /i /c:"BentoHub" /c:"AndroidRuntime" /c:"FATAL" /c:"io.github.bentohub" /c:"OutOfMemory" "%OUT%\logcat_full.txt" > "%OUT%\logcat_app.txt"
echo DONE >> "%LOG%"
echo.
echo  GOTOVO. Javi developer-u da je test zavrsen.

:end
echo END %date% %time% >> "%LOG%"
echo.
echo  Mozes da zatvoris ovaj prozor.
exit /b 0

:go
"%ADB%" shell am start -n %ACT% --es screen %1 >> "%OUT%\am_start.txt" 2>&1
call :wait %2
exit /b 0

:shot
"%ADB%" shell screencap -p /sdcard/bh_%1.png
"%ADB%" pull /sdcard/bh_%1.png "%OUT%\%1.png" >nul 2>&1
"%ADB%" shell rm /sdcard/bh_%1.png
echo     screenshot %1
exit /b 0

:wait
set /a "_n=%1+1"
ping -n !_n! 127.0.0.1 >nul
exit /b 0

:devinfo
echo == getprop ==
for %%P in (ro.build.version.release ro.build.version.sdk ro.build.display.id ro.product.manufacturer ro.product.model ro.product.board ro.hardware ro.board.platform ro.sf.lcd_density dalvik.vm.heapsize dalvik.vm.heapgrowthlimit dalvik.vm.heapstartsize persist.sys.timezone ro.product.locale.language) do (
  for /f "delims=" %%V in ('call "%ADB%" shell getprop %%P') do echo %%P=%%V
)
echo.
echo == /proc/cpuinfo ==
"%ADB%" shell cat /proc/cpuinfo
echo.
echo == /proc/meminfo ==
"%ADB%" shell cat /proc/meminfo
echo.
echo == pm list features ==
"%ADB%" shell pm list features
echo.
echo == dumpsys battery ==
"%ADB%" shell dumpsys battery
echo.
echo == date / uptime ==
"%ADB%" shell date
"%ADB%" shell uptime
echo.
echo == df ==
"%ADB%" shell df
exit /b 0

:pctools
echo == Windows ==
ver
echo.
echo == java ==
java -version 2>&1
echo == javac ==
javac -version 2>&1
echo JAVA_HOME=%JAVA_HOME%
echo == .jdks ==
dir /b "%USERPROFILE%\.jdks" 2>&1
echo.
echo ANDROID_HOME=%ANDROID_HOME%
echo ANDROID_SDK_ROOT=%ANDROID_SDK_ROOT%
echo == %LOCALAPPDATA%\Android\Sdk ==
dir /b "%LOCALAPPDATA%\Android\Sdk" 2>&1
echo == platforms ==
dir /b "%LOCALAPPDATA%\Android\Sdk\platforms" 2>&1
echo == build-tools ==
dir /b "%LOCALAPPDATA%\Android\Sdk\build-tools" 2>&1
echo.
echo == gradle ==
where gradle 2>&1
dir /b "%USERPROFILE%\.gradle\wrapper\dists" 2>&1
echo.
echo == python ==
where python 2>&1
python --version 2>&1
py -0p 2>&1
echo.
echo == ffmpeg ==
where ffmpeg 2>&1
if not errorlevel 1 (
  ffmpeg -version > "%TEMP%\bh_ff.txt" 2>&1
  set "FFV="
  set /p FFV=<"%TEMP%\bh_ff.txt"
  echo !FFV!
)
echo.
echo == yt-dlp ==
where yt-dlp 2>&1
if not errorlevel 1 yt-dlp --version 2>&1
echo.
echo == winget ==
where winget 2>&1
exit /b 0
