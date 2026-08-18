package com.astroweather.ui.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astroweather.R
import com.astroweather.data.local.AppSettingsStore
import com.astroweather.data.local.TelescopeStore
import com.astroweather.data.model.EquipmentPreset
import com.astroweather.ui.theme.AccentAmber
import com.astroweather.ui.theme.BackgroundCard
import com.astroweather.ui.theme.BackgroundPrimary
import com.astroweather.ui.theme.BodySmall
import com.astroweather.ui.theme.Divider
import com.astroweather.ui.theme.Headline
import com.astroweather.ui.theme.TextMuted
import com.astroweather.ui.theme.TextPrimary
import com.astroweather.ui.theme.TextSecondary
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/**
 * First run.
 *
 * Four screens, and it earns each one. The order follows what actually works:
 * say what the app is for before asking for anything; ask for a permission only
 * on the screen that explains why it is needed, immediately before the system
 * dialog, so the request has context; and make every step skippable, because a
 * user who is forced through setup arrives at the app already annoyed.
 *
 * The permission screens are honest about the consequence of declining rather
 * than nagging: refusing location leaves a working app that cannot know where you
 * are, and it says so.
 */
private const val STEP_COUNT = 4

@Composable
fun OnboardingScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settingsStore = remember { AppSettingsStore(context) }
    val telescopeStore = remember { TelescopeStore(context) }

    var step by remember { mutableIntStateOf(0) }
    var selectedPreset by remember { mutableStateOf<EquipmentPreset?>(null) }

    val finish: () -> Unit = {
        scope.launch {
            // Someone who skipped the equipment question still gets a planner that
            // works, rather than an empty screen asking them to come back later.
            telescopeStore.save((selectedPreset ?: EquipmentPreset.default).toProfile())
            settingsStore.setOnboardingCompleted(true)
        }
        onFinished()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundPrimary)
    ) {
        OnboardingTopBar(
            step = step,
            onSkip = finish
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            AnimatedContent(
                targetState = step,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "onboarding-step"
            ) { current ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .widthIn(max = 560.dp)
                        .padding(horizontal = 24.dp)
                ) {
                    when (current) {
                        0 -> WelcomeStep()
                        1 -> LocationStep(onDone = { step = 2 })
                        2 -> AlertsStep(onDone = { step = 3 })
                        else -> EquipmentStep(
                            selected = selectedPreset,
                            onSelect = { selectedPreset = it }
                        )
                    }
                }
            }
        }

        // The permission steps supply their own buttons, because "Next" would be
        // ambiguous next to a system dialog.
        if (step == 0 || step == STEP_COUNT - 1) {
            Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp)) {
                Button(
                    onClick = { if (step == 0) step = 1 else finish() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AccentAmber,
                        contentColor = Color(0xFF15100A)
                    )
                ) {
                    Text(
                        text = stringResource(
                            if (step == 0) R.string.onboarding_next else R.string.onboarding_start
                        ),
                        style = BodySmall.copy(fontSize = 16.sp, color = Color(0xFF15100A))
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingTopBar(step: Int, onSkip: () -> Unit) {
    val progressLabel = stringResource(R.string.onboarding_progress_a11y, step + 1, STEP_COUNT)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 12.dp, top = 20.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.semantics(mergeDescendants = true) {
                contentDescription = progressLabel
            },
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(STEP_COUNT) { index ->
                Box(
                    modifier = Modifier
                        .height(4.dp)
                        .width(if (index == step) 22.dp else 10.dp)
                        .background(
                            color = if (index <= step) AccentAmber else Divider,
                            shape = RoundedCornerShape(2.dp)
                        )
                )
            }
        }
        TextButton(
            onClick = onSkip,
            modifier = Modifier.heightIn(min = 48.dp)
        ) {
            Text(
                text = stringResource(R.string.onboarding_skip),
                style = BodySmall.copy(color = TextMuted)
            )
        }
    }
}

// -------------------------------------------------------------------- steps --

@Composable
private fun WelcomeStep() {
    StepHeading(
        title = stringResource(R.string.onboarding_welcome_title),
        body = stringResource(R.string.onboarding_welcome_body)
    )
    Spacer(modifier = Modifier.height(24.dp))
    // A compact preview of what the app measures separately — the whole argument
    // for its existence, in four words.
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ValueRow(
            title = stringResource(R.string.metric_transparency),
            detail = stringResource(R.string.transparency_explainer)
        )
        ValueRow(
            title = stringResource(R.string.metric_seeing),
            detail = stringResource(R.string.seeing_explainer)
        )
        ValueRow(
            title = stringResource(R.string.metric_dew),
            detail = stringResource(R.string.dew_explainer)
        )
        ValueRow(
            title = stringResource(R.string.metric_moon),
            detail = stringResource(R.string.moon_explainer)
        )
    }
}

