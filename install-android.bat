@echo off
REM Builds the testClaude app and installs it on a USB-connected Android phone.
cd /d "%~dp0"

echo === Checking for a connected phone ===
adb devices
adb get-state >nul 2>&1
if errorlevel 1 (
  echo.
  echo No phone found. On the phone: enable Developer options and USB debugging,
  echo plug it in, and tap "Allow" on the USB debugging prompt. Then run this again.
  pause
  exit /b 1
)

echo.
echo === Installing JavaScript dependencies ===
call npm install
if errorlevel 1 goto :fail

echo.
echo === Building and installing on the phone ===
call npx react-native run-android
if errorlevel 1 goto :fail

echo.
echo Done! The app should now be open on your phone.
echo Keep the Metro window open while using this debug build.
pause
exit /b 0

:fail
echo.
echo Something failed - copy the error above and paste it to Claude.
pause
exit /b 1
