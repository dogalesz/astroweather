package com.astroweather.ui.objects.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import com.astroweather.domain.AstronomyCalculator
import com.astroweather.ui.theme.*
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import androidx.compose.ui.res.stringResource
import com.astroweather.R

private val timeFmt = DateTimeFormatter.ofPattern("HH:mm")

@Composable
fun TonightWindow(
    info: AstronomyCalculator.CelestialInfo,
    astroDuskLocal: LocalDateTime,
    astroDawnLocal: LocalDateTime
) {
    if (info.isNeverRises) return

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Text(text = stringResource(R.string.objects_tonight_window_heading), style = SectionLabel)
        Spacer(modifier = Modifier.height(12.dp))

        val now = LocalDateTime.now()

        // Total window: from astro dusk to astro dawn
        val windowStart = astroDuskLocal
        val windowEnd = astroDawnLocal
        val totalMinutes = ChronoUnit.MINUTES.between(windowStart, windowEnd).toFloat().coerceAtLeast(1f)

        // Object visibility window within the astro dark period
        val objRise = info.riseTime?.toLocalDateTime()
        val objSet = info.setTime?.toLocalDateTime()

        val visStart = when {
            info.isCircumpolar -> windowStart
            objRise != null && objRise.isAfter(windowStart) -> objRise
            objRise != null -> windowStart
            info.isAboveHorizon -> windowStart
            else -> null
        }
        val visEnd = when {
            info.isCircumpolar -> windowEnd
            objSet != null && objSet.isBefore(windowEnd) -> objSet
            objSet != null -> windowEnd
            info.isAboveHorizon -> windowEnd
            else -> null
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
        ) {
            val barHeight = 20.dp.toPx()
            val barTop = (size.height - barHeight) / 2f

            // Full dark window bar
            drawRect(
                color = Color(0xFF1A1A3A),
                topLeft = Offset(0f, barTop),
                size = Size(size.width, barHeight)
            )

            // Object visibility overlap
            if (visStart != null && visEnd != null) {
                val startOffset = ChronoUnit.MINUTES.between(windowStart, visStart).toFloat() / totalMinutes
                val endOffset = ChronoUnit.MINUTES.between(windowStart, visEnd).toFloat() / totalMinutes
                val x1 = (startOffset.coerceIn(0f, 1f) * size.width)
                val x2 = (endOffset.coerceIn(0f, 1f) * size.width)
                drawRect(
                    color = AccentGreen.copy(alpha = 0.4f),
                    topLeft = Offset(x1, barTop),
                    size = Size((x2 - x1).coerceAtLeast(2f), barHeight)
                )
            }

            // Current time marker
            if (now.isAfter(windowStart) && now.isBefore(windowEnd)) {
                val nowOffset = ChronoUnit.MINUTES.between(windowStart, now).toFloat() / totalMinutes
                val nowX = nowOffset.coerceIn(0f, 1f) * size.width
                drawLine(
                    color = AccentAmber,
                    start = Offset(nowX, barTop - 4.dp.toPx()),
                    end = Offset(nowX, barTop + barHeight + 4.dp.toPx()),
                    strokeWidth = 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f))
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Labels
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = windowStart.format(timeFmt),
                style = MonoData.copy(fontSize = 10.sp, color = TextMuted)
            )
            if (visStart != null && visEnd != null) {
                val durationMin = ChronoUnit.MINUTES.between(visStart, visEnd)
                val hrs = durationMin / 60
                val mins = durationMin % 60
                Text(
                    text = if (hrs > 0) "${hrs}h ${mins}m visible" else "${mins}m visible",
                    style = MonoData.copy(fontSize = 10.sp, color = AccentGreen)
                )
            } else {
                Text(
                    text = stringResource(R.string.objects_not_visible),
                    style = MonoData.copy(fontSize = 10.sp, color = AccentRed)
                )
            }
            Text(
                text = windowEnd.format(timeFmt),
                style = MonoData.copy(fontSize = 10.sp, color = TextMuted)
            )
        }
    }
}
