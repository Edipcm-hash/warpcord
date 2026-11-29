package com.edpcmhash.warpcord.warp

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.edpcmhash.warpcord.BuildConfig
import com.edpcmhash.warpcord.data.AccountStore
import com.edpcmhash.warpcord.data.Registration
import com.edpcmhash.warpcord.data.TunnelScope
import com.edpcmhash.warpcord.data.WarpAccount
import com.edpcmhash.warpcord.data.WarpConfig
import com.edpcmhash.warpcord.data.WarpEndpoints
import com.edpcmhash.warpcord.log.AppLog
import com.edpcmhash.warpcord.net.Prober
import com.edpcmhash.warpcord.net.ReleaseInfo
import com.edpcmhash.warpcord.tunnel.TunnelController
import com.edpcmhash.warpcord.util.Versions
import com.wireguard.android.backend.Tunnel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class Phase { IDLE, CONNECTING, CONNECTED, DISCONNECTING, ERROR }

data class WarpState(
    val phase: Phase = Phase.IDLE,
    val endpoint: String = "—",
    val latencyMs: Long = -1L,
    val rx: Long = 0L,
    val tx: Long = 0L,
    val connectedAt: Long = 0L,
    val discordInstalled: Boolean = false,
    val browsersInstalled: Int = 0,
    val browserNames: List<String> = emptyList(),
    val includeDiscord: Boolean = true,
    val includeBrowsers: Boolean = false,
    val includeAll: Boolean = false,
    val scopeSummary: String = "",
    val provider: String = "",
    val update: ReleaseInfo? = null,
    val updateNewer: Boolean = false,
    val engineVersion: String = "—",
    val hasAccount: Boolean = false,
    val message: String? = null,
    val error: String? = null
)

/**
 * Owns the tunnel lifecycle: register a WARP device if needed, resolve which
 * apps to capture, pick a WARP endpoint that actually passes traffic, and keep
 * statistics flowing to the UI.
 */
class WarpViewModel(application: Application) : AndroidViewModel(application) {

    private val store = AccountStore(application)
    private val tunnel = TunnelController(application)
    private val registration = Registration()
    private val _state = MutableStateFlow(WarpState())
    val state: StateFlow<WarpState> = _state.asStateFlow()

    private var monitor: Job? = null

    init {
        if (!store.scopeInitialised) {
            val discordPresent = isInstalled(TunnelScope.DISCORD)
            store.includeDiscord = discordPresent
            store.includeBrowsers = !discordPresent
            store.includeAll = false
            store.scopeInitialised = true
        }

        val account = store.account()
        _state.update {
            it.copy(
                hasAccount = account != null,
                endpoint = account?.endpoint() ?: "—",
                latencyMs = store.lastLatency,
                connectedAt = store.connectedAt,
                engineVersion = tunnel.version(),
                includeDiscord = store.includeDiscord,
                includeBrowsers = store.includeBrowsers,
                includeAll = store.includeAll
            )
        }
        refreshScope()
        viewModelScope.launch {
            val label = Prober.provider()
            if (label.isNotEmpty()) _state.update { it.copy(provider = label) }
        }
        AppLog.header("WarpCord ${BuildConfig.VERSION_NAME}")
        AppLog.info("motor: ${tunnel.version()}")
        if (account == null) AppLog.info("henüz cihaz kaydı yok") else AppLog.ok("kayıtlı cihaz: ${account.addressV4}")
        if (tunnel.state() == Tunnel.State.UP) {
            _state.update { it.copy(phase = Phase.CONNECTED, connectedAt = store.connectedAt) }
            startMonitor()
        }
    }

    fun refreshEnvironment() = refreshScope()

    fun refreshScope() {
        val installed = installedPackages()
        val resolution = TunnelScope.resolve(installed, store.includeDiscord, store.includeBrowsers, store.includeAll)
        _state.update {
            it.copy(
                discordInstalled = installed.contains(TunnelScope.DISCORD),
                browsersInstalled = resolution.browsers.size,
                browserNames = resolution.browsers.mapNotNull { label(it) },
                includeDiscord = store.includeDiscord,
                includeBrowsers = store.includeBrowsers,
                includeAll = store.includeAll,
                scopeSummary = TunnelScope.describe(resolution),
                engineVersion = tunnel.version(),
                hasAccount = store.account() != null
            )
        }
    }

