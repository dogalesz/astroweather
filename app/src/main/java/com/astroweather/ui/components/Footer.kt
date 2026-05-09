package com.astroweather.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import com.astroweather.ui.theme.*

@Composable
fun Footer(lastUpdated: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(BackgroundSurface)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Open-Meteo · Meteoblue · StormGlass",
            style = LabelUppercase.copy(fontSize = 10.sp, color = TextVeryMuted)
        )
        Text(
            text = "upd. $lastUpdated",
            style = MonoData.copy(fontSize = 10.sp, color = TextVeryMuted)
        )
    }
}
