package com.edpcmhash.warpcord.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.edpcmhash.warpcord.BuildConfig
import com.edpcmhash.warpcord.log.LogKind
import com.edpcmhash.warpcord.log.LogLine
import com.edpcmhash.warpcord.util.Format
import com.edpcmhash.warpcord.warp.Phase
import com.edpcmhash.warpcord.warp.WarpState
import com.edpcmhash.warpcord.warp.WarpViewModel
import kotlinx.coroutines.delay
import kotlin.random.Random

private fun t(lang: String, key: String) = Strings.get(lang, key)

private val sharp = RoundedCornerShape(0.dp)

@Composable
fun MainScreen(
    state: WarpState,
    logs: List<LogLine>,
    language: String,
    animate: Boolean = true,
    onToggle: () -> Unit,
    onRepair: () -> Unit,
    onCheckUpdate: () -> Unit,
    onDiagnostics: () -> Unit,
    onScopeChange: (Boolean, Boolean, Boolean) -> Unit,
    onModeChange: (String) -> Unit,
    onClearLogs: () -> Unit,
    onCopyLogs: () -> Unit,
    onOpenUrl: (String) -> Unit
) {
    var showAbout by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().background(Palette.background)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Header(
                language = language,
                animate = animate,
                phase = state.phase,
                onInfo = { showAbout = true },
                onRefresh = onCheckUpdate
            )

            Spacer(Modifier.height(14.dp))
            StatusPanel(state, language, animate)
            Spacer(Modifier.height(12.dp))

            state.error?.let { ErrorBanner(it) }
            if (state.warning == WarpViewModel.NO_DATA_WARNING && state.phase == Phase.CONNECTED) {
                Spacer(Modifier.height(8.dp))
                NoteBanner(t(language, "noData"), Palette.Amber)
            }
            if (!state.discordInstalled && !state.includeBrowsers && !state.includeAll) {
                Spacer(Modifier.height(8.dp))
                NoteBanner(t(language, "discordMissing"), Palette.Amber)
            }
            if (!state.discordInstalled && state.includeBrowsers && !state.includeAll) {
                Spacer(Modifier.height(8.dp))
                NoteBanner(t(language, "browserFallback"), Palette.Dim)
            }

            Spacer(Modifier.height(12.dp))
            PrimaryButton(
                text = if (state.phase == Phase.CONNECTED) t(language, "disconnect") else t(language, "connect"),
                enabled = state.phase != Phase.CONNECTING && state.phase != Phase.DISCONNECTING,
                busy = state.phase == Phase.CONNECTING || state.phase == Phase.DISCONNECTING,
                danger = state.phase == Phase.CONNECTED,
                onClick = onToggle
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GhostButton(t(language, "repair"), Modifier.weight(1f), onRepair)
                GhostButton(t(language, "checkUpdate"), Modifier.weight(1f), onCheckUpdate)
                GhostButton(t(language, "diagnostics"), Modifier.weight(1f), onDiagnostics)
            }

            state.update?.takeIf { state.updateNewer }?.let { release ->
                Spacer(Modifier.height(8.dp))
                NoteBanner("${t(language, "updateAvailable")}: ${release.tag} → ${t(language, "updateOpen")}", Palette.Text) {
                    onOpenUrl(release.pageUrl)
                }
            }

            Spacer(Modifier.height(14.dp))
            InfoCard(state, language)
            Spacer(Modifier.height(12.dp))
            ModeChips(state, language, onModeChange)
            Spacer(Modifier.height(10.dp))
            ScopeChips(state, language, onScopeChange)
            Spacer(Modifier.height(14.dp))
            LogCard(logs, language, animate, onCopyLogs, onClearLogs)
            Spacer(Modifier.height(10.dp))
            Footer(state, language)
        }

        // CRT scanlines over everything, never intercepting touches
        Scanlines(Modifier.fillMaxSize(), alpha = 0.045f)
    }

    if (showAbout) {
        AboutDialog(language, state, onDismiss = { showAbout = false }, onOpenUrl = onOpenUrl)
    }
}

