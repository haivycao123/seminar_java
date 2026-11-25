@echo off
setlocal
@rem UTF-8 for the Windows console. JVM stdout/stderr use .mvn/jvm.config.
chcp 65001 >nul 2>nul
pushd "%~dp0"
set "DEMO_ARGS=%*"
if not defined DEMO_ARGS set "DEMO_ARGS=help"
if exist "%~dp0.maven-cache\" (
    call "%~dp0mvnw.cmd" -q --no-transfer-progress "-Dmaven.repo.local=%~dp0.maven-cache" compile exec:java "-Dexec.args=%DEMO_ARGS%"
) else (
    call "%~dp0mvnw.cmd" -q --no-transfer-progress compile exec:java "-Dexec.args=%DEMO_ARGS%"
)
set "DEMO_EXIT=%ERRORLEVEL%"
popd
exit /b %DEMO_EXIT%
