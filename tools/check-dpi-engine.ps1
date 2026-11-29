# WarpCord - DPI (TLS kayit parcalama) yolunu uctan uca dogrular.
#
# Android'in DPI modu da ayni sing-box kuralini kullanir:
#   route.rules[].tls_record_fragment = true
# Bu betik SOCKS inbound'lu bir yapilandirmayla motoru calistirir, Discord API'ye
# parcali TLS ile baglanir ve HTTP 200 bekler.
#
# Kullanim:
#   powershell -NoProfile -ExecutionPolicy Bypass -File tools\check-dpi-engine.ps1

$ErrorActionPreference = 'Stop'
$singBox = 'C:\ProgramData\DiscordTunnel\sing-box.exe'
if (-not (Test-Path $singBox)) { throw "sing-box yok: $singBox" }

$port = 1096
$configPath = Join-Path $env:TEMP 'warpcord-dpi-engine-check.json'
$logPath = Join-Path $env:TEMP 'warpcord-dpi-engine-check.log'
$bodyPath = Join-Path $env:TEMP 'warpcord-dpi-engine-check.body'

$config = [ordered]@{
    log = @{ level = 'warn' }
    inbounds = @(@{ type = 'socks'; tag = 'socks-in'; listen = '127.0.0.1'; listen_port = $port })
    outbounds = @(@{ type = 'direct'; tag = 'direct' })
    route = [ordered]@{
        auto_detect_interface = $true
        final = 'direct'
        rules = @(
            @{ action = 'sniff' },
            @{ protocol = 'dns'; action = 'hijack-dns' },
            @{ domain_suffix = @('discord.com', 'discord.gg', 'discordapp.com'); outbound = 'direct'; tls_record_fragment = $true }
        )
    }
}
[IO.File]::WriteAllText($configPath, ($config | ConvertTo-Json -Depth 8), [Text.UTF8Encoding]::new($false))

& $singBox check -c $configPath | Out-Null
if ($LASTEXITCODE -ne 0) { throw "sing-box check basarisiz" }

$process = Start-Process -FilePath $singBox -ArgumentList @('run', '-c', $configPath) -PassThru -RedirectStandardError $logPath -RedirectStandardOutput (Join-Path $env:TEMP 'warpcord-dpi-engine-check.out')
try {
    Start-Sleep -Seconds 5
    $result = curl.exe -s -o $bodyPath -w "%{http_code} %{time_appconnect} %{time_total}" --max-time 25 -x "socks5h://127.0.0.1:$port" https://discord.com/api/v9/gateway
    Write-Host "yanit (kod tls_toplam): $result"
    $code = ($result -split ' ')[0]
    if ($code -ne '200') {
        Write-Host "== sing-box gunlugu =="
        Get-Content $logPath -Tail 12 -ErrorAction SilentlyContinue
        throw "DPI uzerinden Discord API yanit vermedi (kod=$code)"
    }
    $body = Get-Content $bodyPath -Raw -ErrorAction SilentlyContinue
    if ($body -notmatch 'gateway') { throw "beklenmeyen govde: $body" }
    Write-Host "SONUC: DPI (tls_record_fragment) calisiyor, Discord API 200."
} finally {
    if (-not $process.HasExited) { Stop-Process -Id $process.Id -Force }
}