@Composable
private fun Header(
    language: String,
    animate: Boolean,
    phase: Phase,
    onInfo: () -> Unit,
    onRefresh: () -> Unit
) {
    var glitching by remember { mutableStateOf(false) }
    LaunchedEffect(phase) {
        if (!animate) return@LaunchedEffect
        glitching = true
        delay(260)
        glitching = false
    }
    val title = if (glitching) scramble("WarpCord") else "WarpCord"

    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        PixelLogo(modifier = Modifier.size(42.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text("[ SYS::WARPCORD ]", color = Palette.Faint, fontSize = 9.sp, letterSpacing = 1.sp)
            Text(
                title,
                color = Palette.Text,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(t(language, "tagline"), color = Palette.Dim, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconAction(Icons.Filled.Refresh, t(language, "checkUpdate"), onRefresh)
        IconAction(Icons.Filled.Info, t(language, "about"), onInfo)
    }
}

private fun scramble(word: String): String {
    val glyphs = "▓▒░#/%\\<>|_"
    val chars = word.toCharArray()
    repeat(3) { chars[Random.nextInt(chars.size)] = glyphs[Random.nextInt(glyphs.length)] }
    return String(chars)
}

@Composable
private fun IconAction(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = Palette.Dim, modifier = Modifier.size(19.dp))
    }
}

@Composable
private fun StatusPanel(state: WarpState, language: String, animate: Boolean) {
    val connected = state.phase == Phase.CONNECTED
    val label = when (state.phase) {
        Phase.IDLE -> t(language, "idle")
        Phase.CONNECTING -> t(language, "connecting")
        Phase.CONNECTED -> t(language, "connected")
        Phase.DISCONNECTING -> t(language, "disconnecting")
        Phase.ERROR -> t(language, "error")
    }
    val hasLatency = state.latencyMs > 0

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Palette.Stroke)
            .background(Palette.Panel)
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // inverse video when up, hollow when down - terminal style
            Box(
                modifier = Modifier
                    .background(if (connected) Palette.Text else Color.Transparent)
                    .border(1.dp, if (connected) Palette.Text else Palette.StrokeHi)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    label,
                    color = if (connected) Palette.Bg else Palette.Dim,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                state.endpoint,
                color = Palette.Faint,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                if (hasLatency) "${state.latencyMs}" else "—",
                color = if (hasLatency) Palette.Text else Palette.Faint,
                fontSize = if (hasLatency) 38.sp else 24.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
            if (hasLatency) {
                Text(" ms", color = Palette.Dim, fontSize = 13.sp, modifier = Modifier.padding(bottom = 6.dp))
            }
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                Text(t(language, "latency"), color = Palette.Faint, fontSize = 9.sp, letterSpacing = 1.sp)
                if (animate && (state.phase == Phase.CONNECTING || state.phase == Phase.DISCONNECTING)) {
                    Text("[ .. ]", color = Palette.Dim, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                } else {
                    Text(
                        if (connected) "[ OK ]" else "[ -- ]",
                        color = if (connected) Palette.Text else Palette.Faint,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}

@Composable
private fun PrimaryButton(text: String, enabled: Boolean, busy: Boolean, danger: Boolean, onClick: () -> Unit) {
    val background = when {
        !enabled -> Palette.PanelHi
        danger -> Palette.Red.copy(alpha = 0.16f)
        else -> Palette.Text
    }
    val foreground = when {
        !enabled -> Palette.Faint
        danger -> Palette.Red
        else -> Palette.Bg
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .background(background)
            .border(1.dp, if (danger) Palette.Red else Palette.Text)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            if (busy) "[ .... ]" else text.uppercase(locale = java.util.Locale.ROOT),
            color = foreground,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp
        )
    }
}

@Composable
private fun GhostButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .height(42.dp)
            .background(Palette.Panel)
            .border(1.dp, Palette.Stroke)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text.uppercase(locale = java.util.Locale.ROOT), color = Palette.Dim, fontSize = 11.sp, letterSpacing = 1.sp)
    }
}

