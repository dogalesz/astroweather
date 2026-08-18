package com.astroweather.ui.pointer.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.astroweather.ui.theme.AccentAmber
import com.astroweather.ui.theme.AccentGreen
import com.astroweather.ui.theme.AccentRed
import com.astroweather.ui.theme.Divider
import kotlin.math.atan2
import androidx.compose.ui.res.stringResource
import com.astroweather.R

@Composable
fun PointerArrow(
    azError: Double,
    altError: Double,
    totalError: Double,
    modifier: Modifier = Modifier
) {
    val guideLabel = stringResource(R.string.pointer_arrow_a11y)
    val arrowColor = when {
        totalError < 0.5 -> AccentGreen
        totalError < 5.0 -> AccentAmber
        else -> Color(0xFFCCCCCC)
    }

    val lockRingColor = when {
        totalError < 0.5 -> AccentGreen
        totalError < 2.0 -> AccentAmber
        else -> Divider
    }

    val angleDeg = Math.toDegrees(atan2(azError, altError)).toFloat()

    val spokenDirection = when {
        totalError < 2.0 -> "Target acquired"
        kotlin.math.abs(azError) > kotlin.math.abs(altError) && azError > 0 -> "Move right"
        kotlin.math.abs(azError) > kotlin.math.abs(altError) -> "Move left"
        altError > 0 -> "Move up"
        else -> "Move down"
    }

    Canvas(
        modifier = modifier
            .size(280.dp)
            .semantics {
                contentDescription = guideLabel
                stateDescription = "$spokenDirection, ${totalError.toInt()} degrees away"
            }
    ) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension / 2f - 20f

        // Outer ring
        drawCircle(
            color = Divider,
            radius = radius,
            center = center,
            style = Stroke(width = 1f)
        )

        // Lock ring (inner, glows when close)
        drawCircle(
            color = lockRingColor,
            radius = radius * 0.15f,
            center = center,
            style = Stroke(width = if (totalError < 0.5) 3f else 1.5f)
        )

        // Crosshair
        val crossLen = radius * 0.08f
        drawLine(
            color = Divider,
            start = Offset(center.x - crossLen, center.y),
            end = Offset(center.x + crossLen, center.y),
            strokeWidth = 1f
        )
        drawLine(
            color = Divider,
            start = Offset(center.x, center.y - crossLen),
            end = Offset(center.x, center.y + crossLen),
            strokeWidth = 1f
        )

        // Arrow pointing toward target
        if (totalError > 0.5) {
            rotate(angleDeg, pivot = center) {
                drawArrow(center, radius, arrowColor)
            }
        } else {
            // Locked on - draw dot
            drawCircle(
                color = AccentGreen,
                radius = 6f,
                center = center
            )
        }

        // Cardinal markers
        drawCardinals(center, radius)
    }
}

private fun DrawScope.drawArrow(center: Offset, radius: Float, color: Color) {
    val arrowLength = radius * 0.65f
    val arrowWidth = radius * 0.08f
    val tipY = center.y - arrowLength

    val path = Path().apply {
        moveTo(center.x, tipY)
        lineTo(center.x - arrowWidth, center.y - arrowLength * 0.35f)
        lineTo(center.x, center.y - arrowLength * 0.45f)
        lineTo(center.x + arrowWidth, center.y - arrowLength * 0.35f)
        close()
    }

    drawPath(path, color)

    // Arrow shaft
    drawLine(
        color = color,
        start = Offset(center.x, center.y - arrowLength * 0.45f),
        end = Offset(center.x, center.y + arrowLength * 0.1f),
        strokeWidth = 2f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawCardinals(center: Offset, radius: Float) {
    val tickLen = 8f
    val r = radius + 4f

    // N
    drawLine(
        color = AccentRed,
        start = Offset(center.x, center.y - r),
        end = Offset(center.x, center.y - r - tickLen),
        strokeWidth = 2f,
        cap = StrokeCap.Round
    )
    // E
    drawLine(
        color = Color(0xFF444444),
        start = Offset(center.x + r, center.y),
        end = Offset(center.x + r + tickLen, center.y),
        strokeWidth = 1.5f,
        cap = StrokeCap.Round
    )
    // S
    drawLine(
        color = Color(0xFF444444),
        start = Offset(center.x, center.y + r),
        end = Offset(center.x, center.y + r + tickLen),
        strokeWidth = 1.5f,
        cap = StrokeCap.Round
    )
    // W
    drawLine(
        color = Color(0xFF444444),
        start = Offset(center.x - r, center.y),
        end = Offset(center.x - r - tickLen, center.y),
        strokeWidth = 1.5f,
        cap = StrokeCap.Round
    )
}
