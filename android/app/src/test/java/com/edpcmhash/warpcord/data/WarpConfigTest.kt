package com.edpcmhash.warpcord.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WarpAccountTest {

    private fun sampleAccount() = WarpAccount(
        privateKey = "cHJpdmF0ZQ==",
        publicKey = "cHVibGlj",
        addressV4 = "172.16.0.2/32",
        addressV6 = "2606:4700:110:8a36::1/128",
        peerPublicKey = "cGVlcg==",
        endpointHost = "162.159.192.9",
        endpointPort = 2408,
        reserved = listOf(1, 2, 3),
        clientId = "AQID",
        deviceId = "device",
        accountId = "account",
        registeredAt = "2026-11-28 19:00:00"
    )

    @Test
    fun registrationResponseMapsToAccount() {
        val response = JSONObject(
            """
            {
              "key": "cHVibGlj",
              "id": "device-1",
              "account": { "id": "account-1" },
              "config": {
                "client_id": "AQID",
                "interface": { "addresses": { "v4": "172.16.0.2/32", "v6": "2606:4700:110:8a36::1/128" } },
                "peers": [
                  {
                    "public_key": "cGVlcg==",
                    "endpoint": { "host": "engage.cloudflareclient.com", "v4": "162.159.192.7:2408", "ports": [2408, 500] }
                  }
                ]
              }
            }
            """.trimIndent()
        )

        val account = WarpAccount.fromRegistration(response, "cHJpdmF0ZQ==")
        assertNotNull(account)
        assertEquals("cGVlcg==", account!!.peerPublicKey)
        assertEquals("172.16.0.2/32", account.addressV4)
        assertEquals("162.159.192.7", account.endpointHost)
        assertEquals(2408, account.endpointPort)
        assertEquals(listOf(1, 2, 3), account.reserved)
        assertEquals("device-1", account.deviceId)
        assertEquals("account-1", account.accountId)
    }

    @Test
    fun missingConfigIsRejected() {
        assertNull(WarpAccount.fromRegistration(JSONObject("{}"), "x"))
        assertNull(WarpAccount.fromRegistration(JSONObject("""{"config":{"peers":[]}}"""), "x"))
    }

    @Test
    fun endpointUsesPortsArrayFirst() {
        val withoutPorts = JSONObject("""{"config":{"peers":[{"public_key":"p","endpoint":{"v4":"1.2.3.4:500"}}]}}""")
        val account = WarpAccount.fromRegistration(withoutPorts, "k")
        assertEquals(500, account?.endpointPort)
        assertEquals("1.2.3.4:500", account?.endpoint())
    }

    @Test
    fun accountRoundTripsThroughJson() {
        val original = sampleAccount()
        val restored = WarpAccount.fromJson(original.toJson())
        assertNotNull(restored)
        assertEquals(original.privateKey, restored!!.privateKey)
        assertEquals(original.reserved, restored.reserved)
        assertEquals(original.endpoint(), restored.endpoint())
        assertEquals("162.159.192.9:2408", restored.endpoint())
    }

    @Test
    fun invalidJsonIsRejected() {
        assertNull(WarpAccount.fromJson(JSONObject("{}")))
        assertNull(WarpAccount.fromJson(null))
    }

    @Test
    fun realApiShapeIsNormalised() {
        // Captured from api.cloudflareclient.com: host carries the port, v4 is :0,
        // addresses come without a prefix.
        val response = JSONObject(
            """
            {
              "id": "device",
              "account": { "id": "account" },
              "config": {
                "client_id": "dmop",
                "interface": { "addresses": { "v4": "172.16.0.2", "v6": "2606:4700:110:8f4c:26f4:367b:2446:a50e" } },
                "peers": [
                  {
                    "public_key": "bmXOC+F1FxEMF9dyiK2H5/1SUtzH0JuVo51h2wPfgyo=",
                    "endpoint": {
                      "host": "engage.cloudflareclient.com:2408",
                      "v4": "162.159.192.2:0",
                      "ports": [2408, 500, 1701, 4500]
                    }
                  }
                ]
              }
            }
            """.trimIndent()
        )

        val account = WarpAccount.fromRegistration(response, "cHJpdmF0ZQ==")
        assertNotNull(account)
        assertEquals("162.159.192.2", account!!.endpointHost)
        assertEquals(2408, account.endpointPort)
        assertEquals("162.159.192.2:2408", account.endpoint())
        assertEquals("172.16.0.2/32", account.addressV4)
        assertEquals("2606:4700:110:8f4c:26f4:367b:2446:a50e/128", account.addressV6)
    }

    @Test
    fun portFallsBackWhenPortsAreZero() {
        assertEquals(2408, WarpAccount.endpointPort("1.2.3.4:0", null))
        assertEquals(500, WarpAccount.endpointPort("1.2.3.4:500", null))
        assertEquals(1701, WarpAccount.endpointPort("1.2.3.4:0", org.json.JSONArray(listOf(0, 1701))))
    }

    @Test
    fun stripPortHandlesHostAndIpv6() {
        assertEquals("engage.cloudflareclient.com", WarpAccount.stripPort("engage.cloudflareclient.com:2408"))
        assertEquals("162.159.192.2", WarpAccount.stripPort("162.159.192.2:0"))
        assertEquals("2606:4700::1", WarpAccount.stripPort("[2606:4700::1]:2408"))
        assertEquals("2606:4700::1", WarpAccount.stripPort("2606:4700::1"))
        assertEquals("", WarpAccount.stripPort(""))
    }

    @Test
    fun cidrIsOnlyAddedOnce() {
        assertEquals("172.16.0.2/32", WarpAccount.normalizeCidr("172.16.0.2", 32))
        assertEquals("172.16.0.2/32", WarpAccount.normalizeCidr("172.16.0.2/32", 32))
        assertEquals("", WarpAccount.normalizeCidr("", 32))
    }    @Test
    fun reservedBytesComeFromBase64() {
        assertEquals(listOf(1, 2, 3), WarpAccount.reservedFromClientId("AQID"))
        assertEquals(listOf(0, 0, 0), WarpAccount.reservedFromClientId(""))
        assertEquals(listOf(0, 0, 0), WarpAccount.reservedFromClientId("!!notbase64!!"))
    }
}