@Composable
private fun InfoCard(state: WarpState, language: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Palette.Panel)
            .border(1.dp, Palette.Stroke)
            .padding(horizontal = 14.dp, vertical = 4.dp)
    ) {
        InfoRow(t(language, "endpoint"), state.endpoint, Palette.Text)
        Divider()
        InfoRow(t(language, "traffic"), "↑ ${Format.bytes(state.tx)} · ↓ ${Format.bytes(state.rx)}", Palette.Green)
        Divider()
        InfoRow(t(language, "uptime"), uptime(state), Palette.Blue)
        Divider()
        InfoRow(t(language, "provider"), if (state.provider.isBlank()) "—" else state.provider, Palette.Dim)
        Divider()
        InfoRow(t(language, "scope"), state.scopeSummary.ifBlank { "—" }, Palette.Dim)
    }
}

@Composable
private fun InfoRow(label: String, value: String, accent: Color) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label.uppercase(locale = java.util.Locale.ROOT), color = Palette.Faint, fontSize = 9.sp, letterSpacing = 1.sp)
        Spacer(Modifier.weight(1f))
        Text(
            value,
            color = accent,
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End
        )
    }
}

@Composable
private fun Divider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(Palette.Stroke))
}

private fun uptime(state: WarpState): String {
    if (state.connectedAt <= 0L) return "—"
    return Format.duration(System.currentTimeMillis() - state.connectedAt)
}

@Composable
private fun ModeChips(state: WarpState, language: String, onChange: (String) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            t(language, "mode").uppercase(java.util.Locale.ROOT),
            color = Palette.Faint,
            fontSize = 9.sp,
            letterSpacing = 1.sp,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModeChip(t(language, "modeAuto"), state.mode == "auto", Modifier.weight(1f)) { onChange("auto") }
            ModeChip(t(language, "modeWarp"), state.mode == "warp", Modifier.weight(1f)) { onChange("warp") }
            ModeChip(t(language, "modeDpi"), state.mode == "dpi", Modifier.weight(1f)) { onChange("dpi") }
        }
    }
}

@Composable
private fun ModeChip(label: String, checked: Boolean, modifier: Modifier = Modifier, onToggle: () -> Unit) {
    Box(
        modifier = modifier
            .height(36.dp)
            .background(if (checked) Palette.Text else Palette.Panel)
            .border(1.dp, if (checked) Palette.Text else Palette.Stroke)
            .clickable(onClick = onToggle),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = if (checked) Palette.Bg else Palette.Dim,
            fontSize = 10.sp,
            fontWeight = if (checked) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1
        )
    }
}

@Composable
private fun ScopeChips(state: WarpState, language: String, onChange: (Boolean, Boolean, Boolean) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ScopeChip(
                label = t(language, "discordApp"),
                available = state.discordInstalled,
                checked = state.includeDiscord && !state.includeAll,
                modifier = Modifier.weight(1f),
                onToggle = { onChange(!state.includeDiscord, state.includeBrowsers, false) }
            )
            ScopeChip(
                label = if (state.browsersInstalled > 0) "${t(language, "browsers")} (${state.browsersInstalled})" else t(language, "browsers"),
                available = state.browsersInstalled > 0,
                checked = state.includeBrowsers && !state.includeAll,
                modifier = Modifier.weight(1f),
                onToggle = { onChange(state.includeDiscord, !state.includeBrowsers, false) }
            )
        }
        Spacer(Modifier.height(8.dp))
        ScopeChip(
            label = "${t(language, "allApps")} · ${t(language, "allAppsHint")}",
            available = true,
            checked = state.includeAll,
            modifier = Modifier.fillMaxWidth(),
            onToggle = { onChange(state.includeDiscord, state.includeBrowsers, !state.includeAll) }
        )
    }
}

