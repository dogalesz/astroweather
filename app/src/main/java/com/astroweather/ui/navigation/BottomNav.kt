package com.astroweather.ui.navigation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.astroweather.ui.theme.*

enum class AppTab { WEATHER, OBJECTS, TONIGHT }

@Composable
fun BottomNav(
    selectedTab: AppTab,
    onTabSelected: (AppTab) -> Unit
) {
    Column {
        // Top border
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(Divider)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .background(BackgroundPrimary),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NavItem(
                isSelected = selectedTab == AppTab.WEATHER,
                onClick = { onTabSelected(AppTab.WEATHER) },
                drawIcon = { color -> drawWeatherIcon(color) }
            )
            NavItem(
                isSelected = selectedTab == AppTab.OBJECTS,
                onClick = { onTabSelected(AppTab.OBJECTS) },
                drawIcon = { color -> drawObjectsIcon(color) }
            )
            NavItem(
                isSelected = selectedTab == AppTab.TONIGHT,
                onClick = { onTabSelected(AppTab.TONIGHT) },
                drawIcon = { color -> drawTonightIcon(color) }
            )
        }
    }
}

@Composable
private fun NavItem(
    isSelected: Boolean,
    onClick: () -> Unit,
    drawIcon: DrawScope.(Color) -> Unit
) {
    val color = if (isSelected) TextPrimary else Color(0xFF444444)
    Box(
        modifier = Modifier
            .size(56.dp)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(20.dp)) {
            drawIcon(color)
        }
    }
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
