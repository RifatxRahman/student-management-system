#!/usr/bin/env bash
# gen-cert.sh - SEC-03: self-signed TLS certificate বানায় (certs/server.crt, certs/server.key)।
# আগেই থাকলে কিছু করে না। Docker লাগে (image: alpine/openssl)।

set -e

if [ -f certs/server.crt ] && [ -f certs/server.key ]; then
    echo "[INFO] TLS certificate আগেই আছে (certs/server.crt), নতুন করে বানানো হচ্ছে না।"
    exit 0
fi

mkdir -p certs

# Git Bash-এ /d/... না দিয়ে D:/... পাঠাতে হয়, তাই pwd -W চেষ্টা করা হয়।
host_dir=$(pwd -W 2>/dev/null || pwd)

echo "[INFO] self-signed TLS certificate তৈরি হচ্ছে..."
# MSYS2_ARG_CONV_EXCL='*': Git Bash যেন /certs/server.key-কে Windows path বানিয়ে না দেয়।
if ! MSYS2_ARG_CONV_EXCL='*' docker run --rm -v "$host_dir/certs:/certs" alpine/openssl req -x509 -nodes -newkey rsa:2048 \
        -days 825 -keyout /certs/server.key -out /certs/server.crt \
        -subj "/CN=localhost" -addext "subjectAltName=DNS:localhost,IP:127.0.0.1" >/dev/null 2>&1; then
    echo "[ERROR] TLS certificate তৈরি করা যায়নি। Docker Desktop চালু আছে কি না দেখুন।"
    exit 1
fi

echo "[INFO] TLS certificate তৈরি হয়েছে: certs/server.crt"
