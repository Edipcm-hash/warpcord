package com.edpcmhash.warpcord.data

import com.edpcmhash.warpcord.log.AppLog
import com.edpcmhash.warpcord.net.Http
import com.wireguard.crypto.KeyPair
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Registers a free WARP device against Cloudflare, exactly like the desktop
 * engine does (same body, same headers, same fallback endpoint versions).
 */
class Registration(
    private val client: okhttp3.OkHttpClient = Http.client
) {

    sealed class Result {
        data class Success(val account: WarpAccount) : Result()
        data class Failure(val message: String) : Result()
    }

    private val endpoints = listOf(
        "https://api.cloudflareclient.com/v0a5641/reg",
        "https://api.cloudflareclient.com/v0a2158/reg",
        "https://api.cloudflareclient.com/v0i1909/reg"
    )

    suspend fun register(): Result = withContext(Dispatchers.IO) {
        val keyPair = KeyPair()
        val privateKey = keyPair.privateKey.toBase64()
        val publicKey = keyPair.publicKey.toBase64()

        val body = JSONObject().apply {
            put("key", publicKey)
            put("install_id", "")
            put("fcm_token", "")
            put("tos", tos())
            put("model", "PC")
            put("serial_number", "")
            put("locale", "en_US")
        }.toString()

        var lastError = "bilinmeyen hata"
        for (url in endpoints) {
            try {
                AppLog.step("WARP cihazı kaydediliyor: ${url.substringAfterLast('/')}")
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "okhttp/3.12.1")
                    .header("CF-Client-Version", "a-6.30-3106")
                    .header("Accept", "application/json")
                    .post(body.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()

                client.newCall(request).execute().use { response ->
                    val text = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        lastError = "HTTP ${response.code}"
                        AppLog.warn("kayıt reddedildi: HTTP ${response.code}")
                        return@use
                    }
                    val account = WarpAccount.fromRegistration(JSONObject(text), privateKey)
                    if (account == null) {
                        lastError = "cevap beklenen biçimde değil"
                        AppLog.warn("kayıt cevabı çözümlenemedi")
                        return@use
                    }
                    AppLog.ok("WARP cihazı kaydedildi (${account.addressV4})")
                    return@withContext Result.Success(account)
                }
            } catch (ex: Exception) {
                lastError = ex.message ?: ex.javaClass.simpleName
                AppLog.warn("kayıt denemesi başarısız: $lastError")
            }
        }
        Result.Failure(lastError)
    }

    private fun tos(): String {
        val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        format.timeZone = TimeZone.getTimeZone("UTC")
        return format.format(Date())
    }
}
