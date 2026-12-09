package com.voicetabata.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BackgroundDark = Color(0xFF0D1117)
val SurfaceDark = Color(0xFF161B22)
val SurfaceElevated = Color(0xFF21262D)
val BorderSubtle = Color(0xFF30363D)
val TextPrimary = Color(0xFFF0F6FC)
val TextSecondary = Color(0xFF8B949E)

val PhaseWork = Color(0xFF22C55E)
val PhaseRest = Color(0xFF38BDF8)
val PhasePrep = Color(0xFFF59E0B)
val PhaseComplete = Color(0xFFA855F7)
val DangerRed = Color(0xFFEF4444)

private val VoiceTabataColorScheme = darkColorScheme(
    primary = PhaseWork,
    onPrimary = Color(0xFF04140A),
    primaryContainer = Color(0xFF123522),
    onPrimaryContainer = Color(0xFFA7F3D0),
    secondary = PhaseRest,
    onSecondary = Color(0xFF041624),
    secondaryContainer = Color(0xFF0F293D),
    onSecondaryContainer = Color(0xFFBAE6FD),
    tertiary = PhasePrep,
    onTertiary = Color(0xFF1E1302),
    background = BackgroundDark,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = BorderSubtle,
    error = DangerRed,
    onError = Color.White,
)

@Composable
fun VoiceTabataTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = VoiceTabataColorScheme,
        typography = Typography,
        content = content,
    )
}
