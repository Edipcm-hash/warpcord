package com.edpcmhash.warpcord.tunnel

/**
 * Decides what the VpnService should do for a start command. Kept pure so the
 * restart paths are unit-tested without Android.
 */
object ServiceAction {

    data class Plan(
        val start: Boolean,
        val stop: Boolean,
        val config: String,
        val include: String,
        val reason: String,
        val clearStorage: Boolean = false
    )

    fun resolve(action: String?, storedConfig: String?, storedInclude: String?): Plan {
        if (action == WarpVpnService.ACTION_STOP) {
            // Forget the configuration too, otherwise a START_STICKY restart would
            // silently reconnect right after the user pressed disconnect.
            return Plan(false, true, "", "", "explicit stop", clearStorage = true)
        }

        // Android restarts a START_STICKY service with a null intent after the
        // process was killed; the last configuration is the only way back.
        val restored = action == null || action == WarpVpnService.ACTION_RESTORE
        val config = storedConfig.orEmpty()
        val include = storedInclude.orEmpty()

        if (config.isBlank()) {
            return Plan(false, true, "", include, "no configuration", clearStorage = true)
        }
        return Plan(true, false, config, include, if (restored) "restored" else "start")
    }
}
