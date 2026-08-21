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
import androidx.compose.ui.res.stringResource
import com.astroweather.R
import androidx.compose.ui.platform.LocalContext
import com.astroweather.ui.format.formatFullDate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.layout.size
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.contentDescription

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
        viewModel.ensurePlan()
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
                // Idle is a momentary state before the automatic plan starts;
                // showing the same progress text as the computing state avoids a
                // flash of a different screen on the way in.
                is PlannerState.Idle -> {
                    item {
                        PlannerProgress(
                            message = stringResource(R.string.plan_computing)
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
                                text = stringResource(R.string.permission_location_required),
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
                                    text = stringResource(R.string.permission_location_allow),
                                    style = MonoData.copy(fontSize = 13.sp, color = AccentAmber)
                                )
                            }
                        }
                    }
                }

                is PlannerState.ComputingOnDevice -> {
                    item {
                        PlannerProgress(
                            message = stringResource(R.string.plan_computing)
                        )
                    }
                }

                is PlannerState.WaitingForAI -> {
                    item {
                        PlannerProgress(
                            message = stringResource(R.string.plan_refining)
                        )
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
                                    text = stringResource(R.string.plan_offline_note),
                                    style = MonoData.copy(fontSize = 11.sp, color = TextMuted)
                                )
                            }
                        }
                    }

                    // Summary card
                    item {
                        SummaryCard(
                            summary = plan.summary.ifBlank {
                                stringResource(R.string.plan_fallback_summary)
                            }
                        )
                    }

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
                            text = stringResource(R.string.plan_recommended),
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
                                text = stringResource(R.string.plan_regenerate),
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
                                text = stringResource(R.string.action_retry),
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


    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = stringResource(R.string.plan_title),
            style = BodySmall.copy(
                fontSize = 20.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                color = TextPrimary
            )
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = formatFullDate(LocalContext.current, LocalDate.now()),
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
                    text = stringResource(R.string.plan_journal),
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
                text = stringResource(R.string.equipment_not_set),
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
                    text = stringResource(R.string.equipment_heading),
                    style = SectionLabel.copy(fontSize = 9.sp, letterSpacing = 1.sp)
                )
                Spacer(modifier = Modifier.height(2.dp))
                val focalRatio = profile.focalRatio
                    ?.let { stringResource(R.string.equipment_focal_ratio, it) }
                    ?: stringResource(R.string.equipment_focal_ratio_unknown)
                Text(
                    text = stringResource(
                        R.string.equipment_summary,
                        profile.apertureMm,
                        focalRatio,
                        stringResource(
                            R.string.equipment_magnitude_value,
                            profile.limitingMagnitude
                        )
                    ),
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
                    text = stringResource(R.string.equipment_change),
                    style = MonoData.copy(fontSize = 12.sp, color = TextSecondary)
                )
            }
        }
    }
}

/**
 * Progress while the plan is being worked out.
 *
 * A spinner alongside the text, and the whole thing announced politely, so a
 * screen reader says what is happening instead of leaving silence.
 */
@Composable
private fun PlannerProgress(message: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp)
            .semantics(mergeDescendants = true) {
                liveRegion = LiveRegionMode.Polite
                contentDescription = message
            },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(16.dp),
            color = AccentAmber,
            strokeWidth = 2.dp
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = message,
            style = MonoData.copy(fontSize = 12.sp, color = TextMuted)
        )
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
