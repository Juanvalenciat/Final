@echo off
setlocal
set "GRADLE_VERSION=8.9"
set "BOOTSTRAP_DIR=%USERPROFILE%\.gradle\ximba-bootstrap"
set "GRADLE_HOME=%BOOTSTRAP_DIR%\gradle-%GRADLE_VERSION%"
if not exist "%GRADLE_HOME%\bin\gradle.bat" (
  if not exist "%BOOTSTRAP_DIR%" mkdir "%BOOTSTRAP_DIR%"
  echo Descargando Gradle %GRADLE_VERSION%...
  powershell -NoProfile -ExecutionPolicy Bypass -Command "$ProgressPreference='SilentlyContinue'; Invoke-WebRequest 'https://services.gradle.org/distributions/gradle-%GRADLE_VERSION%-bin.zip' -OutFile '%BOOTSTRAP_DIR%\gradle.zip'; Expand-Archive -Force '%BOOTSTRAP_DIR%\gradle.zip' '%BOOTSTRAP_DIR%'; Remove-Item '%BOOTSTRAP_DIR%\gradle.zip'"
  if errorlevel 1 exit /b 1
)
call "%GRADLE_HOME%\bin\gradle.bat" %*
exit /b %ERRORLEVEL%
