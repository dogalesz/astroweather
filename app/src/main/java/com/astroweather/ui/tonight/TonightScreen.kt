package com.astroweather.ui.tonight

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import com.astroweather.data.model.TelescopeProfile
import com.astroweather.ui.theme.*
import com.astroweather.ui.tonight.components.*
import com.astroweather.viewmodel.PlannerState
import com.astroweather.viewmodel.TonightViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun TonightScreen(
    viewModel: TonightViewModel,
    onObjectTap: (String) -> Unit,
    onOpenJournal: () -> Unit = {},
    onRequestLocationPermission: () -> Unit = {}
) {
    val state by viewModel.state.collectAsState()
    val profile by viewModel.telescopeProfile.collectAsState()
    var showTelescopeSheet by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.checkCacheAndPermission()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundPrimary)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 390.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(bottom = 80.dp)
        ) {
            // Section 1 — Top bar
            item { TopBar(onOpenJournal = onOpenJournal) }

            // Section 2 — Divider
            item { ScreenDivider() }

            // Section 3 — Telescope strip
            item {
                TelescopeStrip(
                    profile = profile,
                    onChangeTap = { showTelescopeSheet = true }
                )
            }

            // Section 4 — Divider
            item { ScreenDivider() }

            // Content based on state
            when (val s = state) {
                is PlannerState.Idle -> {
                    item {
                        Spacer(modifier = Modifier.height(16.dp))
                        PlanButton(
                            hasTelescopeProfile = profile != null,
                            onClick = { viewModel.plan() }
                        )
                    }
                }

                is PlannerState.NoLocationPermission -> {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 64.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "location required",
                                style = MonoData.copy(fontSize = 12.sp, color = TextMuted)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .semantics { role = Role.Button }
                                    .clickable(onClick = onRequestLocationPermission)
                                    .padding(horizontal = 20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "allow location",
                                    style = MonoData.copy(fontSize = 13.sp, color = AccentAmber)
                                )
                            }
                        }
                    }
                }

                is PlannerState.ComputingOnDevice -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "computing candidates…",
                                style = MonoData.copy(fontSize = 12.sp, color = TextMuted)
                            )
                        }
                    }
                }

                is PlannerState.WaitingForAI -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "asking deepseek…",
                                style = MonoData.copy(fontSize = 12.sp, color = TextMuted)
                            )
                        }
                    }
                }

                is PlannerState.Success -> {
                    val plan = s.plan

                    // AI fallback notice
                    if (plan.isAiFallback) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = "ai unavailable — showing scored candidates",
                                    style = MonoData.copy(fontSize = 11.sp, color = TextMuted)
                                )
                            }
                        }
                    }

                    // Summary card
                    item { SummaryCard(summary = plan.summary) }

                    // Special events
                    if (plan.specialEvents.isNotEmpty()) {
                        items(plan.specialEvents) { event ->
                            SpecialEventRow(event = event)
                        }
                    }

                    // Divider
                    item { ScreenDivider() }

                    // Object list label
                    item {
                        Text(
                            text = "RECOMMENDED OBJECTS",
                            style = SectionLabel.copy(letterSpacing = 1.2.sp),
                            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp)
                        )
                    }

                    // Object rows
                    items(plan.objects) { obj ->
                        ObjectPlanRow(
                            obj = obj,
                            onClick = { onObjectTap(obj.name) }
                        )
                    }

                    // Regenerate
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .semantics { role = Role.Button }
                                .clickable { viewModel.regenerate() }
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "regenerate",
                                style = MonoData.copy(fontSize = 11.sp, color = TextMuted)
                            )
                        }
                    }

                    // Conditions footer
                    item {
                        ConditionsFooter(
                            conditions = plan.conditionsSnapshot,
                            lastUpdated = plan.generatedAt.format(DateTimeFormatter.ofPattern("HH:mm"))
                        )
                    }
                }

                is PlannerState.Error -> {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 32.dp)
                        ) {
                            Text(
                                text = s.message,
                                style = MonoData.copy(fontSize = 12.sp, color = AccentRed)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "retry",
                                style = MonoData.copy(fontSize = 11.sp, color = AccentAmber),
                                modifier = Modifier.clickable { viewModel.plan() }
                                    .heightIn(min = 48.dp)
                                    .semantics { role = Role.Button }
                                    .padding(vertical = 14.dp, horizontal = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showTelescopeSheet) {
        TelescopeSheet(
            currentProfile = profile,
            onSave = { viewModel.saveTelescopeProfile(it) },
            onDismiss = { showTelescopeSheet = false }
        )
    }
}

@Composable
private fun TopBar(onOpenJournal: () -> Unit) {
    val today = LocalDate.now()
    val dayName = today.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault()).lowercase()
    val dateStr = today.format(DateTimeFormatter.ofPattern("d MMM yyyy")).lowercase()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "tonight",
            style = BodySmall.copy(
                fontSize = 20.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                color = TextPrimary
            )
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "$dayName $dateStr",
                style = MonoData.copy(fontSize = 12.sp, color = TextMuted)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .semantics { role = Role.Button }
                    .clickable(onClick = onOpenJournal)
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "journal",
                    style = MonoData.copy(fontSize = 12.sp, color = AccentAmber)
                )
            }
        }
    }
}

@Composable
private fun TelescopeStrip(
    profile: TelescopeProfile?,
    onChangeTap: () -> Unit
) {
    if (profile == null) {
        // No telescope set
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .background(BackgroundCard)
                .border(0.5.dp, AccentAmber)
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = onChangeTap
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "set your telescope to begin",
                style = MonoData.copy(fontSize = 12.sp, color = AccentAmber)
            )
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "SCOPE",
                    style = SectionLabel.copy(fontSize = 9.sp, letterSpacing = 1.sp)
                )
                Spacer(modifier = Modifier.height(2.dp))
                val focalRatioStr = profile.focalRatio?.let { "f/${String.format("%.0f", it)}" } ?: "—"
                Text(
                    text = "${profile.apertureMm}mm · $focalRatioStr · lim. mag ${String.format("%.1f", profile.limitingMagnitude)}",
                    style = MonoData.copy(fontSize = 13.sp, color = TextSecondary)
                )
            }
            Box(
                modifier = Modifier.clickable(onClick = onChangeTap)
                    .heightIn(min = 48.dp)
                    .semantics { role = Role.Button }
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "change",
                    style = MonoData.copy(fontSize = 12.sp, color = TextSecondary)
                )
            }
        }
    }
}

@Composable
private fun ScreenDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .height(0.5.dp)
            .background(Divider)
    )
}
