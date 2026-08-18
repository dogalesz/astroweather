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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astroweather.R
import com.astroweather.data.model.AstroForecast
import com.astroweather.ui.format.formatCoordinates
import com.astroweather.ui.format.formatFullDate
import com.astroweather.ui.theme.LabelUppercase
import com.astroweather.ui.theme.MonoData
import com.astroweather.ui.theme.TextMuted
import com.astroweather.ui.theme.TextPrimary
import com.astroweather.ui.theme.TitleLarge
import java.time.LocalDate

/**
 * Where you are and when — plus the two controls that belong at the top.
 *
 * Both icons are the standard Android ones for their action, and both carry a
 * spoken label; an unlabelled icon is a guess, and guessing in the dark with cold
 * hands is how people end up in the wrong screen.
 */
@Composable
fun TopBar(
    forecast: AstroForecast,
    onRefresh: (() -> Unit)?,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coordinates = formatCoordinates(forecast.latitude, forecast.longitude)
    val coordinatesDescription = stringResource(R.string.coordinates_a11y, coordinates)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(top = 6.dp, end = 8.dp)
            ) {
                Text(
                    text = forecast.locationName.ifBlank {
                        stringResource(R.string.location_unknown)
                    },
                    style = TitleLarge,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() }
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = formatFullDate(context, LocalDate.now()),
                    style = LabelUppercase
                )
                Text(
                    text = stringResource(R.string.coordinates, coordinates),
                    style = MonoData.copy(fontSize = 12.sp, color = TextMuted),
                    maxLines = 1,
                    modifier = Modifier.semantics {
                        contentDescription = coordinatesDescription
                    }
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onRefresh != null) {
                    val refreshLabel = stringResource(R.string.action_refresh)
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier
                            .size(48.dp)
                            .semantics { contentDescription = refreshLabel }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                val settingsLabel = stringResource(R.string.action_settings)
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .size(48.dp)
                        .semantics { contentDescription = settingsLabel }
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
    }
}
