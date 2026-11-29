package com.edpcmhash.warpcord.data

import android.content.Context
import com.edpcmhash.warpcord.log.AppLog
import org.json.JSONObject

/** Persists the registered device and the small amount of UI state we keep. */
class AccountStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("warpcord", Context.MODE_PRIVATE)

    fun account(): WarpAccount? {
        val raw = prefs.getString(KEY_ACCOUNT, null) ?: return null
        return try {
            WarpAccount.fromJson(JSONObject(raw))
        } catch (ex: Exception) {
            AppLog.warn("kayıtlı cihaz okunamadı: ${ex.message}")
            null
        }
    }

    fun saveAccount(account: WarpAccount) {
        prefs.edit().putString(KEY_ACCOUNT, account.toJson().toString()).apply()
    }

    fun clearAccount() {
        prefs.edit().remove(KEY_ACCOUNT).apply()
    }

    var connectedAt: Long
        get() = prefs.getLong(KEY_CONNECTED_AT, 0L)
        set(value) = prefs.edit().putLong(KEY_CONNECTED_AT, value).apply()

    var lastLatency: Long
        get() = prefs.getLong(KEY_LATENCY, -1L)
        set(value) = prefs.edit().putLong(KEY_LATENCY, value).apply()

    var mode: String
        get() = prefs.getString(KEY_MODE, "auto") ?: "auto"
        set(value) = prefs.edit().putString(KEY_MODE, value).apply()

    /** True once the engine proved that WARP handshakes fail on this line. */
    var warpBlocked: Boolean
        get() = prefs.getBoolean(KEY_WARP_BLOCKED, false)
        set(value) = prefs.edit().putBoolean(KEY_WARP_BLOCKED, value).apply()

    var autoConnect: Boolean
        get() = prefs.getBoolean(KEY_AUTO, false)
        set(value) = prefs.edit().putBoolean(KEY_AUTO, value).apply()

    var includeDiscord: Boolean
        get() = prefs.getBoolean(KEY_SCOPE_DISCORD, true)
        set(value) = prefs.edit().putBoolean(KEY_SCOPE_DISCORD, value).apply()

    var includeBrowsers: Boolean
        get() = prefs.getBoolean(KEY_SCOPE_BROWSERS, false)
        set(value) = prefs.edit().putBoolean(KEY_SCOPE_BROWSERS, value).apply()

    /** True once we picked a sensible default for the scope on this device. */
    var includeAll: Boolean
        get() = prefs.getBoolean(KEY_SCOPE_ALL, false)
        set(value) = prefs.edit().putBoolean(KEY_SCOPE_ALL, value).apply()

    var scopeInitialised: Boolean
        get() = prefs.getBoolean(KEY_SCOPE_INIT, false)
        set(value) = prefs.edit().putBoolean(KEY_SCOPE_INIT, value).apply()

    private companion object {
        const val KEY_ACCOUNT = "account"
        const val KEY_CONNECTED_AT = "connectedAt"
        const val KEY_LATENCY = "latency"
        const val KEY_AUTO = "autoConnect"
        const val KEY_MODE = "tunnelMode"
        const val KEY_WARP_BLOCKED = "warpBlocked"
        const val KEY_SCOPE_DISCORD = "scopeDiscord"
        const val KEY_SCOPE_BROWSERS = "scopeBrowsers"
        const val KEY_SCOPE_INIT = "scopeInitialised"
        const val KEY_SCOPE_ALL = "scopeAll"
    }
}
