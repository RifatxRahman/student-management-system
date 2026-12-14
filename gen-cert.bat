@echo off
chcp 65001 >nul
rem gen-cert.bat - SEC-03: self-signed TLS certificate বানায় (certs\server.crt, certs\server.key)।
rem আগেই থাকলে কিছু করে না। Docker লাগে (image: alpine/openssl)।

if exist "certs\server.crt" if exist "certs\server.key" (
    echo [INFO] TLS certificate আগেই আছে, নতুন করে বানানো হচ্ছে না।
    exit /b 0
)

if not exist "certs" mkdir "certs"

echo [INFO] self-signed TLS certificate তৈরি হচ্ছে...
docker run --rm -v "%CD%\certs:/certs" alpine/openssl req -x509 -nodes -newkey rsa:2048 -days 825 -keyout /certs/server.key -out /certs/server.crt -subj "/CN=localhost" -addext "subjectAltName=DNS:localhost,IP:127.0.0.1" >nul 2>&1
if errorlevel 1 (
    echo [ERROR] TLS certificate তৈরি করা যায়নি। Docker Desktop চালু আছে কি না দেখুন।
    exit /b 1
)

echo [INFO] TLS certificate তৈরি হয়েছে: certs\server.crt
exit /b 0
