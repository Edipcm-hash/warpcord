package com.edpcmhash.warpcord.tunnel

/**
 * Watches the first seconds of a tunnel. An interface that is up but carries no
 * bytes is the signature of a line that blocks the tunnel - but only when the
 * engine actually reported connections. With zero reported connections we have no
 * evidence either way (the counter API may lag or be unavailable), so we must not
 * accuse the line.
 */
object TunnelWatchdog {

    enum class Verdict { IDLE, WARMING, FLOWING, NO_DATA }

    const val WARMUP_SECONDS = 30

    fun evaluate(up: Boolean, uplink: Long, downlink: Long, secondsUp: Long, connections: Int): Verdict {
        if (!up) return Verdict.IDLE
        if (uplink + downlink > 0) return Verdict.FLOWING
        if (connections <= 0) return Verdict.WARMING
        if (secondsUp < WARMUP_SECONDS) return Verdict.WARMING
        return Verdict.NO_DATA
    }
}