# Crop Harvest Session HUD 자동 설치
#  - Fabric 로더 프로필, (필요하면) Fabric API, 이 모드를 한 번에 설치하고 마인크래프트 런처에 "작물 HUD <버전>" 프로필을 만든다.
#  - 버전마다 게임 폴더를 따로 써서(.minecraft\crophud-<버전>) 다른 모드·다른 버전과 섞이지 않는다.
#  - 설정(options.txt)과 서버 목록(servers.dat)은 처음 한 번만 기본 폴더에서 복사해 온다.
#  - 모드 파일은 이 스크립트 옆에 같은 버전의 jar가 있으면 그것을, 없으면 GitHub 릴리스의 공개 파일을 받는다.
#    받은 파일은 GitHub가 알려 주는 SHA-256과 같을 때만 설치한다.
#  - 이 설치기는 모드를 한 번 설치할 뿐이며, 모드 자체에는 자동 업데이트 기능이 없다. 새 버전은 이 설치기를 다시 실행해야 설치된다.
param(
    [ValidateSet('', '26.3', '1.21.11', '1.21.10', '1.21.8', '1.21.7', '1.21.5', '1.21.4')]
    [string]$Version = '',
    [string]$MinecraftDir = (Join-Path $env:APPDATA '.minecraft'),
    [switch]$Yes
)

$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
try { [Console]::OutputEncoding = [Text.Encoding]::UTF8 } catch {}

$Repo = 'java-mod/crops_hud'
$UserAgent = 'crophud-installer/1.0'
$Utf8 = New-Object System.Text.UTF8Encoding($false)
$ScriptDir = if ($PSScriptRoot) { $PSScriptRoot } else { (Get-Location).Path }
# 1.21.x용 jar에는 필요한 Fabric API 모듈이 들어 있어 따로 설치하지 않는다. 26.3용만 Fabric API가 필요하다.
$NeedsFabricApi = @('26.3')

function Write-Step([string]$text) { Write-Host ''; Write-Host "▶ $text" -ForegroundColor Cyan }
function Write-Ok([string]$text) { Write-Host "  ✔ $text" -ForegroundColor Green }
function Write-Note([string]$text) { Write-Host "  · $text" -ForegroundColor Gray }
function Stop-Install([string]$text) {
    Write-Host ''
    Write-Host "✖ $text" -ForegroundColor Red
    if (-not $Yes) { Read-Host '엔터를 누르면 창이 닫힙니다' | Out-Null }
    exit 1
}

function Get-Text([string]$url) {
    $response = Invoke-WebRequest -Uri $url -UseBasicParsing -UserAgent $UserAgent -TimeoutSec 30
    if ($response.Content -is [byte[]]) { return $Utf8.GetString($response.Content) }
    return [string]$response.Content
}

function Save-File([string]$url, [string]$path) {
    $temp = "$path.download"
    Invoke-WebRequest -Uri $url -UseBasicParsing -UserAgent $UserAgent -TimeoutSec 120 -OutFile $temp
    return $temp
}

function Get-Hash([string]$path, [string]$algorithm) {
    return (Get-FileHash -Path $path -Algorithm $algorithm).Hash.ToLowerInvariant()
}

function Write-Json([object]$value, [string]$path) {
    [IO.File]::WriteAllText($path, ($value | ConvertTo-Json -Depth 32), $Utf8)
}

Write-Host '========================================' -ForegroundColor Yellow
Write-Host '   작물 수확 HUD (Crop HUD) 자동 설치' -ForegroundColor Yellow
Write-Host '========================================' -ForegroundColor Yellow

