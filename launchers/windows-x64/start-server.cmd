@echo off
setlocal
chcp 65001 >nul

for %%I in ("%~dp0..\..") do set "APP_HOME=%%~fI"
set "SERVER_JAR=%APP_HOME%\build\libs\messenger-server-1.1.0-all.jar"
set "CONFIG=%APP_HOME%\config\server.properties"
set "LOG_DIR=%APP_HOME%\logs"
set "JAVA_BIN="
set "SERVER_HOST=%~1"
set "SERVER_PORT=%~2"
set "NETWORK_ARGS="
if defined SERVER_HOST set "NETWORK_ARGS=--host %SERVER_HOST%"
if defined SERVER_PORT set "NETWORK_ARGS=%NETWORK_ARGS% --port %SERVER_PORT%"

if not defined JAVA_BIN if exist "%USERPROFILE%\.gradle\jdks\eclipse_adoptium-17-amd64-windows.2\bin\java.exe" set "JAVA_BIN=%USERPROFILE%\.gradle\jdks\eclipse_adoptium-17-amd64-windows.2\bin\java.exe"
if not defined JAVA_BIN if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" set "JAVA_BIN=%JAVA_HOME%\bin\java.exe"
if not defined JAVA_BIN for /f "delims=" %%J in ('where java.exe 2^>nul') do if not defined JAVA_BIN set "JAVA_BIN=%%J"

if not defined JAVA_BIN (
    echo Java 17 or newer was not found. Install a 64-bit JDK and try again.
    pause
    exit /b 1
)
if not exist "%LOG_DIR%" mkdir "%LOG_DIR%"
set "JAVA_INFO=%LOG_DIR%\.java-version-%RANDOM%.tmp"
"%JAVA_BIN%" -XshowSettings:properties -version > "%JAVA_INFO%" 2>&1
set "JAVA_VERSION="
for /f "tokens=3" %%V in ('findstr /C:"java.version =" "%JAVA_INFO%"') do set "JAVA_VERSION=%%V"
del /q "%JAVA_INFO%" >nul 2>&1
for /f "tokens=1 delims=." %%M in ("%JAVA_VERSION%") do set "JAVA_MAJOR=%%M"
if not defined JAVA_MAJOR (
    echo Unable to determine the Java version: "%JAVA_BIN%"
    pause
    exit /b 1
)
if %JAVA_MAJOR% LSS 17 (
    echo Java 17 or newer is required. Found Java %JAVA_VERSION% at "%JAVA_BIN%"
    pause
    exit /b 1
)
if not exist "%SERVER_JAR%" (
    echo Server JAR was not found: "%SERVER_JAR%"
    pause
    exit /b 1
)
"%JAVA_BIN%" ^
  "-Dfile.encoding=UTF-8" ^
  "-DlogFile=%LOG_DIR%\server.log" ^
  -jar "%SERVER_JAR%" ^
  --config "%CONFIG%" %NETWORK_ARGS%

echo.
echo Server stopped. Press any key to close this window.
pause >nul
endlocal
