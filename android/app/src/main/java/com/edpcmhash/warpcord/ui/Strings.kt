package com.edpcmhash.warpcord.ui

import android.content.Context
import java.util.Locale

/**
 * Tiny TR/EN table. The desktop client uses Turkish source strings as keys; here
 * a small key map keeps the same habit while staying testable (both maps must
 * have the same keys, see StringsTest).
 */
object Strings {

    const val TR = "tr"
    const val EN = "en"

    private val tr = mapOf(
        "tagline" to "Discord'a özel split tunnel",
        "idle" to "BAĞLI DEĞİL",
        "connecting" to "BAĞLANIYOR",
        "connected" to "BAĞLI",
        "disconnecting" to "KAPATILIYOR",
        "error" to "SORUN VAR",
        "connect" to "Bağlan",
        "disconnect" to "Bağlantıyı kes",
        "repair" to "Onar",
        "endpoint" to "Uç",
        "provider" to "Sağlayıcı",
        "scope" to "Kapsam",
        "latency" to "Discord API (dogrudan)",
        "traffic" to "Trafik",
        "uptime" to "Süre",
        "logs" to "Günlük",
        "copy" to "Kopyala",
        "clear" to "Sil",
        "checkUpdate" to "Güncelleme",
        "diagnostics" to "Tanı",
        "mode" to "Motor",
        "modeAuto" to "Otomatik",
        "modeWarp" to "WARP",
        "modeDpi" to "DPI",
        "noData" to "Tünel açık ama veri akmıyor — hat WARP'ı engelliyor olabilir. TANI raporunu paylaş.",
        "diagnosticsCopied" to "Tanı raporu kopyalandı",
        "about" to "Hakkında",
        "discordMissing" to "Discord kurulu değil: tünel açılır ama yakalayacak uygulama bulunmaz.",
        "discordRequired" to "Discord kurulu değil. Önce Discord'u kur, sonra bağlan.",
        "updateAvailable" to "Yeni sürüm var",
        "upToDate" to "Güncel",
        "updateOpen" to "Sayfayı aç",
        "aboutText" to "Discord trafiğini ücretsiz WARP tünelinden geçirir; diğer uygulamalar doğrudan çıkar. Sunucu yok, hesap yok, telemetri yok.",
        "version" to "Sürüm",
        "engine" to "Motor",
        "noAccount" to "Henüz cihaz kaydı yok",
        "clearLogsConfirm" to "Günlük temizlensin mi?",
        "copied" to "Kopyalandı",
        "vpnPermission" to "VPN izni verilmedi",
        "registerFailed" to "Kayıt başarısız",
        "tunnelFailed" to "Tünel açılamadı",
        "connectingLog" to "WARP cihazı kaydediliyor…",
        "scope" to "KAPSAM",
        "discordApp" to "Discord uygulaması",
        "browsers" to "Tarayıcılar",
        "installedShort" to "kurulu",
        "missingShort" to "kurulu değil",
        "none" to "yok",
        "scopeHint" to "Yalnızca seçilen uygulamalar tünelden çıkar; gerisi doğrudan gider.",
        "browserFallback" to "Discord uygulaması bulunamadı: web sürümü (discord.com) için tarayıcılar tünelleniyor.",
        "allApps" to "Tüm uygulamalar",
        "allAppsHint" to "Kapsam sorun çıkarırsa tüm trafiği tünelden geçir (VPN gibi).",
        "detected" to "Algılanan",        "ready" to "Hazır",
    )

    private val en = mapOf(
        "tagline" to "Discord-only split tunnel",
        "idle" to "NOT CONNECTED",
        "connecting" to "CONNECTING",
        "connected" to "CONNECTED",
        "disconnecting" to "DISCONNECTING",
        "error" to "PROBLEM",
        "connect" to "Connect",
        "disconnect" to "Disconnect",
        "repair" to "Repair",
        "endpoint" to "Endpoint",
        "provider" to "Provider",
        "scope" to "Scope",
        "latency" to "Discord API (direct)",
        "traffic" to "Traffic",
        "uptime" to "Uptime",
        "logs" to "Log",
        "copy" to "Copy",
        "clear" to "Clear",
        "checkUpdate" to "Update",
        "diagnostics" to "Diagnostics",
        "mode" to "Engine",
        "modeAuto" to "Auto",
        "modeWarp" to "WARP",
        "modeDpi" to "DPI",
        "noData" to "Tunnel is up but no data flows — the line may be blocking WARP. Share the diagnostics report.",
        "diagnosticsCopied" to "Diagnostics report copied",
        "about" to "About",
        "discordMissing" to "Discord is not installed: the tunnel starts but has no app to capture.",
        "discordRequired" to "Discord is not installed. Install it first, then connect.",
        "updateAvailable" to "New version available",
        "upToDate" to "Up to date",
        "updateOpen" to "Open page",
        "aboutText" to "Routes Discord traffic through a free WARP tunnel; everything else goes direct. No server, no account, no telemetry.",
        "version" to "Version",
        "engine" to "Engine",
        "noAccount" to "No device registration yet",
        "clearLogsConfirm" to "Clear the log?",
        "copied" to "Copied",
        "vpnPermission" to "VPN permission was not granted",
        "registerFailed" to "Registration failed",
        "tunnelFailed" to "Could not start the tunnel",
        "connectingLog" to "Registering a WARP device…",
        "scope" to "SCOPE",
        "discordApp" to "Discord app",
        "browsers" to "Browsers",
        "installedShort" to "installed",
        "missingShort" to "not installed",
        "none" to "none",
        "scopeHint" to "Only the selected apps leave through the tunnel; everything else goes direct.",
        "browserFallback" to "No Discord app found: browsers are tunnelled so the web client (discord.com) works.",
        "allApps" to "All apps",
        "allAppsHint" to "If per-app scope misbehaves, tunnel everything (like a VPN).",
        "detected" to "Detected",        "ready" to "Ready",
    )

    fun language(context: Context?): String {
        // minSdk 26, so the LocaleList API is always available.
        val code = context?.resources?.configuration?.locales?.get(0)?.language
            ?: Locale.getDefault().language
        return if (code.equals("tr", ignoreCase = true)) TR else EN
    }

    fun get(language: String, key: String): String {
        val table = if (language == TR) tr else en
        return table[key] ?: key
    }

    fun keys(): Set<String> = tr.keys

    fun values(language: String): Map<String, String> = if (language == TR) tr else en
}
