package com.edpcmhash.warpcord.tunnel

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.VpnService
import android.os.Build
import androidx.core.app.NotificationCompat
import com.edpcmhash.warpcord.MainActivity
import com.edpcmhash.warpcord.log.AppLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import libbox.BridgeOptions
import libbox.BridgeSession
import libbox.CommandServer
import libbox.CommandServerHandler
import libbox.ConnectionOwner
import libbox.InterfaceUpdateListener
import libbox.Libbox
import libbox.LocalDNSTransport
import libbox.NeighborUpdateListener
import libbox.NetworkInterfaceIterator
import libbox.Notification as LibboxNotification
import libbox.OverrideOptions
import libbox.PlatformInterface
import libbox.PlatformUser
import libbox.SetupOptions
import libbox.ShellSession
import libbox.StringIterator
import libbox.SystemProxyStatus
import libbox.TunOptions
import libbox.WIFIState

enum class TunnelState { DOWN, STARTING, UP, ERROR }

data class Traffic(val uplink: Long, val downlink: Long, val connections: Int = 0)

/**
 * Runs the sing-box core (libbox) inside a VpnService. This replaces the old
 * WireGuard GoBackend, which could not send WARP's required `reserved` bytes and
 * therefore never carried traffic.
 */
class WarpVpnService : VpnService(), PlatformInterface, CommandServerHandler {

    companion object {
        const val ACTION_START = "com.edpcmhash.warpcord.action.START"
        const val ACTION_STOP = "com.edpcmhash.warpcord.action.STOP"
        const val ACTION_RESTORE = "com.edpcmhash.warpcord.action.RESTORE"
        const val EXTRA_CONFIG = "config"
        const val EXTRA_INCLUDE = "include"
        private const val CHANNEL_ID = "warpcord"
        private const val NOTIFICATION_ID = 7
        private const val PREFS = "warpcord_tunnel"
        private const val KEY_CONFIG = "config"
        private const val KEY_INCLUDE = "include"

        private val _state = MutableStateFlow(TunnelState.DOWN)
        private val _traffic = MutableStateFlow(Traffic(0, 0))
        private val _warpBlocked = MutableStateFlow(false)
        val state: StateFlow<TunnelState> = _state.asStateFlow()
        val traffic: StateFlow<Traffic> = _traffic.asStateFlow()
        /** Turns true when the engine log proves WARP handshakes cannot leave. */
        val warpBlocked: StateFlow<Boolean> = _warpBlocked.asStateFlow()

        @Volatile
        var lastError: String? = null
            private set

        private var server: CommandServer? = null
        private var setupDone = false
    }

