package com.edpcmhash.warpcord.data

/**
 * Which apps the tunnel captures. Pure logic so the unit tests can cover it:
 * Android only lets us include packages that are actually installed, and
 * Android 11+ needs the manifest <queries> block to see them at all.
 */
object TunnelScope {

    const val DISCORD = "com.discord"
    const val SELF = "com.edpcmhash.warpcord"

    /** Browsers that can host web Discord when the app is unavailable. */
    val BROWSERS = listOf(
        "com.android.chrome",
        "org.mozilla.firefox",
        "com.sec.android.app.sbrowser",
        "com.microsoft.emmx",
        "com.brave.browser",
        "com.opera.browser",
        "com.opera.gx",
        "com.yandex.browser",
        "com.duckduckgo.mobile.android",
        "com.vivaldi.browser"
    )

    enum class Problem { NOTHING_SELECTED, NOTHING_INSTALLED }

    data class Resolution(
        val included: List<String>,
        val browsers: List<String>,
        val discordIncluded: Boolean,
        val problem: Problem?
    )

    /**
     * Builds the IncludedApplications list: the Discord app when selected and
     * installed, the installed browsers when requested, and always ourselves so
     * the latency probe actually travels through the tunnel.
     */
    fun resolve(
        installed: Set<String>,
        includeDiscord: Boolean,
        includeBrowsers: Boolean
    ): Resolution {
        val included = ArrayList<String>()
        val installedBrowsers = ArrayList<String>()

        val discordSelected = includeDiscord && installed.contains(DISCORD)
        if (discordSelected) included.add(DISCORD)

        if (includeBrowsers) {
            BROWSERS.forEach { browser ->
                if (installed.contains(browser)) {
                    included.add(browser)
                    installedBrowsers.add(browser)
                }
            }
        }

        // Always capture ourselves; otherwise the probe measures the raw network.
        included.add(SELF)

        val problem = when {
            !includeDiscord && !includeBrowsers -> Problem.NOTHING_SELECTED
            included.size == 1 -> Problem.NOTHING_INSTALLED
            else -> null
        }

        return Resolution(
            included = included.distinct(),
            browsers = installedBrowsers,
            discordIncluded = discordSelected,
            problem = problem
        )
    }

    /** Human-readable summary used by the UI and the log. */
    fun describe(resolution: Resolution): String {
        if (resolution.problem == Problem.NOTHING_SELECTED) return "kapsam seçilmedi"
        if (resolution.problem == Problem.NOTHING_INSTALLED) return "seçilen uygulamalar kurulu değil"
        val parts = ArrayList<String>()
        if (resolution.discordIncluded) parts.add("Discord")
        if (resolution.browsers.isNotEmpty()) parts.add("${resolution.browsers.size} tarayıcı")
        parts.add("WarpCord")
        return parts.joinToString(", ")
    }
}