    fun setScope(includeDiscord: Boolean, includeBrowsers: Boolean, includeAll: Boolean) {
        store.includeDiscord = includeDiscord
        store.includeBrowsers = includeBrowsers
        store.includeAll = includeAll
        store.scopeInitialised = true
        refreshScope()
        AppLog.info("kapsam: ${_state.value.scopeSummary}")
    }

    val isConnected: Boolean
        get() = _state.value.phase == Phase.CONNECTED

    fun toggle() {
        if (_state.value.phase == Phase.CONNECTED || _state.value.phase == Phase.CONNECTING) disconnect() else connect()
    }

    fun connect() {
        if (_state.value.phase == Phase.CONNECTING || _state.value.phase == Phase.CONNECTED) return
        viewModelScope.launch {
            val resolution = TunnelScope.resolve(
                installedPackages(), store.includeDiscord, store.includeBrowsers, store.includeAll
            )
            when (resolution.problem) {
                TunnelScope.Problem.NOTHING_SELECTED -> {
                    fail("kapsam seçilmedi")
                    return@launch
                }
                TunnelScope.Problem.NOTHING_INSTALLED -> {
                    fail("seçilen uygulamalar kurulu değil")
                    return@launch
                }
                null -> Unit
            }

            _state.update { it.copy(phase = Phase.CONNECTING, error = null) }
            AppLog.header("Bağlanıyor")
            AppLog.info("kapsam: ${TunnelScope.describe(resolution)}")

            val account = store.account() ?: register() ?: run {
                fail("Kayıt başarısız")
                return@launch
            }

            val routes = WarpConfig.defaultRoutes(account)
            val candidates = WarpEndpoints.candidates(account)
            AppLog.info("rotalar: ${routes.joinToString(", ")}")
            var lastError = "hiçbir uç yanıt vermedi"
            var handshakeSeen = false
            var lastUpError: String? = null
            var sameUpError = 0

            for (candidate in candidates.take(6)) {
                val attempt = account.copy(endpointHost = candidate.host, endpointPort = candidate.port)
                val config = WarpConfig.build(
                    account = attempt,
                    allowedIps = routes,
                    includedApplications = resolution.included
                )
                if (!WarpConfig.looksValid(config)) {
                    lastError = "yapılandırma geçersiz"
                    continue
                }

                AppLog.step("uç deneniyor: ${candidate.host}:${candidate.port}")
                _state.update { it.copy(endpoint = attempt.endpoint()) }

                val started = tunnel.up(config)
                if (started.isFailure) {
                    val error = started.exceptionOrNull()
                    val detail = "${error?.javaClass?.simpleName ?: "hata"}: ${error?.message ?: "bilinmeyen"}"
                    AppLog.error("tünel açılamadı → $detail")
                    if (detail == lastUpError) sameUpError++ else { lastUpError = detail; sameUpError = 1 }
                    lastError = detail
                    // A repeatable start error is not endpoint related (config or
                    // permission); stop burning time on other addresses.
                    if (sameUpError >= 2) break
                    continue
                }

                if (!awaitHandshake(6_000)) {
                    AppLog.warn("el sıkışma yok: ${candidate.host}:${candidate.port}")
                    tunnel.down()
                    lastError = "el sıkışma yok"
                    continue
                }

                handshakeSeen = true
                val latency = Prober.latency()
                if (latency <= 0) {
                    AppLog.warn("el sıkışma var ama trafik geçmiyor: ${candidate.host}:${candidate.port}")
                    tunnel.down()
                    lastError = "el sıkışma var, trafik geçmiyor"
                    continue
                }

                // Remember the endpoint that worked so the next connect is fast.
                store.saveAccount(attempt)
                store.connectedAt = System.currentTimeMillis()
                store.lastLatency = latency
                AppLog.ok("bağlı: ${attempt.endpoint()} (${latency} ms)")
                _state.update {
                    it.copy(
                        phase = Phase.CONNECTED,
                        endpoint = attempt.endpoint(),
                        connectedAt = store.connectedAt,
                        latencyMs = latency,
                        hasAccount = true,
                        error = null
                    )
                }
                startMonitor()
                return@launch
            }

            tunnel.down()
            val reason = if (handshakeSeen) {
                "uç el sıkıştı ama trafik geçmedi (WARP cihazı etkin değil ya da tünel motoru reserved alanını gönderemiyor)"
            } else {
                lastError
            }
            AppLog.error("bağlantı kurulamadı: $reason")
            fail("Bağlantı kurulamadı: $reason")
        }
    }

