package com.edpcmhash.warpcord.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.edpcmhash.warpcord.BuildConfig
import com.edpcmhash.warpcord.log.LogKind
import com.edpcmhash.warpcord.log.LogLine
import com.edpcmhash.warpcord.util.Format
import com.edpcmhash.warpcord.warp.Phase
import com.edpcmhash.warpcord.warp.WarpState

private fun t(lang: String, key: String) = Strings.get(lang, key)

@Composable
fun MainScreen(
    state: WarpState,
    logs: List<LogLine>,
    language: String,
    onToggle: () -> Unit,
    onRepair: () -> Unit,
    onCheckUpdate: () -> Unit,
    onScopeChange: (Boolean, Boolean) -> Unit,
    onClearLogs: () -> Unit,
    onCopyLogs: () -> Unit,
    onOpenUrl: (String) -> Unit
) {
    var showAbout by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().background(Palette.background)) {
        GlowBackdrop()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Header(
                language = language,
                onInfo = { showAbout = true },
                onRefresh = onCheckUpdate
            )

            Spacer(Modifier.height(18.dp))
            StatusRing(state = state, language = language)
            Spacer(Modifier.height(18.dp))

            state.error?.let { ErrorBanner(it, language) }
            state.message?.let { MessageBanner(it) }
            if (!state.discordInstalled && !state.includeBrowsers) {
                Spacer(Modifier.height(12.dp))
                WarningCard(t(language, "discordMissing"))
            }
            if (!state.discordInstalled && state.includeBrowsers) {
                Spacer(Modifier.height(12.dp))
                InfoCard(t(language, "browserFallback"))
            }

            Spacer(Modifier.height(20.dp))
            PrimaryButton(
                text = if (state.phase == Phase.CONNECTED) t(language, "disconnect") else t(language, "connect"),
                enabled = state.phase != Phase.CONNECTING && state.phase != Phase.DISCONNECTING,
                busy = state.phase == Phase.CONNECTING || state.phase == Phase.DISCONNECTING,
                danger = state.phase == Phase.CONNECTED,
                onClick = onToggle
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                GhostButton(t(language, "repair"), Modifier.weight(1f), onRepair)
                GhostButton(t(language, "checkUpdate"), Modifier.weight(1f), onCheckUpdate)
            }

            state.update?.takeIf { state.updateNewer }?.let { release ->
                Spacer(Modifier.height(12.dp))
                UpdateBanner(
                    text = "${t(language, "updateAvailable")}: ${release.tag}",
                    action = t(language, "updateOpen"),
                    onClick = { onOpenUrl(release.pageUrl) }
                )
            }

            Spacer(Modifier.height(16.dp))
            ScopeCard(state, language, onScopeChange)
            Spacer(Modifier.height(18.dp))
            StatsGrid(state, language)
            Spacer(Modifier.height(18.dp))
            LogCard(
                logs = logs,
                language = language,
                onCopy = onCopyLogs,
                onClear = onClearLogs
            )
            Spacer(Modifier.height(16.dp))
            Footer(state, language)
        }
    }

    if (showAbout) {
        AboutDialog(language, state, onDismiss = { showAbout = false }, onOpenUrl = onOpenUrl)
    }
}

@Composable
private fun GlowBackdrop() {
    val colors = listOf(Palette.Cyan.copy(alpha = 0.16f), Color.Transparent)
    val colors2 = listOf(Palette.Violet.copy(alpha = 0.14f), Color.Transparent)
    Canvas(modifier = Modifier.fillMaxSize()) {
        drawCircle(
            brush = Brush.radialGradient(colors, center = Offset(size.width * 0.15f, size.height * 0.08f), radius = size.width * 0.7f),
            radius = size.width * 0.7f,
            center = Offset(size.width * 0.15f, size.height * 0.08f)
        )
        drawCircle(
            brush = Brush.radialGradient(colors2, center = Offset(size.width * 0.95f, size.height * 0.30f), radius = size.width * 0.6f),
            radius = size.width * 0.6f,
            center = Offset(size.width * 0.95f, size.height * 0.30f)
        )
    }
}

@Composable
private fun Header(language: String, onInfo: () -> Unit, onRefresh: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Palette.accent),
            contentAlignment = Alignment.Center
        ) {
            Text("W", color = Color(0xFF06111C), fontSize = 24.sp, fontWeight = FontWeight.Black)
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text("WarpCord", color = Palette.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(t(language, "tagline"), color = Palette.Dim, fontSize = 12.sp)
        }
        IconButton(onClick = onRefresh) { Icon(Icons.Filled.Refresh, contentDescription = t(language, "checkUpdate"), tint = Palette.Dim) }
        IconButton(onClick = onInfo) { Icon(Icons.Filled.Info, contentDescription = t(language, "about"), tint = Palette.Dim) }
    }
}

