param(
    [switch]$Quiet,
    [switch]$NoPause
)

# 导入演示数据：7 天负荷曲线 + 告警 / 申诉 / 报修 / 通知 / 信用 / 简报。
# 读取项目根 .env，可重复执行（脚本内先清理 demo 数据）。

$ErrorActionPreference = "Stop"
$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$root = Split-Path -Parent $scriptDir

function Say([string]$text, [string]$color = "Gray") {
    if (-not $Quiet) { Write-Host $text -ForegroundColor $color }
}

function Fail([string]$message) {
    if (-not $Quiet) { Write-Host "FAILED: $message" -ForegroundColor Red }
    throw $message
}

$envFile = Join-Path $root ".env"
if (-not (Test-Path $envFile)) {
    Fail "未找到 .env，请先启动一次系统或由 .env.example 生成。"
}

$cfg = @{}
foreach ($line in Get-Content $envFile -Encoding UTF8) {
    $t = $line.Trim()
    if (-not $t -or $t.StartsWith("#")) { continue }
    $idx = $t.IndexOf("=")
    if ($idx -lt 1) { continue }
    $cfg[$t.Substring(0, $idx).Trim()] = $t.Substring($idx + 1).Trim().Trim('"').Trim("'")
}

$dbHost = "127.0.0.1"
if ($cfg["MYSQL_HOST"]) { $dbHost = $cfg["MYSQL_HOST"] }
$port = "3306"
if ($cfg["MYSQL_PORT"]) { $port = $cfg["MYSQL_PORT"] }
$dbUser = "ansu"
if ($cfg["DB_USER"]) { $dbUser = $cfg["DB_USER"] }
$dbPwd = "ansu"
if ($cfg["DB_PASSWORD"]) { $dbPwd = $cfg["DB_PASSWORD"] }
$dbName = "ansu"
if ($cfg["DB_URL"] -match "://[^/]+/([^?]+)") { $dbName = $Matches[1] }

$mysqlPath = $null
$mysqlCmd = Get-Command mysql.exe -ErrorAction SilentlyContinue
if ($mysqlCmd) { $mysqlPath = $mysqlCmd.Source }
if (-not $mysqlPath) {
    $candidates = @(
        "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe",
        "C:\Program Files\MySQL\MySQL Server 8.4\bin\mysql.exe",
        "C:\Program Files\MySQL\MySQL Server 8.1\bin\mysql.exe",
        "C:\Program Files\MySQL\MySQL Server 5.7\bin\mysql.exe"
    )
    foreach ($c in $candidates) {
        if (Test-Path $c) { $mysqlPath = $c; break }
    }
}
if (-not $mysqlPath) {
    Fail "找不到 mysql.exe。请安装 MySQL 客户端，或把 MySQL 的 bin 目录加入 PATH。"
}

$sqlPath = Join-Path $scriptDir "demo-data.sql"
if (-not (Test-Path $sqlPath)) {
    Fail "缺少 scripts\demo-data.sql。"
}

Say "[1/2] 读取 .env ... ok" Green
Say "      MySQL ${dbHost}:$port  数据库=$dbName  账号=$dbUser"

Say "[2/2] 导入演示数据 ... " -NoNewline
$oldEncoding = $OutputEncoding
$oldPwd = $env:MYSQL_PWD
$OutputEncoding = [System.Text.Encoding]::UTF8
$env:MYSQL_PWD = $dbPwd
try {
    Get-Content -LiteralPath $sqlPath -Raw -Encoding UTF8 |
        & $mysqlPath "--host=$dbHost" "--port=$port" "--user=$dbUser" `
            "--default-character-set=utf8mb4" "--batch" $dbName
    if ($LASTEXITCODE -ne 0) {
        Fail "导入失败（mysql exit $LASTEXITCODE）"
    }
} finally {
    $env:MYSQL_PWD = $oldPwd
    $OutputEncoding = $oldEncoding
}
Say "ok" Green

Say ""
Say "演示数据已就绪：7 天曲线、1 条告警、1 条申诉、1 条报修、3 条通知、1 份简报。" Green
Say "刷新安全大屏、告警、申诉、报修、通知与数据分析页面即可看到。" 
Say ""

if (-not $NoPause -and -not $Quiet) {
    Read-Host "按回车关闭窗口" | Out-Null
}
