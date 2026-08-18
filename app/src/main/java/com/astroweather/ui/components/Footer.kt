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
import androidx.compose.ui.unit.sp
import com.astroweather.R
import com.astroweather.data.model.ForecastConfidence
import com.astroweather.ui.format.labelRes
import com.astroweather.ui.format.rememberClockFormatter
import com.astroweather.ui.theme.BackgroundSurface
import com.astroweather.ui.theme.BodySmall
import com.astroweather.ui.theme.LabelUppercase
import com.astroweather.ui.theme.TextMuted
import java.time.LocalDateTime

/**
 * Where the numbers came from, and how much to trust them.
 *
 * Astronomers are quick to distrust a forecast that has been wrong once, and
 * rightly so. Stating the source, the update time and an honest confidence — one
 * that admits it measures coverage rather than agreement between models — is
 * worth more than a confident number that turns out to be wrong.
 */
@Composable
fun Footer(
    updatedAt: LocalDateTime?,
    confidence: ForecastConfidence,
    modifier: Modifier = Modifier
) {
    val formatClock = rememberClockFormatter()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(BackgroundSurface)
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Text(
                text = if (updatedAt != null) {
                    stringResource(R.string.footer_updated, formatClock(updatedAt))
                } else {
                    stringResource(R.string.footer_updated_never)
                },
                style = BodySmall
            )
            Text(
                text = if (confidence.isAvailable) {
                    stringResource(
                        R.string.footer_confidence_score,
                        stringResource(confidence.level.labelRes),
                        confidence.score
                    )
                } else {
                    stringResource(
                        R.string.footer_confidence,
                        stringResource(confidence.level.labelRes)
                    )
                },
                style = BodySmall,
                color = TextMuted
            )
        }

        if (confidence.isAvailable) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(specialistSourceRes(confidence)),
                style = BodySmall.copy(fontSize = 12.sp, color = TextMuted)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.confidence_single_model),
                style = BodySmall.copy(fontSize = 12.sp, color = TextMuted)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.footer_sources),
            style = LabelUppercase
        )
    }
}

private fun specialistSourceRes(confidence: ForecastConfidence): Int = when {
    confidence.hasSeeingSource && confidence.hasAstronomySource ->
        R.string.confidence_specialist_both
    confidence.hasSeeingSource -> R.string.confidence_specialist_seeing
    confidence.hasAstronomySource -> R.string.confidence_specialist_astronomy
    else -> R.string.confidence_specialist_none
}
