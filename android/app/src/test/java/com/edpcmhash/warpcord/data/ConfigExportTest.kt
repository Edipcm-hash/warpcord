package com.edpcmhash.warpcord.data

import org.junit.Test
import java.io.File

/**
 * Writes the exact JSON the app hands to libbox so the CI/manual check can run
 * `sing-box check` against the real parser. Not an assertion test by itself; the
 * schema validation happens in tools/check-config.ps1.
 */
class ConfigExportTest {

    @Test
    fun exportSampleConfig() {
        val account = WarpAccount(
            privateKey = "YAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
            publicKey = "yAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
            addressV4 = "172.16.0.2/32",
            addressV6 = "",
            peerPublicKey = "bmV2ZXJnb25uYWdpdmV5b3V1cGd1dGVzdGtleTAwMDA=",
            endpointHost = "162.159.192.9",
            endpointPort = 2408,
            reserved = listOf(166, 208, 196),
            clientId = "",
            deviceId = "",
            accountId = "",
            registeredAt = ""
        )
        val dpi = SingBoxConfig.buildDpi(listOf("com.discord", "com.android.chrome"), logOutput = "C:/temp/singbox.log")
        File("build/sing-box-check-dpi.json").writeText(dpi)
        val json = SingBoxConfig.build(account, logOutput = "C:/temp/singbox.log")
        val out = File("build/sing-box-check.json")
        out.parentFile?.mkdirs()
        out.writeText(json)
        println("wrote ${out.absolutePath} (${json.length} bytes)")
    }
}
