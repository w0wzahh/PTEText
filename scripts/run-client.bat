@echo off
rem Run the Swing client. Compiles once, then launches with plain java -
rem do NOT use mvn exec:java for this, it can kill the window thread
rem when main() returns (the window never appears or instantly dies).
cd /d "%~dp0\.."

if not exist target\classes\com\ptetext\client\gui\ApiClient.class (
    echo Compiling...
    call mvn -q compile dependency:copy-dependencies -DoutputDirectory=target/deps
    if errorlevel 1 (echo Build failed & pause & exit /b 1)
)
if not exist target\deps (
    echo Copying dependencies...
    call mvn -q dependency:copy-dependencies -DoutputDirectory=target/deps
)

rem Recompile cheaply every run so code edits are picked up
call mvn -q compile -o >nul 2>&1

start "PTEText client" javaw -cp "target\classes;target\deps\*" com.ptetext.client.gui.ApiClient
