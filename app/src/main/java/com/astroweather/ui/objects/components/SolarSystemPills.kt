package com.astroweather.ui.objects.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import com.astroweather.ui.theme.*
import androidx.compose.ui.res.stringResource
import com.astroweather.R

@Composable
fun SolarSystemPills(onSelect: (String) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Text(
            text = stringResource(R.string.objects_solar_system),
            style = SectionLabel
        )
        Spacer(modifier = Modifier.height(8.dp))

        // FlowRow equivalent using multiple rows
        val bodies = listOf("Sun", "Moon", "Mercury", "Venus", "Mars", "Jupiter", "Saturn", "Uranus", "Neptune")
        FlowRowLayout(items = bodies, onSelect = onSelect)
    }
}

@Composable
private fun FlowRowLayout(items: List<String>, onSelect: (String) -> Unit) {
    // Simple flow layout using Rows
    val rows = mutableListOf<List<String>>()
    var currentRow = mutableListOf<String>()
    var currentWidth = 0

    items.forEach { item ->
        val estimatedWidth = item.length * 9 + 24 + 8 // rough estimate
        if (currentWidth + estimatedWidth > 350 && currentRow.isNotEmpty()) {
            rows.add(currentRow.toList())
            currentRow = mutableListOf()
            currentWidth = 0
        }
        currentRow.add(item)
        currentWidth += estimatedWidth
    }
    if (currentRow.isNotEmpty()) rows.add(currentRow)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { item ->
                    Pill(text = item, onClick = { onSelect(item) })
                }
            }
        }
    }
}

@Composable
private fun Pill(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .background(BackgroundCard, shape = RectangleShape)
            .border(0.5.dp, Divider, shape = RectangleShape)
            .heightIn(min = 48.dp)
            .semantics { role = Role.Button }
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(
            text = text,
            style = MonoData.copy(fontSize = 12.sp, color = TextSecondary)
        )
    }
}
