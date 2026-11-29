package com.edpcmhash.warpcord.warp

import android.app.Application
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.edpcmhash.warpcord.BuildConfig
import com.edpcmhash.warpcord.data.AccountStore
import com.edpcmhash.warpcord.data.Registration
import com.edpcmhash.warpcord.data.SingBoxConfig
import com.edpcmhash.warpcord.data.TunnelScope
import com.edpcmhash.warpcord.data.WarpAccount
import com.edpcmhash.warpcord.log.AppLog
import com.edpcmhash.warpcord.net.Prober
import com.edpcmhash.warpcord.net.ReleaseInfo
import com.edpcmhash.warpcord.tunnel.TunnelState
import com.edpcmhash.warpcord.tunnel.TunnelWatchdog
import com.edpcmhash.warpcord.tunnel.WarpVpnService
import com.edpcmhash.warpcord.util.Versions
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
    val rxTrafficConnections: Int = 0,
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
    val engineVersion: String = "libbox",
    val hasAccount: Boolean = false,
    val message: String? = null,
    val warning: String? = null,
    val mode: String = "auto",
    val effectiveMode: String = "",
    val error: String? = null
)

/**
 * Owns the tunnel lifecycle. The data path is sing-box (libbox), started inside
 * [WarpVpnService]; this class only prepares the account, decides the scope and
 * reacts to the service state.
 */
class WarpViewModel(application: Application) : AndroidViewModel(application) {

    private val store = AccountStore(application)
    private val registration = Registration()
    private val _state = MutableStateFlow(WarpState())
    val state: StateFlow<WarpState> = _state.asStateFlow()

