package com.astroweather.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.astroweather.R
import com.astroweather.ui.theme.BackgroundSurface
import com.astroweather.ui.theme.BodySmall
import com.astroweather.ui.theme.LabelUppercase
import com.astroweather.ui.theme.TextMuted

@Composable
fun Footer(
    lastUpdated: String,
    confidence: String,
    confidenceScore: Int? = null,
    confidenceSummary: String? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(BackgroundSurface)
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.forecast_updated, lastUpdated.ifBlank { "—" }),
                style = BodySmall
            )
            Text(
                text = if (confidenceScore != null) {
                    stringResource(
                        R.string.forecast_confidence_score,
                        confidence,
                        confidenceScore
                    )
                } else {
                    stringResource(R.string.forecast_confidence, confidence)
                },
                style = BodySmall,
                color = TextMuted
            )
        }
        if (!confidenceSummary.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = confidenceSummary,
                style = BodySmall,
                color = TextMuted
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.forecast_sources),
            style = LabelUppercase,
            color = TextMuted
        )
    }
}
