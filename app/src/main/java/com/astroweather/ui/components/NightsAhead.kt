package com.astroweather.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astroweather.R
import com.astroweather.data.model.AstroForecast
import com.astroweather.data.model.DayOutlook
import com.astroweather.data.model.NightQuality
import com.astroweather.ui.format.formatWeekday
import com.astroweather.ui.format.labelRes
import com.astroweather.ui.theme.BackgroundCard
import com.astroweather.ui.theme.BarBackground
import com.astroweather.ui.theme.BodySmall
import com.astroweather.ui.theme.DividerSubtle
import com.astroweather.ui.theme.MonoData
import com.astroweather.ui.theme.SectionLabel
import com.astroweather.ui.theme.TextMuted
import com.astroweather.ui.theme.TextPrimary
import com.astroweather.ui.theme.VerdictBad
import com.astroweather.ui.theme.VerdictFair
import com.astroweather.ui.theme.VerdictGood
import com.astroweather.ui.theme.cloudFillColor

/**
 * The nights ahead, for deciding which one to take off work for.
 *
 * Each night carries cloud *and* Moon illumination, because those two together
 * decide a deep-sky night — a perfectly clear night under a full Moon is not the
 * one to plan a galaxy hunt around. A leading line names the best night outright
 * so the common question is answered without reading the table.
 */
@Composable
fun NightsAhead(
    forecast: AstroForecast,
    modifier: Modifier = Modifier
) {
    val nights = forecast.fiveDayOutlook
    if (nights.isEmpty()) return
    val context = LocalContext.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            text = stringResource(R.string.outlook_heading),
            style = SectionLabel,
            modifier = Modifier.semantics { heading() }
        )
        Spacer(modifier = Modifier.height(8.dp))

        val best = nights
            .filter { it.quality != NightQuality.POOR }
            .minByOrNull { it.cloudPercent + it.moonIlluminationPercent / 3 }
        Text(
            text = if (best != null) {
                stringResource(
                    R.string.outlook_best_night,
                    formatWeekday(context, best.date),
                    best.cloudPercent,
                    best.moonIlluminationPercent
                )
            } else {
                stringResource(R.string.outlook_none_good)
            },
            style = BodySmall,
            color = TextPrimary
        )

        Spacer(modifier = Modifier.height(12.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = BackgroundCard,
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                nights.forEachIndexed { index, night ->
                    NightRow(
                        night = night,
                        label = formatWeekday(context, night.date)
                    )
                    if (index < nights.lastIndex) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .height(1.dp)
                                .background(DividerSubtle)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NightRow(night: DayOutlook, label: String) {
    val qualityText = stringResource(night.quality.labelRes)
    val description = stringResource(
        R.string.outlook_night_a11y,
        label,
        qualityText,
        night.cloudPercent,
        night.moonIlluminationPercent
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .semantics(mergeDescendants = true) { contentDescription = description }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        QualityDot(quality = night.quality)
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            style = BodySmall.copy(color = TextPrimary),
            modifier = Modifier.width(48.dp),
            maxLines = 1
        )

        // Cloud as a proportional bar: comparing nights by eye is the whole job.
        Box(
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
                .background(BarBackground, RoundedCornerShape(3.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(night.cloudPercent.coerceIn(0, 100) / 100f)
                    .height(6.dp)
                    .background(cloudFillColor(night.cloudPercent), RoundedCornerShape(3.dp))
            )
        }

        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = stringResource(R.string.value_percent, night.cloudPercent),
            style = MonoData.copy(fontSize = 12.sp, color = TextMuted),
            modifier = Modifier.width(40.dp),
            maxLines = 1
        )
        Text(
            text = stringResource(R.string.outlook_moon, night.moonIlluminationPercent),
            style = MonoData.copy(fontSize = 12.sp, color = TextMuted),
            maxLines = 1
        )
    }
}

/** Colour cue that always sits next to the spoken and written quality. */
@Composable
private fun QualityDot(quality: NightQuality) {
    Box(
        modifier = Modifier
            .size(10.dp)
            .background(nightQualityColor(quality), RoundedCornerShape(5.dp))
    )
}

private fun nightQualityColor(quality: NightQuality): Color = when (quality) {
    NightQuality.GOOD -> VerdictGood
    NightQuality.MIXED -> VerdictFair
    NightQuality.POOR -> VerdictBad
}
