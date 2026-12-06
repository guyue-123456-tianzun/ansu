param(
    [switch]$Quiet,
    [switch]$NoPause
)

# 初始化安宿数据库：建库、建应用账号、授权。可重复执行（幂等）。
# 读取项目根 .env 的 MYSQL_HOST / MYSQL_PORT / MYSQL_ROOT_USER /
# MYSQL_ROOT_PASSWORD / DB_USER / DB_PASSWORD / DB_URL。

$ErrorActionPreference = "Stop"
$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$root = Split-Path -Parent $scriptDir

function Say([string]$text, [string]$color = "Gray", [switch]$NoNewline) {
    if ($Quiet) { return }
    if ($NoNewline) {
        Write-Host $text -ForegroundColor $color -NoNewline
    } else {
        Write-Host $text -ForegroundColor $color
    }
}

function Fail([string]$message) {
    if (-not $Quiet) { Write-Host "FAILED: $message" -ForegroundColor Red }
    throw $message
}

$envFile = Join-Path $root ".env"
$envExample = Join-Path $root ".env.example"
if (-not (Test-Path $envFile) -and (Test-Path $envExample)) {
    Copy-Item -LiteralPath $envExample -Destination $envFile
    Say "[i] 已生成 .env（来自 .env.example）" Yellow
}
if (-not (Test-Path $envFile)) {
    Fail "未找到 .env 与 .env.example，无法读取数据库配置。"
}

$cfg = @{}
foreach ($line in Get-Content $envFile -Encoding UTF8) {
    $t = $line.Trim()
    if (-not $t -or $t.StartsWith("#")) { continue }
    $idx = $t.IndexOf("=")
    if ($idx -lt 1) { continue }
    $k = $t.Substring(0, $idx).Trim()
    $v = $t.Substring($idx + 1).Trim().Trim('"').Trim("'")
    $cfg[$k] = $v
}

$dbHost = "127.0.0.1"
if ($cfg["MYSQL_HOST"]) { $dbHost = $cfg["MYSQL_HOST"] }
$port = "3306"
if ($cfg["MYSQL_PORT"]) { $port = $cfg["MYSQL_PORT"] }
$rootUser = "root"
if ($cfg["MYSQL_ROOT_USER"]) { $rootUser = $cfg["MYSQL_ROOT_USER"] }
$rootPwd = $cfg["MYSQL_ROOT_PASSWORD"]
$dbUser = "ansu"
if ($cfg["DB_USER"]) { $dbUser = $cfg["DB_USER"] }
$dbPwd = "ansu"
if ($cfg["DB_PASSWORD"]) { $dbPwd = $cfg["DB_PASSWORD"] }
$dbName = "ansu"
if ($cfg["DB_URL"] -match "://[^/]+/([^?]+)") { $dbName = $Matches[1] }

if ($dbName -notmatch '^[A-Za-z0-9_]+$') { Fail "数据库名只能包含字母、数字、下划线：$dbName" }
if ($dbUser -notmatch '^[A-Za-z0-9_]+$') { Fail "数据库用户只能包含字母、数字、下划线：$dbUser" }
if (-not $rootPwd -or $rootPwd -eq "CHANGE_ME") {
    Fail "请先在 .env 里填写 MYSQL_ROOT_PASSWORD（当前为空或仍是 CHANGE_ME）。"
}

# 找 mysql.exe：优先 PATH，其次常见安装目录。
# 统一保存为完整路径字符串：Get-Item 返回 FileInfo，没有 .Source 属性。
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

function Invoke-Sql([string]$user, [string]$pwd, [string]$sql) {
    $oldPwd = $env:MYSQL_PWD
    $env:MYSQL_PWD = $pwd
    try {
        $output = & $mysqlPath "--host=$dbHost" "--port=$port" "--user=$user" `
            "--default-character-set=utf8mb4" "--batch" "--skip-column-names" "--execute=$sql" 2>&1
        if ($LASTEXITCODE -ne 0) {
            throw (($output | Out-String).Trim())
        }
        return $output
    } finally {
        $env:MYSQL_PWD = $oldPwd
    }
}

Say "[1/3] 读取 .env ... ok" Green
Say "      MySQL ${dbHost}:$port  root=$rootUser  应用账号=$dbUser  数据库=$dbName"

Say "[2/3] 检查数据库 ... " -NoNewline
try {
    $existing = Invoke-Sql $rootUser $rootPwd "SELECT SCHEMA_NAME FROM information_schema.SCHEMATA WHERE SCHEMA_NAME='$dbName';"
} catch {
    Fail "连接 MySQL 失败，请检查 MYSQL_ROOT_USER / MYSQL_ROOT_PASSWORD。原始错误：$($_.Exception.Message)"
}
if ($existing) {
    Say "已存在" Green
    try {
        Invoke-Sql $dbUser $dbPwd "SELECT 1;" | Out-Null
        Say "      应用账号 $dbUser 连接正常，无需初始化" Green
        Say ""
        Say "数据库已就绪：$dbName（应用账号 $dbUser）" Green
        if (-not $NoPause -and -not $Quiet) {
            Read-Host "按回车关闭窗口" | Out-Null
        }
        return
    } catch {
        Say "      应用账号连接失败，将重建账号与授权" Yellow
    }
} else {
    Say "不存在，开始创建" Yellow
}

$safeDbPwd = $dbPwd.Replace("'", "''")
$sqlLines = @(
    "CREATE DATABASE IF NOT EXISTS $dbName CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;",
    "CREATE USER IF NOT EXISTS '$dbUser'@'localhost' IDENTIFIED BY '$safeDbPwd';",
    "ALTER USER '$dbUser'@'localhost' IDENTIFIED BY '$safeDbPwd';",
    "CREATE USER IF NOT EXISTS '$dbUser'@'%' IDENTIFIED BY '$safeDbPwd';",
    "ALTER USER '$dbUser'@'%' IDENTIFIED BY '$safeDbPwd';",
    "GRANT ALL PRIVILEGES ON $dbName.* TO '$dbUser'@'localhost';",
    "GRANT ALL PRIVILEGES ON $dbName.* TO '$dbUser'@'%';",
    "FLUSH PRIVILEGES;"
)
$sql = $sqlLines -join [Environment]::NewLine

Say "[3/3] 建库 / 建账号 / 授权 ... " -NoNewline
try {
    Invoke-Sql $rootUser $rootPwd $sql | Out-Null
    Invoke-Sql $dbUser $dbPwd "SELECT 1;" | Out-Null
} catch {
    Fail "初始化失败：$($_.Exception.Message)"
}
Say "ok" Green

Say ""
Say "数据库已就绪：$dbName（应用账号 $dbUser）" Green
Say "接下来启动后端，Flyway 会自动建表并写入种子数据（V1~V13）。"
Say ""

if (-not $NoPause -and -not $Quiet) {
    Read-Host "按回车关闭窗口" | Out-Null
}
