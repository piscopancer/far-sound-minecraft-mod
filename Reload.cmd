@echo off
cd /d "%~dp0"
"C:\Program Files\Java\jdk-21\bin\java.exe" --add-modules jdk.attach -jar build\reload.jar
if errorlevel 1 echo Update failed. See build\reload-error.log if present.
pause