# ── 1. 게임 버전 고르기 ──────────────────────────────
if (-not $Version) {
    Write-Host ''
    Write-Host '마인크래프트 버전을 고르세요. (playfarm.kr 은 1.21.4 ~ 26.3 을 지원합니다)'
    Write-Host '  [1] 26.3    (최신 버전)'
    Write-Host '  [2] 1.21.11'
    Write-Host '  [3] 1.21.10'
    Write-Host '  [4] 1.21.8'
    Write-Host '  [5] 1.21.7'
    Write-Host '  [6] 1.21.5'
    Write-Host '  [7] 1.21.4  (서버 권장 버전)'
    $choice = Read-Host '번호 입력 후 엔터 (그냥 엔터 = 1)'
    $Version = switch ($choice) {
        '2' { '1.21.11' } '3' { '1.21.10' } '4' { '1.21.8' } '5' { '1.21.7' } '6' { '1.21.5' } '7' { '1.21.4' }
        default { '26.3' }
    }
}
Write-Ok "마인크래프트 $Version 용으로 설치합니다"

# ── 2. 마인크래프트 폴더·런처 확인 ───────────────────
Write-Step '마인크래프트 폴더 확인'
if (-not (Test-Path $MinecraftDir)) {
    Stop-Install "마인크래프트 폴더($MinecraftDir)가 없습니다. 마인크래프트 런처로 게임을 한 번 켰다가 끈 뒤 다시 실행하세요."
}
$profileFiles = @('launcher_profiles.json', 'launcher_profiles_microsoft_store.json') |
    ForEach-Object { Join-Path $MinecraftDir $_ } | Where-Object { Test-Path $_ }
if (-not $profileFiles) {
    Stop-Install '런처 설정(launcher_profiles.json)이 없습니다. 마인크래프트 런처를 한 번 켰다가 끈 뒤 다시 실행하세요.'
}
Write-Ok $MinecraftDir

$running = Get-Process -Name 'MinecraftLauncher', 'Minecraft', 'javaw' -ErrorAction SilentlyContinue |
    Where-Object { $_.ProcessName -ne 'javaw' -or $_.MainWindowTitle -like '*Minecraft*' }
if ($running) {
    Write-Host ''
    Write-Host '  마인크래프트 런처나 게임이 켜져 있습니다. 런처가 꺼질 때 설정을 덮어쓰므로 먼저 모두 꺼 주세요.' -ForegroundColor Yellow
    if (-not $Yes) { Read-Host '  모두 끈 뒤 엔터' | Out-Null }
}

# ── 3. Fabric 로더 프로필 ────────────────────────────
Write-Step 'Fabric 로더 설치'
try {
    $loaders = Get-Text "https://meta.fabricmc.net/v2/versions/loader/$Version" | ConvertFrom-Json
} catch {
    Stop-Install "Fabric 정보를 가져오지 못했습니다. 인터넷 연결을 확인하세요. ($($_.Exception.Message))"
}
$loader = ($loaders | Where-Object { $_.loader.stable } | Select-Object -First 1).loader.version
if (-not $loader) { $loader = ($loaders | Select-Object -First 1).loader.version }
if (-not $loader) { Stop-Install "Fabric이 아직 $Version 을(를) 지원하지 않습니다." }
$versionId = "fabric-loader-$loader-$Version"
$versionDir = Join-Path $MinecraftDir "versions\$versionId"
New-Item -ItemType Directory -Force -Path $versionDir | Out-Null
$profileJson = Get-Text "https://meta.fabricmc.net/v2/versions/loader/$Version/$loader/profile/json"
[IO.File]::WriteAllText((Join-Path $versionDir "$versionId.json"), $profileJson, $Utf8)
$emptyJar = Join-Path $versionDir "$versionId.jar"
if (-not (Test-Path $emptyJar)) { [IO.File]::WriteAllBytes($emptyJar, [byte[]]@()) }
Write-Ok "Fabric Loader $loader"

