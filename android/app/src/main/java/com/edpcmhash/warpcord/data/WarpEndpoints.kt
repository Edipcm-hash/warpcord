package com.edpcmhash.warpcord.data

/**
 * WARP anycast endpoints. The registration response only carries one address,
 * and in some networks that one is filtered; cycling through the well-known
 * ranges is what makes "connect" reliable.
 */
object WarpEndpoints {

    /** Ordered, de-duplicated candidate list: registered endpoint first. */
    fun candidates(account: WarpAccount?, limit: Int = 14): List<Endpoint> {
        val result = LinkedHashSet<Endpoint>()
        if (account != null && account.endpointHost.isNotBlank()) {
            result.add(Endpoint(account.endpointHost, account.endpointPort))
        }
        for (host in WELL_KNOWN_HOSTS) {
            for (port in PORTS) {
                result.add(Endpoint(host, port))
                if (result.size >= limit) return result.toList()
            }
        }
        return result.toList()
    }

    data class Endpoint(val host: String, val port: Int)

    /**
     * Cloudflare's public WARP ranges. Ports 2408 (WireGuard), 500/1701/4500
     * (IKE) are all accepted by the service and blocked independently by ISPs.
     */
    val WELL_KNOWN_HOSTS = listOf(
        "162.159.192.1", "162.159.192.2", "162.159.192.3", "162.159.192.4",
        "162.159.193.1", "162.159.193.2", "162.159.193.3",
        "188.114.96.1", "188.114.96.2", "188.114.96.3",
        "188.114.97.1", "188.114.98.1", "188.114.99.1",
        "162.159.195.1", "162.159.195.2"
    )

    val PORTS = listOf(2408, 500, 1701, 4500)

    fun describe(endpoint: Endpoint): String = "${endpoint.host}:${endpoint.port}"
}
