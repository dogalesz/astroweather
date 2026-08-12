package com.astroweather.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.astroweather.R
import com.astroweather.data.model.AstroForecast
import com.astroweather.ui.theme.BackgroundCard
import com.astroweather.ui.theme.BodySmall
import com.astroweather.ui.theme.SectionLabel
import com.astroweather.ui.theme.StatNumber
import com.astroweather.ui.theme.TextMuted
import java.util.Locale

@Composable
fun StatRow(forecast: AstroForecast) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 16.dp)
    ) {
        Text(
            text = stringResource(R.string.conditions).uppercase(Locale.getDefault()),
            style = SectionLabel,
            modifier = Modifier.semantics { heading() }
        )
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatItem(
                label = stringResource(R.string.condition_cloud),
                value = stringResource(R.string.condition_percent, forecast.currentCloudPercent),
                detail = stringResource(cloudLabelResource(forecast.currentCloudPercent)),
                modifier = Modifier.weight(1f)
            )
            StatItem(
                label = stringResource(R.string.condition_seeing),
                value = stringResource(R.string.condition_seeing_value, forecast.seeingScore),
                detail = forecast.seeingLabel,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatItem(
                label = stringResource(R.string.condition_moon),
                value = stringResource(R.string.condition_percent, forecast.moonPercent),
                detail = forecast.moonPhaseText,
                modifier = Modifier.weight(1f)
            )
            StatItem(
                label = stringResource(R.string.condition_wind),
                value = stringResource(
                    R.string.condition_wind_value,
                    forecast.currentWindKmh.toInt()
                ),
                detail = stringResource(windLabelResource(forecast.currentWindKmh)),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun StatItem(
    label: String,
    value: String,
    detail: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .heightIn(min = 104.dp)
            .semantics(mergeDescendants = true) {},
        color = BackgroundCard,
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = label.uppercase(Locale.getDefault()),
                style = SectionLabel
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = value, style = StatNumber)
            if (detail.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = detail,
                    style = BodySmall.copy(color = TextMuted),
                    maxLines = 2
                )
            }
        }
    }
}

private fun cloudLabelResource(percent: Int) = when {
    percent < 20 -> R.string.cloud_clear
    percent <= 50 -> R.string.cloud_partly_cloudy
    else -> R.string.cloud_cloudy
}

private fun windLabelResource(kmh: Double) = when {
    kmh < 8 -> R.string.wind_calm
    kmh < 20 -> R.string.wind_moderate
    else -> R.string.wind_windy
}
