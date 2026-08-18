package com.astroweather.ui.settings

import android.Manifest
import android.app.Activity
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.astroweather.BuildConfig
import com.astroweather.R
import com.astroweather.data.local.AppSettings
import com.astroweather.data.local.AppSettingsStore
import com.astroweather.data.local.LocaleStore
import com.astroweather.data.local.SettingsKeys
import com.astroweather.data.local.TemperatureUnit
import com.astroweather.data.local.WindUnit
import com.astroweather.support.RewardedAdProvider
import com.astroweather.support.SupportProviders
import com.astroweather.ui.theme.AccentAmber
import com.astroweather.ui.theme.AccentGreen
import com.astroweather.ui.theme.BackgroundPrimary
import com.astroweather.ui.theme.BodySmall
import com.astroweather.ui.theme.Divider
import com.astroweather.ui.theme.LabelUppercase
import com.astroweather.ui.theme.SectionLabel
import com.astroweather.ui.theme.TextMuted
import com.astroweather.ui.theme.TextPrimary
import com.astroweather.ui.theme.TextSecondary
import com.astroweather.ui.theme.TitleLarge
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/**
 * Settings, as a full screen.
 *
 * It used to be a bottom sheet, which worked when there were five switches and
 * stopped working as soon as there were more: a sheet that scrolls internally is
 * awkward one-handed and worse with gloves on. A screen with a back button is
 * plainer and does not fight the user.
 *
 * Every row states what it does in words. Nothing is a bare icon, and nothing is
 * shown that cannot be acted on — the support section disappears entirely when
 * the build has no ads provider rather than offering a button that fails.
 */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenSiteCalibration: () -> Unit,
    onLanguageChanged: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val store = remember { AppSettingsStore(context) }
    val scope = rememberCoroutineScope()
    val settings by store.settings.collectAsState(initial = AppSettings())

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundPrimary)
    ) {
        SettingsHeader(onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .widthIn(max = 640.dp)
        ) {
            AlertsSection(
                settings = settings,
                onToggle = { key, value -> scope.launch { store.setBoolean(key, value) } },
                onThresholdChange = { value ->
                    scope.launch { store.setInt(SettingsKeys.CLEAR_SKY_THRESHOLD, value) }
                },
                onQuietHoursChange = { key, minutes ->
                    scope.launch { store.setInt(key, minutes) }
                }
            )

            SectionDivider()
            AppearanceSection(
                settings = settings,
                onToggle = { key, value -> scope.launch { store.setBoolean(key, value) } }
            )

            SectionDivider()
            LanguageSection(
                currentTag = LocaleStore.languageTag(context),
                onSelect = { tag ->
                    LocaleStore.setLanguageTag(context, tag)
                    scope.launch { store.setLanguageTag(tag) }
                    onLanguageChanged()
                }
            )

            SectionDivider()
            UnitsSection(
                settings = settings,
                onTemperatureUnit = { scope.launch { store.setTemperatureUnit(it) } },
                onWindUnit = { scope.launch { store.setWindUnit(it) } }
            )

            SectionDivider()
            SiteAccuracySection(onOpenSiteCalibration = onOpenSiteCalibration)

            SupportSection(
                supportCount = settings.supportCount,
                onSupported = { scope.launch { store.recordSupport() } }
            )

            SectionDivider()
            AboutSection()

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
private fun SettingsHeader(onBack: () -> Unit) {
    val backLabel = stringResource(R.string.action_back)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .size(48.dp)
                .semantics { contentDescription = backLabel }
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = null,
                tint = TextPrimary
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = stringResource(R.string.settings_title),
            style = TitleLarge,
            modifier = Modifier.semantics { heading() }
        )
    }
}

// ------------------------------------------------------------------- alerts --

