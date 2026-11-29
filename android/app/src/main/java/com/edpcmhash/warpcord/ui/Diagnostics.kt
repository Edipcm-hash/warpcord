package com.edpcmhash.warpcord.ui

import android.content.Context
import android.os.Build
import com.edpcmhash.warpcord.BuildConfig
import com.edpcmhash.warpcord.log.AppLog
import com.edpcmhash.warpcord.warp.Phase
import com.edpcmhash.warpcord.warp.WarpState

/**
 * Plain-text report the user can copy and send when the tunnel misbehaves.
 * Secrets (private key, token) never enter it.
 */
object Diagnostics {

    private fun engineLog(context: Context?): String {
        if (context == null) return "(yok)"
        return try {
            val file = java.io.File(context.filesDir, "singbox.log")
            if (!file.exists()) return "(dosya yok)"
            val lines = file.readLines()
            lines.takeLast(60).joinToString("\n").ifBlank { "(boş)" }
        } catch (ex: Exception) {
            "(okunamadı: ${ex.message})"
        }
    }
    fun report(context: Context?, state: WarpState, engineVersion: String): String {
        val builder = StringBuilder()
        builder.appendLine("WarpCord Android")
        builder.appendLine("version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        builder.appendLine("engine: $engineVersion")
        builder.appendLine("device: ${Build.MANUFACTURER ?: "?"} ${Build.MODEL ?: "?"}")
        builder.appendLine("android: ${Build.VERSION.RELEASE ?: "?"} (sdk ${Build.VERSION.SDK_INT})")
        val abis = Build.SUPPORTED_ABIS?.joinToString(", ") ?: "—"
        builder.appendLine("abi: $abis")
        builder.appendLine("phase: ${state.phase}")
        builder.appendLine("endpoint: ${state.endpoint}")
        builder.appendLine("latency: ${if (state.latencyMs > 0) "${state.latencyMs} ms" else "—"}")
        builder.appendLine("provider: ${state.provider.ifBlank { "—" }}")
        builder.appendLine("scope: ${state.scopeSummary}")
        builder.appendLine("discord: ${if (state.discordInstalled) "installed" else "missing"}")
        builder.appendLine("browsers: ${state.browsersInstalled}")
        builder.appendLine("error: ${state.error ?: "—"}")
        builder.appendLine("--- engine log ---")
        builder.appendLine(engineLog(context))
        builder.appendLine("--- app log ---")
        builder.appendLine(AppLog.text())
        return builder.toString()
    }
}
