package com.edpcmhash.warpcord.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Builds the sing-box JSON we hand to libbox. Pure Kotlin so the unit tests can
 * assert the parts that matter (the WARP endpoint must carry `reserved`, the tun
 * inbound must auto-route, and DNS must be our DoH-capable server).
 */
object SingBoxConfig {

    const val TUN_ADDRESS = "172.19.0.1/30"
    const val TUN_MTU = 1400
    const val DNS_SERVER = "1.1.1.1"

    fun build(account: WarpAccount, logLevel: String = "info", logOutput: String? = null): String {
        val root = JSONObject()

        val log = JSONObject()
            .put("level", logLevel)
            .put("timestamp", true)
        if (!logOutput.isNullOrBlank()) log.put("output", logOutput)
        root.put("log", log)
        root.put("experimental", JSONObject().put("cache_file", JSONObject().put("enabled", false)))

        root.put(
            "dns", JSONObject()
                .put(
                    "servers", JSONArray().put(
                        JSONObject()
                            .put("type", "udp")
                            .put("tag", "dns")
                            .put("server", DNS_SERVER)
                    )
                )
                .put("final", "dns")
        )

        val addresses = JSONArray().put(TUN_ADDRESS)
        root.put(
            "inbounds", JSONArray().put(
                JSONObject()
                    .put("type", "tun")
                    .put("tag", "tun-in")
                    .put("address", addresses)
                    .put("mtu", TUN_MTU)
                    .put("auto_route", true)
                    .put("strict_route", false)
                    .put("stack", "gvisor")
            )
        )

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
                .put("auto_detect_interface", true)
                .put("final", "warp")
                .put(
                    "rules", JSONArray()
                        .put(JSONObject().put("action", "sniff"))
                        .put(JSONObject().put("protocol", "dns").put("action", "hijack-dns"))
                )
        )

        return root.toString()
    }

    fun looksValid(json: String): Boolean {
        return try {
            val root = JSONObject(json)
            val endpoints = root.optJSONArray("endpoints") ?: return false
            if (endpoints.length() == 0) return false
            val peer = endpoints.optJSONObject(0)?.optJSONArray("peers")?.optJSONObject(0) ?: return false
            peer.optString("public_key").isNotEmpty() &&
                peer.optString("address").isNotEmpty() &&
                peer.optInt("port", 0) > 0 &&
                root.optJSONArray("inbounds")?.length() ?: 0 > 0
        } catch (_: Exception) {
            false
        }
    }
}