@Composable
private fun AlertsSection(
    settings: AppSettings,
    onToggle: (androidx.datastore.preferences.core.Preferences.Key<Boolean>, Boolean) -> Unit,
    onThresholdChange: (Int) -> Unit,
    onQuietHoursChange: (androidx.datastore.preferences.core.Preferences.Key<Int>, Int) -> Unit
) {
    val context = LocalContext.current
    var notificationsAllowed by remember {
        mutableStateOf(hasNotificationPermission(context))
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> notificationsAllowed = granted }

    SectionHeader(stringResource(R.string.settings_alerts_heading))

    if (!notificationsAllowed) {
        // Nothing below this point can work while Android is blocking delivery, so
        // say so at the top rather than letting the user toggle switches that do
        // nothing.
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
            Text(
                text = stringResource(R.string.settings_alerts_blocked),
                style = BodySmall.copy(color = AccentAmber)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        openAppNotificationSettings(context)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AccentAmber,
                    contentColor = BackgroundPrimary
                )
            ) {
                Text(stringResource(R.string.permission_notifications_allow))
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    ToggleRow(
        label = stringResource(R.string.settings_alert_clear_sky),
        detail = stringResource(R.string.settings_alert_clear_sky_detail),
        checked = settings.clearSkyAlerts,
        onCheckedChange = { onToggle(SettingsKeys.CLEAR_SKY_ALERTS, it) }
    )

    if (settings.clearSkyAlerts) {
        ThresholdRow(
            threshold = settings.clearSkyCloudThreshold,
            onChange = onThresholdChange
        )
    }

    ToggleRow(
        label = stringResource(R.string.settings_alert_good_seeing),
        detail = stringResource(R.string.settings_alert_good_seeing_detail),
        checked = settings.goodSeeingAlerts,
        onCheckedChange = { onToggle(SettingsKeys.GOOD_SEEING_ALERTS, it) }
    )
    ToggleRow(
        label = stringResource(R.string.settings_alert_events),
        detail = stringResource(R.string.settings_alert_events_detail),
        checked = settings.eventsShowers,
        onCheckedChange = { onToggle(SettingsKeys.EVENTS_SHOWERS, it) }
    )
    ToggleRow(
        label = stringResource(R.string.settings_alert_iss),
        detail = stringResource(R.string.settings_alert_iss_detail),
        checked = settings.issPasses,
        onCheckedChange = { onToggle(SettingsKeys.ISS_PASSES, it) }
    )
    ToggleRow(
        label = stringResource(R.string.settings_alert_new_moon),
        detail = stringResource(R.string.settings_alert_new_moon_detail),
        checked = settings.newMoonReminder,
        onCheckedChange = { onToggle(SettingsKeys.NEW_MOON_REMINDER, it) }
    )

    ToggleRow(
        label = stringResource(R.string.settings_quiet_hours),
        detail = stringResource(R.string.settings_quiet_hours_detail),
        checked = settings.quietHoursEnabled,
        onCheckedChange = { onToggle(SettingsKeys.QUIET_HOURS_ENABLED, it) }
    )
    if (settings.quietHoursEnabled) {
        QuietHoursRow(
            settings = settings,
            onChange = onQuietHoursChange
        )
    }
}

@Composable
private fun ThresholdRow(threshold: Int, onChange: (Int) -> Unit) {
    var live by remember(threshold) { mutableStateOf(threshold.toFloat()) }
    val label = stringResource(R.string.settings_alert_threshold)
    val value = stringResource(R.string.settings_alert_threshold_value, live.toInt())

    Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = BodySmall.copy(color = TextSecondary))
            Text(text = value, style = BodySmall.copy(color = TextPrimary))
        }
        Slider(
            value = live,
            onValueChange = { live = it },
            onValueChangeFinished = { onChange(live.toInt()) },
            valueRange = 5f..90f,
            steps = 16,
            colors = SliderDefaults.colors(
                thumbColor = AccentAmber,
                activeTrackColor = AccentAmber,
                inactiveTrackColor = Divider
            ),
            modifier = Modifier.semantics { contentDescription = "$label $value" }
        )
    }
}

@Composable
private fun QuietHoursRow(
    settings: AppSettings,
    onChange: (androidx.datastore.preferences.core.Preferences.Key<Int>, Int) -> Unit
) {
    val context = LocalContext.current
    val formatter = remember { DateTimeFormatter.ofPattern("HH:mm") }
    val value = stringResource(
        R.string.settings_quiet_hours_value,
        settings.quietHoursStart.format(formatter),
        settings.quietHoursEnd.format(formatter)
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = value
                role = Role.Button
            }
            .clickable {
                // The platform picker respects the device's 12/24-hour setting and
                // is already familiar, which beats anything hand-rolled here.
                showTimePicker(context, settings.quietHoursStart) { startMinutes ->
                    onChange(SettingsKeys.QUIET_HOURS_START, startMinutes)
                    showTimePicker(context, settings.quietHoursEnd) { endMinutes ->
                        onChange(SettingsKeys.QUIET_HOURS_END, endMinutes)
                    }
                }
            }
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = stringResource(R.string.settings_quiet_hours),
            style = BodySmall.copy(color = TextSecondary)
        )
        Text(text = value, style = BodySmall.copy(color = AccentAmber))
    }
}

