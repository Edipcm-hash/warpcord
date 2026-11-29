package com.edpcmhash.warpcord.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SingBoxConfigTest {

    private fun account(reserved: List<Int> = listOf(166, 208, 196)) = WarpAccount(
        privateKey = "cHJpdmF0ZQ==",
        publicKey = "cHVibGlj",
        addressV4 = "172.16.0.2/32",
        addressV6 = "",
        peerPublicKey = "cGVlcg==",
        endpointHost = "162.159.192.9",
        endpointPort = 2408,
        reserved = reserved,
        clientId = "",
        deviceId = "",
        accountId = "",
        registeredAt = ""
    )

    @Test
    fun configCarriesReservedAndTun() {
        val json = JSONObject(SingBoxConfig.build(account()))
        val endpoint = json.getJSONArray("endpoints").getJSONObject(0)
        val peer = endpoint.getJSONArray("peers").getJSONObject(0)

        assertEquals("wireguard", endpoint.getString("type"))
        assertEquals("162.159.192.9", peer.getString("address"))
        assertEquals(2408, peer.getInt("port"))
        assertEquals(3, peer.getJSONArray("reserved").length())
        assertEquals(166, peer.getJSONArray("reserved").getInt(0))

        val inbound = json.getJSONArray("inbounds").getJSONObject(0)
        assertEquals("tun", inbound.getString("type"))
        assertTrue(inbound.getBoolean("auto_route"))
        assertEquals("gvisor", inbound.getString("stack"))

        assertFalse(json.getJSONObject("route").getBoolean("auto_detect_interface"))
        assertEquals("warp", json.getJSONObject("route").getString("final"))
    }

    @Test
    fun reservedIsOmittedWhenMissing() {
        val json = JSONObject(SingBoxConfig.build(account(reserved = emptyList())))
        val peer = json.getJSONArray("endpoints").getJSONObject(0).getJSONArray("peers").getJSONObject(0)
        assertFalse(peer.has("reserved"))
    }

    @Test
    fun validityCheckRejectsBrokenConfig() {
        assertTrue(SingBoxConfig.looksValid(SingBoxConfig.build(account())))
        assertFalse(SingBoxConfig.looksValid("{}"))
        assertFalse(SingBoxConfig.looksValid("not json"))
    }
}
