@echo off
chcp 65001 >nul
echo ==========================================================
echo   School Management System - Docker Production Launcher
echo ==========================================================

if not exist .env (
    if exist .env.example (
        echo [INFO] .env ফাইল পাওয়া যায়নি, .env.example থেকে কপি করা হচ্ছে...
        copy .env.example .env
        call :write_random_jwt_secret
    ) else (
        echo [ERROR] .env বা .env.example ফাইল পাওয়া যায়নি!
        pause
        exit /b 1
    )
)

rem SEC-03: TLS certificate না থাকলে self-signed বানানো হয় (certs\server.crt)
call gen-cert.bat
if errorlevel 1 (
    echo [ERROR] TLS certificate তৈরি করা যায়নি। Docker Desktop চালু আছে কি না দেখুন।
    pause
    exit /b 1
)

echo [INFO] ডকার কন্টেইনারগুলো বিল্ড ও চালু করা হচ্ছে...
docker compose up -d --build

if %ERRORLEVEL% EQU 0 (
    echo.
    echo [SUCCESS] সিস্টেম সফলভাবে ব্যাকগ্রাউন্ডে চালু হয়েছে!
    echo ব্রাউজারে খুলুন: https://localhost
    echo লগ দেখতে কমান্ড: docker compose logs -f
    echo বন্ধ করতে কমান্ড: docker compose down
) else (
    echo.
    echo [ERROR] ডকার স্টার্ট হতে সমস্যা হয়েছে। Docker Desktop চালু আছে কি না পরীক্ষা করুন।
)
pause
exit /b 0

:write_random_jwt_secret
rem SEC-01: প্রতিটি ইনস্টলে আলাদা random JWT secret (৩২ বাইট = ৬৪ hex অক্ষর)
echo [INFO] নতুন random JWT secret তৈরি হচ্ছে...
set "NEW_JWT_SECRET="
for /f "delims=" %%s in ('powershell -NoProfile -Command "-join (0..31).ForEach({ '{0:x2}' -f (Get-Random -Maximum 256) })"') do set "NEW_JWT_SECRET=%%s"
if "%NEW_JWT_SECRET%"=="" (
    echo [ERROR] random JWT secret তৈরি করা যায়নি। .env ফাইলে JWT_SECRET নিজে সেট করুন।
    exit /b 1
)
powershell -NoProfile -Command "$p=(Resolve-Path .env).Path; $t=[System.IO.File]::ReadAllText($p); $t=[regex]::Replace($t, '(?m)^JWT_SECRET=[^\r\n]*', 'JWT_SECRET=%NEW_JWT_SECRET%'); [System.IO.File]::WriteAllText($p, $t)"
echo [INFO] JWT_SECRET .env ফাইলে লেখা হয়েছে।
exit /b 0
