@echo off
setlocal
cd /d "%~dp0"
if exist "nestofnet\dist\NestOfNET.exe" (
    start "" "nestofnet\dist\NestOfNET.exe"
    exit /b 0
)
echo NestOfNET.exe bulunamadi. Once: powershell -ExecutionPolicy Bypass -File nestofnet\build.ps1
pause
