package com.edpcmhash.warpcord.tunnel

import org.junit.Assert.assertEquals
import org.junit.Test

class TunnelWatchdogTest {

    @Test
    fun downIsIdle() {
        assertEquals(TunnelWatchdog.Verdict.IDLE, TunnelWatchdog.evaluate(false, 0, 0, 60))
    }

    @Test
    fun warmingUp() {
        assertEquals(TunnelWatchdog.Verdict.WARMING, TunnelWatchdog.evaluate(true, 0, 0, 3))
    }

    @Test
    fun trafficMeansFlowing() {
        assertEquals(TunnelWatchdog.Verdict.FLOWING, TunnelWatchdog.evaluate(true, 0, 12, 2))
        assertEquals(TunnelWatchdog.Verdict.FLOWING, TunnelWatchdog.evaluate(true, 40, 0, 30))
    }

    @Test
    fun silentTunnelIsFlaggedAfterWarmup() {
        assertEquals(
            TunnelWatchdog.Verdict.NO_DATA,
            TunnelWatchdog.evaluate(true, 0, 0, TunnelWatchdog.WARMUP_SECONDS.toLong())
        )
    }

    @Test
    fun exactlyAtWarmupIsAlreadyFlagged() {
        assertEquals(TunnelWatchdog.Verdict.NO_DATA, TunnelWatchdog.evaluate(true, 0, 0, 15))
        assertEquals(TunnelWatchdog.Verdict.WARMING, TunnelWatchdog.evaluate(true, 0, 0, 14))
    }
}
