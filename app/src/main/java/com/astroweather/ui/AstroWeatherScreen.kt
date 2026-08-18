package com.astroweather.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.astroweather.R
import com.astroweather.data.model.AstroForecast
import com.astroweather.ui.components.CloudLayers
import com.astroweather.ui.components.Footer
import com.astroweather.ui.components.KeyMetrics
import com.astroweather.ui.components.NightTimeline
import com.astroweather.ui.components.NightsAhead
import com.astroweather.ui.components.TopBar
import com.astroweather.ui.components.VerdictHero
import com.astroweather.ui.theme.AccentAmber
import com.astroweather.ui.theme.AccentRed
import com.astroweather.ui.theme.BackgroundPrimary
import com.astroweather.ui.theme.BodySmall
import com.astroweather.ui.theme.TextPrimary
import com.astroweather.ui.theme.TitleLarge

/**
 * The main screen: tonight, in the order an observer asks about it.
 *
 * Verdict, then the dark window, then the four measurements that explain the
 * verdict, then the hour-by-hour detail. Everything needed for the go/no-go
 * decision sits in the first screenful; the rest is there for the observer who
 * wants to know *why*.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AstroWeatherScreen(
    forecast: AstroForecast?,
    isLoading: Boolean,
    error: String?,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onPlanTonight: (() -> Unit)? = null,
    onOpenAlerts: (() -> Unit)? = null,
    onOpenSettings: () -> Unit = {}
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundPrimary)
    ) {
        when {
            forecast != null -> ForecastContent(
                forecast = forecast,
                refreshError = error,
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                onPlanTonight = onPlanTonight,
                onOpenAlerts = onOpenAlerts,
                onOpenSettings = onOpenSettings
            )
            isLoading -> LoadingState()
            else -> EmptyState(
                detail = error ?: stringResource(R.string.forecast_empty_detail),
                onRetry = onRetry
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ForecastContent(
    forecast: AstroForecast,
    refreshError: String?,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onPlanTonight: (() -> Unit)?,
    onOpenAlerts: (() -> Unit)?,
    onOpenSettings: () -> Unit
) {
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                // Capped so the layout stays readable on a tablet or unfolded
                // device instead of stretching a two-column grid across 12 inches.
                .widthIn(max = 640.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item {
                TopBar(
                    forecast = forecast,
                    onRefresh = onRefresh,
                    onOpenSettings = onOpenSettings
                )
            }

            if (!refreshError.isNullOrBlank()) {
                item { StaleForecastNotice(error = refreshError) }
            }

            item {
                VerdictHero(
                    forecast = forecast,
                    onPlanTonight = onPlanTonight,
                    onOpenAlerts = onOpenAlerts
                )
            }
            item { KeyMetrics(forecast = forecast) }
            item { NightTimeline(forecast = forecast) }
            item { CloudLayers(forecast = forecast) }
            item { NightsAhead(forecast = forecast) }
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Footer(
                    updatedAt = forecast.updatedAt,
                    confidence = forecast.forecastConfidence
                )
            }
        }
    }
}

/**
 * Shown when a refresh failed but a previous forecast is still on screen.
 *
 * Keeping the old data visible matters: dark sites have poor signal, and a
 * forecast from an hour ago beats an error page. Saying it is stale is the part
 * that keeps it honest.
 */
@Composable
private fun StaleForecastNotice(error: String) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        color = AccentRed.copy(alpha = 0.12f),
        contentColor = TextPrimary,
        shape = RoundedCornerShape(12.dp)
    ) {
        Text(
            text = stringResource(R.string.cached_forecast_warning, error),
            style = BodySmall,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        )
    }
}

@Composable
private fun LoadingState() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundPrimary)
            .padding(32.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator(
            color = AccentAmber,
            trackColor = Color.White.copy(alpha = 0.12f)
        )
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.loading_forecast),
            style = TitleLarge,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.loading_forecast_detail),
            style = BodySmall,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * One empty state rather than separate "error" and "nothing yet" screens.
 *
 * From the observer's side those are the same situation — no forecast, one button
 * to fix it — and a distinct error screen only adds a wall to read.
 */
@Composable
private fun EmptyState(detail: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundPrimary)
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.forecast_unavailable),
            style = TitleLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() }
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = detail,
            style = BodySmall,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = onRetry,
            modifier = Modifier.heightIn(min = 48.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = AccentAmber,
                contentColor = Color(0xFF15100A)
            )
        ) {
            Text(text = stringResource(R.string.action_retry))
        }
    }
}
