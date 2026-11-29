package com.edpcmhash.warpcord.ui

import com.edpcmhash.warpcord.log.AppLog
import com.edpcmhash.warpcord.warp.Phase
import com.edpcmhash.warpcord.warp.WarpState
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticsTest {

    private fun state() = WarpState(
        phase = Phase.ERROR,
        endpoint = "162.159.192.9:2408",
        latencyMs = 84,
        provider = "AS9121 · Turk Telekom",
        scopeSummary = "Discord, 2 tarayıcı, WarpCord",
        discordInstalled = true,
        browsersInstalled = 2,
        error = "libbox: tun arayüzü kurulamadı"
    )

    @Test
    fun reportCarriesTheUsefulBits() {
        AppLog.clear()
        AppLog.error("libbox: test satırı")
        val text = Diagnostics.report(null, state(), "libbox 1.14.6")

        assertTrue(text.contains("engine: libbox 1.14.6"))
        assertTrue(text.contains("phase: ERROR"))
        assertTrue(text.contains("endpoint: 162.159.192.9:2408"))
        assertTrue(text.contains("provider: AS9121 · Turk Telekom"))
        assertTrue(text.contains("scope: Discord, 2 tarayıcı, WarpCord"))
        assertTrue(text.contains("error: libbox: tun arayüzü kurulamadı"))
        assertTrue(text.contains("libbox: test satırı"))
    }

    @Test
    fun reportNeverLeaksKeyMaterial() {
        val text = Diagnostics.report(null, state(), "libbox")
        assertFalse(text.contains("private_key"))
        assertFalse(text.contains("PrivateKey"))
        assertFalse(text.contains("token"))
    }
}
