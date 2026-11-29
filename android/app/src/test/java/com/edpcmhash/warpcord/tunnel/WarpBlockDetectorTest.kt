package com.edpcmhash.warpcord.tunnel

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WarpBlockDetectorTest {

    @Test
    fun realSingBoxLines() {
        val log = """
            ERROR endpoint/wireguard[warp]: peer(bmXO...): failed to send handshake initiation: write udp4: network is unreachable
            INFO  endpoint/wireguard[warp]: outbound connection to discord.com:443
        """.trimIndent()
        assertTrue(WarpBlockDetector.isBlocked(log))
    }

    @Test
    fun silentLogIsNotBlocked() {
        assertFalse(WarpBlockDetector.isBlocked(""))
        assertFalse(WarpBlockDetector.isBlocked("INFO router: found package name: com.discord"))
    }

    @Test
    fun timeoutMarkerCounts() {
        assertTrue(WarpBlockDetector.isBlocked("WARN endpoint/wireguard[warp]: no recent network activity"))
    }
}
