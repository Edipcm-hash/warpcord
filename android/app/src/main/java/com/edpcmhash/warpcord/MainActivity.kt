package com.edpcmhash.warpcord

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edpcmhash.warpcord.log.AppLog
import com.edpcmhash.warpcord.ui.Diagnostics
import com.edpcmhash.warpcord.ui.MainScreen
import com.edpcmhash.warpcord.ui.Strings
import com.edpcmhash.warpcord.ui.WarpCordTheme
import com.edpcmhash.warpcord.warp.Phase
import com.edpcmhash.warpcord.warp.WarpViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: WarpViewModel by viewModels()

    private val vpnPermission = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            viewModel.connect()
        } else {
            Toast.makeText(this, Strings.get(Strings.language(this), "vpnPermission"), Toast.LENGTH_LONG).show()
            AppLog.warn("VPN izni verilmedi")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestNotificationPermission()
        viewModel.refreshEnvironment()

        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            val logs by AppLog.state.collectAsStateWithLifecycle()
            val language = Strings.language(this)

            WarpCordTheme {
                MainScreen(
                    state = state,
                    logs = logs,
                    language = language,
                    onToggle = { toggleTunnel() },
                    onRepair = { viewModel.repair() },
                    onCheckUpdate = { viewModel.checkUpdate() },
                    onDiagnostics = { copyDiagnostics() },
                    onScopeChange = { discord, browsers, all -> viewModel.setScope(discord, browsers, all) },
                    onModeChange = { viewModel.setMode(it) },
                    onClearLogs = {
                        if (state.phase == Phase.CONNECTING) return@MainScreen
                        AppLog.clear()
                        AppLog.info("günlük temizlendi")
                    },
                    onCopyLogs = { copyLogs() },
                    onOpenUrl = { url -> openUrl(url) }
                )
            }
        }
    }

    private fun toggleTunnel() {
        if (viewModel.state.value.phase == Phase.CONNECTED) {
            viewModel.disconnect()
            return
        }
        val prepare = VpnService.prepare(this)
        if (prepare != null) {
            vpnPermission.launch(prepare)
        } else {
            viewModel.connect()
        }
    }

    private fun copyLogs() {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("WarpCord log", AppLog.text()))
        Toast.makeText(this, Strings.get(Strings.language(this), "copied"), Toast.LENGTH_SHORT).show()
    }

    private fun copyDiagnostics() {
        val state = viewModel.state.value
        val report = Diagnostics.report(this, state, state.engineVersion)
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("WarpCord diagnostics", report))
        Toast.makeText(this, Strings.get(Strings.language(this), "diagnosticsCopied"), Toast.LENGTH_SHORT).show()
    }
    private fun openUrl(url: String) {
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!granted) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 42)
    }
}
