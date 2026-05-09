package com.astroweather

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.rememberNavController
import androidx.work.*
import com.astroweather.data.local.WidgetDataStore
import com.astroweather.ui.navigation.AppNavHost
import com.astroweather.ui.navigation.AppTab
import com.astroweather.ui.navigation.BottomNav
import com.astroweather.ui.navigation.Routes
import com.astroweather.ui.theme.AstroWeatherTheme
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

    private val notificationPermissionRequest = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        // If denied, notifications silently don't fire — do not nag
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.statusBars())
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.isAppearanceLightStatusBars = false

        setContent {
            AstroWeatherTheme {
                weatherViewModel = viewModel()
                val objectTrackerViewModel: ObjectTrackerViewModel = viewModel()
                val tonightViewModel: TonightViewModel = viewModel()
                val navController = rememberNavController()
                var selectedTab by remember { mutableStateOf(AppTab.WEATHER) }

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
                            lastUpdate = forecast.lastUpdated
                        )
                    }
                }

                Scaffold(
                    bottomBar = {
                        BottomNav(
                            selectedTab = selectedTab,
                            onTabSelected = { tab ->
                                selectedTab = tab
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
                ) { innerPadding ->
                    AppNavHost(
                        navController = navController,
                        weatherViewModel = weatherViewModel,
                        objectTrackerViewModel = objectTrackerViewModel,
                        tonightViewModel = tonightViewModel,
                        onRefresh = { weatherViewModel.fetchForecast(isRefresh = true) },
                        onRetry = { weatherViewModel.fetchForecast() },
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }

        locationPermissionRequest.launch(
            arrayOf(
                android.Manifest.permission.ACCESS_FINE_LOCATION,
                android.Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )

        // Request notification permission (Android 13+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionRequest.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }

        // Schedule daily event worker
        scheduleDailyEventWorker()
    }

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
