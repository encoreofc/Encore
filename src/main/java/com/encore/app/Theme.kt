package com.encore.app

import android.app.Activity
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

class Palette(
    val dark: Boolean,
    val bg: Color,
    val ink: Color,
    val onInk: Color,
    val muted: Color,
    val line: Color,
    val soft: Color,
    val mine: Color,
    val onMine: Color,
    val theirs: Color,
    val border: Color = line,
    val replyCard: Color = soft
)

// colours from the design (Figma "Colors" page). Names follow the design tokens:
// white-snow = app background, white = bars/items, white-smoke = input/section background,
// grey-whisper = borders, grey = secondary text.
private val LightPalette = Palette(
    dark = false,
    bg = Color(0xFFFCFCFC),
    ink = Color(0xFF000000),
    onInk = Color(0xFFFFFFFF),
    muted = Color(0xFF7A7A7A),
    line = Color(0xFFECEBEB),
    soft = Color(0xFFFFFFFF),
    mine = Color(0xFFECEBEB),
    onMine = Color(0xFF000000),
    theirs = Color(0xFFFFFFFF),
    border = Color(0xFFECEBEB),
    replyCard = Color(0xFFF2F2F2)
)

private val DarkPalette = Palette(
    dark = true,
    bg = Color(0xFF070A0D),
    ink = Color(0xFFFFFFFF),
    onInk = Color(0xFF000000),
    muted = Color(0xFF7A7A7A),
    line = Color(0xFF1C1E22),
    soft = Color(0xFF101418),
    mine = Color(0xFF1C1E22),
    onMine = Color(0xFFFFFFFF),
    theirs = Color(0xFF101418),
    border = Color(0xFF1C1E22),
    replyCard = Color(0xFF13151B)
)

val LocalPalette = staticCompositionLocalOf { LightPalette }

object Ui {
    val bg: Color
        @Composable @ReadOnlyComposable get() = LocalPalette.current.bg
    val ink: Color
        @Composable @ReadOnlyComposable get() = LocalPalette.current.ink
    val onInk: Color
        @Composable @ReadOnlyComposable get() = LocalPalette.current.onInk
    val muted: Color
        @Composable @ReadOnlyComposable get() = LocalPalette.current.muted
    val line: Color
        @Composable @ReadOnlyComposable get() = LocalPalette.current.line
    val soft: Color
        @Composable @ReadOnlyComposable get() = LocalPalette.current.soft
    val mine: Color
        @Composable @ReadOnlyComposable get() = LocalPalette.current.mine
    val onMine: Color
        @Composable @ReadOnlyComposable get() = LocalPalette.current.onMine
    val theirs: Color
        @Composable @ReadOnlyComposable get() = LocalPalette.current.theirs
}

object ThemeStore {
    var mode by mutableStateOf("system")
    private var loaded = false

    fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        mode = ctx.getSharedPreferences("encore_ui", Context.MODE_PRIVATE)
            .getString("theme", "system") ?: "system"
    }

    fun set(ctx: Context, value: String) {
        mode = value
        ctx.getSharedPreferences("encore_ui", Context.MODE_PRIVATE)
            .edit().putString("theme", value).apply()
    }
}

@Composable
fun EncoreTheme(content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    ThemeStore.load(ctx)
    val dark = when (ThemeStore.mode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val p = if (dark) DarkPalette else LightPalette
    // primary = the design's button colours: blue with white text (light), white with blue text (dark)
    val scheme = if (dark) {
        darkColorScheme(
            primary = Color(0xFFFFFFFF), onPrimary = Color(0xFF005FFF),
            background = p.bg, onBackground = p.ink,
            surface = p.bg, onSurface = p.ink,
            surfaceVariant = p.soft, onSurfaceVariant = p.muted,
            surfaceContainer = p.soft, surfaceContainerHigh = p.soft, surfaceContainerLow = p.bg,
            outline = p.border, error = Color(0xFFFF3742)
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF005FFF), onPrimary = Color(0xFFFFFFFF),
            background = p.bg, onBackground = p.ink,
            surface = p.bg, onSurface = p.ink,
            surfaceVariant = p.soft, onSurfaceVariant = p.muted,
            surfaceContainer = p.soft, surfaceContainerHigh = p.soft, surfaceContainerLow = p.bg,
            outline = p.border, error = Color(0xFFFF3742)
        )
    }

    val view = LocalView.current
    SideEffect {
        val window = (view.context as Activity).window
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = !dark
        controller.isAppearanceLightNavigationBars = !dark
    }

    // text sizes in the design are fixed, so the phone's font size setting does not scale them
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalPalette provides p,
        LocalDensity provides Density(density.density, fontScale = 1f)
    ) {
        MaterialTheme(colorScheme = scheme, typography = appTypography(), content = content)
    }
}

fun ComponentActivity.edgeToEdgeLight() {
    enableEdgeToEdge(
        statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        navigationBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
    )
}
