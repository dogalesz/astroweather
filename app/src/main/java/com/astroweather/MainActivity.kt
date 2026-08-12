package com.astroweather

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.work.*
import com.astroweather.data.local.NotificationSettings
import com.astroweather.data.local.NotificationSettingsStore
import com.astroweather.data.local.WidgetDataStore
import com.astroweather.ui.navigation.AppNavHost
import com.astroweather.ui.navigation.AppTab
import com.astroweather.ui.navigation.BottomNav
import com.astroweather.ui.navigation.Routes
import com.astroweather.ui.theme.AstroWeatherTheme
import com.astroweather.ui.theme.fieldModeFilter
import com.astroweather.viewmodel.AstroWeatherViewModel
import com.astroweather.viewmodel.ObjectTrackerViewModel
import com.astroweather.viewmodel.TonightViewModel
import com.astroweather.work.DailyEventWorker
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {

    private lateinit var weatherViewModel: AstroWeatherViewModel

    private val locationPermissionRequest = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineGranted = permissions[android.Manifest.permission.ACCESS_FINE_LOCATION] ?: false
        val coarseGranted = permissions[android.Manifest.permission.ACCESS_COARSE_LOCATION] ?: false
        if (fineGranted || coarseGranted) {
            weatherViewModel.fetchForecast()
            weatherViewModel.startPeriodicRefresh()
        } else {
            weatherViewModel.fetchForecast()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        setContent {
            val notificationSettingsStore = remember { NotificationSettingsStore(this@MainActivity) }
            val notificationSettings by notificationSettingsStore.settings.collectAsState(
                initial = NotificationSettings()
            )
            var showLocationExplanation by remember {
                mutableStateOf(!hasLocationPermission())
            }

            AstroWeatherTheme(fieldModeEnabled = notificationSettings.fieldModeEnabled) {
                weatherViewModel = viewModel()
                val objectTrackerViewModel: ObjectTrackerViewModel = viewModel()
                val tonightViewModel: TonightViewModel = viewModel()
                val navController = rememberNavController()
                val currentBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = currentBackStackEntry?.destination?.route ?: Routes.WEATHER
                val selectedTab = when (currentRoute) {
                    Routes.OBJECTS, Routes.POINTER -> AppTab.OBJECTS
                    Routes.TONIGHT, Routes.JOURNAL -> AppTab.TONIGHT
                    else -> AppTab.WEATHER
                }
                val showBottomBar = currentRoute !in setOf(
                    Routes.POINTER,
                    Routes.JOURNAL,
                    Routes.CALIBRATION
                )

                LaunchedEffect(Unit) {
                    if (hasLocationPermission()) {
                        weatherViewModel.fetchForecast()
                        weatherViewModel.startPeriodicRefresh()
                    }
                }

                // Write widget data when forecast updates
                val uiState by weatherViewModel.uiState.collectAsState()
                val context = this@MainActivity
                val widgetScope = rememberCoroutineScope()
                LaunchedEffect(uiState.forecast) {
                    val forecast = uiState.forecast ?: return@LaunchedEffect
                    widgetScope.launch {
                        val store = WidgetDataStore(context)
                        store.write(
                            cloudPct = forecast.currentCloudPercent,
                            seeingIndex = forecast.seeingScore,
                            astroStart = forecast.astroDarkStart,
                            astroEnd = forecast.astroDarkEnd,
                            verdict = forecast.tonightVerdict,
                            lastUpdate = forecast.lastUpdated,
                            bestWindowStart = forecast.bestObservingWindow?.displayStart ?: "--:--",
                            bestWindowEnd = forecast.bestObservingWindow?.displayEnd ?: "--:--",
                            bestWindowScore = forecast.bestObservingWindow?.score ?: 0,
                            confidenceScore = forecast.forecastConfidence.score,
                            confidenceLabel = forecast.forecastConfidence.label
                        )
                    }
                }

                Scaffold(
                    modifier = Modifier.fieldModeFilter(notificationSettings.fieldModeEnabled),
                    bottomBar = {
                        if (showBottomBar) {
                            BottomNav(
                                selectedTab = selectedTab,
                                onTabSelected = { tab ->
                                    val route = when (tab) {
                                        AppTab.WEATHER -> Routes.WEATHER
                                        AppTab.OBJECTS -> Routes.OBJECTS
                                        AppTab.TONIGHT -> Routes.TONIGHT
                                    }
                                    navController.navigate(route) {
                                        popUpTo(navController.graph.startDestinationId) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            )
                        }
                    }
                ) { innerPadding ->
                    AppNavHost(
                        navController = navController,
                        weatherViewModel = weatherViewModel,
                        objectTrackerViewModel = objectTrackerViewModel,
                        tonightViewModel = tonightViewModel,
                        onRefresh = { weatherViewModel.fetchForecast(isRefresh = true) },
                        onRetry = {
                            if (hasLocationPermission()) {
                                weatherViewModel.fetchForecast()
                            } else {
                                showLocationExplanation = true
                            }
                        },
                        onRequestLocationPermission = { showLocationExplanation = true },
                        modifier = Modifier.padding(innerPadding)
                    )
                }

                if (showLocationExplanation) {
                    LocationPermissionDialog(
                        onContinue = {
                            showLocationExplanation = false
                            locationPermissionRequest.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        },
                        onNotNow = {
                            showLocationExplanation = false
                            weatherViewModel.fetchForecast()
                        }
                    )
                }
            }
        }

        // Schedule daily event worker
        scheduleDailyEventWorker()
    }

    private fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    private fun scheduleDailyEventWorker() {
        val dailyWork = PeriodicWorkRequestBuilder<DailyEventWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(computeDelayUntilNoon(), TimeUnit.MILLISECONDS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "daily_astro_events",
            ExistingPeriodicWorkPolicy.KEEP,
            dailyWork
        )
    }

    private fun computeDelayUntilNoon(): Long {
        val now = LocalDateTime.now()
        var nextNoon = now.toLocalDate().atTime(LocalTime.NOON)
        if (now.isAfter(nextNoon)) {
            nextNoon = nextNoon.plusDays(1)
        }
        return ChronoUnit.MILLIS.between(now, nextNoon)
    }
}

@Composable
private fun LocationPermissionDialog(
    onContinue: () -> Unit,
    onNotNow: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onNotNow,
        title = { Text("Use your observing location?") },
        text = {
            Text(
                "AstroWeather uses approximate or precise location to calculate local twilight, sky conditions, and visible objects. Your coordinates stay on this device except when sent to weather providers for a forecast."
            )
        },
        confirmButton = {
            TextButton(onClick = onContinue) { Text("continue") }
        },
        dismissButton = {
            TextButton(onClick = onNotNow) { Text("not now") }
        }
    )
}
