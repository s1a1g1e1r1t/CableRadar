package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class CableRadarColors(
    val signalSafe: Color,
    val signalWeak: Color,
    val signalMedium: Color,
    val signalDanger: Color,
    val gridLine: Color,
    val radarBackground: Color,
    val channelX: Color,
    val channelY: Color,
    val channelZ: Color,
    val channelAc: Color
)

private val DarkRadarColors = CableRadarColors(
    signalSafe = SafeEmerald,
    signalWeak = ElectricCyan,
    signalMedium = LiveAmber,
    signalDanger = AlertCrimson,
    gridLine = RadarGridDark,
    radarBackground = Color(0xFF070B10),
    channelX = ChannelXColor,
    channelY = ChannelYColor,
    channelZ = ChannelZColor,
    channelAc = ChannelAcColor
)

private val LightRadarColors = CableRadarColors(
    signalSafe = EmeraldLight,
    signalWeak = CobaltCyan,
    signalMedium = CopperAmber,
    signalDanger = CrimsonLight,
    gridLine = RadarGridLight,
    radarBackground = Color(0xFFE9EFF6),
    channelX = Color(0xFF0284C7),
    channelY = Color(0xFF7C3AED),
    channelZ = Color(0xFF059669),
    channelAc = Color(0xFFD97706)
)

val LocalCableRadarColors = staticCompositionLocalOf { DarkRadarColors }

private val DarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = Color(0xFF00242A),
    primaryContainer = DeepCyanContainer,
    onPrimaryContainer = LightCyanTint,
    secondary = LiveAmber,
    onSecondary = Color(0xFF281A00),
    secondaryContainer = DeepAmberContainer,
    onSecondaryContainer = LightAmberTint,
    tertiary = SafeEmerald,
    onTertiary = Color(0xFF002914),
    error = AlertCrimson,
    onError = Color.White,
    errorContainer = DeepCrimsonContainer,
    onErrorContainer = Color(0xFFFFDADE),
    background = VoidObsidian,
    onBackground = TextPrimaryDark,
    surface = DeepInstrument,
    onSurface = TextPrimaryDark,
    surfaceVariant = ElevatedPanel,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainer = ElevatedPanel,
    surfaceContainerHigh = HighPanel,
    outline = OutlineDark
)

private val LightColorScheme = lightColorScheme(
    primary = CobaltCyan,
    onPrimary = Color.White,
    primaryContainer = LightCyanContainer,
    onPrimaryContainer = DeepCyanText,
    secondary = CopperAmber,
    onSecondary = Color.White,
    secondaryContainer = LightAmberContainer,
    onSecondaryContainer = DeepAmberText,
    tertiary = EmeraldLight,
    onTertiary = Color.White,
    error = CrimsonLight,
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
    background = DaylightSlate,
    onBackground = TextPrimaryLight,
    surface = CrispSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = SoftInstrumentLight,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainer = SoftInstrumentLight,
    surfaceContainerHigh = HighPanelLight,
    outline = OutlineLight
)

@Composable
fun CableRadarTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val radarColors = if (darkTheme) DarkRadarColors else LightRadarColors

    CompositionLocalProvider(LocalCableRadarColors provides radarColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
