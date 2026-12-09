package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val VoicePartyColorScheme = darkColorScheme(
    primary = AmberGold,
    onPrimary = ObsidianNight,
    primaryContainer = AmberGoldContainer,
    onPrimaryContainer = AmberGoldBright,
    secondary = ElectricLavender,
    onSecondary = MidnightPlum,
    secondaryContainer = LoungeCardElevated,
    onSecondaryContainer = SoftLavender,
    tertiary = EmeraldLive,
    onTertiary = ObsidianNight,
    tertiaryContainer = EmeraldLiveContainer,
    onTertiaryContainer = PureWhite,
    background = ObsidianNight,
    onBackground = PureWhite,
    surface = MidnightPlum,
    onSurface = PureWhite,
    surfaceVariant = LoungeCardSurface,
    onSurfaceVariant = MutedSlate,
    outline = LoungeBorder,
    outlineVariant = DeepIndigo,
    error = CoralDanger,
    onError = PureWhite,
    errorContainer = CoralDangerContainer,
    onErrorContainer = PureWhite
)

private val VoicePartyShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun VoicePartyTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = VoicePartyColorScheme,
        typography = VoicePartyTypography,
        shapes = VoicePartyShapes,
        content = content
    )
}
