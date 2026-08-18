package com.astroweather.ui.calibration

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astroweather.data.local.ObservingSiteCalibrationStore
import com.astroweather.data.model.AstroForecast
import com.astroweather.data.model.SiteConditionReport
import com.astroweather.domain.SiteCalibrationCalculator
import com.astroweather.ui.theme.*
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import androidx.compose.ui.res.stringResource
import com.astroweather.R

@Composable
fun SiteCalibrationScreen(
    forecast: AstroForecast?,
    onBack: () -> Unit,
    onCalibrationSaved: () -> Unit = {}
) {
    val context = LocalContext.current.applicationContext
    val store = remember(context) { ObservingSiteCalibrationStore(context) }
    val reports by store.reports.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var observedCloud by remember(forecast) {
        mutableFloatStateOf((forecast?.currentCloudPercent ?: 50).toFloat())
    }
    var observedSeeing by remember(forecast) {
        mutableFloatStateOf((forecast?.seeingScore ?: 3).coerceIn(1, 5).toFloat())
    }
    var notes by remember { mutableStateOf("") }
    var savedMessage by remember { mutableStateOf<String?>(null) }

    val correction = remember(reports, forecast) {
        forecast?.let {
            SiteCalibrationCalculator.correctionFor(reports, it.latitude, it.longitude)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundPrimary)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.action_back), color = AccentAmber)
            }
            Text(
                text = stringResource(R.string.settings_site_heading),
                style = TitleLarge,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .semantics { heading() }
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.CenterHorizontally),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    "Record what you actually see. AstroWeather keeps reports private on this device and applies nearby corrections after the next refresh.",
                    style = BodySmall.copy(color = TextSecondary)
                )
            }

            if (forecast == null) {
                item {
                    Surface(
                        color = BackgroundCard,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Refresh the weather forecast before recording a site report.",
                            style = BodySmall,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                item {
                    CalibrationControlCard(
                        forecast = forecast,
                        observedCloud = observedCloud,
                        onCloudChange = { observedCloud = it },
                        observedSeeing = observedSeeing,
                        onSeeingChange = { observedSeeing = it },
                        notes = notes,
                        onNotesChange = { notes = it },
                        onSave = {
                            val report = SiteConditionReport.fromForecast(
                                forecast = forecast,
                                observedCloudPercent = observedCloud.roundToInt(),
                                observedSeeingScore = observedSeeing.roundToInt(),
                                notes = notes
                            )
                            scope.launch {
                                store.append(report)
                                savedMessage = "Saved. Refresh to apply the updated local correction."
                                notes = ""
                                onCalibrationSaved()
                            }
                        }
                    )
                }

                if (correction != null) {
                    item {
                        Surface(
                            color = BackgroundCard,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(16.dp)) {
                                Text(stringResource(R.string.calibration_learned_heading), style = LabelUppercase)
                                Spacer(Modifier.height(7.dp))
                                Text(
                                    if (correction.sampleCount == 0) {
                                        "No nearby reports yet"
                                    } else {
                                        stringResource(
                                            R.string.calibration_correction_summary,
                                            correction.sampleCount,
                                            signed(correction.cloudOffsetPercent),
                                            signed(correction.seeingOffset)
                                        )
                                    },
                                    style = MonoData.copy(fontSize = 12.sp, color = TextSecondary)
                                )
                            }
                        }
                    }
                }
            }

            savedMessage?.let { message ->
                item {
                    Text(
                        message,
                        color = AccentGreen,
                        style = BodySmall,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
            }

            if (reports.isNotEmpty()) {
                item { Text(
                stringResource(R.string.calibration_recent_heading),
                style = LabelUppercase,
                modifier = Modifier.padding(top = 8.dp)
            ) }
                items(reports.take(10), key = { it.id }) { report ->
                    CalibrationHistoryRow(report)
                }
            }
        }
    }
}

@Composable
private fun CalibrationControlCard(
    forecast: AstroForecast,
    observedCloud: Float,
    onCloudChange: (Float) -> Unit,
    observedSeeing: Float,
    onSeeingChange: (Float) -> Unit,
    notes: String,
    onNotesChange: (String) -> Unit,
    onSave: () -> Unit
) {
    Surface(
        color = BackgroundCard,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(forecast.locationName, style = BodySmall.copy(fontSize = 16.sp, color = TextPrimary))
            Text(
                "Forecast: ${forecast.currentCloudPercent}% cloud · seeing ${forecast.seeingScore}/5",
                style = MonoData.copy(fontSize = 12.sp, color = TextMuted)
            )
            Spacer(Modifier.height(18.dp))

            Text(
                stringResource(R.string.calibration_observed_cloud, observedCloud.roundToInt()),
                style = BodySmall
            )
            Slider(
                value = observedCloud,
                onValueChange = onCloudChange,
                valueRange = 0f..100f,
                steps = 19
            )

            Text(
                stringResource(R.string.calibration_observed_seeing, observedSeeing.roundToInt()),
                style = BodySmall
            )
            Slider(
                value = observedSeeing,
                onValueChange = onSeeingChange,
                valueRange = 1f..5f,
                steps = 3
            )

            OutlinedTextField(
                value = notes,
                onValueChange = onNotesChange,
                label = { Text(stringResource(R.string.calibration_note)) },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onSave,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AccentAmber,
                    contentColor = BackgroundPrimary
                )
            ) {
                Text(stringResource(R.string.calibration_submit))
            }
        }
    }
}

@Composable
private fun CalibrationHistoryRow(report: SiteConditionReport) {
    val time = remember(report.recordedAtEpochMillis) {
        Instant.ofEpochMilli(report.recordedAtEpochMillis)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("d MMM · HH:mm"))
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(BackgroundCard, RoundedCornerShape(12.dp))
            .padding(14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(time, style = MonoData.copy(fontSize = 12.sp, color = TextMuted))
            Text(
                "cloud ${report.forecastCloudPercent}% → ${report.observedCloudPercent}%",
                style = MonoData.copy(fontSize = 12.sp, color = TextSecondary)
            )
        }
        Text(
            "seeing ${report.forecastSeeingScore} → ${report.observedSeeingScore}",
            style = MonoData.copy(fontSize = 12.sp, color = TextSecondary)
        )
    }
}

private fun signed(value: Double): String =
    if (value >= 0) {
        "+${String.format(Locale.getDefault(), "%.1f", value)}"
    } else {
        String.format(Locale.getDefault(), "%.1f", value)
    }
