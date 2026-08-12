package com.astroweather.ui.pointer.components

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import com.astroweather.ui.theme.*

@Composable
fun ErrorReadout(
    totalError: Double,
    azError: Double,
    altError: Double,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = "Total pointing error ${formatDeg(totalError)}. Azimuth ${formatSignedDeg(azError)}. Altitude ${formatSignedDeg(altError)}."
            }
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Total error
        Text(
            text = formatDeg(totalError),
            style = StatNumber.copy(
                fontSize = 28.sp,
                color = when {
                    totalError < 0.5 -> AccentGreen
                    totalError < 5.0 -> AccentAmber
                    else -> TextPrimary
                }
            )
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "total error",
            style = SectionLabel
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Az / Alt breakdown
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = formatSignedDeg(azError),
                    style = MonoData.copy(fontSize = 14.sp)
                )
                Text(
                    text = "az",
                    style = SectionLabel.copy(fontSize = 10.sp)
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = formatSignedDeg(altError),
                    style = MonoData.copy(fontSize = 14.sp)
                )
                Text(
                    text = "alt",
                    style = SectionLabel.copy(fontSize = 10.sp)
                )
            }
        }
    }
}

private fun formatDeg(deg: Double): String {
    return if (deg < 1.0) {
        val arcmin = deg * 60.0
        "%.1f′".format(arcmin)
    } else {
        "%.1f°".format(deg)
    }
}

private fun formatSignedDeg(deg: Double): String {
    val sign = if (deg >= 0) "+" else ""
    return if (kotlin.math.abs(deg) < 1.0) {
        val arcmin = deg * 60.0
        "%s%.1f′".format(sign, arcmin)
    } else {
        "%s%.1f°".format(sign, deg)
    }
}
