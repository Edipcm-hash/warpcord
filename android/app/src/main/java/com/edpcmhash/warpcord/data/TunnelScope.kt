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
        "com.chrome.beta",
        "com.chrome.dev",
        "com.chrome.canary",
        "org.mozilla.firefox",
        "org.mozilla.fenix",
        "com.sec.android.app.sbrowser",
        "com.microsoft.emmx",
        "com.brave.browser",
        "com.opera.browser",
        "com.opera.gx",
        "com.yandex.browser",
        "com.duckduckgo.mobile.android",
        "com.vivaldi.browser",
        "com.kiwibrowser.browser",
        "com.UCMobile.intl"
    )

    enum class Problem { NOTHING_SELECTED, NOTHING_INSTALLED }

    data class Resolution(
        val included: List<String>,
        val browsers: List<String>,
        val discordIncluded: Boolean,
        val allApps: Boolean,
        val problem: Problem?
    )

    /**
     * Builds the IncludedApplications list. An empty list means "no
     * IncludedApplications key", i.e. every app goes through the tunnel - the
     * fallback for phones where per-app capturing misbehaves.
     */
    fun resolve(
        installed: Set<String>,
        includeDiscord: Boolean,
        includeBrowsers: Boolean,
        includeAll: Boolean = false
    ): Resolution {
        val installedBrowsers = BROWSERS.filter { installed.contains(it) }

        if (includeAll) {
            return Resolution(
                included = emptyList(),
                browsers = installedBrowsers,
                discordIncluded = installed.contains(DISCORD),
                allApps = true,
                problem = null
            )
        }

        val included = ArrayList<String>()
        val discordSelected = includeDiscord && installed.contains(DISCORD)
        if (discordSelected) included.add(DISCORD)
        if (includeBrowsers) included.addAll(installedBrowsers)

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
            allApps = false,
            problem = problem
        )
    }

    /** Human-readable summary used by the UI and the log. */
    fun describe(resolution: Resolution): String {
        if (resolution.problem == Problem.NOTHING_SELECTED) return "kapsam seçilmedi"
        if (resolution.problem == Problem.NOTHING_INSTALLED) return "seçilen uygulamalar kurulu değil"
        if (resolution.allApps) return "tüm uygulamalar"
        val parts = ArrayList<String>()
        if (resolution.discordIncluded) parts.add("Discord")
        if (resolution.browsers.isNotEmpty()) parts.add("${resolution.browsers.size} tarayıcı")
        parts.add("WarpCord")
        return parts.joinToString(", ")
    }
}
