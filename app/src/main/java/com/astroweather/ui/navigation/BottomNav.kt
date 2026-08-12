package com.astroweather.ui.navigation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.astroweather.R
import com.astroweather.ui.theme.*

enum class AppTab { WEATHER, OBJECTS, TONIGHT }

@Composable
fun BottomNav(
    selectedTab: AppTab,
    onTabSelected: (AppTab) -> Unit
) {
    NavigationBar(
        containerColor = BackgroundSurface,
        contentColor = TextPrimary,
        tonalElevation = 0.dp
    ) {
        NavItem(
            label = stringResource(R.string.nav_weather),
            isSelected = selectedTab == AppTab.WEATHER,
            onClick = { onTabSelected(AppTab.WEATHER) },
            drawIcon = { color -> drawWeatherIcon(color) }
        )
        NavItem(
            label = stringResource(R.string.nav_objects),
            isSelected = selectedTab == AppTab.OBJECTS,
            onClick = { onTabSelected(AppTab.OBJECTS) },
            drawIcon = { color -> drawObjectsIcon(color) }
        )
        NavItem(
            label = stringResource(R.string.nav_tonight),
            isSelected = selectedTab == AppTab.TONIGHT,
            onClick = { onTabSelected(AppTab.TONIGHT) },
            drawIcon = { color -> drawTonightIcon(color) }
        )
    }
}

@Composable
private fun RowScope.NavItem(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    drawIcon: DrawScope.(Color) -> Unit
) {
    val color = if (isSelected) TextPrimary else TextMuted
    NavigationBarItem(
        selected = isSelected,
        onClick = onClick,
        icon = {
            Canvas(modifier = Modifier.size(20.dp)) {
                drawIcon(color)
            }
        },
        label = {
            Text(text = label)
        },
        alwaysShowLabel = true,
        colors = NavigationBarItemDefaults.colors(
            selectedIconColor = TextPrimary,
            selectedTextColor = TextPrimary,
            indicatorColor = BackgroundCard,
            unselectedIconColor = TextMuted,
            unselectedTextColor = TextMuted
        )
    )
}

// Three horizontal lines, stacked, 16dp wide, 2dp gaps
private fun DrawScope.drawWeatherIcon(color: Color) {
    val strokeWidth = 1.5.dp.toPx()
    val lineWidth = 16.dp.toPx()
    val gap = 2.dp.toPx()
    val cx = size.width / 2
    val cy = size.height / 2
    val startX = cx - lineWidth / 2
    val endX = cx + lineWidth / 2

    // Middle line at center, top and bottom offset by (strokeWidth + gap)
    val offset = strokeWidth + gap
    drawLine(color, Offset(startX, cy - offset), Offset(endX, cy - offset), strokeWidth, StrokeCap.Round)
    drawLine(color, Offset(startX, cy), Offset(endX, cy), strokeWidth, StrokeCap.Round)
    drawLine(color, Offset(startX, cy + offset), Offset(endX, cy + offset), strokeWidth, StrokeCap.Round)
}

// Circle (2dp stroke) with centered dot (3dp filled)
private fun DrawScope.drawObjectsIcon(color: Color) {
    val cx = size.width / 2
    val cy = size.height / 2
    val radius = 8.dp.toPx()
    val strokeWidth = 2.dp.toPx()
    val dotRadius = 1.5.dp.toPx()

    drawCircle(color, radius, Offset(cx, cy), style = Stroke(width = strokeWidth))
    drawCircle(color, dotRadius, Offset(cx, cy))
}

// Four-pointed star / sparkle
private fun DrawScope.drawTonightIcon(color: Color) {
    val cx = size.width / 2
    val cy = size.height / 2
    val strokeWidth = 1.5.dp.toPx()
    val armLength = 8.dp.toPx()
    val diamondTip = 2.dp.toPx()

    // Vertical line
    drawLine(color, Offset(cx, cy - armLength), Offset(cx, cy + armLength), strokeWidth, StrokeCap.Round)
    // Horizontal line
    drawLine(color, Offset(cx - armLength, cy), Offset(cx + armLength, cy), strokeWidth, StrokeCap.Round)

    // Diamond tips — small cross strokes at each end
    // Top
    drawLine(color, Offset(cx - diamondTip, cy - armLength + diamondTip), Offset(cx, cy - armLength), strokeWidth, StrokeCap.Round)
    drawLine(color, Offset(cx + diamondTip, cy - armLength + diamondTip), Offset(cx, cy - armLength), strokeWidth, StrokeCap.Round)
    // Bottom
    drawLine(color, Offset(cx - diamondTip, cy + armLength - diamondTip), Offset(cx, cy + armLength), strokeWidth, StrokeCap.Round)
    drawLine(color, Offset(cx + diamondTip, cy + armLength - diamondTip), Offset(cx, cy + armLength), strokeWidth, StrokeCap.Round)
    // Left
    drawLine(color, Offset(cx - armLength + diamondTip, cy - diamondTip), Offset(cx - armLength, cy), strokeWidth, StrokeCap.Round)
    drawLine(color, Offset(cx - armLength + diamondTip, cy + diamondTip), Offset(cx - armLength, cy), strokeWidth, StrokeCap.Round)
    // Right
    drawLine(color, Offset(cx + armLength - diamondTip, cy - diamondTip), Offset(cx + armLength, cy), strokeWidth, StrokeCap.Round)
    drawLine(color, Offset(cx + armLength - diamondTip, cy + diamondTip), Offset(cx + armLength, cy), strokeWidth, StrokeCap.Round)
}
