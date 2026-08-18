package com.astroweather

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.astroweather.data.local.AppSettings
import com.astroweather.data.local.AppSettingsStore
import com.astroweather.data.local.LocaleStore
import com.astroweather.data.local.WidgetDataStore
import com.astroweather.ui.navigation.AppNavHost
import com.astroweather.ui.navigation.AppTab
import com.astroweather.ui.navigation.BottomNav
import com.astroweather.ui.navigation.Routes
import com.astroweather.ui.onboarding.OnboardingScreen
import com.astroweather.ui.theme.AstroWeatherTheme
import com.astroweather.ui.theme.fieldModeFilter
import com.astroweather.viewmodel.AstroWeatherViewModel
import com.astroweather.viewmodel.ObjectTrackerViewModel
import com.astroweather.viewmodel.TonightViewModel
import com.astroweather.work.AstroWorkScheduler
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

class MainActivity : ComponentActivity() {

    private lateinit var weatherViewModel: AstroWeatherViewModel

    private val locationPermissionRequest = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        // Either outcome ends with a fetch: granted gets a real forecast, denied
        // gets the state that explains what is missing. Doing nothing would leave
        // a spinner running forever.
        weatherViewModel.fetchForecast()
        if (hasLocationPermission()) {
            weatherViewModel.startPeriodicRefresh()
            AstroWorkScheduler.scheduleAll(this)
        }
    }

    /**
     * Applies the chosen display language before any resource is read.
     *
     * Below Android 13 there is no per-app locale in the platform, so the
     * configuration is wrapped here — the earliest point at which it takes effect
     * without a visible flash of the wrong language.
     */
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleStore.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val settingsStore = remember { AppSettingsStore(this@MainActivity) }
            val settings by settingsStore.settings.collectAsState(initial = AppSettings())

            AstroWeatherTheme(fieldModeEnabled = settings.fieldModeEnabled) {
                // Created here rather than inside a branch so that onboarding
                // finishing can hand straight over to a live view model.
                weatherViewModel = viewModel()
                KeepScreenOn(enabled = settings.keepScreenOn)

                if (!settings.onboardingCompleted) {
                    OnboardingScreen(
                        onFinished = {
                            if (hasLocationPermission()) {
                                weatherViewModel.fetchForecast()
                                weatherViewModel.startPeriodicRefresh()
                            }
                            AstroWorkScheduler.scheduleAll(this@MainActivity)
                        },
                        modifier = Modifier.fieldModeFilter(settings.fieldModeEnabled)
                    )
                } else {
                    MainContent(
                        settings = settings,
                        onRequestLocationPermission = ::requestLocationPermission
                    )
                }
            }
        }

        AstroWorkScheduler.scheduleAll(this)
    }

    @Composable
    private fun MainContent(
        settings: AppSettings,
        onRequestLocationPermission: () -> Unit
    ) {
        val objectTrackerViewModel: ObjectTrackerViewModel = viewModel()
        val tonightViewModel: TonightViewModel = viewModel()
        val navController = rememberNavController()
        val currentBackStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = currentBackStackEntry?.destination?.route ?: Routes.WEATHER
        var showLocationRationale by remember { mutableStateOf(false) }

        val selectedTab = when (currentRoute) {
            Routes.OBJECTS, Routes.POINTER -> AppTab.OBJECTS
            Routes.TONIGHT, Routes.JOURNAL -> AppTab.TONIGHT
            else -> AppTab.WEATHER
        }
        // Full-screen destinations own the whole viewport; a bar underneath them
        // would only offer a second, competing way back.
        val showBottomBar = currentRoute !in setOf(
            Routes.POINTER,
            Routes.JOURNAL,
            Routes.CALIBRATION,
            Routes.SETTINGS
        )

        LaunchedEffect(Unit) {
            if (hasLocationPermission()) {
                weatherViewModel.fetchForecast()
                weatherViewModel.startPeriodicRefresh()
            } else {
                showLocationRationale = true
            }
        }

        // Keep the home-screen widget in step with what the app is showing.
        val uiState by weatherViewModel.uiState.collectAsState()
        val widgetScope = rememberCoroutineScope()
        LaunchedEffect(uiState.forecast) {
            val forecast = uiState.forecast ?: return@LaunchedEffect
            widgetScope.launch {
                WidgetDataStore(this@MainActivity).writeFrom(forecast)
            }
        }

        Scaffold(
            modifier = Modifier.fieldModeFilter(settings.fieldModeEnabled),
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
                        weatherViewModel.fetchForecast(isRefresh = true)
                    } else {
                        showLocationRationale = true
                    }
                },
                onRequestLocationPermission = { showLocationRationale = true },
                onLanguageChanged = { recreate() },
                modifier = Modifier.padding(innerPadding)
            )
        }

        if (showLocationRationale) {
            LocationPermissionDialog(
                onContinue = {
                    showLocationRationale = false
                    onRequestLocationPermission()
                },
                onNotNow = {
                    showLocationRationale = false
                    weatherViewModel.fetchForecast()
                }
            )
        }
    }

    private fun requestLocationPermission() {
        locationPermissionRequest.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    private fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * Holds the screen awake while the setting is on, and — importantly — lets go
     * again when it is turned off or the screen leaves composition. A flag left
     * set is a flat battery by morning.
     */
    @Composable
    private fun KeepScreenOn(enabled: Boolean) {
        DisposableEffect(enabled) {
            if (enabled) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            onDispose {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }
}

@Composable
private fun LocationPermissionDialog(
    onContinue: () -> Unit,
    onNotNow: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onNotNow,
        title = { Text(stringResource(R.string.permission_location_title)) },
        text = { Text(stringResource(R.string.permission_location_body)) },
        confirmButton = {
            TextButton(onClick = onContinue) {
                Text(stringResource(R.string.permission_location_allow))
            }
        },
        dismissButton = {
            TextButton(onClick = onNotNow) {
                Text(stringResource(R.string.permission_location_deny))
            }
        }
    )
}