    private var monitor: Job? = null
    private var autoSwitched = false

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
                includeDiscord = store.includeDiscord,
                includeBrowsers = store.includeBrowsers,
                includeAll = store.includeAll,
                mode = store.mode
            )
        }
        refreshScope()

        viewModelScope.launch {
            val label = Prober.provider()
            if (label.isNotEmpty()) _state.update { it.copy(provider = label) }
        }

        viewModelScope.launch {
            WarpVpnService.warpBlocked.collect { blocked ->
                if (!blocked) return@collect
                store.warpBlocked = true
                if (store.mode != "auto") {
                    _state.update { it.copy(message = "WARP bu hatta engelli — DPI modunu seç") }
                }
                if (store.mode == "auto" && !autoSwitched) {
                    autoSwitched = true
                    AppLog.warn("otomatik: WARP bu hatta engelli, DPI moduna geçiliyor")
                    _state.update { it.copy(message = "WARP engelli: DPI moduna geçildi") }
                    sendStop()
                    hardStop()
                    delay(1200)
                    connect()
                }
            }
        }

        viewModelScope.launch {
            WarpVpnService.traffic.collect { traffic ->
                _state.update { it.copy(rx = traffic.downlink, tx = traffic.uplink, rxTrafficConnections = traffic.connections) }
            }
        }

        viewModelScope.launch {
            WarpVpnService.state.collect { serviceState ->
                when (serviceState) {
                    TunnelState.UP -> {
                        if (store.connectedAt == 0L) store.connectedAt = System.currentTimeMillis()
                        _state.update {
                            it.copy(phase = Phase.CONNECTED, connectedAt = store.connectedAt, error = null)
                        }
                        startMonitor()
                    }
                    TunnelState.ERROR -> _state.update {
                        it.copy(phase = Phase.ERROR, error = WarpVpnService.lastError ?: "tünel hatası")
                    }
                    TunnelState.DOWN -> if (_state.value.phase == Phase.CONNECTED ||
                        _state.value.phase == Phase.CONNECTING
                    ) {
                        _state.update { it.copy(phase = Phase.IDLE, rx = 0, tx = 0, connectedAt = 0) }
                    }
                    TunnelState.STARTING -> Unit
                }
            }
        }

        AppLog.header("WarpCord ${BuildConfig.VERSION_NAME}")
        AppLog.info("motor: ${engineVersion()}")
        if (account == null) AppLog.info("henüz cihaz kaydı yok") else AppLog.ok("kayıtlı cihaz: ${account.addressV4}")
    }

    private fun engineVersion(): String = try {
        val version = libbox.Libbox.version()
        // The AAR is built without -X ldflags, so the Go side reports "unknown".
        if (version.isNullOrBlank() || version.contains("unknown")) "libbox 1.14.6" else "libbox $version"
    } catch (_: Throwable) {
        "libbox 1.14.6"
    }
    fun refreshEnvironment() {
        refreshScope()
        viewModelScope.launch {
            val label = Prober.provider(force = true)
            if (label.isNotEmpty()) _state.update { it.copy(provider = label) }
        }
    }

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
                hasAccount = store.account() != null
            )
        }
    }

    fun setMode(mode: String) {
        if (mode !in setOf("auto", "warp", "dpi")) return
        store.mode = mode
        autoSwitched = false
        _state.update { it.copy(mode = mode) }
        AppLog.info("motor: $mode")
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

            val logFile = java.io.File(getApplication<Application>().filesDir, "singbox.log")
            val warpKnownBlocked = store.warpBlocked && store.mode == "auto"
            val requested = if (autoSwitched || warpKnownBlocked) "dpi" else store.mode
            var config: String
            var account: WarpAccount? = null
            if (requested == "dpi") {
                config = SingBoxConfig.buildDpi(resolution.included, logOutput = logFile.absolutePath)
                _state.update { it.copy(effectiveMode = "dpi") }
                AppLog.info("motor: DPI (TLS parcalama)")
            } else {
                account = store.account() ?: register() ?: run {
                    if (store.mode == "auto") {
                        autoSwitched = true
                        AppLog.warn("kayıt yapılamadı, otomatik DPI moduna geçiliyor")
                        connect()
                    } else {
                        fail("Kayıt başarısız")
                    }
                    return@launch
                }
                config = SingBoxConfig.build(account, logOutput = logFile.absolutePath)
                _state.update { it.copy(effectiveMode = "warp") }
            }
            if (!SingBoxConfig.looksValid(config)) {
                fail("yapılandırma geçersiz")
                return@launch
            }

            viewModelScope.launch {
                val label = Prober.provider(force = true)
                if (label.isNotEmpty()) _state.update { it.copy(provider = label) }
            }
            val endpointText = account?.endpoint() ?: "direct · DPI"
            _state.update { it.copy(endpoint = endpointText) }
            AppLog.step("libbox başlatılıyor ($endpointText)")

            val intent = Intent(getApplication(), WarpVpnService::class.java).apply {
                action = WarpVpnService.ACTION_START
                putExtra(WarpVpnService.EXTRA_CONFIG, config)
                putExtra(WarpVpnService.EXTRA_INCLUDE, resolution.included.joinToString(","))
            }
            ContextCompat.startForegroundService(getApplication(), intent)

            // The service reports UP/ERROR through its state flow; guard against
            // a silent hang if it never starts.
            delay(12_000)
            if (_state.value.phase == Phase.CONNECTING) {
                sendStop()
                hardStop()
                fail("tünel 12 saniye içinde açılmadı")
            }
        }
    }

    fun disconnect() {
        viewModelScope.launch {
            _state.update { it.copy(phase = Phase.DISCONNECTING) }
            sendStop()
            // Give the service a moment to tear the interface down; if it does not
            // report DOWN, force it. Keeping the UI in DISCONNECTING makes a stuck
            // tunnel visible instead of pretending we are idle.
            for (attempt in 0 until 10) {
                if (WarpVpnService.state.value == TunnelState.DOWN) break
                delay(500)
            }
            if (WarpVpnService.state.value != TunnelState.DOWN) {
                AppLog.warn("servis kapanmadı, zorla durduruluyor")
                hardStop()
                delay(500)
            }
            store.connectedAt = 0L
            _state.update { it.copy(phase = Phase.IDLE, rx = 0, tx = 0, connectedAt = 0, warning = null) }
        }
    }

    fun repair() {
        viewModelScope.launch {
            AppLog.header("Onarım")
            autoSwitched = false
            store.warpBlocked = false
            sendStop()
            delay(400)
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

    private fun sendStop() {
        val intent = Intent(getApplication(), WarpVpnService::class.java).apply {
            action = WarpVpnService.ACTION_STOP
        }
        runCatching { getApplication<Application>().startService(intent) }
    }

    private fun hardStop() {
        runCatching {
            getApplication<Application>().stopService(Intent(getApplication(), WarpVpnService::class.java))
        }
    }

    private fun startMonitor() {
        monitor?.cancel()
        monitor = viewModelScope.launch {
            var tick = 0
            val startedAt = System.currentTimeMillis()
            while (_state.value.phase == Phase.CONNECTED) {
                if (tick % 5 == 0) {
                    val latency = Prober.latency()
                    store.lastLatency = latency
                    val previous = _state.value.latencyMs
                    _state.update { it.copy(latencyMs = latency) }
                    // The probe runs outside the tunnel on purpose (WarpCord is
                    // excluded), so a failure here only describes the raw line.
                    if (previous <= 0 && latency > 0) AppLog.info("doğrudan hat: Discord API ${latency} ms")
                    if (previous > 0 && latency <= 0) AppLog.info("doğrudan hat: Discord API yanıt vermiyor (hat engelli olabilir)")
                }
                val seconds = (System.currentTimeMillis() - startedAt) / 1000
                val verdict = TunnelWatchdog.evaluate(
                    up = _state.value.phase == Phase.CONNECTED,
                    uplink = _state.value.tx,
                    downlink = _state.value.rx,
                    secondsUp = seconds,
                    connections = _state.value.rxTrafficConnections
                )
                val warning = if (verdict == TunnelWatchdog.Verdict.NO_DATA) NO_DATA_WARNING else null
                if (_state.value.warning != warning) {
                    _state.update { it.copy(warning = warning) }
                    if (warning != null) AppLog.warn("tünel açık ama veri akmıyor")
                }

                tick++
                delay(2000)
            }
        }
    }

    companion object {
        const val NO_DATA_WARNING = "no-data"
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
