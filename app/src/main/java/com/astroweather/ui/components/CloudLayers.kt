package com.astroweather.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.astroweather.R
import com.astroweather.data.model.AstroForecast
import com.astroweather.ui.theme.AccentAmber
import com.astroweather.ui.theme.AccentGreen
import com.astroweather.ui.theme.BackgroundCard
import com.astroweather.ui.theme.BarBackground
import com.astroweather.ui.theme.BodySmall
import com.astroweather.ui.theme.MonoData
import com.astroweather.ui.theme.SectionLabel
import com.astroweather.ui.theme.TextMuted
import java.util.Locale

@Composable
fun CloudLayers(forecast: AstroForecast) {
    var expanded by remember { mutableStateOf(false) }
    val title = stringResource(R.string.cloud_layers)
    val expandDescription = stringResource(
        if (expanded) R.string.action_collapse else R.string.action_expand,
        title
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .animateContentSize(),
        color = BackgroundCard,
        shape = RoundedCornerShape(14.dp)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clickable { expanded = !expanded }
                    .semantics { contentDescription = expandDescription }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = title.uppercase(Locale.getDefault()),
                        style = SectionLabel
                    )
                    Text(
                        text = stringResource(
                            R.string.cloud_layers_period,
                            forecast.astroDarkStart,
                            forecast.astroDarkEnd
                        ),
                        style = BodySmall.copy(color = TextMuted)
                    )
                }
                Text(
                    text = if (expanded) "−" else "+",
                    style = MonoData,
                    modifier = Modifier.padding(start = 16.dp)
                )
            }

            if (expanded) {
                Column(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 18.dp)
                ) {
                    CloudLayerRow(
                        label = stringResource(R.string.cloud_high),
                        percent = forecast.cloudHigh
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    CloudLayerRow(
                        label = stringResource(R.string.cloud_mid),
                        percent = forecast.cloudMid
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    CloudLayerRow(
                        label = stringResource(R.string.cloud_low),
                        percent = forecast.cloudLow
                    )
                }
            }
        }
    }
}

@Composable
private fun CloudLayerRow(label: String, percent: Int) {
    val fillColor = when {
        percent < 20 -> AccentGreen
        percent <= 50 -> AccentAmber
        else -> TextMuted
    }
    val description = stringResource(R.string.cloud_layer_value, label, percent)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = description
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = percent.coerceIn(0, 100).toFloat(),
                    range = 0f..100f
                )
            }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label.uppercase(Locale.getDefault()),
                style = SectionLabel
            )
            Text(text = "$percent%", style = MonoData)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .background(BarBackground, shape = RoundedCornerShape(99.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth((percent / 100f).coerceIn(0f, 1f))
                    .height(6.dp)
                    .background(fillColor, shape = RoundedCornerShape(99.dp))
            )
        }
    }
}