@Composable
private fun StatusRing(state: WarpState, language: String) {
    val accent = when (state.phase) {
        Phase.CONNECTED -> Palette.success
        Phase.CONNECTING, Phase.DISCONNECTING -> Palette.accentWarm
        Phase.ERROR -> Brush.linearGradient(listOf(Palette.Red, Palette.Amber))
        else -> Brush.linearGradient(listOf(Palette.Faint, Palette.Dim))
    }
    val label = when (state.phase) {
        Phase.IDLE -> t(language, "idle")
        Phase.CONNECTING -> t(language, "connecting")
        Phase.CONNECTED -> t(language, "connected")
        Phase.DISCONNECTING -> t(language, "disconnecting")
        Phase.ERROR -> t(language, "error")
    }
    val latencyText = if (state.latencyMs > 0) "${state.latencyMs} ms" else "—"

    Box(modifier = Modifier.size(230.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 12.dp.toPx()
            val inset = stroke / 2 + 6.dp.toPx()
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            drawArc(
                color = Palette.PanelEdge,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            val sweep = if (state.phase == Phase.CONNECTED) 300f else 200f
            drawArc(
                brush = accent,
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                label,
                color = Palette.Text,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 2.sp
            )
            Spacer(Modifier.height(6.dp))
            Text(latencyText, color = Palette.Cyan, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text(t(language, "latency"), color = Palette.Faint, fontSize = 11.sp)
        }
    }
}

@Composable
private fun PrimaryButton(text: String, enabled: Boolean, busy: Boolean, danger: Boolean, onClick: () -> Unit) {
    val brush = if (danger) Palette.accentWarm else Palette.accent
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (enabled) brush else Brush.linearGradient(listOf(Palette.Faint, Palette.Faint)))
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(18.dp))
            .then(if (enabled) Modifier.clickableNoRipple(onClick) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (busy) "…" else text,
            color = Color(0xFF07121C),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

private fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier = this.clickable(onClick = onClick)

@Composable
private fun GhostButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .height(46.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, Palette.PanelEdge, RoundedCornerShape(14.dp))
            .clickableNoRipple(onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = Palette.Text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun ScopeCard(state: WarpState, language: String, onChange: (Boolean, Boolean) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Palette.Panel.copy(alpha = 0.8f))
            .border(1.dp, Palette.PanelEdge, RoundedCornerShape(18.dp))
            .padding(14.dp)
    ) {
        Text(t(language, "scope"), color = Palette.Faint, fontSize = 11.sp, letterSpacing = 1.sp)
        Spacer(Modifier.height(8.dp))
        ScopeRow(
            label = t(language, "discordApp"),
            detail = if (state.discordInstalled) t(language, "installedShort") else t(language, "missingShort"),
            available = state.discordInstalled,
            checked = state.includeDiscord,
            accent = Palette.Cyan,
            onChecked = { onChange(it, state.includeBrowsers) }
        )
        ScopeRow(
            label = t(language, "browsers"),
            detail = if (state.browsersInstalled > 0) "${state.browsersInstalled} ${t(language, "installedShort")}" else t(language, "missingShort"),
            available = state.browsersInstalled > 0,
            checked = state.includeBrowsers,
            accent = Palette.Violet,
            onChecked = { onChange(state.includeDiscord, it) }
        )
        Spacer(Modifier.height(6.dp))
        Text(t(language, "scopeHint"), color = Palette.Faint, fontSize = 11.sp, lineHeight = 16.sp)
        if (state.scopeSummary.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(state.scopeSummary, color = Palette.Dim, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        }
    }
}

@Composable
private fun ScopeRow(label: String, detail: String, available: Boolean, checked: Boolean, accent: Color, onChecked: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickableNoRipple { onChecked(!checked) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(if (checked) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f))
                .border(1.dp, if (checked) accent else Palette.PanelEdge, RoundedCornerShape(7.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (checked) Text("✓", color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(10.dp))
        Text(label, color = Palette.Text, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(detail, color = if (available) Palette.Green else Palette.Faint, fontSize = 11.sp)
    }
}

@Composable
private fun InfoCard(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Palette.Cyan.copy(alpha = 0.10f))
            .border(1.dp, Palette.Cyan.copy(alpha = 0.30f), RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        Text(text, color = Palette.Cyan, fontSize = 12.sp, lineHeight = 17.sp)
    }
}

@Composable
private fun StatsGrid(state: WarpState, language: String) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            StatCard(t(language, "endpoint"), state.endpoint, Palette.Cyan, Modifier.weight(1f))
            StatCard(t(language, "latency"), if (state.latencyMs > 0) "${state.latencyMs} ms" else "—", Palette.Violet, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            StatCard(t(language, "traffic"), "↑ ${Format.bytes(state.tx)} · ↓ ${Format.bytes(state.rx)}", Palette.Green, Modifier.weight(1f))
            StatCard(t(language, "uptime"), uptime(state), Palette.Blue, Modifier.weight(1f))
        }
    }
}

private fun uptime(state: WarpState): String {
    if (state.connectedAt <= 0L) return "—"
    return Format.duration(System.currentTimeMillis() - state.connectedAt)
}

@Composable
private fun StatCard(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Palette.Panel.copy(alpha = 0.75f))
            .border(1.dp, Palette.PanelEdge, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(label, color = Palette.Faint, fontSize = 11.sp, letterSpacing = 1.sp)
        Spacer(Modifier.height(4.dp))
        Text(value, color = accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun LogCard(logs: List<LogLine>, language: String, onCopy: () -> Unit, onClear: () -> Unit) {
    val listState = rememberLazyListState()
    LaunchedEffect(logs.size) {
        if (logs.isNotEmpty()) listState.scrollToItem(logs.size - 1)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Palette.Panel.copy(alpha = 0.85f))
            .border(1.dp, Palette.PanelEdge, RoundedCornerShape(18.dp))
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(t(language, "logs"), color = Palette.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            TextButton(onClick = onCopy) { Text(t(language, "copy"), color = Palette.Dim, fontSize = 12.sp) }
            IconButton(onClick = onClear, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Filled.Delete, contentDescription = t(language, "clear"), tint = Palette.Dim, modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.height(6.dp))
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth().heightIn(min = 150.dp, max = 260.dp)
        ) {
            items(logs) { line ->
                Text(
                    text = "${line.time}  ${line.message}",
                    color = when (line.kind) {
                        LogKind.OK, LogKind.STEP -> Palette.Green
                        LogKind.WARN -> Palette.Amber
                        LogKind.ERROR -> Palette.Red
                        LogKind.HEADER -> Palette.Violet
                        LogKind.INFO -> Palette.Dim
                    },
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }
        }
    }
}

@Composable
private fun WarningCard(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Palette.Amber.copy(alpha = 0.12f))
            .border(1.dp, Palette.Amber.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        Text(text, color = Palette.Amber, fontSize = 12.sp, lineHeight = 17.sp)
    }
}

@Composable
private fun ErrorBanner(text: String, language: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Palette.Red.copy(alpha = 0.12f))
            .border(1.dp, Palette.Red.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        Text("${t(language, "error")}: $text", color = Palette.Red, fontSize = 12.sp)
    }
}

@Composable
private fun MessageBanner(text: String) {
    Text(text, color = Palette.Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
}

@Composable
private fun UpdateBanner(text: String, action: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Palette.Cyan.copy(alpha = 0.10f))
            .border(1.dp, Palette.Cyan.copy(alpha = 0.30f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text, color = Palette.Cyan, fontSize = 12.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = onClick) { Text(action, color = Palette.Cyan, fontSize = 12.sp) }
        }
    }
}

@Composable
private fun Footer(state: WarpState, language: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Text(
            "${t(language, "version")} ${BuildConfig.VERSION_NAME} · ${t(language, "engine")} ${state.engineVersion}",
            color = Palette.Faint,
            fontSize = 11.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = Palette.Faint, modifier = Modifier.size(12.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                if (state.hasAccount) t(language, "ready") else t(language, "noAccount"),
                color = Palette.Faint,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun AboutDialog(language: String, state: WarpState, onDismiss: () -> Unit, onOpenUrl: (String) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.Panel,
        title = { Text("WarpCord", color = Palette.Text) },
        text = {
            Column {
                Text(t(language, "aboutText"), color = Palette.Dim, fontSize = 13.sp, lineHeight = 19.sp)
                Spacer(Modifier.height(12.dp))
                Text("${t(language, "version")}: ${BuildConfig.VERSION_NAME}", color = Palette.Dim, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                Text("${t(language, "engine")}: ${state.engineVersion}", color = Palette.Dim, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onOpenUrl("https://github.com/Edipcm-hash/warpcord")
                onDismiss()
            }) { Text("GitHub", color = Palette.Cyan) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(t(language, "clear"), color = Palette.Dim) }
        }
    )
}