// --------------------------------------------------------------- appearance --

@Composable
private fun AppearanceSection(
    settings: AppSettings,
    onToggle: (androidx.datastore.preferences.core.Preferences.Key<Boolean>, Boolean) -> Unit
) {
    SectionHeader(stringResource(R.string.settings_appearance_heading))
    ToggleRow(
        label = stringResource(R.string.settings_field_mode),
        detail = stringResource(R.string.settings_field_mode_detail),
        checked = settings.fieldModeEnabled,
        onCheckedChange = { onToggle(SettingsKeys.FIELD_MODE, it) }
    )
    ToggleRow(
        label = stringResource(R.string.settings_keep_screen_on),
        detail = stringResource(R.string.settings_keep_screen_on_detail),
        checked = settings.keepScreenOn,
        onCheckedChange = { onToggle(SettingsKeys.KEEP_SCREEN_ON, it) }
    )
}

// ----------------------------------------------------------------- language --

@Composable
private fun LanguageSection(
    currentTag: String,
    onSelect: (String) -> Unit
) {
    SectionHeader(stringResource(R.string.settings_language_heading))
    LocaleStore.supportedLanguageTags.forEach { tag ->
        val label = if (tag.isEmpty()) {
            stringResource(R.string.settings_language_system)
        } else {
            LocaleStore.displayName(tag)
        }
        ChoiceRow(
            label = label,
            selected = tag == currentTag,
            onSelect = { onSelect(tag) }
        )
    }
}

// -------------------------------------------------------------------- units --

@Composable
private fun UnitsSection(
    settings: AppSettings,
    onTemperatureUnit: (TemperatureUnit) -> Unit,
    onWindUnit: (WindUnit) -> Unit
) {
    SectionHeader(stringResource(R.string.settings_units_heading))

    SubHeader(stringResource(R.string.settings_temperature_unit))
    ChoiceRow(
        label = stringResource(R.string.settings_unit_celsius),
        selected = settings.temperatureUnit == TemperatureUnit.CELSIUS,
        onSelect = { onTemperatureUnit(TemperatureUnit.CELSIUS) }
    )
    ChoiceRow(
        label = stringResource(R.string.settings_unit_fahrenheit),
        selected = settings.temperatureUnit == TemperatureUnit.FAHRENHEIT,
        onSelect = { onTemperatureUnit(TemperatureUnit.FAHRENHEIT) }
    )

    SubHeader(stringResource(R.string.settings_wind_unit))
    ChoiceRow(
        label = stringResource(R.string.settings_unit_kmh),
        selected = settings.windUnit == WindUnit.KMH,
        onSelect = { onWindUnit(WindUnit.KMH) }
    )
    ChoiceRow(
        label = stringResource(R.string.settings_unit_mph),
        selected = settings.windUnit == WindUnit.MPH,
        onSelect = { onWindUnit(WindUnit.MPH) }
    )
    ChoiceRow(
        label = stringResource(R.string.settings_unit_ms),
        selected = settings.windUnit == WindUnit.MS,
        onSelect = { onWindUnit(WindUnit.MS) }
    )
}

// ------------------------------------------------------------ site accuracy --

@Composable
private fun SiteAccuracySection(onOpenSiteCalibration: () -> Unit) {
    SectionHeader(stringResource(R.string.settings_site_heading))
    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
        Text(
            text = stringResource(R.string.settings_site_detail),
            style = BodySmall.copy(color = TextMuted)
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = onOpenSiteCalibration,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text(stringResource(R.string.settings_site_action))
        }
    }
}

// ------------------------------------------------------------------ support --

/**
 * The only place an ad can appear, and only after a deliberate press.
 *
 * Hidden entirely when the build has no provider, so there is never a button that
 * cannot do what it says.
 */
