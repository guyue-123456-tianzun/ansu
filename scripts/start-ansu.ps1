param(
    [switch]$NoBrowser,
    [switch]$NoPause,
    [switch]$Stop,
    [switch]$WithAI
)

$ErrorActionPreference = "Stop"
$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$root = Split-Path -Parent $scriptDir
$logs = Join-Path $root "logs"
New-Item -ItemType Directory -Force $logs | Out-Null

# 读取项目根目录 .env（KEY=VALUE），让后端/AI 子进程继承；没有 .env 时使用 application.yml 默认值。
# 首次运行时自动由 .env.example 生成 .env，用户只需填写数据库 root 密码。
$envFile = Join-Path $root ".env"
$envExample = Join-Path $root ".env.example"
if (-not (Test-Path $envFile) -and (Test-Path $envExample)) {
    Copy-Item -LiteralPath $envExample -Destination $envFile
    Write-Host "[i] 已生成 .env（来自 .env.example）；请填写 MYSQL_ROOT_PASSWORD 后重新运行。" -ForegroundColor Yellow
}
if (Test-Path $envFile) {
    foreach ($line in Get-Content $envFile -Encoding UTF8) {
        $trimmed = $line.Trim()
        if (-not $trimmed -or $trimmed.StartsWith("#")) { continue }
        $idx = $trimmed.IndexOf("=")
        if ($idx -lt 1) { continue }
        $key = $trimmed.Substring(0, $idx).Trim()
        $value = $trimmed.Substring($idx + 1).Trim().Trim('"').Trim("'")
        if ($key -match '^[A-Za-z_][A-Za-z0-9_]*$') {
            [Environment]::SetEnvironmentVariable($key, $value, "Process")
        }
    }
}

# Windows PowerShell 5.1: Start-Process fails if both HTTPS_PROXY and https_proxy exist.
# Use .NET APIs (not the Env: provider) to collapse them to one uppercase key.
foreach ($name in @("http_proxy", "https_proxy", "no_proxy", "all_proxy")) {
    $value = [Environment]::GetEnvironmentVariable($name, "Process")
    if ($value) {
        [Environment]::SetEnvironmentVariable($name, $null, "Process")
        [Environment]::SetEnvironmentVariable($name.ToUpper(), $value, "Process")
    }
}

function Test-Url([string]$url) {
    try {
        $req = [System.Net.HttpWebRequest]::Create($url)
        $req.Method = "GET"
        $req.Timeout = 2000
        $req.AllowAutoRedirect = $true
        $resp = $req.GetResponse()
        $code = [int]$resp.StatusCode
        $resp.Close()
        return ($code -ge 200 -and $code -lt 400)
    } catch { return $false }
}

function Get-Listener([int]$port) {
    try {
        return Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue |
            Select-Object -First 1
    } catch { return $null }
}

function Wait-Url([string]$url, [int]$seconds, $proc) {
    $deadline = (Get-Date).AddSeconds($seconds)
    while ((Get-Date) -lt $deadline) {
        if (Test-Url $url) { return $true }
        if ($proc -and $proc.HasExited) { return $false }
        Start-Sleep -Milliseconds 800
    }
    return $false
}

function Start-ServiceWindow([string]$title, [string]$workDir, [string]$command) {
    $inner = "`$Host.UI.RawUI.WindowTitle = '$title'; Set-Location '$workDir'; $command"
    return Start-Process -FilePath "powershell.exe" `
        -ArgumentList @("-NoExit", "-NoProfile", "-ExecutionPolicy", "Bypass", "-Command", $inner) `
        -WindowStyle Normal -PassThru
}

if ($Stop) {
    foreach ($name in @("backend", "web", "ai")) {
        $pidFile = Join-Path $logs "$name.pid"
        if (Test-Path $pidFile) {
            $procId = 0
            [void][int]::TryParse((Get-Content $pidFile -Raw).Trim(), [ref]$procId)
            if ($procId -gt 0) {
                $prev = $ErrorActionPreference
                $ErrorActionPreference = "Continue"
                $null = & taskkill.exe /PID $procId /T /F 2>&1
                $code = $LASTEXITCODE
                $ErrorActionPreference = $prev
                if ($code -eq 0) {
                    Write-Host "Stopped $name (PID $procId)" -ForegroundColor Green
                } else {
                    Write-Host "Already stopped: $name (PID $procId)" -ForegroundColor DarkGray
                }
            }
            Remove-Item $pidFile -Force -ErrorAction SilentlyContinue
        }
    }
    Write-Host "Done. Ports 8080/5173 should be free." -ForegroundColor Cyan
    exit 0
}

