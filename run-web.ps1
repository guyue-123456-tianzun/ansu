# AnSu frontend launcher (Vite dev server)
$ErrorActionPreference = "Stop"
$root = $PSScriptRoot
Set-Location "$root/ansu-web"

try {
    if (-not (Get-Command npm -ErrorAction SilentlyContinue)) {
        throw "npm not found. Install Node.js 18+ first."
    }
    if (-not (Test-Path "./node_modules")) {
        Write-Host "node_modules not found, running npm install ..." -ForegroundColor Yellow
        npm install
    }
    $busy = Get-NetTCPConnection -LocalPort 5173 -State Listen -ErrorAction SilentlyContinue
    if ($busy) {
        $pidText = ($busy | Select-Object -First 1 -ExpandProperty OwningProcess)
        throw "Port 5173 is already in use (PID $pidText). Close it or open http://127.0.0.1:5173 directly."
    }
    Write-Host ""
    Write-Host "Web UI: http://127.0.0.1:5173" -ForegroundColor Green
    Write-Host "API proxy: http://127.0.0.1:8080 (start run-server.ps1 first)" -ForegroundColor DarkGray
    Write-Host ""
    npm run dev -- --host 127.0.0.1 --port 5173 --strictPort
}
catch {
    Write-Host ""
    Write-Host "Start failed: $($_.Exception.Message)" -ForegroundColor Red
    exit 1
}
