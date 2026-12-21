@echo off
rem Bento Hub 16 - instalira ili nadogradjuje aplikaciju na tabletu (adb install -r: podaci ostaju).
rem Upotreba: install-app.bat          (varijanta nobt, za tablete bez Bluetooth-a)
rem           install-app.bat bt       (varijanta sa Bluetooth zvucnikom)
rem APK se trazi pored skripte, u ..\APK\ ili u build\ folderu repoa. Tablet: USB ili Wi-Fi (connect-tablet-wifi.bat).
setlocal EnableExtensions EnableDelayedExpansion
set "VAR=nobt"
if /i "%~1"=="bt" set "VAR=bt"
set "APK="
for %%D in ("%~dp0" "%~dp0..\APK\" "%~dp0..\..\build\") do if not defined APK if exist "%%~DBentoHub16-!VAR!.apk" set "APK=%%~DBentoHub16-!VAR!.apk"
if not defined APK (
  echo GRESKA: BentoHub16-!VAR!.apk nije pronadjen. Preuzmi ga sa GitHub Releases i stavi pored ove skripte.
  goto :end
)
call "%~dp0_adb.bat"
if not defined ADB (
  echo GRESKA: adb nije pronadjen. Instaliraj Android platform-tools i dodaj ga u PATH.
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
echo Instaliram !APK! ...
"%ADB%" !SEL! install -r "!APK!" > "%TEMP%\bento_install.txt" 2>&1
findstr /c:"Success" "%TEMP%\bento_install.txt" >nul
if errorlevel 1 (
  type "%TEMP%\bento_install.txt"
  echo GRESKA: instalacija nije uspela. Proveri USB kabl ili pokreni connect-tablet-wifi.bat.
  goto :end
)
"%ADB%" !SEL! shell am start -n io.github.bentohub/.ui.MainActivity >nul 2>&1
echo Gotovo: Bento Hub 16 (!VAR!) je instaliran i pokrenut.

:end
echo.
pause
exit /b 0