class WarpConfigTest {

    private fun account() = WarpAccount(
        privateKey = "cHJpdmF0ZQ==",
        publicKey = "cHVibGlj",
        addressV4 = "172.16.0.2/32",
        addressV6 = "",
        peerPublicKey = "cGVlcg==",
        endpointHost = "162.159.192.9",
        endpointPort = 2408,
        reserved = listOf(0, 0, 0),
        clientId = "",
        deviceId = "",
        accountId = "",
        registeredAt = ""
    )

    @Test
    fun buildsDiscordOnlyConfig() {
        val text = WarpConfig.build(
            account = account(),
            allowedIps = listOf("0.0.0.0/0"),
            includedApplications = listOf("com.discord", "com.edpcmhash.warpcord")
        )

        assertTrue(text.contains("[Interface]"))
        assertTrue(text.contains("PrivateKey = cHJpdmF0ZQ=="))
        assertTrue(text.contains("Address = 172.16.0.2/32"))
        assertTrue(text.contains("DNS = 1.1.1.1"))
        assertTrue(text.contains("IncludedApplications = com.discord, com.edpcmhash.warpcord"))
        assertTrue(text.contains("[Peer]"))
        assertTrue(text.contains("PublicKey = cGVlcg=="))
        assertTrue(text.contains("AllowedIPs = 0.0.0.0/0"))
        assertTrue(text.contains("Endpoint = 162.159.192.9:2408"))
        assertTrue(text.contains("PersistentKeepalive = 25"))
        assertTrue(WarpConfig.looksValid(text))
    }

    @Test
    fun omitsApplicationsWhenNotRequested() {
        val text = WarpConfig.build(account(), listOf("0.0.0.0/0"))
        assertFalse(text.contains("IncludedApplications"))
        assertTrue(WarpConfig.looksValid(text))
    }

    @Test
    fun invalidConfigIsRejected() {
        assertFalse(WarpConfig.looksValid(""))
        assertFalse(WarpConfig.looksValid("[Interface]\nPrivateKey = x\n"))
        assertFalse(
            WarpConfig.looksValid(
                "[Interface]\nPrivateKey = x\n[Peer]\nPublicKey = y\nEndpoint = host\n"
            )
        )
    }

    @Test
    fun routesIncludeIpv6WhenTheAccountHasOne() {
        val withV6 = account().copy(
            addressV6 = "2606:4700:110:8f4c::1/128"
        )
        val routes = WarpConfig.defaultRoutes(withV6)
        assertTrue(routes.contains("0.0.0.0/0"))
        assertTrue("an IPv6 route is required, otherwise browsers hang", routes.contains("::/0"))

        val text = WarpConfig.build(withV6, routes, includedApplications = listOf("com.android.chrome"))
        assertTrue(text.contains("AllowedIPs = 0.0.0.0/0, ::/0"))
    }

    @Test
    fun routesStayV4OnlyWithoutAnIpv6Address() {
        val routes = WarpConfig.defaultRoutes(account())
        assertEquals(listOf("0.0.0.0/0"), routes)
    }
    @Test
    fun ipv6EndpointIsBracketed() {
        val v6 = account().copy(endpointHost = "2606:4700::1")
        assertTrue(WarpConfig.build(v6, listOf("0.0.0.0/0")).contains("Endpoint = [2606:4700::1]:2408"))
    }
}
