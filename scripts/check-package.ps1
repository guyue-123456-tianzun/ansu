# 打包前自检：确认交付包不含真实口令与构建垃圾。
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent (Split-Path -Parent $MyInvocation.MyCommand.Path)
$src = Join-Path $root "submission\AnSu-安宿\01-源代码"
$fail = 0

function Bad([string]$msg) { Write-Host "  [x] $msg" -ForegroundColor Red; $script:fail++ }
function Ok([string]$msg) { Write-Host "  [v] $msg" -ForegroundColor Green }

Write-Host "检查交付包内容：$src"

$envFile = Join-Path $src ".env"
if (-not (Test-Path $envFile)) { Bad "缺少 .env" }
else {
    $text = Get-Content $envFile -Raw -Encoding UTF8
    if ($text -match "MYSQL_ROOT_PASSWORD=(?!CHANGE_ME).+") { Bad ".env 的 MYSQL_ROOT_PASSWORD 不是模板值" } else { Ok "MYSQL_ROOT_PASSWORD 为模板值" }
    $keyLine = ($text -split "`r?`n" | Where-Object { $_ -match "^RAG_LLM_API_KEY=" } | Select-Object -First 1)
    if ($keyLine -and $keyLine.Trim() -ne "RAG_LLM_API_KEY=") { Bad ".env 的 RAG_LLM_API_KEY 有值" } else { Ok "RAG_LLM_API_KEY 为空" }
}

foreach ($junk in @("node_modules", "node_modules.bak", "logs", ".venv", "dist-analyze")) {
    $found = Get-ChildItem -Path $src -Recurse -Directory -Filter $junk -ErrorAction SilentlyContinue
    if ($found) { Bad "发现不该打包的目录：$junk" } else { Ok "无 $junk" }
}

if (-not (Test-Path (Join-Path $src "ansu-server\target\ansu-server-0.1.0.jar"))) { Bad "缺少预置 jar" } else { Ok "预置 jar 存在" }
if (-not (Test-Path (Join-Path $src "ansu-web\dist\index.html"))) { Bad "缺少前端 dist" } else { Ok "前端 dist 存在" }

if ($fail -gt 0) { Write-Host "自检失败：$fail 项" -ForegroundColor Red; exit 1 }
Write-Host "自检通过" -ForegroundColor Green
