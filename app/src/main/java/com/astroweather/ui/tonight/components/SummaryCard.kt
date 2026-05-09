package com.astroweather.ui.tonight.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import com.astroweather.ui.theme.*

@Composable
fun SummaryCard(
    summary: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(BackgroundCard)
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Text(
            text = "TONIGHT",
            style = SectionLabel.copy(letterSpacing = 1.2.sp)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = summary,
            style = BodySmall.copy(
                fontSize = 14.sp,
                color = TextPrimary,
                lineHeight = 22.sp
            )
        )
    }
}
