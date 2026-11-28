package com.edpcmhash.warpcord.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TunnelScopeTest {

    @Test
    fun discordAndBrowsersAreBothCaptured() {
        val installed = setOf(TunnelScope.DISCORD, "com.android.chrome", "org.mozilla.firefox", "com.example.other")
        val resolution = TunnelScope.resolve(installed, includeDiscord = true, includeBrowsers = true)

        assertTrue(resolution.included.contains(TunnelScope.DISCORD))
        assertTrue(resolution.included.contains("com.android.chrome"))
        assertTrue(resolution.included.contains("org.mozilla.firefox"))
        assertTrue(resolution.included.contains(TunnelScope.SELF))
        assertFalse(resolution.included.contains("com.example.other"))
        assertNull(resolution.problem)
        assertEquals(2, resolution.browsers.size)
        assertTrue(resolution.discordIncluded)
    }

    @Test
    fun missingDiscordFallsBackToBrowsers() {
        val installed = setOf("com.android.chrome")
        val resolution = TunnelScope.resolve(installed, includeDiscord = true, includeBrowsers = true)

        assertFalse(resolution.discordIncluded)
        assertFalse(resolution.included.contains(TunnelScope.DISCORD))
        assertTrue(resolution.included.contains("com.android.chrome"))
        assertNull(resolution.problem)
    }

    @Test
    fun nothingSelectedIsReported() {
        val resolution = TunnelScope.resolve(emptySet(), includeDiscord = false, includeBrowsers = false)
        assertEquals(TunnelScope.Problem.NOTHING_SELECTED, resolution.problem)
    }

    @Test
    fun selectedButNotInstalledIsReported() {
        val resolution = TunnelScope.resolve(emptySet(), includeDiscord = true, includeBrowsers = true)
        assertEquals(TunnelScope.Problem.NOTHING_INSTALLED, resolution.problem)
        assertEquals(listOf(TunnelScope.SELF), resolution.included)
    }

    @Test
    fun onlySelfWhenNothingElseSelected() {
        val installed = setOf(TunnelScope.DISCORD)
        val resolution = TunnelScope.resolve(installed, includeDiscord = false, includeBrowsers = false)
        assertEquals(listOf(TunnelScope.SELF), resolution.included)
    }

    @Test
    fun allAppsModeSendsNoIncludedListSoEverythingIsCaptured() {
        val installed = setOf(TunnelScope.DISCORD, "com.android.chrome", "org.mozilla.firefox")
        val resolution = TunnelScope.resolve(installed, includeDiscord = true, includeBrowsers = true, includeAll = true)

        assertTrue(resolution.allApps)
        assertTrue("empty list means no IncludedApplications key", resolution.included.isEmpty())
        assertNull(resolution.problem)
        assertEquals("tüm uygulamalar", TunnelScope.describe(resolution))
        assertEquals(2, resolution.browsers.size)
    }

    @Test
    fun allAppsModeWorksWithoutAnySelectedApp() {
        val resolution = TunnelScope.resolve(emptySet(), false, false, includeAll = true)
        assertTrue(resolution.allApps)
        assertNull(resolution.problem)
    }
    @Test
    fun describeMentionsWhatIsCaptured() {
        val installed = setOf(TunnelScope.DISCORD, "com.android.chrome")
        val resolution = TunnelScope.resolve(installed, includeDiscord = true, includeBrowsers = true)
        val text = TunnelScope.describe(resolution)
        assertTrue(text.contains("Discord"))
        assertTrue(text.contains("tarayıcı"))
        assertTrue(TunnelScope.describe(TunnelScope.resolve(emptySet(), false, false)).contains("seçilmedi"))
    }

    @Test
    fun browserListHasNoDuplicatesAndIsStable() {
        assertEquals(TunnelScope.BROWSERS.size, TunnelScope.BROWSERS.distinct().size)
        assertTrue(TunnelScope.BROWSERS.contains("com.android.chrome"))
        assertTrue(TunnelScope.BROWSERS.contains("org.mozilla.firefox"))
    }
}