# ── 4. 이 버전 전용 게임 폴더 ────────────────────────
Write-Step '게임 폴더 준비'
$gameDir = Join-Path $MinecraftDir "crophud-$Version"
$modsDir = Join-Path $gameDir 'mods'
New-Item -ItemType Directory -Force -Path $modsDir | Out-Null
foreach ($name in 'options.txt', 'servers.dat') {
    $source = Join-Path $MinecraftDir $name
    $target = Join-Path $gameDir $name
    if ((Test-Path $source) -and -not (Test-Path $target)) {
        Copy-Item $source $target
        Write-Note "$name 을(를) 기본 폴더에서 복사했습니다"
    }
}
Write-Ok $gameDir

# ── 5. 작물 수확 HUD ─────────────────────────────────
Write-Step '작물 수확 HUD 설치'
$suffix = "+mc$Version.jar"
$file = $null
$temp = $null

# 5-1. 설치기 옆에 같은 버전의 jar가 있으면 그것을 쓴다(인터넷 없이 직접 받은 파일로 설치).
$local = Get-ChildItem -Path $ScriptDir -Filter 'crophud-*.jar' -ErrorAction SilentlyContinue |
    Where-Object { $_.Name.EndsWith($suffix) } | Sort-Object Name -Descending | Select-Object -First 1
if ($local) {
    $file = $local.Name
    $temp = Join-Path $modsDir "$file.download"
    Copy-Item $local.FullName $temp -Force
    Write-Note "설치기 옆의 파일을 사용합니다: $file"
} else {
    # 5-2. GitHub 릴리스의 공개 파일을 받고, GitHub가 알려 주는 SHA-256과 대조한다.
    try {
        $releases = Get-Text "https://api.github.com/repos/$Repo/releases?per_page=30" | ConvertFrom-Json
    } catch {
        Stop-Install "릴리스 정보를 가져오지 못했습니다. 인터넷 연결을 확인하세요. ($($_.Exception.Message))"
    }
    $asset = $null
    foreach ($release in $releases) {
        if ($release.draft -or $release.prerelease) { continue }
        $asset = $release.assets | Where-Object { $_.name -like 'crophud-*.jar' -and $_.name.EndsWith($suffix) } | Select-Object -First 1
        if ($asset) { break }
    }
    if (-not $asset) { Stop-Install "공개된 릴리스에 $Version 용 파일이 없습니다. https://github.com/$Repo/releases 를 확인하세요." }
    $file = $asset.name
    $expected = if ($asset.digest -match '^sha256:([0-9a-fA-F]{64})$') { $Matches[1].ToLowerInvariant() } else { $null }
    if (-not $expected) { Stop-Install "$file 의 SHA-256 값을 확인할 수 없어 설치하지 않았습니다." }
    $temp = Save-File $asset.browser_download_url (Join-Path $modsDir $file)
    if ((Get-Hash $temp 'SHA256') -ne $expected) {
        Remove-Item $temp -Force
        Stop-Install '받은 파일이 릴리스의 SHA-256 값과 달라 설치하지 않았습니다. 잠시 뒤 다시 시도하세요.'
    }
}
Get-ChildItem $modsDir -Filter 'crophud-*.jar' | Where-Object { $_.Extension -eq '.jar' } | ForEach-Object {
    Remove-Item $_.FullName -Force
    if ($_.Name -ne $file) { Write-Note "예전 파일 $($_.Name) 삭제" }
}
Move-Item $temp (Join-Path $modsDir $file) -Force
Write-Ok "$file  (SHA-256 $(Get-Hash (Join-Path $modsDir $file) 'SHA256'))"

