package com.edpcmhash.warpcord.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DpiConfigTest {

    @Test
    fun dpiModeHasNoEndpointAndFragmentsDiscord() {
        val json = JSONObject(SingBoxConfig.buildDpi(listOf("com.discord", "com.android.chrome")))
        assertFalse(json.has("endpoints"))

        val rules = json.getJSONObject("route").getJSONArray("rules")
        var packageRule: JSONObject? = null
        var domainRule: JSONObject? = null
        for (i in 0 until rules.length()) {
            val rule = rules.getJSONObject(i)
            if (rule.has("package_name")) packageRule = rule
            if (rule.has("domain_suffix")) domainRule = rule
        }
        assertTrue(packageRule!!.getBoolean("tls_record_fragment"))
        assertEquals("direct", packageRule.getString("outbound"))
        assertEquals(2, packageRule.getJSONArray("package_name").length())

        assertTrue(domainRule!!.getBoolean("tls_record_fragment"))
        val domains = domainRule.getJSONArray("domain_suffix")
        val list = (0 until domains.length()).map { domains.getString(it) }
        assertTrue(list.contains("discord.com"))
        assertTrue(list.contains("discord.gg"))

        assertEquals("direct", json.getJSONObject("route").getString("final"))
        assertEquals("direct", json.getJSONArray("outbounds").getJSONObject(0).getString("tag"))
    }

    @Test
    fun dpiModeDropsOurOwnPackage() {
        val json = JSONObject(SingBoxConfig.buildDpi(listOf("com.discord", "com.edpcmhash.warpcord")))
        val rules = json.getJSONObject("route").getJSONArray("rules")
        for (i in 0 until rules.length()) {
            val rule = rules.getJSONObject(i)
            if (!rule.has("package_name")) continue
            val names = rule.getJSONArray("package_name")
            val list = (0 until names.length()).map { names.getString(it) }
            assertFalse(list.contains("com.edpcmhash.warpcord"))
        }
    }

    @Test
    fun dpiModeWithoutPackagesStillFragmentsDomains() {
        val json = JSONObject(SingBoxConfig.buildDpi(emptyList()))
        val rules = json.getJSONObject("route").getJSONArray("rules")
        val domainRule = (0 until rules.length())
            .map { rules.getJSONObject(it) }
            .first { it.has("domain_suffix") }
        assertTrue(domainRule.getBoolean("tls_record_fragment"))
    }

    @Test
    fun modeDetection() {
        val account = WarpAccount(
            privateKey = "a", publicKey = "b", addressV4 = "172.16.0.2/32", addressV6 = "",
            peerPublicKey = "c", endpointHost = "162.159.192.9", endpointPort = 2408,
            reserved = listOf(1, 2, 3), clientId = "", deviceId = "", accountId = "", registeredAt = ""
        )
        assertEquals("warp", SingBoxConfig.modeOf(SingBoxConfig.build(account)))
        assertEquals("dpi", SingBoxConfig.modeOf(SingBoxConfig.buildDpi(listOf("com.discord"))))
        assertEquals("unknown", SingBoxConfig.modeOf("nope"))
    }
}
