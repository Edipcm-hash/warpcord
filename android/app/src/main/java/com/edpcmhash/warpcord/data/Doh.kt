package com.edpcmhash.warpcord.data

import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.InetAddress
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * DNS over HTTPS (Cloudflare JSON API) for WarpCord's own requests.
 *
 * Some ISPs answer `discord.com` with a block page address (the device log showed
 * 195.175.254.2 instead of Discord's Cloudflare IPs). Resolving through
 * https://1.1.1.1/dns-query sidesteps that, so registration, update checks and
 * probes see the real addresses.
 */
object Doh : Dns {

    private const val ENDPOINT = "https://1.1.1.1/dns-query"
    private const val TTL_MS = 10 * 60 * 1000L

    private data class Entry(val addresses: List<InetAddress>, val at: Long)

    private val cache = ConcurrentHashMap<String, Entry>()

    private val client = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .callTimeout(6, TimeUnit.SECONDS)
        .build()

    override fun lookup(hostname: String): List<InetAddress> {
        val now = System.currentTimeMillis()
        cache[hostname]?.let { entry ->
            if (now - entry.at < TTL_MS && entry.addresses.isNotEmpty()) return entry.addresses
        }

        val resolved = runCatching { query(hostname) }.getOrDefault(emptyList())
        if (resolved.isNotEmpty()) {
            cache[hostname] = Entry(resolved, now)
            return resolved
        }
        // Last resort: the platform resolver (may be poisoned, but better than nothing).
        return Dns.SYSTEM.lookup(hostname)
    }

    fun query(hostname: String): List<InetAddress> {
        val request = Request.Builder()
            .url("$ENDPOINT?name=$hostname&type=A")
            .header("accept", "application/dns-json")
            .build()
        val body = client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return emptyList()
            response.body?.string().orEmpty()
        }
        return parseAnswers(body)
    }

    /** Parses the Cloudflare/Google JSON DNS response; unit-tested without network. */
    fun parseAnswers(json: String): List<InetAddress> {
        return try {
            val root = JSONObject(json)
            val answers = root.optJSONArray("Answer") ?: return emptyList()
            val addresses = ArrayList<InetAddress>()
            for (i in 0 until answers.length()) {
                val answer = answers.optJSONObject(i) ?: continue
                if (answer.optInt("type", 0) != 1) continue // A records only
                val data = answer.optString("data")
                if (data.isBlank()) continue
                runCatching { InetAddress.getByName(data) }.getOrNull()?.let { addresses.add(it) }
            }
            addresses.distinct()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun clear() = cache.clear()
}
