# Builds the Discord-only PAC file used by the SAC-safe mode.
# Kept separate so warpac.ps1 and the tests share one source of truth.

function New-WarpPac {
    param([int]$ProxyPort = 1081)

    # The "DIRECT" fallback matters: if the local proxy dies while the PAC is
    # still configured, WinINET falls back to a plain connection instead of
    # leaving Discord without any network at all.
    return @"
function FindProxyForURL(url, host) {
  var h = host.toLowerCase();
  if (h == "discord.com" || h == "discord.gg" || h == "discordapp.com" || h == "discordapp.net" ||
      h == "discord.media" || h == "discord.dev" ||
      dnsDomainIs(h, ".discord.com") || dnsDomainIs(h, ".discord.gg") ||
      dnsDomainIs(h, ".discordapp.com") || dnsDomainIs(h, ".discordapp.net") ||
      dnsDomainIs(h, ".discord.media") || dnsDomainIs(h, ".discord.dev")) {
    return "PROXY 127.0.0.1:$ProxyPort; DIRECT";
  }
  return "DIRECT";
}
"@
}