@Composable
private fun SupportSection(
    supportCount: Int,
    onSupported: () -> Unit
) {
    val provider = remember { SupportProviders.current() }
    if (!provider.isConfigured || !BuildConfig.ADS_ENABLED) return

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isBusy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    val unavailableText = stringResource(R.string.support_unavailable)
    val thanksText = stringResource(R.string.support_thanks)

    SectionDivider()
    SectionHeader(stringResource(R.string.support_heading))

    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
        Text(
            text = stringResource(R.string.support_body),
            style = BodySmall.copy(color = TextMuted)
        )

        if (supportCount > 0) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = AccentGreen.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = stringResource(R.string.support_badge),
                        style = BodySmall.copy(fontSize = 12.sp, color = AccentGreen),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = pluralStringResource(
                        R.plurals.support_count,
                        supportCount,
                        supportCount
                    ),
                    style = BodySmall.copy(fontSize = 12.sp, color = TextMuted)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Button(
            onClick = {
                val activity = context as? Activity ?: return@Button
                if (isBusy) return@Button
                isBusy = true
                message = null
                scope.launch {
                    // Consent first: no ad is requested until the user has had the
                    // chance to decide how their data may be used.
                    val consented = provider.showConsentFormIfRequired(activity)
                    val loaded = consented && provider.prepare(activity)
                    if (!loaded) {
                        message = unavailableText
                        isBusy = false
                        return@launch
                    }
                    when (provider.show(activity)) {
                        RewardedAdProvider.Outcome.Rewarded -> {
                            onSupported()
                            message = thanksText
                        }
                        // Backing out is a legitimate choice and gets no complaint.
                        RewardedAdProvider.Outcome.Dismissed -> message = null
                        is RewardedAdProvider.Outcome.Failed -> message = unavailableText
                    }
                    isBusy = false
                }
            },
            enabled = !isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = AccentAmber,
                contentColor = BackgroundPrimary
            )
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = BackgroundPrimary,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(stringResource(R.string.support_loading))
            } else {
                Text(stringResource(R.string.support_watch_ad))
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.support_consent_note),
            style = BodySmall.copy(fontSize = 11.sp, color = TextMuted)
        )

        message?.let { text ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = text, style = BodySmall.copy(color = AccentGreen))
        }

        if (provider.isPrivacyOptionsRequired()) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    val activity = context as? Activity ?: return@OutlinedButton
                    scope.launch { provider.showPrivacyOptions(activity) }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.support_privacy_options))
            }
        }
    }
}

// -------------------------------------------------------------------- about --

@Composable
private fun AboutSection() {
    SectionHeader(stringResource(R.string.settings_about_heading))
    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
        Text(
            text = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
            style = BodySmall.copy(color = TextSecondary)
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.settings_privacy_detail),
            style = BodySmall.copy(fontSize = 12.sp, color = TextMuted)
        )
    }
}

// ----------------------------------------------------------------- building --

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = SectionLabel,
        modifier = Modifier
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp)
            .semantics { heading() }
    )
}

@Composable
private fun SubHeader(text: String) {
    Text(
        text = text,
        style = LabelUppercase,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 4.dp)
    )
}

@Composable
private fun SectionDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
        color = Divider
    )
}

/**
 * A switch row.
 *
 * The whole row is the target rather than just the switch, which is a 56dp strip
 * instead of a thumb-sized one — the difference between usable and not with cold
 * hands in the dark.
 */
@Composable
private fun ToggleRow(
    label: String,
    detail: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier
            .weight(1f)
            .padding(end = 16.dp)) {
            Text(text = label, style = BodySmall.copy(color = TextPrimary))
            if (detail != null) {
                Text(
                    text = detail,
                    style = BodySmall.copy(fontSize = 12.sp, color = TextMuted),
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 2
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = AccentAmber,
                checkedTrackColor = AccentAmber.copy(alpha = 0.3f),
                uncheckedThumbColor = TextMuted,
                uncheckedTrackColor = Divider
            )
        )
    }
}

/** A single-choice row, announced as a radio button. */
@Composable
private fun ChoiceRow(
    label: String,
    selected: Boolean,
    onSelect: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onSelect
            )
            .padding(horizontal = 20.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            colors = androidx.compose.material3.RadioButtonDefaults.colors(
                selectedColor = AccentAmber,
                unselectedColor = TextMuted
            )
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            style = BodySmall.copy(color = if (selected) TextPrimary else TextSecondary)
        )
    }
}

// ------------------------------------------------------------------ helpers --

private fun hasNotificationPermission(context: android.content.Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

private fun openAppNotificationSettings(context: android.content.Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}

private fun showTimePicker(
    context: android.content.Context,
    initial: LocalTime,
    onPicked: (Int) -> Unit
) {
    TimePickerDialog(
        context,
        { _, hour, minute -> onPicked(hour * 60 + minute) },
        initial.hour,
        initial.minute,
        android.text.format.DateFormat.is24HourFormat(context)
    ).show()
}
