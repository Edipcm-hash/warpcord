package com.edpcmhash.warpcord.data

import com.edpcmhash.warpcord.log.AppLog
import com.edpcmhash.warpcord.net.Http
import com.edpcmhash.warpcord.data.Curve25519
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
        val keyPair = Curve25519.generateKeyPair()
        val privateKey = keyPair.privateBase64()
        val publicKey = keyPair.publicBase64()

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
                    val payload = JSONObject(text)
                    val account = WarpAccount.fromRegistration(payload, privateKey)
                    if (account == null) {
                        lastError = "cevap beklenen biçimde değil"
                        AppLog.warn("kayıt cevabı çözümlenemedi")
                        return@use
                    }
                    // A fresh WARP device is registered with warp_enabled=false;
                    // without this PATCH the handshake is answered but no data
                    // is forwarded.
                    enable(account.deviceId, payload.optString("token"))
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

/** Turns the WARP tunnel on for this device (`PATCH /reg/{id}` + bearer). */
    private fun enable(deviceId: String, token: String) {
        if (deviceId.isEmpty() || token.isEmpty()) {
            AppLog.warn("etkinleştirme atlandı: token/cihaz yok")
            return
        }
        for (version in listOf("v0a2158", "v0a5641")) {
            try {
                val request = Request.Builder()
                    .url("https://api.cloudflareclient.com/$version/reg/$deviceId")
                    .header("User-Agent", "okhttp/3.12.1")
                    .header("CF-Client-Version", "a-6.30-3106")
                    .header("Accept", "application/json")
                    .header("Authorization", "Bearer $token")
                    .patch(JSONObject().put("warp_enabled", true).toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
                client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (response.isSuccessful) {
                        val enabled = runCatching { JSONObject(body).optBoolean("warp_enabled", false) }.getOrDefault(false)
                        AppLog.ok("WARP etkinleştirildi (warp_enabled=$enabled)")
                        return
                    }
                    AppLog.warn("etkinleştirme HTTP ${response.code}")
                }
            } catch (ex: Exception) {
                AppLog.warn("etkinleştirme hatası: ${ex.message ?: ex.javaClass.simpleName}")
            }
        }
    }
    private fun tos(): String {
        val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        format.timeZone = TimeZone.getTimeZone("UTC")
        return format.format(Date())
    }
}
