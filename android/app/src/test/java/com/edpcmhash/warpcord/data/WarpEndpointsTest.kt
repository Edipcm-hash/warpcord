package com.edpcmhash.warpcord.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WarpEndpointsTest {

    private fun account(host: String = "162.159.192.2", port: Int = 2408) = WarpAccount(
        privateKey = "k",
        publicKey = "p",
        addressV4 = "172.16.0.2/32",
        addressV6 = "",
        peerPublicKey = "peer",
        endpointHost = host,
        endpointPort = port,
        reserved = listOf(0, 0, 0),
        clientId = "",
        deviceId = "",
        accountId = "",
        registeredAt = ""
    )

    @Test
    fun registeredEndpointComesFirst() {
        val candidates = WarpEndpoints.candidates(account("198.51.100.7", 500))
        assertEquals("198.51.100.7", candidates.first().host)
        assertEquals(500, candidates.first().port)
    }

    @Test
    fun listIsCappedAndDeduplicated() {
        val candidates = WarpEndpoints.candidates(account(), limit = 10)
        assertEquals(10, candidates.size)
        assertEquals(candidates.size, candidates.distinct().size)
    }

    @Test
    fun knownRangesAndPortsAreCovered() {
        val all = WarpEndpoints.candidates(account(), limit = 200)
        assertTrue(all.any { it.host == "162.159.192.1" })
        assertTrue(all.any { it.host == "188.114.96.1" })
        assertTrue(all.any { it.port == 2408 })
        assertTrue(all.any { it.port == 500 })
        assertTrue(all.any { it.port == 1701 })
        assertTrue(all.any { it.port == 4500 })
    }

    @Test
    fun worksWithoutAnAccount() {
        assertTrue(WarpEndpoints.candidates(null).isNotEmpty())
    }

    @Test
    fun describeIncludesPort() {
        assertEquals("162.159.192.1:2408", WarpEndpoints.describe(WarpEndpoints.Endpoint("162.159.192.1", 2408)))
    }
}
