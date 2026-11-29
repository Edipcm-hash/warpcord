package com.edpcmhash.warpcord.tunnel

/**
 * Watches the first seconds of a tunnel. An interface that is up but carries no
 * bytes is the signature of a line that blocks WARP, so the UI should say that
 * instead of showing a green "connected" forever.
 */
object TunnelWatchdog {

    enum class Verdict { IDLE, WARMING, FLOWING, NO_DATA }

    const val WARMUP_SECONDS = 15

    fun evaluate(up: Boolean, uplink: Long, downlink: Long, secondsUp: Long): Verdict {
        if (!up) return Verdict.IDLE
        if (uplink + downlink > 0) return Verdict.FLOWING
        if (secondsUp < WARMUP_SECONDS) return Verdict.WARMING
        return Verdict.NO_DATA
    }
}