# ── 6. Fabric API (26.3 용만) ────────────────────────
if ($NeedsFabricApi -contains $Version) {
    Write-Step 'Fabric API 내려받기'
    $query = 'game_versions=' + [Uri]::EscapeDataString("[`"$Version`"]") + '&loaders=' + [Uri]::EscapeDataString('["fabric"]')
    try {
        $apiReleases = Get-Text "https://api.modrinth.com/v2/project/fabric-api/version?$query" | ConvertFrom-Json
    } catch {
        Stop-Install "Fabric API 정보를 가져오지 못했습니다. ($($_.Exception.Message))"
    }
    $apiRelease = $apiReleases | Where-Object { $_.version_type -eq 'release' } | Select-Object -First 1
    if (-not $apiRelease) { $apiRelease = $apiReleases | Select-Object -First 1 }
    $apiFile = $apiRelease.files | Where-Object { $_.primary } | Select-Object -First 1
    if (-not $apiFile) { $apiFile = $apiRelease.files | Select-Object -First 1 }
    if (-not $apiFile) { Stop-Install "Modrinth에 $Version 용 Fabric API가 없습니다." }
    $apiTarget = Join-Path $modsDir $apiFile.filename
    if ((Test-Path $apiTarget) -and (Get-Hash $apiTarget 'SHA512') -eq $apiFile.hashes.sha512) {
        Write-Ok "$($apiFile.filename) (이미 최신)"
    } else {
        $apiTemp = Save-File $apiFile.url $apiTarget
        if ((Get-Hash $apiTemp 'SHA512') -ne $apiFile.hashes.sha512) {
            Remove-Item $apiTemp -Force
            Stop-Install 'Fabric API 파일 확인에 실패해 설치하지 않았습니다. 잠시 뒤 다시 시도하세요.'
        }
        Get-ChildItem $modsDir -Filter 'fabric-api-*.jar' | Where-Object { $_.Extension -eq '.jar' } | ForEach-Object { Remove-Item $_.FullName -Force }
        Move-Item $apiTemp $apiTarget -Force
        Write-Ok $apiFile.filename
    }
}

# ── 7. 런처 프로필 ───────────────────────────────────
Write-Step '런처에 프로필 추가'
$now = (Get-Date).ToUniversalTime().ToString("yyyy-MM-dd'T'HH:mm:ss.fff'Z'")
$profileKey = "crophud-$Version"
foreach ($path in $profileFiles) {
    $backup = "$path.crophud-backup"
    if (-not (Test-Path $backup)) { Copy-Item $path $backup }
    $json = [IO.File]::ReadAllText($path, $Utf8) | ConvertFrom-Json
    if (-not $json.profiles) { $json | Add-Member -NotePropertyName profiles -NotePropertyValue ([pscustomobject]@{}) -Force }
    $old = $json.profiles.PSObject.Properties[$profileKey]
    $entry = [ordered]@{
        name          = "작물 HUD $Version"
        type          = 'custom'
        icon          = 'Grass'
        lastVersionId = $versionId
        gameDir       = $gameDir
        created       = $(if ($old -and $old.Value.created) { $old.Value.created } else { $now })
        lastUsed      = $now
    }
    if ($old -and $old.Value.javaArgs) { $entry.javaArgs = $old.Value.javaArgs }
    $json.profiles | Add-Member -NotePropertyName $profileKey -NotePropertyValue ([pscustomobject]$entry) -Force
    Write-Json $json $path
    Write-Note "$(Split-Path $path -Leaf) 갱신 (처음 상태는 $(Split-Path $backup -Leaf)에 보관)"
}
Write-Ok "프로필 `"작물 HUD $Version`""

Write-Host ''
Write-Host '========================================' -ForegroundColor Green
Write-Host '  설치 완료!' -ForegroundColor Green
Write-Host '========================================' -ForegroundColor Green
Write-Host '  1. 마인크래프트 런처를 켭니다.'
Write-Host "  2. 플레이 버튼 왼쪽에서 `"작물 HUD $Version`" 프로필을 고르고 플레이를 누릅니다."
Write-Host '  3. playfarm.kr 에서 작물을 수확하면 오른쪽 위에 수확 현황이 보입니다.'
Write-Host ''
Write-Host '  이 모드는 자동으로 업데이트되지 않습니다. 새 버전이 나오면 이 설치기를 다시 실행하세요.'
if (-not $Yes) { Read-Host '엔터를 누르면 창이 닫힙니다' | Out-Null }