    fun disconnect() {
        viewModelScope.launch {
            _state.update { it.copy(phase = Phase.DISCONNECTING) }
            tunnel.down()
            store.connectedAt = 0L
            _state.update { it.copy(phase = Phase.IDLE, rx = 0, tx = 0, connectedAt = 0) }
        }
    }

    /** Forget the device and connect again: the "repair" button. */
    fun repair() {
        viewModelScope.launch {
            AppLog.header("Onarım")
            if (tunnel.state() == Tunnel.State.UP) {
                tunnel.down()
                delay(300)
            }
            store.clearAccount()
            _state.update { it.copy(phase = Phase.IDLE, hasAccount = false, rx = 0, tx = 0) }
            AppLog.info("kayıt sıfırlandı, yeniden denenecek")
            connect()
        }
    }

    fun checkUpdate() {
        viewModelScope.launch {
            AppLog.info("sürüm denetleniyor…")
            val release = Prober.latestRelease() ?: run {
                _state.update { it.copy(message = "güncelleme denetlenemedi") }
                return@launch
            }
            val newer = Versions.isNewer(release.tag, BuildConfig.VERSION_NAME)
            _state.update { it.copy(update = release, updateNewer = newer, message = if (newer) null else "güncel") }
            if (newer) AppLog.ok("yeni sürüm: ${release.tag}") else AppLog.ok("güncel: ${BuildConfig.VERSION_NAME}")
        }
    }

    fun consumeMessage() = _state.update { it.copy(message = null, error = null) }

    private suspend fun register(): WarpAccount? {
        AppLog.step("WARP cihazı kaydediliyor…")
        return when (val result = registration.register()) {
            is Registration.Result.Success -> {
                store.saveAccount(result.account)
                _state.update { it.copy(hasAccount = true) }
                result.account
            }
            is Registration.Result.Failure -> {
                AppLog.error("kayıt başarısız: ${result.message}")
                null
            }
        }
    }

    private fun fail(text: String) {
        _state.update { it.copy(phase = Phase.ERROR, error = text) }
        AppLog.error(text)
    }

    /** A WireGuard handshake shows up as received bytes; without it nothing works. */
    private suspend fun awaitHandshake(timeoutMs: Long): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val stats = tunnel.statistics()
            if (stats != null && stats.totalRx() > 0) return true
            delay(300)
        }
        return false
    }

    private fun startMonitor() {
        monitor?.cancel()
        monitor = viewModelScope.launch {
            var tick = 0
            while (true) {
                val stats = tunnel.statistics()
                if (stats != null) {
                    _state.update { it.copy(rx = stats.totalRx(), tx = stats.totalTx()) }
                }
                if (tunnel.state() != Tunnel.State.UP) {
                    _state.update { it.copy(phase = Phase.IDLE, rx = 0, tx = 0) }
                    monitor = null
                    return@launch
                }
                if (tick % 5 == 0) {
                    val latency = Prober.latency()
                    store.lastLatency = latency
                    _state.update { it.copy(latencyMs = latency) }
                }
                tick++
                delay(2000)
            }
        }
    }

    private fun installedPackages(): Set<String> {
        val wanted = ArrayList<String>()
        wanted.add(TunnelScope.DISCORD)
        wanted.addAll(TunnelScope.BROWSERS)
        return wanted.filter { isInstalled(it) }.toSet()
    }

    private fun label(packageName: String): String? = try {
        val manager = getApplication<Application>().packageManager
        val info = manager.getApplicationInfo(packageName, 0)
        manager.getApplicationLabel(info).toString()
    } catch (_: Exception) {
        null
    }

    private fun isInstalled(packageName: String): Boolean = try {
        getApplication<Application>().packageManager.getPackageInfo(packageName, 0)
        true
    } catch (_: Exception) {
        false
    }
}
