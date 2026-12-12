@echo off
call "%~dp0gradlew.bat" assembleDebug
if errorlevel 1 exit /b 1
echo.
echo APK generado en app\build\outputs\apk\debug\app-debug.apk
