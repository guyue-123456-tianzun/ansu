#!/usr/bin/env bash
# AnSu frontend launcher (Vite dev server)
set -euo pipefail
cd "$(dirname "$0")/ansu-web"

command -v npm >/dev/null 2>&1 || { echo "npm not found. Install Node.js 18+."; exit 1; }
[ -d node_modules ] || { echo "Installing dependencies..."; npm install; }

if netstat -ano 2>/dev/null | grep -E ":5173[[:space:]]+.*LISTENING" >/dev/null; then
  echo "Port 5173 is already in use. Open http://127.0.0.1:5173 directly."
  exit 1
fi

echo ""
echo "Web UI: http://127.0.0.1:5173"
echo "API proxy: http://127.0.0.1:8080 (start run-server.sh first)"
echo ""
exec npm run dev -- --host 127.0.0.1 --port 5173 --strictPort
