param(
    [switch]$NoBrowser,
    [switch]$NoPause,
    [switch]$Stop,
    [switch]$WithAI,
    [switch]$Rebuild
)

$ErrorActionPreference = "Stop"
$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$root = Split-Path -Parent $scriptDir
$logs = Join-Path $root "logs"
New-Item -ItemType Directory -Force $logs | Out-Null

# 读取项目根 .env（KEY=VALUE），让后端/AI 子进程继承。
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

function Show-LogTail([string]$name, [int]$lines = 20) {
    foreach ($suffix in @("out", "err")) {
        $path = Join-Path $logs "$name.$suffix.log"
        if ((Test-Path $path) -and ((Get-Item $path).Length -gt 0)) {
            Write-Host "--- $name.$suffix.log (tail) ---" -ForegroundColor DarkGray
            Get-Content $path -Tail $lines | ForEach-Object { Write-Host "  $_" -ForegroundColor DarkGray }
        }
    }
}

function Find-Java {
    if ($env:JAVA_HOME) {
        $candidate = Join-Path $env:JAVA_HOME "bin\java.exe"
        if (Test-Path $candidate) { return $candidate }
    }
    $cmd = Get-Command java.exe -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    return $null
}

function Find-Node {
    $cmd = Get-Command node.exe -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    return $null
}

function Find-Mvn {
    $cmd = Get-Command mvn.cmd -ErrorAction SilentlyContinue
    if (-not $cmd) { $cmd = Get-Command mvn -ErrorAction SilentlyContinue }
    if ($cmd) { return $cmd.Source }
    return $null
}

# 生成 run-*.cmd 并由 cmd.exe 在独立控制台启动：
# 1) 命令行不再经过 powershell -Command 字符串，中文目录安全；
# 2) 子进程不共用启动器控制台，关闭启动器窗口不会结束服务；
# 3) stdout/stderr 落到 logs\*.out.log / *.err.log。
function New-RunCmd([string]$dir, [string]$name, [string]$commandLine) {
    $cmdPath = Join-Path $dir "run-$name.cmd"
    $content = @(
        "@echo off",
        'cd /d "%~dp0"',
        $commandLine
    ) -join "`r`n"
    Set-Content -LiteralPath $cmdPath -Value $content -Encoding Default
    return $cmdPath
}

function Start-Hidden([string]$cmdPath) {
    return Start-Process -FilePath "cmd.exe" `
        -ArgumentList @("/c", "`"$cmdPath`"") `
        -WindowStyle Hidden -PassThru
}

function Stop-ByPort([int]$port) {
    $conn = Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue
    if (-not $conn) { return }
    $procId = $conn.OwningProcess
    $info = Get-CimInstance Win32_Process -Filter "ProcessId=$procId" -ErrorAction SilentlyContinue
    $cmdline = $null
    if ($info) { $cmdline = $info.CommandLine }
    $isOurs = $false
    if ($cmdline) {
        if ($cmdline -match 'ansu') { $isOurs = $true }
        elseif ($port -eq 5173 -and $cmdline -match 'vite\.js') { $isOurs = $true }
        elseif ($port -eq 8000 -and $cmdline -match 'uvicorn') { $isOurs = $true }
    }
    if ($isOurs) {
        $prev = $ErrorActionPreference
        $ErrorActionPreference = "Continue"
        $null = & taskkill.exe /PID $procId /T /F 2>&1
        $ErrorActionPreference = $prev
        Write-Host "Stopped port $port (PID $procId)" -ForegroundColor Green
    } else {
        Write-Host "Port $port is held by a non-AnSu process; left untouched." -ForegroundColor Yellow
    }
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
                $ErrorActionPreference = $prev
            }
            Remove-Item $pidFile -Force -ErrorAction SilentlyContinue
        }
    }
    foreach ($port in @(8080, 5173, 8000)) { Stop-ByPort $port }
    Write-Host "Done. Ports 8080/5173/8000 should be free." -ForegroundColor Cyan
    exit 0
}

