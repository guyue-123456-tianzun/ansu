#!/usr/bin/env bash
# AnSu backend launcher for Git Bash / WSL
set -euo pipefail
cd "$(dirname "$0")/ansu-server"

command -v mvn >/dev/null 2>&1 || { echo "mvn not found. Add Maven to PATH."; exit 1; }
command -v java >/dev/null 2>&1 || { echo "java not found. Install JDK 17."; exit 1; }

if netstat -ano 2>/dev/null | grep -E ":8080[[:space:]]+.*LISTENING" >/dev/null; then
  echo "Port 8080 is already in use:"
  netstat -ano | grep -E ":8080[[:space:]]+.*LISTENING" | head -3
  exit 1
fi

mkdir -p ../logs
echo "Starting backend: http://127.0.0.1:8080  (log: logs/server.log)"
exec mvn -f pom.xml spring-boot:run "-Dspring-boot.run.profiles=demo" 2>&1 | tee ../logs/server.log