    private var includePackages: List<String> = emptyList()
    private var tunDescriptor: android.os.ParcelFileDescriptor? = null
    private var tunFd: Int = -1
    private var tracker: TrafficTracker? = null
    private var trafficJob: kotlinx.coroutines.Job? = null
    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default + kotlinx.coroutines.SupervisorJob())
    private var monitorCallback: ConnectivityManager.NetworkCallback? = null
    private var monitorListener: InterfaceUpdateListener? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)

        // Disconnect must be immediate and final: tear the interface down before
        // touching libbox (close() can block) and drop the stored config so a
        // sticky restart cannot reconnect.
        if (intent?.action == ACTION_STOP) {
            prefs.edit().clear().apply()
            stopTunnel()
            return START_NOT_STICKY
        }

        val incoming = intent?.getStringExtra(EXTRA_CONFIG)
        if (!incoming.isNullOrBlank()) {
            prefs.edit()
                .putString(KEY_CONFIG, incoming)
                .putString(KEY_INCLUDE, intent.getStringExtra(EXTRA_INCLUDE).orEmpty())
                .apply()
        }

        val plan = ServiceAction.resolve(
            intent?.action,
            prefs.getString(KEY_CONFIG, null),
            prefs.getString(KEY_INCLUDE, null)
        )
        if (plan.clearStorage) prefs.edit().clear().apply()
        if (plan.stop) {
            if (plan.reason == "no configuration") AppLog.warn("libbox: yeniden başlatma için kayıt yok")
            stopTunnel()
            return if (plan.reason == "no configuration") START_NOT_STICKY else START_STICKY
        }
        AppLog.info("libbox: servis ${plan.reason}")
        startTunnel(plan.config, plan.include)
        return START_STICKY
    }

    private fun startTunnel(config: String, include: String) {
        // Do not race a previous teardown: a reconnect right after disconnect used
        // to hit a half-closed command server.
        var waited = 0
        while (closing && waited < 3000) {
            Thread.sleep(50)
            waited += 50
        }
        includePackages = include.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        _state.value = TunnelState.STARTING
        startForegroundNotification()

        try {
            if (!setupDone) {
                val options = SetupOptions().apply {
                    basePath = filesDir.absolutePath
                    workingPath = filesDir.absolutePath
                    tempPath = cacheDir.absolutePath
                    fixAndroidStack = true
                }
                Libbox.setup(options)
                setupDone = true
            }

            val commandServer = server ?: Libbox.newCommandServer(this, this).also {
                it.start()
                server = it
                AppLog.info("libbox: komut sunucusu hazır")
            }

            val override = OverrideOptions()
            commandServer.startOrReloadService(config, override)
            _state.value = TunnelState.UP
            startTraffic()
            AppLog.ok("tünel açıldı (libbox)")
        } catch (ex: Exception) {
            lastError = "${ex.javaClass.simpleName}: ${ex.message}"
            AppLog.error("libbox: $lastError")
            _state.value = TunnelState.ERROR
            stopTunnel()
        }
    }

    private var trafficLogged = false
    private var warpChecked = false

    private fun startTraffic() {
        trafficJob?.cancel()
        trafficLogged = false
        tracker = runCatching { TrafficTracker() }.getOrNull()
        trafficJob = scope.launch {
            while (true) {
                val current = tracker
                if (current != null) {
                    runCatching { current.poll() }
                        .onSuccess {
                            val snapshot = Traffic(current.uplink, current.downlink)
                            if (snapshot.uplink + snapshot.downlink > 0 && !trafficLogged) {
                                trafficLogged = true
                                AppLog.ok("trafik akıyor: ↑${snapshot.uplink} B ↓${snapshot.downlink} B")
                            }
                            _traffic.value = snapshot
                        }
                }
                kotlinx.coroutines.delay(2000)
            }
        }
    }

    /**
     * The engine writes handshake failures to filesDir/singbox.log (we pass it as
     * log.output). If those lines appear, WARP cannot leave this line and auto mode
     * should use DPI instead of pretending to be connected.
     */
    private fun detectBlockedWarp() {
        val log = java.io.File(filesDir, "singbox.log")
        if (!log.exists()) return
        val tail = runCatching { log.readLines().takeLast(120).joinToString("\n") }.getOrNull().orEmpty()
        if (tail.isEmpty()) return
        val blocked = WarpBlockDetector.isBlocked(tail)
        if (blocked) {
            AppLog.warn("motor: WARP el sıkışması çıkamıyor (hat engelli)")
            _warpBlocked.value = true
        }
    }
    private fun stopTraffic() {
        trafficJob?.cancel()
        trafficJob = null
        tracker = null
        _traffic.value = Traffic(0, 0)
        _warpBlocked.value = false
    }

    private fun closeTunFd() {
        val fd = tunFd
        tunFd = -1
        if (fd < 0) return
        runCatching { android.os.ParcelFileDescriptor.adoptFd(fd).close() }
            .onSuccess { AppLog.info("tun fd kapatıldı ($fd)") }
            .onFailure { AppLog.warn("tun fd kapatılamadı ($fd): ${it.message}") }
    }
    private fun stopTunnel() {
        closing = true
        _state.value = TunnelState.DOWN
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        protectedOnce = false

        // 2) Stop the engine off the main thread so a slow native close cannot
        //    keep the service alive.
        val current = server
        server = null
        if (current != null) {
            Thread {
                runCatching { current.closeService() }
                    .onFailure { AppLog.warn("libbox closeService: ${it.message}") }
                runCatching { current.close() }
                    .onFailure { AppLog.warn("libbox close: ${it.message}") }
                closing = false
            }.apply { isDaemon = true }.start()
        }

        // Closing the raw descriptor is what removes the VpnService interface; the
        // engine may take its time (or hang) in closeService/close.
        closeTunFd()
        stopTraffic()
        stopMonitor()
        runCatching { tunDescriptor?.close() }
        tunDescriptor = null
        AppLog.info("tünel kapatıldı")
        stopSelf()
    }

    override fun onDestroy() {
        closeTunFd()
        runCatching { tunDescriptor?.close() }
        tunDescriptor = null
        stopMonitor()
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        super.onDestroy()
    }

    override fun onRevoke() {
        stopTunnel()
        super.onRevoke()
    }

    private fun startForegroundNotification() {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "WarpCord", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val pending = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("WarpCord")
            .setContentText("Discord tüneli açık")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setOngoing(true)
            .setContentIntent(pending)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    // ------------------------------------------------------------- platform ---

    override fun openTun(options: TunOptions): Int {
        if (prepare(this) != null) throw IllegalStateException("android: vpn izni yok")

        val builder = Builder()
            .setSession("WarpCord")
            .setMtu(options.mtu)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) builder.setMetered(false)

        val v4 = options.inet4Address
        while (v4.hasNext()) {
            val prefix = v4.next()
            builder.addAddress(prefix.address(), prefix.prefix())
        }
        val v6 = options.inet6Address
        while (v6.hasNext()) {
            val prefix = v6.next()
            builder.addAddress(prefix.address(), prefix.prefix())
        }

        val dnsServers = ArrayList<String>()
        val dns = options.dnsServerAddress
        while (dns.hasNext()) {
            val address = dns.next()
            dnsServers.add(address)
            builder.addDnsServer(address)
        }
        // Without a DNS server the VPN captures lookups but nothing answers, and
        // the whole device (including registration) fails with "No address
        // associated with hostname". Fall back to public resolvers.
        if (dnsServers.isEmpty()) {
            dnsServers.add("1.1.1.1")
            dnsServers.add("8.8.8.8")
            builder.addDnsServer("1.1.1.1")
            builder.addDnsServer("8.8.8.8")
        }
        AppLog.info("tun: mtu=${options.mtu} · dns=${dnsServers.joinToString(",")} · kapsam=${includePackages.size}")

        if (options.autoRoute) {
            builder.addRoute("0.0.0.0", 0)
            builder.addRoute("::", 0)
        }

        // Android forbids mixing the two allow/deny lists: "addDisallowedApplication:
        // addAllowedApplication already called". Pick exactly one strategy.
        if (includePackages.isEmpty()) {
            // Whole-device scope: capture everything except WarpCord itself, so its
            // registration and probes never loop into a tunnel that is not up yet.
            runCatching { builder.addDisallowedApplication(packageName) }
                .onFailure { AppLog.warn("kendi paketimiz dışlanamadı: ${it.message}") }
            AppLog.info("kapsam: tüm uygulamalar (WarpCord hariç)")
        } else {
            // Per-app scope: apps outside the list (including WarpCord) bypass the
            // tunnel automatically.
            for (pkg in includePackages) {
                runCatching { builder.addAllowedApplication(pkg) }
                    .onFailure { AppLog.warn("kapsam: $pkg eklenemedi (${it.message})") }
            }
            AppLog.info("kapsam: ${includePackages.size} uygulama")
        }

        val descriptor = builder.establish() ?: throw IllegalStateException("tun arayüzü kurulamadı")
        tunDescriptor = descriptor
        val fd = descriptor.detachFd()
        // detachFd transfers ownership to the engine and makes the PFD useless for
        // closing, so remember the raw descriptor: closing it is the only reliable
        // way to drop the interface when the engine does not.
        tunFd = fd
        AppLog.info("tun fd=$fd")
        return fd
    }

    override fun usePlatformAutoDetectInterfaceControl(): Boolean = true

    private var protectedOnce = false
    private var interfacesLogged = false
    @Volatile private var closing = false

    override fun autoDetectInterfaceControl(fd: Int) {
        val ok = protect(fd)
        if (!protectedOnce) {
            protectedOnce = true
            AppLog.info("libbox soketi korundu (protect=$ok)")
        }
    }

    override fun getInterfaces(): NetworkInterfaceIterator {
        val manager = getSystemService(ConnectivityManager::class.java)
        val entries = ArrayList<libbox.NetworkInterface>()
        for (network in manager.allNetworks) {
            val link = manager.getLinkProperties(network) ?: continue
            val caps = manager.getNetworkCapabilities(network) ?: continue
            val name = link.interfaceName ?: continue
            val item = libbox.NetworkInterface()
            item.name = name
            item.index = runCatching { java.net.NetworkInterface.getByName(name)?.index ?: 0 }.getOrDefault(0)
            item.mtu = link.mtu
            item.dnsServer = Strings(link.dnsServers.mapNotNull { it.hostAddress }.iterator())
            item.addresses = Strings(
                link.linkAddresses.map { "${it.address.hostAddress}/${it.prefixLength}" }.iterator()
            )
            item.gateway = Strings(link.routes.mapNotNull { it.gateway?.hostAddress }.iterator())
            item.metered = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
            item.type = when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> Libbox.InterfaceTypeWIFI
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> Libbox.InterfaceTypeCellular
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> Libbox.InterfaceTypeEthernet
                else -> Libbox.InterfaceTypeOther
            }
            entries.add(item)
        }
        if (!interfacesLogged) {
            interfacesLogged = true
            AppLog.info("arayüz: ${entries.size} (${entries.joinToString(",") { it.name }})")
        }
        return NetworkInterfaceList(entries)
    }

    override fun startDefaultInterfaceMonitor(listener: InterfaceUpdateListener) {
        monitorListener = listener
        val manager = getSystemService(ConnectivityManager::class.java)
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) = reportDefault(manager, network)
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) =
                reportDefault(manager, network)

            private fun reportDefault(cm: ConnectivityManager, network: Network) {
                val link = cm.getLinkProperties(network) ?: return
                val caps = cm.getNetworkCapabilities(network) ?: return
                if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return
                val name = link.interfaceName ?: return
                val index = runCatching { java.net.NetworkInterface.getByName(name)?.index ?: 0 }.getOrDefault(0)
                val expensive = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
                listener.updateDefaultInterface(name, index, expensive, false)
            }
        }
        monitorCallback = callback
        runCatching { manager.registerDefaultNetworkCallback(callback) }
            .onSuccess { AppLog.info("arayüz izleyici kayıtlı") }
            .onFailure { AppLog.warn("arayüz izleyici: ${it.message}") }
    }

    override fun closeDefaultInterfaceMonitor(listener: InterfaceUpdateListener) {
        stopMonitor()
    }

    private fun stopMonitor() {
        val callback = monitorCallback ?: return
        runCatching { getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(callback) }
        monitorCallback = null
        monitorListener = null
    }

    // Unused platform surface: explicit stubs keep the interface honest.
    override fun localDNSTransport(): LocalDNSTransport? = null
    override fun findConnectionOwner(ipProtocol: Int, sourceAddress: String, sourcePort: Int, destinationAddress: String, destinationPort: Int): ConnectionOwner {
        // Needed by DPI mode: package rules can only match when sing-box can ask
        // which uid owns a socket. Android 10+ answers this; older releases fall
        // back to the domain rules.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            throw UnsupportedOperationException("owner lookup needs Android 10")
        }
        val uid = getSystemService(ConnectivityManager::class.java).getConnectionOwnerUid(
            ipProtocol,
            java.net.InetSocketAddress(sourceAddress, sourcePort),
            java.net.InetSocketAddress(destinationAddress, destinationPort)
        )
        if (uid == android.os.Process.INVALID_UID) throw IllegalStateException("owner not found")
        val owner = ConnectionOwner()
        owner.userId = uid
        val packages = packageManager.getPackagesForUid(uid)
        owner.userName = packages?.firstOrNull() ?: ""
        owner.setAndroidPackageNames(Strings((packages?.toList() ?: emptyList()).iterator()))
        return owner
    }

    override fun underNetworkExtension(): Boolean = false
    override fun includeAllNetworks(): Boolean = false
    override fun readWIFIState(): WIFIState? = null
    override fun clearDNSCache() = Unit
    override fun sendNotification(notification: LibboxNotification) = Unit
    override fun cancelNotification(identifier: String, typeID: Int) = Unit
    override fun registerMyInterface(name: String) = Unit
    override fun usePlatformShell(): Boolean = false
    override fun checkPlatformShell() = throw UnsupportedOperationException("shell")
    override fun openShellSession(user: PlatformUser?, command: String?, environ: StringIterator?, term: String?, rows: Int, cols: Int): ShellSession =
        throw UnsupportedOperationException("shell")
    override fun lookupUser(username: String?): PlatformUser = throw UnsupportedOperationException("user")
    override fun lookupSFTPServer(): String = throw UnsupportedOperationException("sftp")
    override fun readSystemSSHHostKey(): String = throw UnsupportedOperationException("ssh")
    override fun tailscaleHostname(): String = ""
    override fun usePlatformBridge(): Boolean = false
    override fun createBridge(options: BridgeOptions?): BridgeSession =
        throw UnsupportedOperationException("bridge")
    override fun startNeighborMonitor(listener: NeighborUpdateListener?) = throw UnsupportedOperationException("neighbor")
    override fun closeNeighborMonitor(listener: NeighborUpdateListener?) = Unit

    // --------------------------------------------------- command handler ----

    override fun serviceReload() = Unit
    override fun serviceStop() = stopTunnel()
    override fun getSystemProxyStatus(): SystemProxyStatus = SystemProxyStatus().apply {
        available = false
        enabled = false
    }
    override fun setSystemProxyEnabled(enabled: Boolean) = Unit
    override fun connectSSHAgent(): Int = -1
    override fun triggerNativeCrash() = Unit
    override fun writeDebugMessage(message: String) {
        if (!message.isNullOrBlank()) AppLog.info("libbox: $message")
    }
}

/** Minimal StringIterator over a Kotlin list. */
internal class Strings(private val source: Iterator<String>) : StringIterator {
    override fun hasNext(): Boolean = source.hasNext()
    override fun next(): String = source.next()
    override fun len(): Int = 0
}

/** Minimal NetworkInterfaceIterator over a Kotlin list. */
internal class NetworkInterfaceList(private val items: List<libbox.NetworkInterface>) : NetworkInterfaceIterator {
    private var index = 0
    override fun hasNext(): Boolean = index < items.size
    override fun next(): libbox.NetworkInterface = items[index++]
}
