package com.edpcmhash.warpcord.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.graphicsLayer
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
import kotlinx.coroutines.delay

private fun t(lang: String, key: String) = Strings.get(lang, key)

@Composable
fun MainScreen(
    state: WarpState,
    logs: List<LogLine>,
    language: String,
    animate: Boolean = true,
    onToggle: () -> Unit,
    onRepair: () -> Unit,
    onCheckUpdate: () -> Unit,
    onScopeChange: (Boolean, Boolean, Boolean) -> Unit,
    onClearLogs: () -> Unit,
    onCopyLogs: () -> Unit,
    onOpenUrl: (String) -> Unit
) {
    var showAbout by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().background(Palette.background)) {
        Backdrop(animate)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                // Edge-to-edge is on, so keep everything inside the safe area:
                // this is what stopped the header from sliding under the status bar.
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Reveal(animate, 0) {
                Header(language = language, onInfo = { showAbout = true }, onRefresh = onCheckUpdate)
            }

            Reveal(animate, 80) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(14.dp))
                    StatusRing(state = state, language = language, animate = animate)
                    Spacer(Modifier.height(4.dp))
                    EndpointLine(state, language)
                }
            }

            Reveal(animate, 160) {
                Column(Modifier.fillMaxWidth()) {
                    if (state.error != null) {
                        Spacer(Modifier.height(10.dp))
                        ErrorBanner(state.error, language)
                    }
                    state.message?.let { message ->
                        Spacer(Modifier.height(8.dp))
                        Text(message, color = Palette.Dim, fontSize = 12.sp)
                    }
                    if (!state.discordInstalled && !state.includeBrowsers) {
                        Spacer(Modifier.height(10.dp))
                        WarningCard(t(language, "discordMissing"))
                    }
                    if (!state.discordInstalled && state.includeBrowsers) {
                        Spacer(Modifier.height(10.dp))
                        InfoCard(t(language, "browserFallback"))
                    }

                    Spacer(Modifier.height(16.dp))
                    PrimaryButton(
                        text = if (state.phase == Phase.CONNECTED) t(language, "disconnect") else t(language, "connect"),
                        enabled = state.phase != Phase.CONNECTING && state.phase != Phase.DISCONNECTING,
                        busy = state.phase == Phase.CONNECTING || state.phase == Phase.DISCONNECTING,
                        danger = state.phase == Phase.CONNECTED,
                        onClick = onToggle
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GhostButton(t(language, "repair"), Modifier.weight(1f), onRepair)
                        GhostButton(t(language, "checkUpdate"), Modifier.weight(1f), onCheckUpdate)
                    }
                }
            }

            Reveal(animate, 220) {
                Column(Modifier.fillMaxWidth()) {
                    state.update?.takeIf { state.updateNewer }?.let { release ->
                        Spacer(Modifier.height(10.dp))
                        UpdateBanner(
                            text = "${t(language, "updateAvailable")}: ${release.tag}",
                            action = t(language, "updateOpen"),
                            onClick = { onOpenUrl(release.pageUrl) }
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    ScopeChips(state, language, onScopeChange)
                    Spacer(Modifier.height(12.dp))
                    StatsGrid(state, language)
                }
            }

            Reveal(animate, 300) {
                Column(Modifier.fillMaxWidth()) {
                    Spacer(Modifier.height(16.dp))
                    LogCard(logs = logs, language = language, animate = animate, onCopy = onCopyLogs, onClear = onClearLogs)
                    Spacer(Modifier.height(14.dp))
                    Footer(state, language)
                }
            }
        }
    }

    if (showAbout) {
        AboutDialog(language, state, onDismiss = { showAbout = false }, onOpenUrl = onOpenUrl)
    }
}

/** Staggered entry: fade + rise + a touch of scale. Disabled in tests. */
@Composable
private fun Reveal(animate: Boolean, delayMs: Int, content: @Composable () -> Unit) {
    if (!animate) {
        content()
        return
    }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(delayMs.toLong())
        visible = true
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(380)) +
            slideInVertically(tween(460)) { it / 8 } +
            scaleIn(tween(380), initialScale = 0.97f)
    ) {
        content()
    }
}

@Composable
private fun Backdrop(animate: Boolean) {
    val shift = if (animate) {
        val transition = rememberInfiniteTransition(label = "backdrop")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Reverse),
            label = "shift"
        ).value
    } else {
        0.35f
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val cyanCenter = Offset(size.width * (0.10f + 0.08f * shift), size.height * 0.06f)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Palette.Cyan.copy(alpha = 0.18f), Color.Transparent),
                center = cyanCenter,
                radius = size.width * 0.75f
            ),
            radius = size.width * 0.75f,
            center = cyanCenter
        )
        val violetCenter = Offset(size.width * (0.95f - 0.06f * shift), size.height * 0.34f)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Palette.Violet.copy(alpha = 0.16f), Color.Transparent),
                center = violetCenter,
                radius = size.width * 0.65f
            ),
            radius = size.width * 0.65f,
            center = violetCenter
        )
    }
}

