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
import androidx.compose.ui.res.stringResource
import com.astroweather.R
import java.util.Locale

@Composable
fun ErrorReadout(
    totalError: Double,
    azError: Double,
    altError: Double,
    modifier: Modifier = Modifier
) {
    val errorDescription = stringResource(
        R.string.pointer_error_a11y,
        formatDeg(totalError),
        formatSignedDeg(azError),
        formatSignedDeg(altError)
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = errorDescription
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
            text = stringResource(R.string.pointer_total_error),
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
                    text = stringResource(R.string.pointer_az_short),
                    style = SectionLabel.copy(fontSize = 10.sp)
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = formatSignedDeg(altError),
                    style = MonoData.copy(fontSize = 14.sp)
                )
                Text(
                    text = stringResource(R.string.pointer_alt_short),
                    style = SectionLabel.copy(fontSize = 10.sp)
                )
            }
        }
    }
}

// Below one degree the reading is shown in arcminutes, which is the unit an
// observer actually thinks in when they are close to the target. The locale is
// explicit so the decimal separator follows the user's language.
private fun formatDeg(deg: Double): String = if (deg < 1.0) {
    String.format(Locale.getDefault(), "%.1f\u2032", deg * 60.0)
} else {
    String.format(Locale.getDefault(), "%.1f\u00B0", deg)
}

private fun formatSignedDeg(deg: Double): String {
    val sign = if (deg >= 0) "+" else ""
    return if (kotlin.math.abs(deg) < 1.0) {
        String.format(Locale.getDefault(), "%s%.1f\u2032", sign, deg * 60.0)
    } else {
        String.format(Locale.getDefault(), "%s%.1f\u00B0", sign, deg)
    }
}
