package com.astroweather.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astroweather.data.local.NotificationSettings
import com.astroweather.data.local.NotificationSettingsKeys
import com.astroweather.data.local.NotificationSettingsStore
import com.astroweather.ui.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsBottomSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val store = remember { NotificationSettingsStore(context) }
    val scope = rememberCoroutineScope()
    val settings by store.settings.collectAsState(initial = NotificationSettings())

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
            .height(44.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MonoData.copy(fontSize = 13.sp, color = TextSecondary)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = AccentAmber,
                checkedTrackColor = AccentAmber.copy(alpha = 0.3f),
                uncheckedThumbColor = TextMuted,
                uncheckedTrackColor = Divider
            )
        )
    }
}
