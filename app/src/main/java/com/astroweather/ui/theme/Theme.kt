package com.astroweather.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.draw.drawWithCache

private val DarkColorScheme = darkColorScheme(
    primary = AccentAmber,
    secondary = AccentGreen,
    background = BackgroundPrimary,
    surface = BackgroundSurface,
    surfaceVariant = BackgroundCard,
    onPrimary = TextPrimary,
    onSecondary = TextPrimary,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    onSurfaceVariant = TextSecondary,
    outline = Divider
)

private val FieldColorScheme = darkColorScheme(
    primary = Color(0xFFFF4A3D),
    secondary = Color(0xFFCF3A32),
    background = Color.Black,
    surface = Color(0xFF090000),
    surfaceVariant = Color(0xFF140000),
    onPrimary = Color.Black,
    onSecondary = Color.Black,
    onBackground = Color(0xFFFF6257),
    onSurface = Color(0xFFFF6257),
    onSurfaceVariant = Color(0xFFDB4A42),
    outline = Color(0xFF5C1713)
)

private val AstroTypography = Typography(
    bodyLarge = BodySmall,
    bodyMedium = BodySmall,
    labelLarge = ButtonLabel,
    titleLarge = TitleLarge
)

@Composable
fun AstroWeatherTheme(
    fieldModeEnabled: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (fieldModeEnabled) FieldColorScheme else DarkColorScheme,
        typography = AstroTypography,
        content = content
    )
}

/**
 * Converts the whole interface to luminance-only red, including the app's existing
 * custom-drawn icons and legacy colors. This keeps field mode consistent without
 * replacing the visual language users already know.
 */
fun Modifier.fieldModeFilter(enabled: Boolean): Modifier {
    if (!enabled) return this
    return drawWithCache {
        val matrix = ColorMatrix(
            floatArrayOf(
                0.32f, 0.52f, 0.16f, 0f, 0f,
                0f, 0f, 0f, 0f, 0f,
                0f, 0f, 0f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        val paint = Paint().apply {
            colorFilter = ColorFilter.colorMatrix(matrix)
        }
        onDrawWithContent {
            drawContext.canvas.saveLayer(
                Rect(0f, 0f, size.width, size.height),
                paint
            )
            drawContent()
            drawContext.canvas.restore()
        }
    }
}
