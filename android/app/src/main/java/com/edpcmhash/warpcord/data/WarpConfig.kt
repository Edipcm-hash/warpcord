package com.edpcmhash.warpcord.data

/**
 * Builds the wg-quick text the tunnel library parses. Pure Kotlin on purpose:
 * the unit tests feed it accounts and assert the exact output.
 */
object WarpConfig {

    const val DEFAULT_MTU = 1280
    const val DEFAULT_DNS = "1.1.1.1"

    fun build(
        account: WarpAccount,
        allowedIps: List<String>,
        dns: String = DEFAULT_DNS,
        mtu: Int = DEFAULT_MTU,
        includedApplications: List<String> = emptyList(),
        excludedApplications: List<String> = emptyList()
    ): String {
        val address = buildString {
            if (account.addressV4.isNotEmpty()) append(account.addressV4)
            if (account.addressV6.isNotEmpty()) {
                if (isNotEmpty()) append(", ")
                append(account.addressV6)
            }
        }
        val routes = if (allowedIps.isEmpty()) defaultRoutes(account) else allowedIps.distinct()

        return buildString {
            appendLine("[Interface]")
            appendLine("PrivateKey = ${account.privateKey}")
            if (address.isNotEmpty()) appendLine("Address = $address")
            if (dns.isNotEmpty()) appendLine("DNS = $dns")
            if (includedApplications.isNotEmpty()) appendLine("IncludedApplications = ${includedApplications.distinct().joinToString(", ")}")
            if (excludedApplications.isNotEmpty()) appendLine("ExcludedApplications = ${excludedApplications.distinct().joinToString(", ")}")
            appendLine("MTU = $mtu")
            appendLine()
            appendLine("[Peer]")
            appendLine("PublicKey = ${account.peerPublicKey}")
            appendLine("AllowedIPs = ${routes.joinToString(", ")}")
            appendLine("Endpoint = ${account.endpoint()}")
            appendLine("PersistentKeepalive = 25")
        }.trimEnd() + "\n"
    }

    /**
     * Both families must be routed. With only 0.0.0.0/0 a browser that gets an
     * AAAA record sends IPv6 packets outside the tunnel, where the ISP drops
     * them - the page then hangs although IPv4 traffic works.
     */
    fun defaultRoutes(account: WarpAccount): List<String> {
        val routes = mutableListOf("0.0.0.0/0")
        if (account.addressV6.isNotEmpty()) routes.add("::/0")
        return routes
    }

    /** True when the text looks like something the tunnel library will accept. */
    fun looksValid(text: String): Boolean {
        val hasInterface = text.contains("[Interface]")
        val hasPeer = text.contains("[Peer]")
        val hasKey = Regex("PrivateKey\\s*=\\s*\\S+").containsMatchIn(text)
        val hasPeerKey = Regex("PublicKey\\s*=\\s*\\S+").containsMatchIn(text)
        val hasEndpoint = Regex("Endpoint\\s*=\\s*\\S+:\\d+").containsMatchIn(text)
        val hasApps = Regex("IncludedApplications\\s*=\\s*\\S+").containsMatchIn(text)
        return hasInterface && hasPeer && hasKey && hasPeerKey && hasEndpoint
    }
}
