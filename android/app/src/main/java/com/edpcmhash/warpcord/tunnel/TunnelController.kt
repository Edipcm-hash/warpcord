package com.edpcmhash.warpcord.tunnel

import android.content.Context
import com.edpcmhash.warpcord.log.AppLog
import com.wireguard.android.backend.Backend
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Statistics
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import java.io.BufferedReader
import java.io.StringReader

/**
 * Thin wrapper over the WireGuard GoBackend.
 *
 * The library builds the VpnService interface for us; per-app routing comes from
 * the config keys IncludedApplications/ExcludedApplications, which is why the
 * Discord-only promise survives the port.
 */
class TunnelController(context: Context) {

    private val backend: Backend = GoBackend(context.applicationContext)

    private val tunnel = object : Tunnel {
        override fun getName(): String = TUNNEL_NAME

        override fun onStateChange(newState: Tunnel.State) {
            AppLog.info("tünel durumu: $newState")
        }
    }

    fun up(configText: String): Result<Long> {
        val started = System.currentTimeMillis()
        return try {
            val config = Config.parse(BufferedReader(StringReader(configText)))
            backend.setState(tunnel, Tunnel.State.UP, config)
            AppLog.ok("tünel açıldı (${System.currentTimeMillis() - started} ms)")
            Result.success(started)
        } catch (ex: Exception) {
            AppLog.error("tünel açılamadı: ${ex.message ?: ex.javaClass.simpleName}")
            Result.failure(ex)
        }
    }

    fun down() {
        try {
            backend.setState(tunnel, Tunnel.State.DOWN, null)
            AppLog.info("tünel kapatıldı")
        } catch (ex: Exception) {
            AppLog.warn("tünel kapatılırken hata: ${ex.message ?: ex.javaClass.simpleName}")
        }
    }

    fun state(): Tunnel.State = try {
        backend.getState(tunnel)
    } catch (_: Exception) {
        Tunnel.State.DOWN
    }

    fun statistics(): Statistics? = try {
        backend.getStatistics(tunnel)
    } catch (_: Exception) {
        null
    }

    fun version(): String = try {
        backend.getVersion()
    } catch (_: Exception) {
        "?"
    }

    companion object {
        const val TUNNEL_NAME = "warpcord"
        const val DISCORD_PACKAGE = "com.discord"
        const val SELF_PACKAGE = "com.edpcmhash.warpcord"
    }
}
