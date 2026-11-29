package com.edpcmhash.warpcord.tunnel

import org.junit.Assert.assertEquals
import org.junit.Test

class TunnelWatchdogTest {

    @Test
    fun downIsIdle() {
        assertEquals(TunnelWatchdog.Verdict.IDLE, TunnelWatchdog.evaluate(false, 0, 0, 60, 5))
    }

    @Test
    fun warmingUp() {
        assertEquals(TunnelWatchdog.Verdict.WARMING, TunnelWatchdog.evaluate(true, 0, 0, 3, 2))
    }

    @Test
    fun trafficMeansFlowing() {
        assertEquals(TunnelWatchdog.Verdict.FLOWING, TunnelWatchdog.evaluate(true, 0, 12, 2, 1))
        assertEquals(TunnelWatchdog.Verdict.FLOWING, TunnelWatchdog.evaluate(true, 40, 0, 30, 3))
    }

    @Test
    fun silentTunnelWithConnectionsIsFlagged() {
        assertEquals(
            TunnelWatchdog.Verdict.NO_DATA,
            TunnelWatchdog.evaluate(true, 0, 0, TunnelWatchdog.WARMUP_SECONDS.toLong(), 2)
        )
    }

    @Test
    fun withoutConnectionsWeNeverAccuseTheLine() {
        // The counter API can lag or report nothing; that is not proof of blocking.
        assertEquals(TunnelWatchdog.Verdict.WARMING, TunnelWatchdog.evaluate(true, 0, 0, 300, 0))
    }

    @Test
    fun exactlyAtWarmupIsAlreadyFlagged() {
        assertEquals(TunnelWatchdog.Verdict.NO_DATA, TunnelWatchdog.evaluate(true, 0, 0, 30, 1))
        assertEquals(TunnelWatchdog.Verdict.WARMING, TunnelWatchdog.evaluate(true, 0, 0, 29, 1))
    }
}
