package com.astroweather.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.astroweather.R
import com.astroweather.data.model.AstroForecast
import com.astroweather.ui.settings.SettingsBottomSheet
import com.astroweather.ui.theme.LabelUppercase
import com.astroweather.ui.theme.MonoData
import com.astroweather.ui.theme.TextMuted
import com.astroweather.ui.theme.TextPrimary
import com.astroweather.ui.theme.TitleLarge
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun TopBar(
    forecast: AstroForecast,
    onRefresh: (() -> Unit)? = null,
    onOpenSiteCalibration: (() -> Unit)? = null
) {
    val now = LocalDateTime.now()
    val dateStr = now.format(DateTimeFormatter.ofPattern("EEE, dd MMM yyyy", Locale.getDefault()))
    val timeStr = now.format(DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault()))
    val coordStr = String.format(Locale.getDefault(), "%.4f, %.4f", forecast.latitude, forecast.longitude)
    var showSettings by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(top = 3.dp, end = 8.dp)
            ) {
                Text(
                    text = forecast.locationName.ifBlank { stringResource(R.string.app_name) },
                    style = TitleLarge,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.coordinates, coordStr),
                    style = MonoData.copy(color = TextMuted),
                    maxLines = 1
                )
                Text(
                    text = "$dateStr · $timeStr",
                    style = LabelUppercase
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onRefresh != null) {
                    val refreshDescription = stringResource(R.string.action_refresh)
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier
                            .size(48.dp)
                            .semantics { contentDescription = refreshDescription }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                val settingsDescription = stringResource(R.string.action_settings)
                IconButton(
                    onClick = { showSettings = true },
                    modifier = Modifier
                        .size(48.dp)
                        .semantics { contentDescription = settingsDescription }
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.astro_dark).uppercase(Locale.getDefault()),
                style = LabelUppercase
            )
            Text(
                text = stringResource(
                    R.string.astro_dark_range,
                    forecast.astroDarkStart,
                    forecast.astroDarkEnd
                ),
                style = MonoData
            )
        }
    }

    if (showSettings) {
        SettingsBottomSheet(
            onDismiss = { showSettings = false },
            onOpenSiteCalibration = onOpenSiteCalibration
        )
    }
}