@Composable
private fun LocationStep(onDone: () -> Unit) {
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { onDone() }

    StepHeading(
        title = stringResource(R.string.onboarding_location_title),
        body = stringResource(R.string.onboarding_location_body)
    )
    Spacer(modifier = Modifier.height(28.dp))
    Button(
        onClick = {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        },
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = AccentAmber,
            contentColor = Color(0xFF15100A)
        )
    ) {
        Text(stringResource(R.string.permission_location_allow))
    }
    Spacer(modifier = Modifier.height(10.dp))
    OutlinedButton(
        onClick = onDone,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
    ) {
        Text(
            text = stringResource(R.string.permission_location_deny),
            color = TextSecondary
        )
    }
}

@Composable
private fun AlertsStep(onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settingsStore = remember { AppSettingsStore(context) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { onDone() }

    StepHeading(
        title = stringResource(R.string.onboarding_alerts_title),
        body = stringResource(R.string.onboarding_alerts_body)
    )
    Spacer(modifier = Modifier.height(28.dp))
    Button(
        onClick = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                onDone()
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = AccentAmber,
            contentColor = Color(0xFF15100A)
        )
    ) {
        Text(stringResource(R.string.onboarding_alerts_enable))
    }
    Spacer(modifier = Modifier.height(10.dp))
    OutlinedButton(
        onClick = {
            // Declining here turns the switches off too, so the app does not sit
            // there believing it has permission it was never granted.
            scope.launch {
                settingsStore.setBoolean(
                    com.astroweather.data.local.SettingsKeys.CLEAR_SKY_ALERTS, false
                )
                settingsStore.setBoolean(
                    com.astroweather.data.local.SettingsKeys.GOOD_SEEING_ALERTS, false
                )
                settingsStore.setBoolean(
                    com.astroweather.data.local.SettingsKeys.EVENTS_SHOWERS, false
                )
                settingsStore.setBoolean(
                    com.astroweather.data.local.SettingsKeys.NEW_MOON_REMINDER, false
                )
            }
            onDone()
        },
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
    ) {
        Text(
            text = stringResource(R.string.onboarding_alerts_skip),
            color = TextSecondary
        )
    }
}

@Composable
private fun EquipmentStep(
    selected: EquipmentPreset?,
    onSelect: (EquipmentPreset) -> Unit
) {
    StepHeading(
        title = stringResource(R.string.onboarding_equipment_title),
        body = stringResource(R.string.onboarding_equipment_body)
    )
    Spacer(modifier = Modifier.height(20.dp))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        EquipmentPreset.entries.forEach { preset ->
            EquipmentRow(
                preset = preset,
                selected = preset == selected,
                onSelect = { onSelect(preset) }
            )
        }
    }
}

// ------------------------------------------------------------------- pieces --

@Composable
private fun StepHeading(title: String, body: String) {
    Spacer(modifier = Modifier.height(24.dp))
    Text(
        text = title,
        style = Headline.copy(fontSize = 28.sp, lineHeight = 34.sp),
        modifier = Modifier.semantics { heading() }
    )
    Spacer(modifier = Modifier.height(12.dp))
    Text(
        text = body,
        style = BodySmall.copy(fontSize = 15.sp, lineHeight = 22.sp, color = TextSecondary)
    )
}

@Composable
private fun ValueRow(title: String, detail: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = BackgroundCard,
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(text = title, style = BodySmall.copy(color = TextPrimary))
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = detail,
                style = BodySmall.copy(fontSize = 12.sp, color = TextMuted)
            )
        }
    }
}

@Composable
private fun EquipmentRow(
    preset: EquipmentPreset,
    selected: Boolean,
    onSelect: () -> Unit
) {
    val title = stringResource(presetTitleRes(preset))
    val detail = stringResource(presetDetailRes(preset))

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onSelect
            ),
        color = if (selected) AccentAmber.copy(alpha = 0.14f) else BackgroundCard,
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(
                        color = if (selected) AccentAmber else Divider,
                        shape = RoundedCornerShape(5.dp)
                    )
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = BodySmall.copy(
                        color = if (selected) TextPrimary else TextSecondary
                    )
                )
                Text(
                    text = detail,
                    style = BodySmall.copy(fontSize = 12.sp, color = TextMuted)
                )
            }
        }
    }
}

private fun presetTitleRes(preset: EquipmentPreset): Int = when (preset) {
    EquipmentPreset.NAKED_EYE -> R.string.equipment_naked_eye
    EquipmentPreset.BINOCULARS -> R.string.equipment_binoculars
    EquipmentPreset.SMALL_TELESCOPE -> R.string.equipment_small_telescope
    EquipmentPreset.MEDIUM_TELESCOPE -> R.string.equipment_medium_telescope
    EquipmentPreset.LARGE_TELESCOPE -> R.string.equipment_large_telescope
}

private fun presetDetailRes(preset: EquipmentPreset): Int = when (preset) {
    EquipmentPreset.NAKED_EYE -> R.string.equipment_naked_eye_detail
    EquipmentPreset.BINOCULARS -> R.string.equipment_binoculars_detail
    EquipmentPreset.SMALL_TELESCOPE -> R.string.equipment_small_telescope_detail
    EquipmentPreset.MEDIUM_TELESCOPE -> R.string.equipment_medium_telescope_detail
    EquipmentPreset.LARGE_TELESCOPE -> R.string.equipment_large_telescope_detail
}
