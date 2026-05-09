package com.astroweather.ui.objects.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import com.astroweather.data.model.SearchResult
import com.astroweather.data.model.SolarBody
import com.astroweather.domain.AstronomyCalculator
import com.astroweather.ui.theme.*

@Composable
fun ObjectHeader(result: SearchResult) {
    val (name, typeStr) = when (result) {
        is SearchResult.SolarSystemObject -> result.body.name.lowercase().replaceFirstChar { it.uppercase() } to "SOLAR SYSTEM"
        is SearchResult.StarObject -> {
            val starName = result.catalogue.proper ?: "HIP ${result.catalogue.hip}"
            val spectStr = result.catalogue.spect?.let { " · $it" } ?: ""
            starName to "STAR$spectStr"
        }
        is SearchResult.DsoObject -> {
            val dsoName = result.catalogue.commonName ?: result.catalogue.name
            dsoName to (result.catalogue.type?.uppercase() ?: "DSO")
        }
        is SearchResult.SimbadObject -> {
            result.result.mainId to result.result.objectType.uppercase()
        }
        else -> "" to ""
    }

    val info = when (result) {
        is SearchResult.SolarSystemObject -> result.info
        is SearchResult.StarObject -> result.info
        is SearchResult.DsoObject -> result.info
        is SearchResult.SimbadObject -> result.info
        else -> null
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                style = Headline.copy(fontSize = 28.sp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = typeStr,
                style = SectionLabel
            )
        }
        if (info != null) {
            VisibilityBadge(info = info)
        }
    }
}

@Composable
private fun VisibilityBadge(info: AstronomyCalculator.CelestialInfo) {
    val (text, bgColor, textColor) = when {
        info.isCircumpolar -> Triple("circumpolar", BackgroundCard, TextSecondary)
        info.isNeverRises -> Triple("not tonight", Color(0xFF2D1A1A), AccentRed)
        info.isAboveHorizon -> Triple("above horizon", AccentGreenDark, Color(0xFFC0DD97))
        info.riseTime != null -> Triple("rises tonight", Color(0xFF633806), Color(0xFFFAC775))
        else -> Triple("not tonight", Color(0xFF2D1A1A), AccentRed)
    }

    Box(
        modifier = Modifier
            .background(bgColor, shape = RectangleShape)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MonoData.copy(fontSize = 11.sp, color = textColor)
        )
    }
}
