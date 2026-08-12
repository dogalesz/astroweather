package com.astroweather.ui.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astroweather.data.local.NotificationSettings
import com.astroweather.data.local.NotificationSettingsKeys
import com.astroweather.data.local.NotificationSettingsStore
import com.astroweather.ui.theme.*
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsBottomSheet(
    onDismiss: () -> Unit,
    onOpenSiteCalibration: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val store = remember { NotificationSettingsStore(context) }
    val scope = rememberCoroutineScope()
    val settings by store.settings.collectAsState(initial = NotificationSettings())
    var notificationPermissionGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> notificationPermissionGranted = granted }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = BackgroundPrimary,
        contentColor = TextPrimary,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 8.dp)
                    .width(32.dp)
                    .height(4.dp)
                    .background(Divider, shape = MaterialTheme.shapes.small)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            Text(
                text = "NOTIFICATIONS",
                style = LabelUppercase,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            if (!notificationPermissionGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Text(
                    text = "Android is currently blocking notification delivery.",
                    style = MonoData.copy(fontSize = 12.sp, color = TextSecondary)
                )
                FilledTonalButton(
                    onClick = {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .padding(vertical = 6.dp)
                ) {
                    Text("allow notifications")
                }
            }

            SettingsToggleRow(
                label = "clear sky alerts",
                checked = settings.clearSkyAlerts,
                onCheckedChange = {
                    scope.launch { store.update(NotificationSettingsKeys.CLEAR_SKY_ALERTS, it) }
                }
            )

            SettingsToggleRow(
                label = "good seeing alerts",
                checked = settings.goodSeeingAlerts,
                onCheckedChange = {
                    scope.launch { store.update(NotificationSettingsKeys.GOOD_SEEING_ALERTS, it) }
                }
            )

            SettingsToggleRow(
                label = "ISS passes",
                checked = settings.issPasses,
                onCheckedChange = {
                    scope.launch { store.update(NotificationSettingsKeys.ISS_PASSES, it) }
                }
            )

            SettingsToggleRow(
                label = "events & showers",
                checked = settings.eventsShowers,
                onCheckedChange = {
                    scope.launch { store.update(NotificationSettingsKeys.EVENTS_SHOWERS, it) }
                }
            )

            SettingsToggleRow(
                label = "new moon reminder",
                checked = settings.newMoonReminder,
                onCheckedChange = {
                    scope.launch { store.update(NotificationSettingsKeys.NEW_MOON_REMINDER, it) }
                }
            )

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 16.dp),
                color = Divider
            )

            Text(
                text = "APPEARANCE",
                style = LabelUppercase,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            SettingsToggleRow(
                label = "red-light field mode",
                checked = settings.fieldModeEnabled,
                onCheckedChange = {
                    scope.launch { store.update(NotificationSettingsKeys.FIELD_MODE, it) }
                }
            )

            Text(
                text = "uses a dim red palette to preserve night vision",
                style = MonoData.copy(fontSize = 11.sp, color = TextSecondary),
                modifier = Modifier.padding(end = 64.dp)
            )

            if (onOpenSiteCalibration != null) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 16.dp),
                    color = Divider
                )
                Text(
                    text = "LOCAL FORECAST LEARNING",
                    style = LabelUppercase,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                Text(
                    text = "Compare the forecast with what you observe. Reports stay on this device and tune this site over time.",
                    style = MonoData.copy(fontSize = 12.sp, color = TextSecondary)
                )
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenSiteCalibration()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .padding(top = 10.dp)
                ) {
                    Text("record actual conditions")
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    label: String,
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
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MonoData.copy(fontSize = 13.sp, color = TextSecondary)
        )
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
