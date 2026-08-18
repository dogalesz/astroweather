package com.astroweather.ui.pointer

import android.hardware.Sensor
import android.hardware.SensorManager
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import com.astroweather.ui.pointer.components.*
import com.astroweather.ui.theme.*
import com.astroweather.viewmodel.SkyPointerViewModel
import androidx.compose.ui.res.stringResource
import com.astroweather.R

@Composable
fun SkyPointerScreen(
    viewModel: SkyPointerViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val sensorManager = remember { context.getSystemService(SensorManager::class.java) }
    val backLabel = stringResource(R.string.action_back)

    val targetAz by viewModel.targetAz.collectAsState()
    val targetAlt by viewModel.targetAlt.collectAsState()
    val phoneAzimuth by viewModel.phoneAzimuth.collectAsState()
    val phonePitch by viewModel.phonePitch.collectAsState()
    val azError by viewModel.azError.collectAsState()
    val altError by viewModel.altError.collectAsState()
    val totalError by viewModel.totalError.collectAsState()
    val magneticInterference by viewModel.magneticInterference.collectAsState()
    val isMuted by viewModel.isMuted.collectAsState()
    val isCalibrated by viewModel.isCalibrated.collectAsState()

    var showCalibration by remember { mutableStateOf(false) }

    // Keep screen on + register sensors
    DisposableEffect(Unit) {
        val activity = context as? android.app.Activity
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val rotationSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val magSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        rotationSensor?.let {
            sensorManager.registerListener(
                viewModel.sensorListener, it, SensorManager.SENSOR_DELAY_UI
            )
        }
        magSensor?.let {
            sensorManager.registerListener(
                viewModel.sensorListener, it, SensorManager.SENSOR_DELAY_NORMAL
            )
        }

        onDispose {
            sensorManager?.unregisterListener(viewModel.sensorListener)
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundSurface)
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier.clickable(onClick = onBack)
                        .heightIn(min = 48.dp)
                        .semantics {
                            role = Role.Button
                            contentDescription = backLabel
                        }
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.action_back),
                        style = MonoData.copy(fontSize = 13.sp, color = AccentAmber)
                    )
                }
                Text(
                    text = stringResource(R.string.pointer_title_short),
                    style = SectionLabel.copy(letterSpacing = 1.5.sp)
                )
                Box(
                    modifier = Modifier.clickable { viewModel.toggleMute() }
                        .heightIn(min = 48.dp)
                        .semantics {
                            role = Role.Button
                            contentDescription = if (isMuted) "Unmute sky pointer" else "Mute sky pointer"
                        }
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isMuted) "unmute" else "mute",
                        style = MonoData.copy(fontSize = 13.sp, color = TextSecondary)
                    )
                }
            }

            // Interference banner
            if (magneticInterference) {
                InterferenceBanner()
            }

            // Target info
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(text = stringResource(R.string.pointer_target), style = SectionLabel.copy(fontSize = 9.sp))
                    Text(
                        text = stringResource(R.string.pointer_az_alt, targetAz, targetAlt),
                        style = MonoData.copy(fontSize = 12.sp, color = TextSecondary)
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(text = stringResource(R.string.pointer_phone), style = SectionLabel.copy(fontSize = 9.sp))
                    Text(
                        text = stringResource(R.string.pointer_az_alt, phoneAzimuth, phonePitch),
                        style = MonoData.copy(fontSize = 12.sp, color = TextSecondary)
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Pointer arrow
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                PointerArrow(
                    azError = azError,
                    altError = altError,
                    totalError = totalError
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Error readout
            ErrorReadout(
                totalError = totalError,
                azError = azError,
                altError = altError
            )

            Spacer(modifier = Modifier.weight(1f))

            // Calibrate button
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp)
                    .height(48.dp)
                    .background(BackgroundCard)
                    .border(0.5.dp, if (isCalibrated) AccentGreen else Divider)
                    .semantics { role = Role.Button }
                    .clickable { showCalibration = true },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isCalibrated) "calibrated ✓" else "calibrate",
                    style = MonoData.copy(
                        fontSize = 12.sp,
                        color = if (isCalibrated) AccentGreen else AccentAmber
                    )
                )
            }
        }
    }

    if (showCalibration) {
        CalibrationSheet(
            onCalibrate = { az, alt -> viewModel.calibrateWithStar(az, alt) },
            onClear = { viewModel.clearCalibration() },
            onDismiss = { showCalibration = false },
            getStarInfo = { ra, dec -> viewModel.getCalibrationStarInfo(ra, dec) },
            isCalibrated = isCalibrated
        )
    }
}
