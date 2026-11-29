package com.edpcmhash.warpcord.tunnel

/**
 * Reads the engine log and decides whether WARP can leave this line at all.
 * Pure so the important patterns are unit-tested against real log lines.
 */
object WarpBlockDetector {

    private val markers = listOf(
        "failed to send handshake",
        "handshake initiation",
        "no recent network activity",
        "failed to send handshake initiation"
    )

    fun isBlocked(logTail: String): Boolean {
        if (logTail.isBlank()) return false
        val lower = logTail.lowercase()
        return markers.any { lower.contains(it) }
    }
}