try {
    Write-Host ""
    Write-Host "AnSu launcher" -ForegroundColor Cyan
    Write-Host "Project: $root" -ForegroundColor DarkGray

    # 1) MySQL
    Write-Host "[1/3] MySQL 3306 ... " -NoNewline
    if (-not (Get-Listener 3306)) {
        throw "MySQL is not listening on 3306. Start MySQL first."
    }
    Write-Host "OK" -ForegroundColor Green

    # 1.5) 数据库初始化（幂等）：建库 / 建应用账号 / 授权
    Write-Host "[+]   DB init ... " -NoNewline
    try {
        & (Join-Path $scriptDir "init-db.ps1") -Quiet
        if ($LASTEXITCODE -ne 0) { throw "init-db exit $LASTEXITCODE" }
        Write-Host "OK" -ForegroundColor Green
    } catch {
        Write-Host "skipped ($($_.Exception.Message))" -ForegroundColor Yellow
    }

    # 2) Backend
    Write-Host "[2/3] Backend 8080 ... " -NoNewline
    $backendUrl = "http://127.0.0.1:8080/api/health"
    if (Test-Url $backendUrl) {
        Write-Host "already running" -ForegroundColor Green
    } else {
        $busy = Get-Listener 8080
        if ($busy) {
            throw "Port 8080 is occupied by PID $($busy.OwningProcess), but /api/health is not OK."
        }
        $mvn = Get-Command mvn.cmd -ErrorAction SilentlyContinue
        if (-not $mvn) { $mvn = Get-Command mvn -ErrorAction SilentlyContinue }
        if (-not $mvn) { throw "mvn not found in PATH. Install Maven or add it to PATH." }
        $mvnPath = $mvn.Source
        $backendScript = "& '$mvnPath' -f pom.xml spring-boot:run"
        $p = Start-ServiceWindow "AnSu Backend" (Join-Path $root "ansu-server") $backendScript
        Set-Content (Join-Path $logs "backend.pid") $p.Id
        if (-not (Wait-Url $backendUrl 150 $p)) {
            Write-Host "FAILED" -ForegroundColor Red
            throw "Backend did not become healthy in 150s. Check the 'AnSu Backend' window."
        }
        Write-Host "started" -ForegroundColor Green
    }

    # 3) Frontend
    Write-Host "[3/3] Frontend 5173 ... " -NoNewline
    $webUrl = "http://127.0.0.1:5173/login"
    if (Test-Url $webUrl) {
        Write-Host "already running" -ForegroundColor Green
    } else {
        $busy = Get-Listener 5173
        if ($busy) {
            throw "Port 5173 is occupied by PID $($busy.OwningProcess), but /login is not OK."
        }
        $npm = Get-Command npm.cmd -ErrorAction SilentlyContinue
        if (-not $npm) { $npm = Get-Command npm -ErrorAction SilentlyContinue }
        if (-not $npm) { throw "npm not found in PATH. Install Node.js 18+." }
        $npmPath = $npm.Source
        $webScript = "& '$npmPath' run dev -- --host 127.0.0.1 --port 5173 --strictPort"
        $w = Start-ServiceWindow "AnSu Web" (Join-Path $root "ansu-web") $webScript
        Set-Content (Join-Path $logs "web.pid") $w.Id
        if (-not (Wait-Url $webUrl 90 $w)) {
            Write-Host "FAILED" -ForegroundColor Red
            throw "Frontend did not become ready in 90s. Check the 'AnSu Web' window."
        }
        Write-Host "started" -ForegroundColor Green
    }

    # Optional AI sidecar
    if ($WithAI) {
        Write-Host "[+]   AI 8000 ... " -NoNewline
        if (Get-Listener 8000) {
            Write-Host "already running" -ForegroundColor Green
        } else {
            $py = Join-Path $root "ansu-ai\.venv\Scripts\python.exe"
            if (-not (Test-Path $py)) {
                Write-Host "skipped (venv not found)" -ForegroundColor Yellow
            } else {
                $aiScript = "& '$py' -m uvicorn app.main:app --host 127.0.0.1 --port 8000"
                $a = Start-ServiceWindow "AnSu AI" (Join-Path $root "ansu-ai") $aiScript
                Set-Content (Join-Path $logs "ai.pid") $a.Id
                Write-Host "started" -ForegroundColor Green
            }
        }
    }

    $url = "http://127.0.0.1:5173/login"
    if (-not $NoBrowser) {
        Write-Host ""
        Write-Host "Opening $url" -ForegroundColor Cyan
        Start-Process $url
    }
    Write-Host ""
    Write-Host ""
    Write-Host "AnSu is ready: $url" -ForegroundColor Green
    Write-Host "Logs: $logs" -ForegroundColor DarkGray
    Write-Host "Stop: .\scripts\start-ansu.ps1 -Stop (or double-click stop-ansu.cmd)" -ForegroundColor DarkGray

    if (-not $NoPause) {
        Write-Host ""
        Read-Host "Press Enter to close this window. Services keep running." | Out-Null
    }
}
catch {
    Write-Host ""
    Write-Host "START FAILED: $($_.Exception.Message)" -ForegroundColor Red
    Write-Host "Logs: $logs" -ForegroundColor Yellow
    exit 1
}
