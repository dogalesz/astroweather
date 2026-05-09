package com.astroweather.ui.navigation

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.astroweather.ui.AstroWeatherScreen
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
    const val POINTER = "pointer/{targetAz}/{targetAlt}"

    fun pointer(az: Double, alt: Double) = "pointer/$az/$alt"
}

@Composable
fun AppNavHost(
    navController: NavHostController,
    weatherViewModel: AstroWeatherViewModel,
    objectTrackerViewModel: ObjectTrackerViewModel,
    tonightViewModel: TonightViewModel,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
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
                    onRetry = onRetry
                )
            }
            composable(Routes.OBJECTS) {
                ObjectTrackerScreen(
                    viewModel = objectTrackerViewModel,
                    onPointTelescope = { az, alt ->
                        navController.navigate(Routes.pointer(az, alt))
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
                    }
                )
            }
            composable(
                route = Routes.POINTER,
                arguments = listOf(
                    navArgument("targetAz") { type = NavType.FloatType },
                    navArgument("targetAlt") { type = NavType.FloatType }
                )
            ) { backStackEntry ->
                val targetAz = backStackEntry.arguments?.getFloat("targetAz")?.toDouble() ?: 0.0
                val targetAlt = backStackEntry.arguments?.getFloat("targetAlt")?.toDouble() ?: 0.0
                val application = LocalContext.current.applicationContext as Application
                val factory = remember(targetAz, targetAlt) {
                    SkyPointerViewModelFactory(application, targetAz, targetAlt)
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
