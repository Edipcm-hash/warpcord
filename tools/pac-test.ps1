# Evaluates the generated PAC with the Windows JScript engine (cscript), so the
# routing rules are tested instead of assumed. WinINET provides dnsDomainIs,
# shExpMatch and friends; the harness defines them per the PAC spec.
$ErrorActionPreference = 'Stop'

$root = Split-Path -Parent $PSScriptRoot
. (Join-Path $PSScriptRoot 'warppac.ps1')

$pac = New-WarpPac -ProxyPort 1081
$pacPath = Join-Path $env:TEMP 'warpcord-pac-test.pac'
$harnessPath = Join-Path $env:TEMP 'warpcord-pac-test.js'
Set-Content -LiteralPath $pacPath -Value $pac -Encoding ascii

$harness = @'
function dnsDomainIs(host, domain) {
  return host.length >= domain.length &&
         host.substring(host.length - domain.length) == domain;
}
function isPlainHostName(host) { return host.indexOf(".") < 0; }
function shExpMatch(str, pattern) {
  var regex = new RegExp("^" + pattern.replace(/\./g, "\\.").replace(/\*/g, ".*").replace(/\?/g, ".") + "$");
  return regex.test(str);
}
function localHostOrDomainIs(host, hostdom) { return host == hostdom; }

var pacText = "";
var fso = new ActiveXObject("Scripting.FileSystemObject");
pacText = fso.OpenTextFile(WScript.Arguments(0), 1).ReadAll();
eval(pacText);

var cases = [
  ["discord.com", "PROXY"],
  ["gateway.discord.gg", "PROXY"],
  ["cdn.discordapp.com", "PROXY"],
  ["media.discordapp.net", "PROXY"],
  ["discord.dev", "PROXY"],
  ["example.com", "DIRECT"],
  ["notdiscord.com", "DIRECT"],
  ["discord.com.evil.example", "DIRECT"],
  ["discordapp.com.br", "DIRECT"]
];

var failed = 0;
for (var i = 0; i < cases.length; i++) {
  var host = cases[i][0];
  var want = cases[i][1];
  var result = FindProxyForURL("https://" + host + "/", host);
  var ok = result.indexOf(want) == 0;
  if (!ok) failed++;
  WScript.Echo((ok ? "  [ok]   " : "  [FAIL] ") + host + " -> " + result);
}
WScript.Echo(failed == 0 ? "SONUC: PAC kurallari dogru." : "SONUC: " + failed + " kural basarisiz.");
WScript.Quit(failed == 0 ? 0 : 1);
'@
Set-Content -LiteralPath $harnessPath -Value $harness -Encoding ascii

& cscript.exe //nologo //E:JScript $harnessPath $pacPath
exit $LASTEXITCODE
