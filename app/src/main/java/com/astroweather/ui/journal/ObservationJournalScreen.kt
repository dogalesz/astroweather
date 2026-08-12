package com.astroweather.ui.journal

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astroweather.data.local.ObservationJournalStore
import com.astroweather.data.model.AstroForecast
import com.astroweather.data.model.ObservationJournalEntry
import com.astroweather.ui.theme.*
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun ObservationJournalScreen(
    forecast: AstroForecast?,
    onBack: () -> Unit
) {
    val context = LocalContext.current.applicationContext
    val store = remember(context) { ObservationJournalStore(context) }
    val entries by store.entries.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var editingEntry by remember { mutableStateOf<ObservationJournalEntry?>(null) }
    var showNewEntry by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundPrimary)
    ) {
        JournalTopBar(onBack = onBack)

        if (entries.isEmpty()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Your observation journal is empty",
                    style = TitleLarge,
                    modifier = Modifier.semantics { heading() }
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Save the forecast, your targets, and field notes together after a session.",
                    style = BodySmall.copy(color = TextSecondary)
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 720.dp)
                    .align(Alignment.CenterHorizontally),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(entries, key = { it.id }) { entry ->
                    JournalEntryCard(entry = entry, onClick = { editingEntry = entry })
                }
            }
        }

        Button(
            onClick = { showNewEntry = true },
            enabled = forecast != null,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = AccentAmber,
                contentColor = BackgroundPrimary
            )
        ) {
            Text(if (forecast == null) "forecast needed to log tonight" else "log tonight's session")
        }
    }

    val draft = when {
        editingEntry != null -> editingEntry
        showNewEntry -> forecast?.let(ObservationJournalEntry::prefilled)
        else -> null
    }
    if (draft != null) {
        JournalEntryDialog(
            entry = draft,
            isNew = editingEntry == null,
            onSave = { updated ->
                scope.launch { store.append(updated) }
                editingEntry = null
                showNewEntry = false
            },
            onDelete = if (editingEntry != null) {
                {
                    scope.launch { store.delete(draft.id) }
                    editingEntry = null
                }
            } else null,
            onDismiss = {
                editingEntry = null
                showNewEntry = false
            }
        )
    }
}

@Composable
private fun JournalTopBar(onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(
            onClick = onBack,
            modifier = Modifier.heightIn(min = 48.dp)
        ) {
            Text("← back", color = AccentAmber)
        }
        Text(
            text = "observation journal",
            style = TitleLarge,
            modifier = Modifier
                .padding(start = 8.dp)
                .semantics { heading() }
        )
    }
}

@Composable
private fun JournalEntryCard(
    entry: ObservationJournalEntry,
    onClick: () -> Unit
) {
    val observedAt = remember(entry.observedAtEpochMillis) {
        Instant.ofEpochMilli(entry.observedAtEpochMillis)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy · HH:mm"))
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(BackgroundCard, RoundedCornerShape(14.dp))
            .semantics(mergeDescendants = true) { role = Role.Button }
            .clickable(onClick = onClick)
            .padding(16.dp)
    ) {
        Text(entry.title, style = BodySmall.copy(fontSize = 16.sp, color = TextPrimary))
        Spacer(Modifier.height(3.dp))
        Text(observedAt, style = MonoData.copy(fontSize = 12.sp, color = TextMuted))
        Spacer(Modifier.height(10.dp))
        Text(
            "${entry.forecastCloudPercent}% cloud · seeing ${entry.forecastSeeingScore}/5 · moon ${entry.forecastMoonPercent}%",
            style = MonoData.copy(fontSize = 12.sp, color = TextSecondary)
        )
        Text(
            "window ${entry.bestWindowStart}–${entry.bestWindowEnd} · confidence ${entry.forecastConfidenceLabel}",
            style = MonoData.copy(fontSize = 12.sp, color = TextSecondary)
        )
        if (entry.notes.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(entry.notes, style = BodySmall.copy(color = TextSecondary), maxLines = 3)
        }
    }
}

@Composable
private fun JournalEntryDialog(
    entry: ObservationJournalEntry,
    isNew: Boolean,
    onSave: (ObservationJournalEntry) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    var title by remember(entry.id) { mutableStateOf(entry.title) }
    var notes by remember(entry.id) { mutableStateOf(entry.notes) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "Log observing session" else "Edit journal entry") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("field notes") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Forecast snapshot: ${entry.forecastCloudPercent}% cloud, seeing ${entry.forecastSeeingScore}/5, ${entry.bestWindowStart}–${entry.bestWindowEnd}",
                    style = MonoData.copy(fontSize = 11.sp, color = TextSecondary)
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(entry.copy(title = title.trim(), notes = notes.trim())) },
                enabled = title.isNotBlank()
            ) { Text("save") }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) { Text("delete", color = AccentRed) }
                }
                TextButton(onClick = onDismiss) { Text("cancel") }
            }
        },
        containerColor = BackgroundSurface,
        textContentColor = TextPrimary,
        titleContentColor = TextPrimary
    )
}
