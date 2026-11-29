# WarpCord - Android tünel yapılandırmasını gerçek sing-box ayrıştırıcısıyla doğrular.
#
# Kullanım:
#   powershell -NoProfile -ExecutionPolicy Bypass -File tools\check-android-config.ps1
#
# Gereksinim: C:\AndroidTools\sing-box.exe (aynı kaynaktan derlenmiş CLI) ve JDK.
# Test, uygulamanın libbox'a verdiği JSON'u android\app\build\sing-box-check.json'a yazar;
# bu betik onu `sing-box check` ile denetler. Şema bozulursa cihaza gitmeden yakalanır.

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$android = Join-Path $root 'android'
$singBox = 'C:\AndroidTools\sing-box.exe'
$config = Join-Path $android 'app\build\sing-box-check.json'

if (-not (Test-Path $singBox)) {
    Write-Host "sing-box CLI yok: $singBox"
    Write-Host "Derlemek icin: go build -tags=with_wireguard,with_gvisor -o $singBox ./cmd/sing-box"
    exit 2
}

Push-Location $android
try {
    & .\gradlew.bat :app:testDebugUnitTest --tests "com.edpcmhash.warpcord.data.ConfigExportTest" --rerun-tasks --console=plain | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "ConfigExportTest basarisiz" }
} finally {
    Pop-Location
}

if (-not (Test-Path $config)) { throw "config uretilmedi: $config" }

Write-Host "== uretilen yapilandirma =="
Get-Content $config | Select-Object -First 1

Write-Host "`n== sing-box check =="
& $singBox check -c $config
if ($LASTEXITCODE -ne 0) { throw "sing-box check basarisiz" }

# reserved olmadan da gecerli olmali (motor alan yoksa da calisir)
$text = Get-Content $config -Raw
$withoutReserved = $text -replace ',"reserved":\[[0-9,]+\]', ''
$temp = Join-Path $env:TEMP 'warpcord-config-no-reserved.json'
[IO.File]::WriteAllText($temp, $withoutReserved, [Text.UTF8Encoding]::new($false))
& $singBox check -c $temp
if ($LASTEXITCODE -ne 0) { throw "reserved'siz varyant gecersiz" }

Write-Host "`n== DPI modu =="
$dpiConfig = Join-Path $android 'app\build\sing-box-check-dpi.json'
& $singBox check -c $dpiConfig
if ($LASTEXITCODE -ne 0) { throw "DPI yapilandirmasi gecersiz" }

Write-Host "`nSONUC: yapilandirma gecerli (WARP reserved'li/reserved'siz + DPI)."
