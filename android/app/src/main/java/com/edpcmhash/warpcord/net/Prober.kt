package com.edpcmhash.warpcord.net

import com.edpcmhash.warpcord.data.WarpAccount
import com.edpcmhash.warpcord.log.AppLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.net.InetAddress

data class ReleaseInfo(
    val tag: String,
    val pageUrl: String,
    val assetName: String?,
    val assetUrl: String?
)

/**
 * Network probes: Discord API latency, DoH resolution and the release check.
 * All of them go through whatever tunnel the process currently uses, so a
 * latency number here means "the tunnel works", not just "the network works".
 */
object Prober {

    private const val DISCORD_GATEWAY = "https://discord.com/api/v9/gateway"
    private const val DOH_URL = "https://cloudflare-dns.com/dns-query"
    private const val RELEASES_URL = "https://api.github.com/repos/Edipcm-hash/warpcord/releases/latest"

    suspend fun latency(): Long = withContext(Dispatchers.IO) {
        val started = System.currentTimeMillis()
        try {
            val request = Request.Builder().url(DISCORD_GATEWAY).header("Accept", "application/json").build()
            Http.probeClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    AppLog.warn("Discord API: HTTP ${response.code}")
                    return@withContext -1L
                }
                response.body?.string()
                System.currentTimeMillis() - started
            }
        } catch (ex: Exception) {
            AppLog.warn("Discord API erişilemedi: ${ex.message ?: ex.javaClass.simpleName}")
            -1L
        }
    }

    /** A/AAAA records via DNS-over-HTTPS, falling back to the system resolver. */
    suspend fun resolve(host: String): List<String> = withContext(Dispatchers.IO) {
        val doh = runCatching { resolveDoH(host) }.getOrDefault(emptyList())
        if (doh.isNotEmpty()) return@withContext doh
        runCatching { InetAddress.getAllByName(host).map { it.hostAddress ?: "" }.filter { it.isNotEmpty() } }
            .getOrDefault(emptyList())
    }

    private fun resolveDoH(host: String): List<String> {
        val url = "$DOH_URL?name=$host&type=A"
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/dns-json")
            .build()
        Http.probeClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return emptyList()
            val body = response.body?.string().orEmpty()
            val answer = JSONObject(body).optJSONArray("Answer") ?: return emptyList()
            val result = ArrayList<String>()
            for (i in 0 until answer.length()) {
                val record = answer.optJSONObject(i) ?: continue
                if (record.optInt("type") == 1) {
                    record.optString("data").takeIf { it.isNotEmpty() }?.let { result.add(it) }
                }
            }
            return result
        }
    }

    suspend fun latestRelease(): ReleaseInfo? = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(RELEASES_URL)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "WarpCord-Android")
                .build()
            Http.client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    AppLog.warn("sürüm denetimi: HTTP ${response.code}")
                    return@withContext null
                }
                val json = JSONObject(response.body?.string().orEmpty())
                val assets = json.optJSONArray("assets")
                var name: String? = null
                var url: String? = null
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val candidate = asset.optString("name")
                        if (candidate.endsWith(".apk", ignoreCase = true)) {
                            name = candidate
                            url = asset.optString("browser_download_url")
                            break
                        }
                    }
                }
                ReleaseInfo(
                    tag = json.optString("tag_name"),
                    pageUrl = json.optString("html_url"),
                    assetName = name,
                    assetUrl = url
                )
            }
        } catch (ex: Exception) {
            AppLog.warn("sürüm denetimi başarısız: ${ex.message ?: ex.javaClass.simpleName}")
            null
        }
    }

    private var providerCache: String? = null
    private var providerAt: Long = 0L

    /** ASN + ISP of the current public IP, cached for six hours. */
    suspend fun provider(force: Boolean = false): String = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val cached = providerCache
        // 15 minutes: the phone may switch between Wi-Fi and mobile data, and the
        // provider must follow the line that is actually in use.
        if (!force && cached != null && now - providerAt < 15L * 60 * 1000) return@withContext cached
        try {
            val trace = Http.probeClient.newCall(
                Request.Builder().url("https://1.1.1.1/cdn-cgi/trace").build()
            ).execute().use { it.body?.string().orEmpty() }
            val ip = trace.lineSequence()
                .firstOrNull { it.startsWith("ip=") }
                ?.removePrefix("ip=")
                ?.trim()
                .orEmpty()
            if (ip.isEmpty()) return@withContext ""

            val body = Http.probeClient.newCall(
                Request.Builder().url("https://ipwho.is/$ip").header("Accept", "application/json").build()
            ).execute().use { it.body?.string().orEmpty() }
            val json = JSONObject(body)
            if (!json.optBoolean("success", false)) return@withContext ""
            val connection = json.optJSONObject("connection") ?: return@withContext ""
            val isp = connection.optString("isp")
            val asn = connection.optLong("asn", 0L)
            val label = (if (asn > 0) "AS$asn · " else "") + isp
            providerCache = label
            providerAt = now
            label
        } catch (_: Exception) {
            ""
        }
    }
    /** Candidate endpoints for a future endpoint picker (kept small for now). */
    fun defaultPorts(account: WarpAccount): List<Int> =
        listOf(account.endpointPort, 2408, 500, 1701, 4500).distinct()
}
