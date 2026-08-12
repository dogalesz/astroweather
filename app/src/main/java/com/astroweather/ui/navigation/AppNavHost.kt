package com.astroweather.ui.navigation

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.astroweather.data.model.PointerTarget
import com.astroweather.ui.AstroWeatherScreen
import com.astroweather.ui.calibration.SiteCalibrationScreen
import com.astroweather.ui.journal.ObservationJournalScreen
import com.astroweather.ui.objects.ObjectTrackerScreen
import com.astroweather.ui.pointer.SkyPointerScreen
import com.astroweather.ui.tonight.TonightScreen
import com.astroweather.viewmodel.AstroWeatherViewModel
import com.astroweather.viewmodel.ObjectTrackerViewModel
import com.astroweather.viewmodel.SkyPointerViewModel
import com.astroweather.viewmodel.SkyPointerViewModelFactory
import com.astroweather.viewmodel.TonightViewModel

object Routes {
    const val WEATHER = "weather"
    const val OBJECTS = "objects"
    const val TONIGHT = "tonight"
    const val POINTER = "pointer"
    const val JOURNAL = "journal"
    const val CALIBRATION = "calibration"
}

@Composable
fun AppNavHost(
    navController: NavHostController,
    weatherViewModel: AstroWeatherViewModel,
    objectTrackerViewModel: ObjectTrackerViewModel,
    tonightViewModel: TonightViewModel,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    var pointerTarget by remember { mutableStateOf<PointerTarget?>(null) }
    Box(modifier = modifier) {
        NavHost(
            navController = navController,
            startDestination = Routes.WEATHER
        ) {
            composable(Routes.WEATHER) {
                val uiState by weatherViewModel.uiState.collectAsState()
                AstroWeatherScreen(
                    forecast = uiState.forecast,
                    isLoading = uiState.isLoading,
                    error = uiState.error,
                    isRefreshing = uiState.isRefreshing,
                    onRefresh = onRefresh,
                    onRetry = onRetry,
                    onPlanTonight = {
                        navController.navigate(Routes.TONIGHT) {
                            launchSingleTop = true
                        }
                    },
                    onOpenSiteCalibration = {
                        navController.navigate(Routes.CALIBRATION) {
                            launchSingleTop = true
                        }
                    }
                )
            }
            composable(Routes.OBJECTS) {
                val weatherState by weatherViewModel.uiState.collectAsState()
                ObjectTrackerScreen(
                    viewModel = objectTrackerViewModel,
                    astroDarkStart = weatherState.forecast?.astroDarkStart,
                    astroDarkEnd = weatherState.forecast?.astroDarkEnd,
                    onPointTelescope = { target ->
                        pointerTarget = target
                        navController.navigate(Routes.POINTER)
                    }
                )
            }
            composable(Routes.TONIGHT) {
                TonightScreen(
                    viewModel = tonightViewModel,
                    onObjectTap = { name ->
                        objectTrackerViewModel.setInitialQuery(name)
                        navController.navigate(Routes.OBJECTS) {
                            popUpTo(navController.graph.startDestinationId) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = false
                        }
                    },
                    onOpenJournal = {
                        navController.navigate(Routes.JOURNAL) {
                            launchSingleTop = true
                        }
                    },
                    onRequestLocationPermission = onRequestLocationPermission
                )
            }
            composable(Routes.JOURNAL) {
                val weatherState by weatherViewModel.uiState.collectAsState()
                ObservationJournalScreen(
                    forecast = weatherState.forecast,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Routes.CALIBRATION) {
                val weatherState by weatherViewModel.uiState.collectAsState()
                SiteCalibrationScreen(
                    forecast = weatherState.forecast,
                    onBack = { navController.popBackStack() },
                    onCalibrationSaved = { weatherViewModel.fetchForecast(isRefresh = true) }
                )
            }
            composable(Routes.POINTER) {
                val target = pointerTarget
                if (target == null) {
                    LaunchedEffect(Unit) { navController.popBackStack() }
                    return@composable
                }
                val application = LocalContext.current.applicationContext as Application
                val factory = remember(target) {
                    SkyPointerViewModelFactory(application, target)
                }
                val pointerViewModel: SkyPointerViewModel = viewModel(factory = factory)
                SkyPointerScreen(
                    viewModel = pointerViewModel,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
