package com.edpcmhash.warpcord.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Builds the sing-box JSON we hand to libbox. Pure Kotlin so the unit tests can
 * assert the parts that matter, and every variant is validated against the real
 * parser with tools/check-android-config.ps1.
 */
object SingBoxConfig {

    const val TUN_ADDRESS = "172.19.0.1/30"
    const val TUN_MTU = 1400
    const val DNS_SERVER = "1.1.1.1"

    /** Domains Discord talks to; sniffing maps them even when only an IP is known. */
    val DISCORD_DOMAINS = listOf(
        "discord.com",
        "discord.gg",
        "discordapp.com",
        "discordapp.net",
        "discord.media",
        "discordstatus.com",
        "discord.co",
        "discordapp.io",
        "discordsays.com",
        "discordmerch.com"
    )

    fun build(account: WarpAccount, logLevel: String = "info", logOutput: String? = null): String {
        val root = base(logLevel, logOutput)
        root.put("dns", dnsSection())

        val peer = JSONObject()
            .put("address", account.endpointHost)
            .put("port", account.endpointPort)
            .put("public_key", account.peerPublicKey)
            .put("allowed_ips", JSONArray().put("0.0.0.0/0"))
            .put("persistent_keepalive_interval", 25)
        // WARP drops data unless these three client id bytes travel in the
        // handshake header; this is the whole reason we moved to libbox.
        if (account.reserved.size == 3) {
            peer.put("reserved", JSONArray(account.reserved))
        }

        val endpoint = JSONObject()
            .put("type", "wireguard")
            .put("tag", "warp")
            .put("address", JSONArray().put(account.addressV4))
            .put("private_key", account.privateKey)
            .put("mtu", 1280)
            .put("peers", JSONArray().put(peer))
        root.put("endpoints", JSONArray().put(endpoint))

        root.put(
            "route", JSONObject()
                .put("auto_detect_interface", false)
                .put("final", "warp")
                .put("rules", JSONArray()
                    .put(JSONObject().put("action", "sniff"))
                    .put(JSONObject().put("protocol", "dns").put("action", "hijack-dns"))
                )
        )
        return root.toString()
    }

    /**
     * DPI mode: no WARP at all. Traffic is routed straight out, but TLS records
     * for the selected packages and Discord domains are fragmented, which defeats
     * the SNI-based shaping some ISPs apply.
     */
    fun buildDpi(packages: List<String>, logLevel: String = "info", logOutput: String? = null): String {
        val root = base(logLevel, logOutput)
        root.put("dns", dnsSection())
        root.put("outbounds", JSONArray().put(JSONObject().put("type", "direct").put("tag", DIRECT)))

        val rules = JSONArray()
        rules.put(JSONObject().put("action", "sniff"))
        rules.put(JSONObject().put("protocol", "dns").put("action", "hijack-dns"))

        val realPackages = packages.filter { it.isNotBlank() && it != "com.edpcmhash.warpcord" }
        if (realPackages.isNotEmpty()) {
            rules.put(
                JSONObject()
                    .put("package_name", JSONArray(realPackages))
                    .put("outbound", DIRECT)
                    .put("tls_record_fragment", true)
            )
        }
        rules.put(
            JSONObject()
                .put("domain_suffix", JSONArray(DISCORD_DOMAINS))
                .put("outbound", DIRECT)
                .put("tls_record_fragment", true)
        )

        root.put(
            "route", JSONObject()
                .put("auto_detect_interface", false)
                .put("final", DIRECT)
                .put("rules", rules)
        )
        return root.toString()
    }

    fun modeOf(json: String): String = try {
        val root = JSONObject(json)
        val endpoints = root.optJSONArray("endpoints")
        if (endpoints != null && endpoints.length() > 0) "warp" else "dpi"
    } catch (_: Exception) {
        "unknown"
    }

    fun looksValid(json: String): Boolean {
        return try {
            val root = JSONObject(json)
            val inbounds = root.optJSONArray("inbounds") ?: return false
            if (inbounds.length() == 0) return false
            val endpoints = root.optJSONArray("endpoints")
            if (endpoints != null && endpoints.length() > 0) {
                val peer = endpoints.optJSONObject(0)?.optJSONArray("peers")?.optJSONObject(0) ?: return false
                peer.optString("public_key").isNotEmpty() &&
                    peer.optString("address").isNotEmpty() &&
                    peer.optInt("port", 0) > 0
            } else {
                root.optJSONArray("outbounds")?.length() ?: 0 > 0
            }
        } catch (_: Exception) {
            false
        }
    }

    private const val DIRECT = "direct"

    private fun base(logLevel: String, logOutput: String?): JSONObject {
        val root = JSONObject()
        val log = JSONObject().put("level", logLevel).put("timestamp", true)
        if (!logOutput.isNullOrBlank()) log.put("output", logOutput)
        root.put("log", log)
        root.put("experimental", JSONObject().put("cache_file", JSONObject().put("enabled", false)))

        root.put(
            "inbounds", JSONArray().put(
                JSONObject()
                    .put("type", "tun")
                    .put("tag", "tun-in")
                    .put("address", JSONArray().put(TUN_ADDRESS))
                    .put("mtu", TUN_MTU)
                    .put("auto_route", true)
                    .put("strict_route", false)
                    .put("stack", "gvisor")
            )
        )
        return root
    }

    private fun dnsSection(): JSONObject = JSONObject()
        .put(
            "servers", JSONArray().put(
                JSONObject()
                    .put("type", "https")
                    .put("tag", "dns")
                    .put("server", DNS_SERVER)
                    .put("server_port", 443)
                    .put("path", "/dns-query")
            )
        )
        .put("final", "dns")
}