try {
    Write-Host ""
    Write-Host "AnSu launcher" -ForegroundColor Cyan
    Write-Host "Project: $root" -ForegroundColor DarkGray
    Write-Host "已预置后端与前端构建产物，启动约 15 秒；修改源码后会自动重新构建。" -ForegroundColor DarkGray

    # 1) MySQL
    Write-Host "[1/4] MySQL 3306 ... " -NoNewline
    if (-not (Get-Listener 3306)) {
        throw "MySQL is not listening on 3306. Start MySQL first."
    }
    Write-Host "OK" -ForegroundColor Green

    # 1.5) 数据库初始化（幂等）
    Write-Host "[+]   DB init ... " -NoNewline
    $dbReady = $true
    $dbError = ""
    try {
        & (Join-Path $scriptDir "init-db.ps1") -Quiet
        Write-Host "OK" -ForegroundColor Green
    } catch {
        $dbReady = $false
        $dbError = "$($_.Exception.Message)"
        Write-Host "FAILED" -ForegroundColor Red
        Write-Host ""
        Write-Host "  数据库未就绪，后端即使启动也无法读数据。" -ForegroundColor Yellow
        Write-Host "  原因：$dbError" -ForegroundColor Yellow
        Write-Host "  处理：" -ForegroundColor Yellow
        Write-Host "    1. 打开 01-源代码\.env，填写本机 MySQL 的 root 密码到 MYSQL_ROOT_PASSWORD；" -ForegroundColor Yellow
        Write-Host "       若 root 没有密码，就把它留空（MYSQL_ROOT_PASSWORD=）。" -ForegroundColor Yellow
        Write-Host "    2. 确认 MySQL 服务已启动、端口为 3306。" -ForegroundColor Yellow
        Write-Host "    3. 保存后重新双击 启动安宿.bat。" -ForegroundColor Yellow
        Write-Host ""
        if (-not $NoPause) {
            Read-Host "按回车继续启动（页面可能没有数据），或按 Ctrl+C 退出" | Out-Null
        }
    }

    # 2) Backend：优先 java -jar，源码或 pom 更新时自动重打包
    Write-Host "[2/4] Backend 8080 ... " -NoNewline
    $backendUrl = "http://127.0.0.1:8080/api/health"
    if (Test-Url $backendUrl) {
        Write-Host "already running" -ForegroundColor Green
    } else {
        $busy = Get-Listener 8080
        if ($busy) {
            throw "Port 8080 is occupied by PID $($busy.OwningProcess), but /api/health is not OK."
        }
        $serverDir = Join-Path $root "ansu-server"
        $jarPath = Join-Path $serverDir "target\ansu-server-0.1.0.jar"
        # jar 的时间戳可能被构建工具固定（当前包为 1980-02-01），不能直接和源码比较。
        # 打包成功后写 target\build.stamp，用标记时间判断源码是否变更。
        $stampPath = Join-Path $serverDir "target\build.stamp"
        $needBuild = $Rebuild.IsPresent -or (-not (Test-Path $jarPath))
        if (-not $needBuild) {
            if (Test-Path $stampPath) {
                $builtAt = (Get-Item $stampPath).LastWriteTime
                $pomTime = (Get-Item (Join-Path $serverDir "pom.xml")).LastWriteTime
                if ($pomTime -gt $builtAt) { $needBuild = $true }
                if (-not $needBuild) {
                    $newest = Get-ChildItem (Join-Path $serverDir "src") -Recurse -File -ErrorAction SilentlyContinue |
                        Sort-Object LastWriteTime -Descending | Select-Object -First 1
                    if ($newest -and $newest.LastWriteTime -gt $builtAt) { $needBuild = $true }
                }
            } else {
                # 旧包没有构建标记：jar 已存在，视为已构建并补写标记，避免每次启动都重打包
                Set-Content -LiteralPath $stampPath -Value (Get-Date -Format "o") -Encoding ASCII
            }
        }
        if ($needBuild) {
            $mvn = Find-Mvn
            if (-not $mvn) { throw "mvn not found in PATH. Install Maven or add it to PATH." }
            Write-Host ""
            Write-Host "      packaging backend (first run or sources changed) ..." -ForegroundColor DarkGray
            Push-Location $serverDir
            try {
                & $mvn -q -DskipTests package 2>&1 |
                    Tee-Object -FilePath (Join-Path $logs "mvn-package.log") | Out-Null
                if ($LASTEXITCODE -ne 0) { throw "mvn package failed (exit $LASTEXITCODE). See logs\mvn-package.log" }
            } finally {
                Pop-Location
            }
            Set-Content -LiteralPath $stampPath -Value (Get-Date -Format "o") -Encoding ASCII
            Write-Host "      package ready" -ForegroundColor Green
        }
        $javaExe = Find-Java
        if (-not $javaExe) { throw "java.exe not found. Install JDK 17 or set JAVA_HOME." }
        $backendCmd = New-RunCmd $serverDir "backend" (
            "`"$javaExe`" -Dfile.encoding=UTF-8 -jar `"target\ansu-server-0.1.0.jar`" " +
            "--server.port=8080 1> `"..\logs\backend.out.log`" 2> `"..\logs\backend.err.log`""
        )
        $p = Start-Hidden $backendCmd
        Set-Content (Join-Path $logs "backend.pid") $p.Id
        if (-not (Wait-Url $backendUrl 150 $p)) {
            Write-Host "FAILED" -ForegroundColor Red
            Show-LogTail "backend"
            throw "Backend did not become healthy in 150s."
        }
        Write-Host "started" -ForegroundColor Green
    }

    # 3) Frontend：优先由后端托管生产包；没有或已过期时才启动 Vite
    Write-Host "[3/4] Frontend ... " -NoNewline
    $webDir = Join-Path $root "ansu-web"
    $distIndex = Join-Path $webDir "dist\index.html"
    # 解压会重置所有文件时间，不能用 mtime 判断 dist 是否过期。
    # 改为内容指纹：构建时记录 src 的哈希，与当前 src 哈希一致则直接用生产包。
    # 优先使用构建时写入的版本号：解压会改时间戳、换行符也可能被转换，只有内容指纹不可靠。
    $distVerFile = Join-Path $webDir "dist\.build-version"
    $srcVerFile = Join-Path $webDir ".src-version"
    $useProd = $false
    if (Test-Path $distIndex) {
        if ((Test-Path $distVerFile) -and (Test-Path $srcVerFile)) {
            $distVer = (Get-Content -LiteralPath $distVerFile -Raw).Trim()
            $srcVer = (Get-Content -LiteralPath $srcVerFile -Raw).Trim()
            $useProd = ($distVer -eq $srcVer)
            if (-not $useProd) {
                Write-Host "(dist 版本 $distVer 与源码 $srcVer 不一致，改用开发模式)" -ForegroundColor DarkGray
            }
        } else {
            # 没有版本文件的旧包：dist 存在即视为可用
            $useProd = $true
        }
    }
    if ($useProd) {
        Write-Host "served by backend (production build)" -ForegroundColor Green
    } else {
        $webUrl = "http://127.0.0.1:5173/login"
        if (Test-Url $webUrl) {
            Write-Host "already running" -ForegroundColor Green
        } else {
        $busy = Get-Listener 5173
        if ($busy) {
            throw "Port 5173 is occupied by PID $($busy.OwningProcess), but /login is not OK."
        }
        $viteJs = Join-Path $webDir "node_modules\vite\bin\vite.js"
        if (-not (Test-Path $viteJs)) {
            $npm = Get-Command npm.cmd -ErrorAction SilentlyContinue
            if (-not $npm) { $npm = Get-Command npm -ErrorAction SilentlyContinue }
            if (-not $npm) { throw "npm not found in PATH. Install Node.js 18+." }
            Write-Host ""
            Write-Host "      installing frontend dependencies (first run) ..." -ForegroundColor DarkGray
            # 不要用 `& npm install 2>&1 | Tee-Object`：
            # 脚本头部是 $ErrorActionPreference = "Stop"，原生命令 stderr 经 2>&1 会变成
            # ErrorRecord，任何一条 npm warn（例如 install-scripts allowScripts 提示）
            # 都会被当成终止性错误，安装明明成功、脚本却直接中断。
            # 改为独立进程 + 文件重定向，只按退出码判定成败。
            $npmOut = Join-Path $logs "npm-install.out.log"
            $npmErr = Join-Path $logs "npm-install.err.log"
            $install = Start-Process -FilePath $npm.Source `
                -ArgumentList @("install", "--no-audit", "--no-fund") `
                -WorkingDirectory $webDir `
                -RedirectStandardOutput $npmOut -RedirectStandardError $npmErr `
                -WindowStyle Hidden -Wait -PassThru
            if ($install.ExitCode -ne 0) {
                Write-Host "FAILED" -ForegroundColor Red
                Get-Content $npmErr -Tail 20 -ErrorAction SilentlyContinue |
                    ForEach-Object { Write-Host "    $_" -ForegroundColor DarkGray }
                throw "npm install failed (exit $($install.ExitCode)). See logs\npm-install.err.log"
            }
            Write-Host "      dependencies ready" -ForegroundColor Green
        }
        $nodeExe = Find-Node
        if (-not $nodeExe) { throw "node.exe not found. Install Node.js 18+." }
        # 首次运行先预构建依赖，避免浏览器第一次打开时边编译边加载（Element Plus / ECharts 较大）
        $viteCache = Join-Path $webDir "node_modules\.vite"
        if (-not (Test-Path $viteCache)) {
            Write-Host ""
            Write-Host "      pre-bundling frontend dependencies (first run) ..." -ForegroundColor DarkGray
            $null = Start-Process -FilePath $nodeExe `
                -ArgumentList @("node_modules\vite\bin\vite.js", "optimize") `
                -WorkingDirectory $webDir -WindowStyle Hidden -Wait -PassThru
        }
        $webCmd = New-RunCmd $webDir "web" (
            "`"$nodeExe`" `"node_modules\vite\bin\vite.js`" --host 127.0.0.1 --port 5173 --strictPort " +
            "1> `"..\logs\web.out.log`" 2> `"..\logs\web.err.log`""
        )
        $w = Start-Hidden $webCmd
        Set-Content (Join-Path $logs "web.pid") $w.Id
        if (-not (Wait-Url $webUrl 90 $w)) {
            Write-Host "FAILED" -ForegroundColor Red
            Show-LogTail "web"
            throw "Frontend did not become ready in 90s."
        }
        Write-Host "started" -ForegroundColor Green
        }
    }

    # 4) AI sidecar
    Write-Host "[4/4] AI 8000 ... " -NoNewline
    if (-not $WithAI) {
        Write-Host "skipped (-WithAI not set)" -ForegroundColor DarkGray
    } elseif (Get-Listener 8000) {
        Write-Host "already running" -ForegroundColor Green
    } else {
        $aiDir = Join-Path $root "ansu-ai"
        $py = Join-Path $aiDir ".venv\Scripts\python.exe"
        if (-not (Test-Path $py)) {
            Write-Host "skipped (ansu-ai\.venv not found)" -ForegroundColor Yellow
        } else {
            $aiCmd = New-RunCmd $aiDir "ai" (
                "`"$py`" -m uvicorn app.main:app --host 127.0.0.1 --port 8000 " +
                "1> `"..\logs\ai.out.log`" 2> `"..\logs\ai.err.log`""
            )
            $a = Start-Hidden $aiCmd
            Set-Content (Join-Path $logs "ai.pid") $a.Id
            Write-Host "started" -ForegroundColor Green
        }
    }

    if ($useProd) {
        $url = "http://127.0.0.1:8080/"
    } else {
        $url = "http://127.0.0.1:5173/login"
    }
    if (-not $NoBrowser) {
        Write-Host ""
        Write-Host "Opening $url" -ForegroundColor Cyan
        Start-Process $url
    }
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
