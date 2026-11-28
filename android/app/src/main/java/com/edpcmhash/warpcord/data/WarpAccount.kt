package com.edpcmhash.warpcord.data

import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * A registered free WARP device: the fields the WireGuard config needs plus the
 * identity Cloudflare handed out (kept so repeat installs reuse the device).
 */
data class WarpAccount(
    val privateKey: String,
    val publicKey: String,
    val addressV4: String,
    val addressV6: String,
    val peerPublicKey: String,
    val endpointHost: String,
    val endpointPort: Int,
    val reserved: List<Int>,
    val clientId: String,
    val deviceId: String,
    val accountId: String,
    val registeredAt: String
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("privateKey", privateKey)
        put("publicKey", publicKey)
        put("addressV4", addressV4)
        put("addressV6", addressV6)
        put("peerPublicKey", peerPublicKey)
        put("endpointHost", endpointHost)
        put("endpointPort", endpointPort)
        put("reserved", JSONArray(reserved))
        put("clientId", clientId)
        put("deviceId", deviceId)
        put("accountId", accountId)
        put("registeredAt", registeredAt)
    }

    fun endpoint(): String = if (endpointHost.contains(':')) "[$endpointHost]:$endpointPort" else "$endpointHost:$endpointPort"

    companion object {
        private val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

        fun now(): String = stamp.format(Date())

        fun fromJson(json: JSONObject?): WarpAccount? {
            if (json == null) return null
            val privateKey = json.optString("privateKey")
            val peer = json.optString("peerPublicKey")
            val host = json.optString("endpointHost")
            if (privateKey.isEmpty() || peer.isEmpty()) return null
            val reservedArray = json.optJSONArray("reserved")
            val reserved = ArrayList<Int>()
            if (reservedArray != null) {
                for (i in 0 until reservedArray.length()) reserved.add(reservedArray.optInt(i))
            }
            return WarpAccount(
                privateKey = privateKey,
                publicKey = json.optString("publicKey"),
                addressV4 = json.optString("addressV4"),
                addressV6 = json.optString("addressV6"),
                peerPublicKey = peer,
                endpointHost = host,
                endpointPort = json.optInt("endpointPort", 2408),
                reserved = reserved,
                clientId = json.optString("clientId"),
                deviceId = json.optString("deviceId"),
                accountId = json.optString("accountId"),
                registeredAt = json.optString("registeredAt")
            )
        }

        /**
         * Maps the Cloudflare registration response onto our account shape.
         * Mirrors the desktop ConvertTo-WarpAccount so both clients agree.
         */
        fun fromRegistration(response: JSONObject, privateKey: String): WarpAccount? {
            val config = response.optJSONObject("config") ?: return null
            val peers = config.optJSONArray("peers") ?: return null
            if (peers.length() == 0) return null
            val peer = peers.optJSONObject(0) ?: return null
            val peerKey = peer.optString("public_key")
            if (peerKey.isEmpty()) return null

            val clientId = config.optString("client_id")
            val reserved = reservedFromClientId(clientId)
            val addresses = config.optJSONObject("interface")?.optJSONObject("addresses")
            val endpoint = peer.optJSONObject("endpoint")
            val v4 = endpoint?.optString("v4").orEmpty()
            val declaredHost = stripPort(endpoint?.optString("host").orEmpty())
            val v4Address = stripPort(v4)
            // The live API sends "engage.cloudflareclient.com:2408" and
            // "162.159.192.2:0"; prefer the concrete IP, and never trust a :0 port.
            val host = if (isIpv4(v4Address)) v4Address else declaredHost
            val port = endpointPort(v4, endpoint?.optJSONArray("ports"))

            return WarpAccount(
                privateKey = privateKey,
                publicKey = response.optString("key"),
                addressV4 = normalizeCidr(addresses?.optString("v4").orEmpty(), 32),
                addressV6 = normalizeCidr(addresses?.optString("v6").orEmpty(), 128),
                peerPublicKey = peerKey,
                endpointHost = if (host.isNotEmpty()) host else "162.159.192.1",
                endpointPort = port,
                reserved = reserved,
                clientId = clientId,
                deviceId = response.optString("id"),
                accountId = response.optJSONObject("account")?.optString("id").orEmpty(),
                registeredAt = now()
            )
        }

        fun stripPort(value: String): String {
            val trimmed = value.trim()
            if (trimmed.isEmpty()) return trimmed
            if (trimmed.startsWith("[")) {
                val close = trimmed.indexOf(']')
                return if (close > 0) trimmed.substring(1, close) else trimmed
            }
            val lastColon = trimmed.lastIndexOf(':')
            if (lastColon > 0 && trimmed.substring(lastColon + 1).all { it.isDigit() }) {
                // host:port has exactly one colon; a bare IPv6 address has many.
                return if (trimmed.count { it == ':' } == 1) trimmed.substring(0, lastColon) else trimmed
            }
            return trimmed
        }

        fun isIpv4(value: String): Boolean =
            value.isNotEmpty() && value.count { it == '.' } == 3 && value.all { it.isDigit() || it == '.' } &&
                value.split('.').size == 4 && value.split('.').all { part -> part.isNotEmpty() && part.toIntOrNull()?.let { it in 0..255 } == true }

        fun normalizeCidr(address: String, prefix: Int): String {
            val trimmed = address.trim()
            if (trimmed.isEmpty()) return trimmed
            if (trimmed.contains('/')) return trimmed
            return "$trimmed/$prefix"
        }
        /** The first three bytes of the base64 client id; Cloudflare's routing hint. */
        fun reservedFromClientId(clientId: String): List<Int> {
            if (clientId.isEmpty()) return listOf(0, 0, 0)
            return try {
                val decoded = java.util.Base64.getDecoder().decode(clientId)
                if (decoded.size >= 3) listOf(decoded[0].toInt() and 0xFF, decoded[1].toInt() and 0xFF, decoded[2].toInt() and 0xFF)
                else listOf(0, 0, 0)
            } catch (_: Exception) {
                listOf(0, 0, 0)
            }
        }

        fun endpointPort(v4: String, ports: JSONArray?): Int {
            if (ports != null) {
                for (i in 0 until ports.length()) {
                    val candidate = ports.optInt(i, 0)
                    if (candidate > 0) return candidate
                }
            }
            val match = Regex(":(\\d+)$").find(v4.trim())
            val parsed = match?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
            return if (parsed > 0) parsed else 2408
        }
    }
}
