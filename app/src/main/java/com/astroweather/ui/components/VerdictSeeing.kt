package com.astroweather.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import com.astroweather.data.model.AstroForecast
import com.astroweather.ui.theme.*

@Composable
fun VerdictSeeing(forecast: AstroForecast) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.Top
    ) {
        // Left: tonight's verdict
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "TONIGHT'S VERDICT",
                style = SectionLabel
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = forecast.tonightVerdict,
                style = Headline
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = forecast.tonightConditionText,
                style = BodySmall
            )
            Text(
                text = forecast.tonightRainText,
                style = BodySmall
            )
        }

        // Vertical divider
        Box(
            modifier = Modifier
                .width(0.5.dp)
                .height(100.dp)
                .background(Divider)
        )

        // Right: seeing index
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 20.dp)
        ) {
            Text(
                text = "SEEING INDEX",
                style = SectionLabel
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = "${forecast.seeingScore}",
                    style = Headline.copy(color = AccentAmber)
                )
                Text(
                    text = "/",
                    style = Headline.copy(fontSize = 16.sp, color = TextMuted)
                )
                Text(
                    text = "5",
                    style = Headline.copy(fontSize = 16.sp, color = TextMuted)
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = forecast.seeingLabel,
                style = BodySmall
            )
        }
    }
}
