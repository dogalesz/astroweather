package com.astroweather.ui.pointer.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.*
import com.astroweather.domain.AstronomyCalculator
import com.astroweather.ui.theme.*
import androidx.compose.ui.res.stringResource
import com.astroweather.R

data class CalibrationStar(
    val name: String,
    val raHours: Double,
    val decDeg: Double
)

val calibrationStars = listOf(
    CalibrationStar("Polaris", 2.5302, 89.2641),
    CalibrationStar("Sirius", 6.7525, -16.7161),
    CalibrationStar("Vega", 18.6156, 38.7837),
    CalibrationStar("Arcturus", 14.2612, 19.1824),
    CalibrationStar("Betelgeuse", 5.9195, 7.4071),
    CalibrationStar("Capella", 5.2782, 45.9980)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalibrationSheet(
    onCalibrate: (azDeg: Double, altDeg: Double) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
    getStarInfo: (raHours: Double, decDeg: Double) -> AstronomyCalculator.CelestialInfo,
    isCalibrated: Boolean
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = BackgroundCard,
        contentColor = TextPrimary,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .width(32.dp)
                    .height(4.dp)
                    .background(Divider)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            Text(
                text = stringResource(R.string.pointer_calibration_heading),
                style = SectionLabel.copy(letterSpacing = 1.5.sp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.pointer_calibration_body),
                style = BodySmall.copy(color = TextSecondary)
            )
            Spacer(modifier = Modifier.height(16.dp))

            LazyColumn(
                modifier = Modifier.heightIn(max = 320.dp)
            ) {
                items(calibrationStars) { star ->
                    val info = remember(star) { getStarInfo(star.raHours, star.decDeg) }
                    val isVisible = info.isAboveHorizon

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .then(
                                if (isVisible) Modifier.clickable(
                                    indication = null,
                                    interactionSource = remember { MutableInteractionSource() }
                                ) {
                                    onCalibrate(info.azimuthDeg, info.altitudeDeg)
                                    onDismiss()
                                } else Modifier
                            )
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = star.name.lowercase(),
                            style = MonoData.copy(
                                fontSize = 14.sp,
                                color = if (isVisible) TextPrimary else TextVeryMuted
                            )
                        )
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = stringResource(R.string.pointer_az_alt, info.azimuthDeg, info.altitudeDeg),
                                style = MonoData.copy(
                                    fontSize = 11.sp,
                                    color = if (isVisible) TextSecondary else TextVeryMuted
                                )
                            )
                            if (!isVisible) {
                                Text(
                                    text = stringResource(R.string.objects_below_horizon),
                                    style = SectionLabel.copy(fontSize = 9.sp, color = AccentRed)
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(0.5.dp)
                            .background(DividerSubtle)
                    )
                }
            }

            if (isCalibrated) {
                Spacer(modifier = Modifier.height(16.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() }
                        ) {
                            onClear()
                            onDismiss()
                        }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.pointer_clear_calibration),
                        style = MonoData.copy(fontSize = 12.sp, color = AccentRed)
                    )
                }
            }
        }
    }
}
