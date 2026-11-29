# WarpCord - yeni Android APK'sini yerel arsive ekler ve INDEX.md'yi yeniler.
#
# Kullanim:
#   powershell -NoProfile -ExecutionPolicy Bypass -File tools\archive-apk.ps1
#   powershell -NoProfile -ExecutionPolicy Bypass -File tools\archive-apk.ps1 -Source "C:\yol\WarpCord.apk"
#
# Varsayilan kaynak: android\app\build\outputs\apk\release\app-release.apk
# APK'lar .gitignore ile repo disinda tutulur; yalnizca INDEX.md izlenir.

param(
    [string]$Source = ''
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$dist = Join-Path $root 'android\dist'
New-Item -ItemType Directory -Force -Path $dist | Out-Null

if (-not $Source) {
    $Source = Join-Path $root 'android\app\build\outputs\apk\release\app-release.apk'
}
if (-not (Test-Path $Source)) { throw "APK bulunamadi: $Source" }

$sdkRoot = $env:ANDROID_HOME
if (-not $sdkRoot) { $sdkRoot = 'C:\AndroidTools\sdk' }
$aapt2 = Get-ChildItem (Join-Path $sdkRoot 'build-tools') -Directory -ErrorAction SilentlyContinue |
    Sort-Object Name -Descending |
    ForEach-Object { Join-Path $_.FullName 'aapt2.exe' } |
    Where-Object { Test-Path $_ } |
    Select-Object -First 1
if (-not $aapt2) { throw "aapt2 bulunamadi (ANDROID_HOME=$sdkRoot)" }

$badge = & $aapt2 dump badging $Source 2>&1 | Select-String "package: name=" | Select-Object -First 1
$versionName = if ($badge -match "versionName='([^']+)'") { $matches[1] } else { throw "surum okunamadi" }
$versionCode = if ($badge -match "versionCode='([^']+)'") { $matches[1] } else { '?' }

# Surum adi: 6.6.1 -> 0.6.1 (Android yayin numarasi, versionCode - 9)
$release = "0.$($versionName.Split('.')[1]).$($versionName.Split('.')[2])"
$target = Join-Path $dist "WarpCord-$release.apk"
$sourceFull = (Resolve-Path $Source).Path
$targetFull = [IO.Path]::GetFullPath($target)
if ($sourceFull -ne $targetFull) {
    Copy-Item $sourceFull $targetFull -Force
    Write-Host "arsive eklendi: $(Split-Path -Leaf $target) ($versionName / $versionCode)"
} else {
    Write-Host "zaten arsivde: $(Split-Path -Leaf $target) ($versionName / $versionCode)"
}

# INDEX.md'yi yeniden uret
$files = Get-ChildItem $dist -Filter '*.apk' | Sort-Object Name -Descending
$rows = foreach ($file in $files) {
    $item = & $aapt2 dump badging $file.FullName 2>&1 | Select-String "package: name=" | Select-Object -First 1
    $name = if ($item -match "versionName='([^']+)'") { $matches[1] } else { '?' }
    $code = if ($item -match "versionCode='([^']+)'") { $matches[1] } else { '?' }
    $hash = (Get-FileHash $file.FullName -Algorithm SHA256).Hash.ToLower()
    $mb = [math]::Round($file.Length / 1MB, 1)
    "| ``$($file.Name)`` | $name | $code | $mb MB | ``$($hash.Substring(0,16))...`` |"
}

$index = @"
# WarpCord Android - surum arsivi

Bu klasor, yayinlanmis Android yapilarinin yerel arsividir. **Yeni kurulum icin en ustteki (en yeni) surumu kullan.**

| Dosya | Surum | versionCode | Boyut | SHA-256 (ilk 16) |
|---|---|---|---|---|
$($rows -join "`r`n")

## Notlar
- Hepsi **arm64**, minSdk 26, ``com.edpcmhash.warpcord``, gelistirme anahtariyla imzali (``CN=WarpCord Dev``).
- Uzerine kurulum yapilabilir; ayarlar ve kayitli cihaz korunur.
- APK'lar ``.gitignore`` ile repo disinda; bu dosya izlenir.

## Surum nasil eklenir
``gradlew :app:assembleRelease`` sonrasi ``tools/archive-apk.ps1`` calistir; tablo ve SHA-256 otomatik guncellenir.
"@
[IO.File]::WriteAllText((Join-Path $dist 'INDEX.md'), $index, [Text.UTF8Encoding]::new($false))
Write-Host "INDEX.md guncellendi ($($files.Count) APK)"
