# AnSu backend launcher (PowerShell)
$ErrorActionPreference = "Stop"
$root = $PSScriptRoot
Set-Location "$root/ansu-server"

try {
    if (-not (Get-Command mvn -ErrorAction SilentlyContinue)) {
        throw "mvn not found. Add Maven to PATH."
    }
    if (-not (Get-Command java -ErrorAction SilentlyContinue)) {
        throw "java not found. Install JDK 17 and set JAVA_HOME."
    }
    $busy = Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue
    if ($busy) {
        $pidText = ($busy | Select-Object -First 1 -ExpandProperty OwningProcess)
        throw "Port 8080 is already in use (PID $pidText). Stop it first."
    }
    New-Item -ItemType Directory -Force "$root/logs" | Out-Null
    Write-Host "Starting backend: http://127.0.0.1:8080  (log: logs/server.log)" -ForegroundColor Cyan
    mvn -f "./pom.xml" spring-boot:run "-Dspring-boot.run.profiles=demo" 2>&1 | Tee-Object "$root/logs/server.log" -Encoding utf8
}
catch {
    Write-Host ""
    Write-Host "Start failed: $($_.Exception.Message)" -ForegroundColor Red
    Write-Host "Log: $root/logs/server.log" -ForegroundColor Yellow
    exit 1
}
