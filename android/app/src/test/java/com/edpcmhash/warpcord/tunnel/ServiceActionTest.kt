package com.edpcmhash.warpcord.tunnel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ServiceActionTest {

    private val config = """{"endpoints":[]}"""

    @Test
    fun explicitStopWins() {
        val plan = ServiceAction.resolve(WarpVpnService.ACTION_STOP, config, "com.discord")
        assertFalse(plan.start)
        assertTrue(plan.stop)
        assertEquals("explicit stop", plan.reason)
        assertTrue(plan.clearStorage)
    }

    @Test
    fun normalStartUsesStoredConfiguration() {
        val plan = ServiceAction.resolve(WarpVpnService.ACTION_START, config, "com.discord,com.android.chrome")
        assertTrue(plan.start)
        assertEquals(config, plan.config)
        assertEquals("com.discord,com.android.chrome", plan.include)
    }

    @Test
    fun nullIntentRestoresAfterProcessDeath() {
        val plan = ServiceAction.resolve(null, config, "com.discord")
        assertTrue(plan.start)
        assertEquals("restored", plan.reason)
        assertEquals(config, plan.config)
    }

    @Test
    fun restoreWithoutConfigurationStops() {
        val plan = ServiceAction.resolve(null, null, null)
        assertFalse(plan.start)
        assertTrue(plan.stop)
        assertEquals("no configuration", plan.reason)
        assertTrue(plan.clearStorage)
    }

    @Test
    fun emptyConfigurationNeverStarts() {
        val plan = ServiceAction.resolve(WarpVpnService.ACTION_START, "   ", "com.discord")
        assertFalse(plan.start)
        assertEquals("no configuration", plan.reason)
    }

    @Test
    fun explicitRestoreAlsoWorks() {
        val plan = ServiceAction.resolve(WarpVpnService.ACTION_RESTORE, config, "")
        assertTrue(plan.start)
        assertEquals("restored", plan.reason)
    }
}
