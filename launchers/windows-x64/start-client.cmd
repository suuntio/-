@echo off
setlocal
chcp 65001 >nul

for %%I in ("%~dp0..\..") do set "APP_HOME=%%~fI"
set "CLIENT_JAR=%APP_HOME%\build\libs\messenger-client-1.1.0-windows-x64.jar"
set "CONFIG=%APP_HOME%\config\server.properties"
set "LOG_DIR=%APP_HOME%\logs"

set "JAVA_BIN="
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
if not exist "%CLIENT_JAR%" (
    echo Client JAR was not found: "%CLIENT_JAR%"
    pause
    exit /b 1
)

for %%I in ("%USERPROFILE%") do set "USER_PROFILE_SHORT=%%~sI"
set "FX_CACHE=%USER_PROFILE_SHORT%\AppData\Local\TcpLobbyMessenger\javafx-cache"
if not exist "%FX_CACHE%" mkdir "%FX_CACHE%"

"%JAVA_BIN%" ^
  "-Dfile.encoding=UTF-8" ^
  "-Djavafx.cachedir=%FX_CACHE%" ^
  "-Dmessenger.config=%CONFIG%" ^
  "-DlogFile=%LOG_DIR%\client-%RANDOM%.log" ^
  -jar "%CLIENT_JAR%"

echo.
echo Client stopped. Press any key to close this window.
pause >nul
endlocal