@Composable
private fun Header(language: String, onInfo: () -> Unit, onRefresh: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Palette.accent),
            contentAlignment = Alignment.Center
        ) {
            Text("W", color = Color(0xFF06111C), fontSize = 23.sp, fontWeight = FontWeight.Black)
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text("WarpCord", color = Palette.Text, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            Text(t(language, "tagline"), color = Palette.Dim, fontSize = 12.sp)
        }
        IconAction(Icons.Filled.Refresh, t(language, "checkUpdate"), onRefresh)
        Spacer(Modifier.width(2.dp))
        IconAction(Icons.Filled.Info, t(language, "about"), onInfo)
    }
}

@Composable
private fun IconAction(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = Palette.Dim, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun StatusRing(state: WarpState, language: String, animate: Boolean) {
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
    val hasLatency = state.latencyMs > 0
    val latencyText = if (hasLatency) "${state.latencyMs} ms" else "—"

    val rotation = if (animate && state.phase == Phase.CONNECTED) {
        val transition = rememberInfiniteTransition(label = "ring")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(3600, easing = LinearEasing)),
            label = "rotation"
        ).value
    } else {
        0f
    }
    val pulse = if (animate && (state.phase == Phase.CONNECTING || state.phase == Phase.DISCONNECTING)) {
        val transition = rememberInfiniteTransition(label = "pulse")
        transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
            label = "alpha"
        ).value
    } else {
        1f
    }

    Box(modifier = Modifier.size(208.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize().graphicsLayer { alpha = pulse }) {
            val stroke = 11.dp.toPx()
            val inset = stroke / 2 + 3.dp.toPx()
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            drawArc(
                color = Color.White.copy(alpha = 0.07f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            // Rotating highlight gives the ring life while connected.
            drawArc(
                brush = accent,
                startAngle = -90f + rotation,
                sweepAngle = if (state.phase == Phase.CONNECTED) 110f else 220f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawArc(
                brush = accent,
                startAngle = 270f + rotation,
                sweepAngle = if (state.phase == Phase.CONNECTED) 34f else 0f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, color = Palette.Text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.4.sp)
            Spacer(Modifier.height(4.dp))
            Text(
                latencyText,
                color = if (hasLatency) Palette.Cyan else Palette.Faint,
                fontSize = if (hasLatency) 40.sp else 22.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                if (hasLatency) t(language, "latency") else t(language, "ready"),
                color = Palette.Faint,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun EndpointLine(state: WarpState, language: String) {
    val endpoint = if (state.endpoint.isBlank() || state.endpoint == "—") t(language, "noAccount") else state.endpoint
    Text(endpoint, color = Palette.Faint, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
}

@Composable
private fun PrimaryButton(text: String, enabled: Boolean, busy: Boolean, danger: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.975f else 1f, label = "press")
    val brush = when {
        !enabled -> Brush.linearGradient(listOf(Palette.Faint, Palette.Faint))
        danger -> Brush.linearGradient(listOf(Palette.Violet, Color(0xFFFB7185)))
        else -> Palette.accent
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(18.dp))
            .background(brush)
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(18.dp))
            .clickable(enabled = enabled, interactionSource = interaction, indication = null, onClick = onClick),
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

@Composable
private fun GhostButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.98f else 1f, label = "ghost")
    Box(
        modifier = modifier
            .height(44.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .border(1.dp, Palette.PanelEdge, RoundedCornerShape(14.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = Palette.Text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun ScopeChips(state: WarpState, language: String, onChange: (Boolean, Boolean, Boolean) -> Unit) {
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ScopeChip(
                label = t(language, "discordApp"),
                available = state.discordInstalled,
                checked = state.includeDiscord && !state.includeAll,
                accent = Palette.Cyan,
                modifier = Modifier.weight(1f),
                onToggle = { onChange(!state.includeDiscord, state.includeBrowsers, false) }
            )
            ScopeChip(
                label = if (state.browsersInstalled > 0) "${t(language, "browsers")} (${state.browsersInstalled})" else t(language, "browsers"),
                available = state.browsersInstalled > 0,
                checked = state.includeBrowsers && !state.includeAll,
                accent = Palette.Violet,
                modifier = Modifier.weight(1f),
                onToggle = { onChange(state.includeDiscord, !state.includeBrowsers, false) }
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(13.dp))
                .background(if (state.includeAll) Palette.Green.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.04f))
                .border(1.dp, if (state.includeAll) Palette.Green.copy(alpha = 0.5f) else Palette.PanelEdge, RoundedCornerShape(13.dp))
                .clickable { onChange(state.includeDiscord, state.includeBrowsers, !state.includeAll) }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(if (state.includeAll) Palette.Green else Color.White.copy(alpha = 0.14f))
            )
            Spacer(Modifier.width(8.dp))
            Column {
                Text(
                    t(language, "allApps"),
                    color = if (state.includeAll) Palette.Text else Palette.Dim,
                    fontSize = 12.sp,
                    fontWeight = if (state.includeAll) FontWeight.SemiBold else FontWeight.Normal
                )
                Text(t(language, "allAppsHint"), color = Palette.Faint, fontSize = 10.sp, lineHeight = 13.sp)
            }
        }
        if (state.browserNames.isNotEmpty() && !state.includeAll) {
            Spacer(Modifier.height(6.dp))
            Text(
                "${t(language, "detected")}: ${state.browserNames.joinToString(", ")}",
                color = Palette.Faint,
                fontSize = 10.sp,
                lineHeight = 14.sp
            )
        }
    }
}
@Composable
private fun ScopeChip(
    label: String,
    available: Boolean,
    checked: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onToggle: () -> Unit
) {
    Row(
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(if (checked) accent.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.04f))
            .border(1.dp, if (checked) accent.copy(alpha = 0.55f) else Palette.PanelEdge, RoundedCornerShape(13.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .clip(CircleShape)
                .background(if (checked && available) accent else Color.White.copy(alpha = 0.14f)),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            color = if (checked && available) Palette.Text else Palette.Dim,
            fontSize = 12.sp,
            fontWeight = if (checked && available) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1
        )
        if (!available) {
            Spacer(Modifier.width(6.dp))
            Text(t(Strings.TR, "none"), color = Palette.Faint, fontSize = 10.sp)
        }
    }
}

@Composable
private fun StatsGrid(state: WarpState, language: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Palette.Panel.copy(alpha = 0.72f))
            .border(1.dp, Palette.PanelEdge, RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        InfoRow(t(language, "endpoint"), state.endpoint, Palette.Cyan, mono = true)
        RowDivider()
        InfoRow(t(language, "latency"), if (state.latencyMs > 0) "${state.latencyMs} ms" else "—", Palette.Violet)
        RowDivider()
        InfoRow(t(language, "traffic"), "↑ ${Format.bytes(state.tx)} · ↓ ${Format.bytes(state.rx)}", Palette.Green, mono = true)
        RowDivider()
        InfoRow(t(language, "uptime"), uptime(state), Palette.Blue, mono = true)
    }
}

@Composable
private fun InfoRow(label: String, value: String, accent: Color, mono: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Palette.Faint, fontSize = 11.sp, modifier = Modifier.weight(1f), maxLines = 1)
        Text(
            value,
            color = accent,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default,
            textAlign = TextAlign.End,
            maxLines = 1
        )
    }
}

@Composable
private fun RowDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Color.White.copy(alpha = 0.05f))
    )
}
private fun uptime(state: WarpState): String {
    if (state.connectedAt <= 0L) return "—"
    return Format.duration(System.currentTimeMillis() - state.connectedAt)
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
            .clip(RoundedCornerShape(18.dp))
            .background(Palette.Panel.copy(alpha = 0.85f))
            .border(1.dp, Palette.PanelEdge, RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                t(language, "logs").uppercase(),
                color = Palette.Faint,
                fontSize = 10.sp,
                letterSpacing = 1.sp,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onCopy) { Text(t(language, "copy"), color = Palette.Dim, fontSize = 12.sp) }
            TextButton(onClick = onClear) { Text(t(language, "clear"), color = Palette.Dim, fontSize = 12.sp) }
        }
        Spacer(Modifier.height(2.dp))
        LazyColumn(state = listState, modifier = Modifier.fillMaxWidth().height(190.dp)) {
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
        Text(text, color = Palette.Red, fontSize = 12.sp, lineHeight = 17.sp)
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
private fun UpdateBanner(text: String, action: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Palette.Cyan.copy(alpha = 0.10f))
            .border(1.dp, Palette.Cyan.copy(alpha = 0.30f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp)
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
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = Palette.Faint, modifier = Modifier.size(12.dp))
            Spacer(Modifier.width(5.dp))
            Text(
                "${t(language, "version")} ${BuildConfig.VERSION_NAME} · ${t(language, "engine")} ${state.engineVersion}",
                color = Palette.Faint,
                fontSize = 10.sp,
                textAlign = TextAlign.Center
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
