package com.astroweather.ui.tonight.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import com.astroweather.data.model.ConditionsSnapshot
import com.astroweather.ui.theme.*
import java.time.Duration
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import androidx.compose.ui.res.stringResource
import com.astroweather.R

@Composable
fun ConditionsFooter(
    conditions: ConditionsSnapshot,
    lastUpdated: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        // Divider
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(Divider)
        )

        // Stats row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            StatColumn("seeing", "${conditions.seeingIndex}/5")
            StatColumn("cloud", "${conditions.cloudPct}%")
            StatColumn("moon", "${conditions.moonPct}%")
            StatColumn("dark", computeDarkHours(conditions.astroStart, conditions.astroEnd))
        }

        // Divider
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(Divider)
        )

        // Footer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.plan_sources),
                style = MonoData.copy(fontSize = 10.sp, color = TextVeryMuted)
            )
            Text(
                text = stringResource(R.string.plan_updated, lastUpdated),
                style = MonoData.copy(fontSize = 10.sp, color = TextVeryMuted)
            )
        }
    }
}

@Composable
private fun StatColumn(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MonoData.copy(fontSize = 13.sp, color = TextPrimary)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = SectionLabel.copy(fontSize = 9.sp)
        )
    }
}

private fun computeDarkHours(start: String, end: String): String {
    return try {
        val fmt = DateTimeFormatter.ofPattern("HH:mm")
        val s = LocalTime.parse(start, fmt)
        val e = LocalTime.parse(end, fmt)
        var mins = Duration.between(s, e).toMinutes()
        if (mins < 0) mins += 24 * 60
        val hours = mins / 60.0
        String.format(java.util.Locale.getDefault(), "%.1f h", hours)
    } catch (_: Exception) {
        "—"
    }
}
