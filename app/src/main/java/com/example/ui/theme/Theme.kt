package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val FloraDarkColorScheme = darkColorScheme(
    primary = Mint300,
    onPrimary = Forest900,
    primaryContainer = Forest800,
    onPrimaryContainer = Mint100,
    secondary = LimeAccent,
    onSecondary = Forest900,
    secondaryContainer = Forest700,
    onSecondaryContainer = LimeContainer,
    tertiary = AmberWarn,
    onTertiary = Color.White,
    tertiaryContainer = AmberOnContainer,
    onTertiaryContainer = AmberContainer,
    background = DarkBg,
    onBackground = DarkText,
    surface = DarkSurface,
    onSurface = DarkText,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkMutedText,
    outline = Forest700,
    error = CoralOverdue,
    onError = Color.White,
    errorContainer = CoralOnContainer,
    onErrorContainer = CoralContainer
)

private val FloraLightColorScheme = lightColorScheme(
    primary = Forest800,
    onPrimary = Color.White,
    primaryContainer = Mint100,
    onPrimaryContainer = Forest900,
    secondary = Forest700,
    onSecondary = Color.White,
    secondaryContainer = LimeContainer,
    onSecondaryContainer = LimeDeep,
    tertiary = AmberWarn,
    onTertiary = Color.White,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = AmberOnContainer,
    background = MineralBg,
    onBackground = CharcoalText,
    surface = MineralSurface,
    onSurface = CharcoalText,
    surfaceVariant = MineralSurfaceVariant,
    onSurfaceVariant = SlateMuted,
    outline = MineralOutline,
    error = CoralOverdue,
    onError = Color.White,
    errorContainer = CoralContainer,
    onErrorContainer = CoralOnContainer
)

val FloraShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun FloraCekTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> FloraDarkColorScheme
        else -> FloraLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = FloraTypography,
        shapes = FloraShapes,
        content = content
    )
}
