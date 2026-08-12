package com.astroweather.ui.objects

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import com.astroweather.data.model.SearchResult
import com.astroweather.data.model.PointerTarget
import com.astroweather.ui.objects.components.*
import com.astroweather.ui.theme.*
import com.astroweather.viewmodel.ObjectTrackerViewModel
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

@Composable
fun ObjectTrackerScreen(
    viewModel: ObjectTrackerViewModel,
    astroDarkStart: String? = null,
    astroDarkEnd: String? = null,
    onPointTelescope: ((PointerTarget) -> Unit)? = null
) {
    val query by viewModel.query.collectAsState()
    val result by viewModel.result.collectAsState()
    val recents by viewModel.recentSearches.collectAsState()
    val suggestions by viewModel.suggestions.collectAsState()
    var isFocused by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundSurface)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(top = 8.dp, bottom = 80.dp)
        ) {
            item {
                SearchBar(
                    query = query,
                    onQueryChange = { viewModel.search(it) },
                    onSearch = { viewModel.search(it) },
                    onClear = { viewModel.clearQuery() },
                    onFocusChanged = { focused ->
                        isFocused = focused
                        if (!focused) viewModel.clearSuggestions()
                    }
                )
            }

            when {
                query.isEmpty() || result == null -> {
                    // Show suggestions
                    item { SolarSystemPills(onSelect = { viewModel.search(it) }) }
                    item { RecentSearches(recents = recents, onSelect = { viewModel.selectRecent(it) }) }
                }
                result is SearchResult.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 64.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = AccentAmber,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
                result is SearchResult.NotFound -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 64.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "no object found for \"$query\"",
                                style = MonoData.copy(fontSize = 13.sp, color = TextMuted)
                            )
                        }
                    }
                }
                else -> {
                    val res = result!!
                    item { ObjectHeader(result = res) }
                    item { HorizontalDivider() }

                    val info = when (res) {
                        is SearchResult.SolarSystemObject -> res.info
                        is SearchResult.StarObject -> res.info
                        is SearchResult.DsoObject -> res.info
                        is SearchResult.SimbadObject -> res.info
                        else -> null
                    }

                    if (info != null) {
                        item { PositionRow(info = info) }
                        item { HorizontalDivider() }
                        item { TransitInfo(info = info) }
                        item { HorizontalDivider() }
                    }

                    item { ObjectDetails(result = res) }
                    item { HorizontalDivider() }

                    if (info != null) {
                        item {
                            val (astroDusk, astroDawn) = observingWindow(astroDarkStart, astroDarkEnd)
                            TonightWindow(
                                info = info,
                                astroDuskLocal = astroDusk,
                                astroDawnLocal = astroDawn
                            )
                        }

                        // Point telescope button
                        if (onPointTelescope != null) {
                            item {
                                if (info.altitudeDeg >= 0) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 20.dp, vertical = 12.dp)
                                            .heightIn(min = 52.dp)
                                            .background(BackgroundCard)
                                            .border(0.5.dp, AccentAmber)
                                            .semantics { role = Role.Button }
                                            .clickable {
                                                onPointTelescope(pointerTargetFor(res, info.azimuthDeg, info.altitudeDeg))
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "point telescope",
                                            style = MonoData.copy(fontSize = 12.sp, color = AccentAmber)
                                        )
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 20.dp, vertical = 12.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "below horizon",
                                            style = SectionLabel.copy(fontSize = 11.sp, color = AccentRed)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Suggestions overlay
        if (suggestions.isNotEmpty() && isFocused) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .align(Alignment.TopCenter)
                    .padding(top = 57.dp) // 8dp top padding + 48dp search bar + 0.5dp divider
                    .zIndex(1f)
                    .background(Color(0xFF111111))
            ) {
                suggestions.forEachIndexed { index, item ->
                    SuggestionRow(
                        item = item,
                        onTap = { viewModel.selectSuggestion(item) }
                    )
                    if (index < suggestions.lastIndex) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(0.5.dp)
                                .background(Color(0xFF1E1E1E))
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.5.dp)
                        .background(Color(0xFF2E2E2E))
                )
            }
        }
    }
}

private fun observingWindow(start: String?, end: String?): Pair<LocalDateTime, LocalDateTime> {
    val now = LocalDateTime.now()
    val startTime = runCatching { LocalTime.parse(start) }.getOrDefault(LocalTime.of(21, 0))
    val endTime = runCatching { LocalTime.parse(end) }.getOrDefault(LocalTime.of(4, 30))
    val observingDate = if (now.hour < 12) LocalDate.now().minusDays(1) else LocalDate.now()
    val dusk = observingDate.atTime(startTime)
    val dawnDate = if (endTime.isAfter(startTime)) observingDate else observingDate.plusDays(1)
    return dusk to dawnDate.atTime(endTime)
}

private fun pointerTargetFor(
    result: SearchResult,
    azimuthDeg: Double,
    altitudeDeg: Double
): PointerTarget = when (result) {
    is SearchResult.SolarSystemObject -> PointerTarget(
        initialAzimuthDeg = azimuthDeg,
        initialAltitudeDeg = altitudeDeg,
        solarBody = result.body
    )
    is SearchResult.StarObject -> PointerTarget(
        initialAzimuthDeg = azimuthDeg,
        initialAltitudeDeg = altitudeDeg,
        raHours = result.catalogue.ra,
        declinationDeg = result.catalogue.dec
    )
    is SearchResult.DsoObject -> PointerTarget(
        initialAzimuthDeg = azimuthDeg,
        initialAltitudeDeg = altitudeDeg,
        raHours = result.catalogue.ra / 15.0,
        declinationDeg = result.catalogue.dec
    )
    is SearchResult.SimbadObject -> PointerTarget(
        initialAzimuthDeg = azimuthDeg,
        initialAltitudeDeg = altitudeDeg,
        raHours = result.result.ra / 15.0,
        declinationDeg = result.result.dec
    )
    else -> PointerTarget(azimuthDeg, altitudeDeg)
}

@Composable
private fun HorizontalDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .height(0.5.dp)
            .background(Divider)
    )
}
