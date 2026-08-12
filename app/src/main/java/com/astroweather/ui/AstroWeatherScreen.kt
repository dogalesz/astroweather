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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.astroweather.ui.components.FiveDayOutlook
import com.astroweather.ui.components.Footer
import com.astroweather.ui.components.HourlyChart
import com.astroweather.ui.components.StatRow
import com.astroweather.ui.components.TopBar
import com.astroweather.ui.components.VerdictSeeing
import com.astroweather.ui.settings.SettingsBottomSheet
import com.astroweather.ui.theme.AccentAmber
import com.astroweather.ui.theme.AccentRed
import com.astroweather.ui.theme.BackgroundPrimary
import com.astroweather.ui.theme.BodySmall
import com.astroweather.ui.theme.TextPrimary
import com.astroweather.ui.theme.TitleLarge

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
    onCreateAlert: (() -> Unit)? = null,
    onOpenSiteCalibration: (() -> Unit)? = null
) {
    var showAlertSettings by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundPrimary)
    ) {
        when {
            isLoading && forecast == null -> LoadingState()
            error != null && forecast == null -> ErrorState(error = error, onRetry = onRetry)
            forecast != null -> ForecastContent(
                forecast = forecast,
                refreshError = error,
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                onPlanTonight = onPlanTonight,
                onCreateAlert = onCreateAlert ?: { showAlertSettings = true },
                onOpenSiteCalibration = onOpenSiteCalibration
            )
            else -> EmptyState(onRefresh = onRefresh)
        }
    }

    if (showAlertSettings) {
        SettingsBottomSheet(
            onDismiss = { showAlertSettings = false },
            onOpenSiteCalibration = onOpenSiteCalibration
        )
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
    onCreateAlert: (() -> Unit)?,
    onOpenSiteCalibration: (() -> Unit)?
) {
    val calculatedConfidence = forecast.forecastConfidence
    val hasCalculatedConfidence = calculatedConfidence.availableSources.isNotEmpty()
    val confidence = if (hasCalculatedConfidence) {
        calculatedConfidence.label
    } else {
        when {
            forecast.seeing != null && forecast.astronomy != null -> {
                stringResource(R.string.confidence_high)
            }
            forecast.seeing != null || forecast.astronomy != null -> {
                stringResource(R.string.confidence_medium)
            }
            else -> stringResource(R.string.confidence_limited)
        }
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item {
                TopBar(
                    forecast = forecast,
                    onRefresh = onRefresh,
                    onOpenSiteCalibration = onOpenSiteCalibration
                )
            }

            if (!refreshError.isNullOrBlank()) {
                item { CachedForecastWarning(error = refreshError) }
            }

            item {
                VerdictSeeing(
                    forecast = forecast,
                    onPlanTonight = onPlanTonight,
                    onCreateAlert = onCreateAlert
                )
            }
            item { HourlyChart(forecast = forecast) }
            item { StatRow(forecast = forecast) }
            item { CloudLayers(forecast = forecast) }
            item { FiveDayOutlook(forecast = forecast) }
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Footer(
                    lastUpdated = forecast.lastUpdated,
                    confidence = confidence,
                    confidenceScore = calculatedConfidence.score.takeIf {
                        hasCalculatedConfidence
                    },
                    confidenceSummary = calculatedConfidence.summary.takeIf {
                        hasCalculatedConfidence
                    }
                )
            }
        }
    }
}

@Composable
private fun CachedForecastWarning(error: String) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        color = AccentRed.copy(alpha = 0.12f),
        contentColor = TextPrimary,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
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

@Composable
private fun ErrorState(error: String, onRetry: () -> Unit) {
    FullScreenMessage(
        title = stringResource(R.string.forecast_unavailable),
        detail = error,
        actionLabel = stringResource(R.string.action_retry),
        onAction = onRetry
    )
}

@Composable
private fun EmptyState(onRefresh: () -> Unit) {
    FullScreenMessage(
        title = stringResource(R.string.forecast_empty),
        detail = stringResource(R.string.forecast_empty_detail),
        actionLabel = stringResource(R.string.action_refresh),
        onAction = onRefresh
    )
}

@Composable
private fun FullScreenMessage(
    title: String,
    detail: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundPrimary)
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = title,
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
            onClick = onAction,
            modifier = Modifier.heightIn(min = 48.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = AccentAmber,
                contentColor = Color(0xFF15100A)
            )
        ) {
            Text(text = actionLabel)
        }
    }
}
