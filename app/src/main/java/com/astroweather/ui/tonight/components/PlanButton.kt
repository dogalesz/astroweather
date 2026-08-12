package com.astroweather.ui.tonight.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import com.astroweather.ui.theme.*

@Composable
fun PlanButton(
    hasTelescopeProfile: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .height(56.dp)
            .background(BackgroundCard)
            .border(0.5.dp, Divider)
            .semantics {
                role = Role.Button
                if (!hasTelescopeProfile) disabled()
            }
            .then(
                if (hasTelescopeProfile) Modifier.clickable(onClick = onClick) else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (hasTelescopeProfile) "plan tonight's session" else "telescope not set",
            style = MonoData.copy(
                fontSize = 13.sp,
                color = if (hasTelescopeProfile) TextPrimary else TextMuted
            )
        )
    }
}
