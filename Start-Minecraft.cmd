@echo off
setlocal
cd /d "%~dp0"
copy /y "build\dev-next.jar" "run-local\mods\far-sound-1.21.1-0.1.0.jar" >nul
if errorlevel 1 (
  echo Close the previous Minecraft instance before using this launcher.
  pause
  exit /b 1
)
cd run-local
"C:\Program Files\Java\jdk-21\bin\java.exe" @../build/local/launch.args
if errorlevel 1 pause
