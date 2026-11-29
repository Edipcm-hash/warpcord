# WarpCord - WARP motorunu uçtan uca doğrular (Linux/Android ile ayni motor kodu).
#
# Kayitli WARP hesabiyla (reserved dahil) bir SOCKS inbound + wireguard endpoint
# yapilandirmasi kurar, gemi sing-box ile calistirir ve SOCKS uzerinden
# cloudflare/cdn-cgi/trace cagirir. Beklenen: warp=on.
#
# Kullanim:
#   powershell -NoProfile -ExecutionPolicy Bypass -File tools\check-warp-engine.ps1
#
# Notlar:
#   * Windows'ta gemi sing-box (1.14.4) kullanilir; Go 1.26 ile derlenen CLI
#     bu makinede "wsasendmsg: invalid pointer address" veriyor (Go 1.26 Windows
#     UDP regresyonu). Android/Linux bu kod yolunu kullanmaz.
#   * Bu test yalnizca SOCKS portunu kullanir; mevcut tuneli bozmaz.

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$singBox = 'C:\ProgramData\DiscordTunnel\sing-box.exe'
$accountFile = 'C:\ProgramData\DiscordTunnel\account.json'

if (-not (Test-Path $singBox)) { throw "sing-box yok: $singBox (once kurulum yapin)" }
if (-not (Test-Path $accountFile)) { throw "WARP hesabi yok: $accountFile" }

$account = Get-Content $accountFile -Raw | ConvertFrom-Json
if (-not $account.Reserved -or $account.Reserved.Count -ne 3) { throw "reserved alani eksik" }

$port = 1097
$configPath = Join-Path $env:TEMP 'warpcord-warp-engine-check.json'
$logPath = Join-Path $env:TEMP 'warpcord-warp-engine-check.log'

$config = [ordered]@{
    log = @{ level = 'warn' }
    inbounds = @(@{ type = 'socks'; tag = 'socks-in'; listen = '127.0.0.1'; listen_port = $port })
    endpoints = @(@{
        type = 'wireguard'
        tag = 'warp'
        address = @("$($account.AddressV4)/32")
        private_key = $account.PrivateKey
        mtu = 1280
        peers = @(@{
            address = $account.EndpointV4
            port = 2408
            public_key = $account.PeerPublicKey
            reserved = @($account.Reserved | ForEach-Object { [int]$_ })
            allowed_ips = @('0.0.0.0/0')
            persistent_keepalive_interval = 25
        })
    })
    route = @{ final = 'warp' }
}
[IO.File]::WriteAllText($configPath, ($config | ConvertTo-Json -Depth 8), [Text.UTF8Encoding]::new($false))

& $singBox check -c $configPath | Out-Null
if ($LASTEXITCODE -ne 0) { throw "sing-box check basarisiz" }

$process = Start-Process -FilePath $singBox -ArgumentList @('run', '-c', $configPath) -PassThru -RedirectStandardError $logPath -RedirectStandardOutput (Join-Path $env:TEMP 'warpcord-warp-engine-check.out')
try {
    Start-Sleep -Seconds 6
    $trace = curl.exe -s --max-time 20 -x "socks5h://127.0.0.1:$port" https://www.cloudflare.com/cdn-cgi/trace
    $ip = ($trace | Select-String '^ip=' | Select-Object -First 1).Line
    $warp = ($trace | Select-String '^warp=' | Select-Object -First 1).Line
    Write-Host "trace: $ip $warp"
    if ($warp -ne 'warp=on') {
        Write-Host "== sing-box gunlugu =="
        Get-Content $logPath -Tail 12 -ErrorAction SilentlyContinue
        throw "WARP trafigi akmadi (warp=$warp)"
    }
    Write-Host "SONUC: WARP motoru reserved ile trafik tasiyor."
} finally {
    if (-not $process.HasExited) { Stop-Process -Id $process.Id -Force }
}
