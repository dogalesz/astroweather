package com.astroweather.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astroweather.data.model.AstroForecast
import com.astroweather.ui.components.*
import com.astroweather.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AstroWeatherScreen(
    forecast: AstroForecast?,
    isLoading: Boolean,
    error: String?,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onRetry: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundPrimary)
    ) {
        when {
            isLoading && forecast == null -> {
                LoadingState()
            }
            error != null && forecast == null -> {
                ErrorState(error = error, onRetry = onRetry)
            }
            forecast != null -> {
                PullToRefreshBox(
                    isRefreshing = isRefreshing,
                    onRefresh = onRefresh,
                    modifier = Modifier.fillMaxSize()
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 390.dp)
                            .align(Alignment.TopCenter)
                    ) {
                        // Section 1 — Top bar
                        item { TopBar(forecast = forecast) }

                        // Section 2 — Divider
                        item { HorizontalDivider() }

                        // Section 3 — Tonight's verdict + seeing
                        item { VerdictSeeing(forecast = forecast) }

                        // Section 4 — Divider
                        item { HorizontalDivider() }

                        // Section 5 — Stat row
                        item { StatRow(forecast = forecast) }

                        // Section 6 — Divider
                        item { HorizontalDivider() }

                        // Section 7 — Cloud layers
                        item { CloudLayers(forecast = forecast) }

                        // Section 8 — Divider
                        item { HorizontalDivider() }

                        // Section 9 — Hourly cloud chart
                        item { HourlyChart(forecast = forecast) }

                        // Section 10 — Divider
                        item { HorizontalDivider() }

                        // Section 11 — 5-day outlook
                        item { FiveDayOutlook(forecast = forecast) }

                        // Section 12 — Footer
                        item { Footer(lastUpdated = forecast.lastUpdated) }
                    }
                }
            }
        }
    }
}

@Composable
private fun HorizontalDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .height(0.5.dp)
            .background(Divider)
    )
}

@Composable
private fun LoadingState() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundPrimary),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "acquiring forecast…",
            style = MonoData.copy(fontSize = 12.sp, color = TextMuted)
        )
    }
}

@Composable
private fun ErrorState(error: String, onRetry: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundPrimary),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (error == "no internet connection" || error == "location unavailable") {
                Text(
                    text = "no signal",
                    style = MonoData.copy(fontSize = 14.sp, color = TextPrimary)
                )
                Spacer(modifier = Modifier.height(6.dp))
            }
            Text(
                text = error,
                style = MonoData.copy(fontSize = 12.sp, color = TextMuted)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "retry",
                style = MonoData.copy(fontSize = 12.sp, color = AccentAmber),
                modifier = Modifier.clickable { onRetry() }
            )
        }
    }
}
