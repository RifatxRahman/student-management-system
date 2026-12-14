#!/usr/bin/env bash
# start.sh - স্কুল ম্যানেজমেন্ট সিস্টেম ওয়ান-ক্লিক স্টার্ট স্ক্রিপ্ট (Linux / macOS)

set -e

echo "=========================================================="
echo "  School Management System - Docker Production Launcher   "
echo "=========================================================="

if [ ! -f .env ]; then
    if [ -f .env.example ]; then
        echo "[INFO] .env ফাইল পাওয়া যায়নি, .env.example থেকে কপি করা হচ্ছে..."
        cp .env.example .env
# SEC-01: random JWT secret (32 bytes = 64 hex chars)
secret=$(openssl rand -hex 32 2>/dev/null || od -An -tx1 -N 32 /dev/urandom | tr -d ' \n')
        sed "s/^JWT_SECRET=.*/JWT_SECRET=$secret/" .env > .env.tmp && mv .env.tmp .env
echo "[INFO] random JWT_SECRET .env ফাইলে লেখা হয়েছে।"
    else
        echo "[ERROR] .env বা .env.example ফাইল পাওয়া যায়নি!"
        exit 1
    fi
fi

# SEC-03: TLS certificate না থাকলে self-signed বানানো হয় (certs/server.crt)
bash ./gen-cert.sh || { echo "[ERROR] TLS certificate তৈরি করা যায়নি। Docker Desktop চালু আছে কি না দেখুন।"; exit 1; }

echo "[INFO] ডকার কন্টেইনারগুলো বিল্ড ও চালু করা হচ্ছে..."
docker compose up -d --build

echo ""
echo "[SUCCESS] সিস্টেম সফলভাবে ব্যাকগ্রাউন্ডে চালু হয়েছে!"
echo "ব্রাউজারে খুলুন: https://localhost"
echo "লগ দেখতে কমান্ড দিন: docker compose logs -f"
echo "বন্ধ করতে কমান্ড দিন: docker compose down"
