package com.astroweather.ui.objects.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import com.astroweather.data.model.SearchResult
import com.astroweather.data.model.SolarBody
import com.astroweather.domain.AstronomyCalculator
import com.astroweather.ui.theme.*
import androidx.compose.ui.res.stringResource
import com.astroweather.R
import java.util.Locale

@Composable
fun ObjectDetails(result: SearchResult) {
    when (result) {
        is SearchResult.SolarSystemObject -> SolarSystemDetails(result)
        is SearchResult.StarObject -> StarDetails(result)
        is SearchResult.DsoObject -> DsoDetails(result)
        is SearchResult.SimbadObject -> SimbadDetails(result)
        else -> {}
    }
}

@Composable
private fun SolarSystemDetails(obj: SearchResult.SolarSystemObject) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Text(text = stringResource(R.string.objects_details), style = SectionLabel)
        Spacer(modifier = Modifier.height(12.dp))

        val info = obj.info
        DetailGrid(
            items = buildList {
                info.distanceAU?.let {
                    add("Distance" to String.format(Locale.getDefault(), "%.4f AU", it))
                }
                info.angularDiameterArcsec?.let {
                    val display = if (it > 60) String.format(Locale.getDefault(), "%.1f′", it / 60.0) else String.format(Locale.getDefault(), "%.1f″", it)
                    add("Ang. diameter" to display)
                }
                info.illuminationPct?.let {
                    add("Illumination" to String.format(Locale.getDefault(), "%.1f%%", it))
                }
                info.elongationDeg?.let {
                    add("Elongation" to String.format(Locale.getDefault(), "%.1f°", it))
                }
                info.constellation?.let {
                    add("Constellation" to it)
                }
            }
        )

        if (obj.body == SolarBody.MOON && info.moonPhaseAngle != null) {
            Spacer(modifier = Modifier.height(16.dp))
            MoonPhaseDisplay(info.moonPhaseAngle, info.moonPhaseName ?: "")
        }
    }
}

@Composable
private fun StarDetails(obj: SearchResult.StarObject) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Text(text = stringResource(R.string.objects_details), style = SectionLabel)
        Spacer(modifier = Modifier.height(12.dp))

        val star = obj.catalogue
        DetailGrid(
            items = buildList {
                add("Magnitude" to String.format(Locale.getDefault(), "%.2f", star.mag))
                star.spect?.let { add("Spectral type" to it) }
                if (star.dist > 0) add("Distance" to String.format(Locale.getDefault(), "%.1f ly", star.dist * 3.2616))
                star.con?.let {
                    add("Constellation" to AstronomyCalculator.getConstellationFullName(it))
                }
                add("RA" to String.format(Locale.getDefault(), "%.4fh", star.ra))
                add("Dec" to String.format(Locale.getDefault(), "%.4f°", star.dec))
            }
        )
    }
}

@Composable
private fun DsoDetails(obj: SearchResult.DsoObject) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Text(text = stringResource(R.string.objects_details), style = SectionLabel)
        Spacer(modifier = Modifier.height(12.dp))

        val dso = obj.catalogue
        DetailGrid(
            items = buildList {
                dso.mag?.let { add("Magnitude" to String.format(Locale.getDefault(), "%.1f", it)) }
                dso.type?.let { add("Type" to it) }
                dso.sizeMaj?.let { add("Size" to String.format(Locale.getDefault(), "%.1f′", it)) }
                dso.distance?.let { add("Distance" to String.format(Locale.getDefault(), "%.0f ly", it)) }
                dso.con?.let {
                    add("Constellation" to AstronomyCalculator.getConstellationFullName(it))
                }
                add("RA" to String.format(Locale.getDefault(), "%.4f°", dso.ra))
                add("Dec" to String.format(Locale.getDefault(), "%.4f°", dso.dec))
            }
        )
    }
}

@Composable
private fun SimbadDetails(obj: SearchResult.SimbadObject) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Text(text = stringResource(R.string.objects_details), style = SectionLabel)
        Spacer(modifier = Modifier.height(12.dp))

        val r = obj.result

        // Prominent redshift display
        if (r.redshift != null && r.redshift > 0.01) {
            Text(
                text = stringResource(R.string.objects_redshift, r.redshift),
                style = Headline.copy(fontSize = 28.sp, color = AccentAmber)
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        DetailGrid(
            items = buildList {
                r.magnitude?.let { add("Magnitude" to String.format(Locale.getDefault(), "%.2f", it)) }
                r.spectralType?.let { add("Spectral type" to it) }
                r.parallax?.let { add("Parallax" to String.format(Locale.getDefault(), "%.3f mas", it)) }
                r.redshift?.let {
                    if (it <= 0.01) add("Redshift" to String.format(Locale.getDefault(), "%.6f", it))
                }
                obj.info.constellation?.let { add("Constellation" to it) }
                add("RA" to String.format(Locale.getDefault(), "%.5f°", r.ra))
                add("Dec" to String.format(Locale.getDefault(), "%.5f°", r.dec))
            }
        )
    }
}

@Composable
private fun DetailGrid(items: List<Pair<String, String>>) {
    items.chunked(2).forEach { row ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            row.forEach { (label, value) ->
                Column(modifier = Modifier.weight(1f).padding(vertical = 6.dp)) {
                    Text(text = label, style = BodySmall.copy(color = TextMuted))
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(text = value, style = MonoData)
                }
            }
            if (row.size == 1) {
                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun MoonPhaseDisplay(phaseAngle: Double, phaseName: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Canvas(modifier = Modifier.size(64.dp)) {
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            // Draw moon outline
            drawCircle(
                color = Color(0xFF333333),
                radius = radius,
                center = center,
                style = Fill
            )

            // Draw illuminated portion
            val normalizedPhase = phaseAngle / 360.0
            val illuminatedFraction = if (normalizedPhase <= 0.5) {
                normalizedPhase * 2.0
            } else {
                (1.0 - normalizedPhase) * 2.0
            }

            // Simple approximation: draw a lit half-circle
            val litColor = Color(0xFFE0E0E0)
            if (normalizedPhase <= 0.5) {
                // Waxing: lit from right
                drawArc(
                    color = litColor,
                    startAngle = -90f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2, radius * 2)
                )
                // Darken the inner portion based on phase
                val innerWidth = radius * (1.0 - illuminatedFraction * 2).coerceIn(-1.0, 1.0).toFloat()
                drawOval(
                    color = Color(0xFF333333),
                    topLeft = Offset(center.x - innerWidth.coerceAtLeast(0f), center.y - radius),
                    size = Size(innerWidth.coerceAtLeast(0f) * 2, radius * 2)
                )
            } else {
                // Waning: lit from left
                drawArc(
                    color = litColor,
                    startAngle = 90f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2, radius * 2)
                )
                val innerWidth = radius * (1.0 - illuminatedFraction * 2).coerceIn(-1.0, 1.0).toFloat()
                drawOval(
                    color = Color(0xFF333333),
                    topLeft = Offset(center.x - innerWidth.coerceAtLeast(0f), center.y - radius),
                    size = Size(innerWidth.coerceAtLeast(0f) * 2, radius * 2)
                )
            }

            // Outline
            drawCircle(
                color = Color(0xFF444444),
                radius = radius,
                center = center,
                style = Stroke(width = 1f)
            )
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column {
            Text(text = phaseName, style = MonoData)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.objects_degrees, phaseAngle),
                style = BodySmall.copy(color = TextMuted)
            )
        }
    }
}
