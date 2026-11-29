package com.edpcmhash.warpcord.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.edpcmhash.warpcord.log.LogKind
import com.edpcmhash.warpcord.log.LogLine
import com.edpcmhash.warpcord.warp.Phase
import com.edpcmhash.warpcord.warp.WarpState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders the real screen on the JVM (Robolectric native graphics) and writes a
 * PNG per state into app/build/screenshots/, so layout and colours can be
 * checked without a phone.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class UiScreenshotTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun logs(): List<LogLine> = listOf(
        LogLine("19:10:02", LogKind.HEADER, "WarpCord 6.2.0"),
        LogLine("19:10:02", LogKind.OK, "kayıtlı cihaz: 172.16.0.2"),
        LogLine("19:10:03", LogKind.INFO, "motor: 0.0.20230706"),
        LogLine("19:10:04", LogKind.STEP, "WARP cihazı kaydediliyor…"),
        LogLine("19:10:05", LogKind.OK, "tünel açıldı (412 ms)"),
        LogLine("19:10:06", LogKind.WARN, "Discord API erişilemedi: timeout"),
        LogLine("19:10:07", LogKind.ERROR, "kayıt başarısız: HTTP 429")
    )

    private fun shoot(name: String, state: WarpState, language: String = Strings.TR) {
        compose.activity.setContent {
            WarpCordTheme {
                MainScreen(
                    state = state,
                    logs = logs(),
                    language = language,
                    animate = false,
                    onToggle = {},
                    onRepair = {},
                    onCheckUpdate = {},
                    onDiagnostics = {},
                    onScopeChange = { _, _, _ -> },
                    onModeChange = {},
                    onClearLogs = {},
                    onCopyLogs = {},
                    onOpenUrl = {}
                )
            }
        }
        compose.waitForIdle()
        compose.activity.runOnUiThread {
            val decor = compose.activity.window.decorView
            val metrics = compose.activity.resources.displayMetrics
            val width = metrics.widthPixels
            val height = metrics.heightPixels
            decor.measure(
                View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)
            )
            decor.layout(0, 0, width, height)
            compose.activity.window.decorView.draw(Canvas())
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            decor.draw(canvas)
            val directory = File("build/screenshots").apply { mkdirs() }
            File(directory, "$name.png").outputStream().use { stream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            }
        }
    }

    @Test
    fun idleScreen() {
        shoot(
            "idle",
            WarpState(
                phase = Phase.IDLE,
                discordInstalled = true,
                browsersInstalled = 3,
                scopeSummary = "Discord, 3 tarayıcı",
                hasAccount = true,
                engineVersion = "libbox 1.14.6"
            )
        )
    }

    @Test
    fun connectedScreen() {
        shoot(
            "connected",
            WarpState(
                phase = Phase.CONNECTED,
                endpoint = "162.159.192.9:2408",
                latencyMs = 74,
                rx = 12_400_000,
                tx = 1_300_000,
                connectedAt = System.currentTimeMillis() - 125_000,
                discordInstalled = true,
                browsersInstalled = 3,
                scopeSummary = "Discord, 3 tarayıcı",
                hasAccount = true,
                engineVersion = "libbox 1.14.6"
            )
        )
    }

    @Test
    fun englishScreen() {
        shoot(
            "en",
            WarpState(
                phase = Phase.CONNECTED,
                endpoint = "162.159.192.9:2408",
                latencyMs = 81,
                rx = 2_400_000,
                tx = 640_000,
                connectedAt = System.currentTimeMillis() - 65_000,
                discordInstalled = true,
                browsersInstalled = 2,
                scopeSummary = "Discord, 2 browsers",
                provider = "AS9121 · Turk Telekom",
                hasAccount = true,
                engineVersion = "libbox 1.14.6"
            ),
            language = Strings.EN
        )
    }
    @Test
    fun problemAndMissingDiscord() {
        shoot(
            "problem",
            WarpState(
                phase = Phase.ERROR,
                error = "Tünel açılamadı",
                discordInstalled = false,
                includeDiscord = true,
                includeBrowsers = true,
                browsersInstalled = 2,
                scopeSummary = "2 tarayıcı",
                hasAccount = true,
                engineVersion = "libbox 1.14.6"
            )
        )
    }
}
