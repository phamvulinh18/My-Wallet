@echo off
chcp 65001 >nul
title My Wallet - TCP Socket Server (Port 9090) & MySQL
echo [1/3] Giai phong cong 8888 / 9090 neu dang chay nen...
for /f "tokens=5" %%a in ('netstat -ano ^| findstr ":9090 " ^| findstr LISTENING') do taskkill /F /PID %%a >nul 2>&1
for /f "tokens=5" %%a in ('netstat -ano ^| findstr ":8888 " ^| findstr LISTENING') do taskkill /F /PID %%a >nul 2>&1

echo [2/3] Map cong TCP Socket cho thiet bi Android (ADB reverse)...
if exist "%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe" (
    for /f "tokens=1,2" %%d in ('"%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe" devices') do (
        if "%%e"=="device" (
            "%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe" -s %%d reverse tcp:9090 tcp:9090 >nul 2>&1
            "%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe" -s %%d reverse tcp:8888 tcp:8888 >nul 2>&1
            echo   - Da map TCP 9090 & 8888 cho %%d
        )
    )
)

echo [3/3] Khoi chay chuong trinh Java Desktop TCP Server (ServerSocket :9090)...
cd /d f:\my-wallet\backend
java -jar f:\my-wallet\backend\target\my-wallet-backend-0.0.1-SNAPSHOT.jar
pause