@Composable
private fun ScopeChip(label: String, available: Boolean, checked: Boolean, modifier: Modifier = Modifier, onToggle: () -> Unit) {
    Row(
        modifier = modifier
            .height(40.dp)
            .background(if (checked) Palette.Text else Palette.Panel)
            .border(1.dp, if (checked) Palette.Text else Palette.Stroke)
            .clickable(onClick = onToggle)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            if (checked) "■" else "□",
            color = if (checked) Palette.Bg else if (available) Palette.Dim else Palette.Faint,
            fontSize = 11.sp
        )
        Spacer(Modifier.width(7.dp))
        Text(
            label,
            color = if (checked) Palette.Bg else if (available) Palette.Dim else Palette.Faint,
            fontSize = 10.sp,
            fontWeight = if (checked) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LogCard(logs: List<LogLine>, language: String, animate: Boolean, onCopy: () -> Unit, onClear: () -> Unit) {
    val listState = rememberLazyListState()
    LaunchedEffect(logs.size) {
        if (animate && logs.isNotEmpty()) listState.scrollToItem(logs.size - 1)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Palette.Panel)
            .border(1.dp, Palette.Stroke)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(t(language, "logs").uppercase(java.util.Locale.ROOT), color = Palette.Faint, fontSize = 9.sp, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = onCopy) { Text(t(language, "copy").uppercase(java.util.Locale.ROOT), color = Palette.Dim, fontSize = 9.sp) }
            TextButton(onClick = onClear) { Text(t(language, "clear").uppercase(java.util.Locale.ROOT), color = Palette.Dim, fontSize = 9.sp) }
        }
        LazyColumn(state = listState, modifier = Modifier.fillMaxWidth().height(170.dp)) {
            items(logs) { line ->
                Text(
                    "${line.time}  ${line.message}",
                    color = when (line.kind) {
                        LogKind.OK, LogKind.STEP -> Palette.Green
                        LogKind.WARN -> Palette.Amber
                        LogKind.ERROR -> Palette.Red
                        LogKind.HEADER -> Palette.Text
                        LogKind.INFO -> Palette.Dim
                    },
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    lineHeight = 14.sp
                )
            }
        }
    }
}

@Composable
private fun NoteBanner(text: String, accent: Color, onClick: (() -> Unit)? = null) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(accent.copy(alpha = 0.06f))
            .border(1.dp, accent.copy(alpha = 0.45f))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(10.dp)
    ) {
        Text(text, color = accent, fontSize = 10.sp, lineHeight = 14.sp)
    }
}

@Composable
private fun ErrorBanner(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Palette.Red.copy(alpha = 0.08f))
            .border(1.dp, Palette.Red.copy(alpha = 0.55f))
            .padding(10.dp)
    ) {
        Text("!! $text", color = Palette.Red, fontSize = 10.sp, lineHeight = 14.sp)
    }
}

@Composable
private fun Footer(state: WarpState, language: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Text(
            "${BuildConfig.VERSION_NAME} · ${state.engineVersion}",
            color = Palette.Faint,
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace
        )
        Spacer(Modifier.height(2.dp))
        Text(
            if (state.hasAccount) "device: registered" else "device: none",
            color = Palette.Faint,
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
private fun AboutDialog(language: String, state: WarpState, onDismiss: () -> Unit, onOpenUrl: (String) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.Panel,
        title = { Text("WarpCord", color = Palette.Text, fontFamily = FontFamily.Monospace) },
        text = {
            Column {
                Text(t(language, "aboutText"), color = Palette.Dim, fontSize = 11.sp, lineHeight = 16.sp)
                Spacer(Modifier.height(10.dp))
                Text("version: ${BuildConfig.VERSION_NAME}", color = Palette.Faint, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                Text("engine: ${state.engineVersion}", color = Palette.Faint, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onOpenUrl("https://github.com/Edipcm-hash/warpcord")
                onDismiss()
            }) { Text("GitHub", color = Palette.Text, fontSize = 11.sp) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(t(language, "clear").uppercase(java.util.Locale.ROOT), color = Palette.Dim, fontSize = 11.sp) }
        }
    )
}
