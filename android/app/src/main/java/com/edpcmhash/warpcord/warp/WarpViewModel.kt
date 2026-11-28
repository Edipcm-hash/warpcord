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
    val includeDiscord: Boolean = true,
    val includeBrowsers: Boolean = false,
    val scopeSummary: String = "",
    val update: ReleaseInfo? = null,
    val updateNewer: Boolean = false,
    val engineVersion: String = "—",
    val hasAccount: Boolean = false,
    val message: String? = null,
    val error: String? = null
)

/**
 * Owns the tunnel lifecycle: register a WARP device if needed, resolve which
 * apps to capture (Discord, browsers, or both), start/stop the GoBackend and
 * poll statistics.
 */
class WarpViewModel(application: Application) : AndroidViewModel(application) {

    private val store = AccountStore(application)
    private val tunnel = TunnelController(application)
    private val registration = Registration()
    private val _state = MutableStateFlow(WarpState())
    val state: StateFlow<WarpState> = _state.asStateFlow()

    private var monitor: Job? = null

    init {
        // First run on a phone without Discord: default to browsers so the web
        // client (discord.com) is reachable, which is the only option in TR.
        if (!store.scopeInitialised) {
            store.includeDiscord = true
            store.includeBrowsers = !isInstalled(TunnelScope.DISCORD)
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
                includeBrowsers = store.includeBrowsers
            )
        }
        refreshScope()
        AppLog.header("WarpCord ${BuildConfig.VERSION_NAME}")
        AppLog.info("motor: ${tunnel.version()}")
        if (account == null) AppLog.info("henüz cihaz kaydı yok") else AppLog.ok("kayıtlı cihaz: ${account.addressV4}")
        // If the process was recreated while the tunnel is still up, reflect that.
        if (tunnel.state() == Tunnel.State.UP) {
            _state.update { it.copy(phase = Phase.CONNECTED, connectedAt = store.connectedAt) }
            startMonitor()
        }
    }

    fun refreshEnvironment() = refreshScope()

    fun refreshScope() {
        val installed = installedPackages()
        val resolution = TunnelScope.resolve(installed, store.includeDiscord, store.includeBrowsers)
        _state.update {
            it.copy(
                discordInstalled = installed.contains(TunnelScope.DISCORD),
                browsersInstalled = resolution.browsers.size,
                includeDiscord = store.includeDiscord,
                includeBrowsers = store.includeBrowsers,
                scopeSummary = TunnelScope.describe(resolution),
                engineVersion = tunnel.version(),
                hasAccount = store.account() != null
            )
        }
    }

    fun setScope(includeDiscord: Boolean, includeBrowsers: Boolean) {
        store.includeDiscord = includeDiscord
        store.includeBrowsers = includeBrowsers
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
            val resolution = TunnelScope.resolve(installedPackages(), store.includeDiscord, store.includeBrowsers)
            when (resolution.problem) {
                TunnelScope.Problem.NOTHING_SELECTED -> {
                    AppLog.error("kapsam seçilmedi")
                    _state.update { it.copy(phase = Phase.ERROR, error = "kapsam seçilmedi") }
                    return@launch
                }
                TunnelScope.Problem.NOTHING_INSTALLED -> {
                    AppLog.error("seçilen uygulamalar kurulu değil")
                    _state.update { it.copy(phase = Phase.ERROR, error = "seçilen uygulamalar kurulu değil") }
                    return@launch
                }
                null -> Unit
            }

            _state.update { it.copy(phase = Phase.CONNECTING, error = null) }
            AppLog.header("Bağlanıyor")
            AppLog.info("kapsam: ${TunnelScope.describe(resolution)}")

            val account = store.account() ?: register()
            if (account == null) {
                failError(AppLogState.REGISTER_FAILED)
                return@launch
            }

            val config = WarpConfig.build(
                account = account,
                allowedIps = listOf("0.0.0.0/0"),
                includedApplications = resolution.included
            )
            if (!WarpConfig.looksValid(config)) {
                AppLog.error("yapılandırma geçersiz")
                failError(AppLogState.TUNNEL_FAILED)
                return@launch
            }
            AppLog.info("yapılandırma hazır (${account.endpoint()})")

            tunnel.up(config)
                .onSuccess {
                    store.connectedAt = System.currentTimeMillis()
                    _state.update {
                        it.copy(
                            phase = Phase.CONNECTED,
                            endpoint = account.endpoint(),
                            connectedAt = store.connectedAt,
                            hasAccount = true,
                            error = null
                        )
                    }
                    startMonitor()
                }
                .onFailure { failError(AppLogState.TUNNEL_FAILED) }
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

    private fun failError(reason: AppLogState) {
        val text = when (reason) {
            AppLogState.REGISTER_FAILED -> "Kayıt başarısız"
            AppLogState.TUNNEL_FAILED -> "Tünel açılamadı"
        }
        _state.update { it.copy(phase = Phase.ERROR, error = text) }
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

    private fun isInstalled(packageName: String): Boolean = try {
        getApplication<Application>().packageManager.getPackageInfo(packageName, 0)
        true
    } catch (_: Exception) {
        false
    }

    private enum class AppLogState { REGISTER_FAILED, TUNNEL_FAILED }
}
