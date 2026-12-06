package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.NoteEntity
import com.example.ui.components.ReminderPickerDialog
import com.example.ui.viewmodel.NotesViewModel
import com.example.util.ReminderScheduler
import com.example.util.RichTextRenderer
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RemindersScreen(
    viewModel: NotesViewModel,
    onNoteClick: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val reminders by viewModel.allReminders.collectAsState()
    var isAgendaMode by remember { mutableStateOf(true) }
    var selectedDayKey by remember { mutableStateOf<String?>(null) }
    var noteForReminderEdit by remember { mutableStateOf<NoteEntity?>(null) }
    var hasNavigatedBack by remember { mutableStateOf(false) }
    val safeBack: () -> Unit = {
        if (!hasNavigatedBack) {
            hasNavigatedBack = true
            onBack()
        }
    }
    BackHandler(onBack = safeBack)

    val dayKeyFmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    val dayShortFmt = remember { SimpleDateFormat("EEE", Locale.getDefault()) }
    val dayNumFmt = remember { SimpleDateFormat("d", Locale.getDefault()) }
    val timeFmt = remember { SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()) }

    val groupedByAgenda = remember(reminders, selectedDayKey) {
        val todayCal = Calendar.getInstance()
        val todayKey = dayKeyFmt.format(todayCal.time)
        val tomorrowCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }
        val tomorrowKey = dayKeyFmt.format(tomorrowCal.time)
        val now = System.currentTimeMillis()

        val filtered = if (selectedDayKey != null) {
            reminders.filter { it.reminderAt != null && dayKeyFmt.format(Date(it.reminderAt)) == selectedDayKey }
        } else {
            reminders
        }

        filtered.groupBy { note ->
            val t = note.reminderAt ?: 0L
            val k = dayKeyFmt.format(Date(t))
            when {
                t < now -> "Overdue"
                k == todayKey -> "Today"
                k == tomorrowKey -> "Tomorrow"
                else -> SimpleDateFormat("EEEE, MMM dd", Locale.getDefault()).format(Date(t))
            }
        }
    }

    val calendarStripDays = remember(reminders) {
        val countsByDay = reminders.mapNotNull { it.reminderAt }.groupingBy { dayKeyFmt.format(Date(it)) }.eachCount()
        (0..13).map { offset ->
            val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, offset) }
            val key = dayKeyFmt.format(c.time)
            Triple(key, c.time, countsByDay[key] ?: 0)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Reminders",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                },
                navigationIcon = {
                    IconButton(onClick = safeBack, modifier = Modifier.testTag("reminders_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            isAgendaMode = !isAgendaMode
                            selectedDayKey = null
                        },
                        modifier = Modifier.testTag("reminders_view_toggle")
                    ) {
                        Icon(
                            imageVector = if (isAgendaMode) Icons.AutoMirrored.Filled.List else Icons.Default.CalendarMonth,
                            contentDescription = if (isAgendaMode) "Switch to List View" else "Switch to Calendar Agenda"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
        ) {
            if (isAgendaMode) {
                // Interactive 14-day Calendar Agenda Strip
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(calendarStripDays, key = { it.first }) { (key, date, count) ->
                        val isSelected = selectedDayKey == key
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    selectedDayKey = if (isSelected) null else key
                                }
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = dayShortFmt.format(date),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = dayNumFmt.format(date),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                count > 0 && isSelected -> MaterialTheme.colorScheme.onPrimary
                                                count > 0 -> MaterialTheme.colorScheme.primary
                                                else -> androidx.compose.ui.graphics.Color.Transparent
                                            }
                                        )
                                )
                            }
                        }
                    }
                }
            }

            if (reminders.isEmpty() || groupedByAgenda.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                            modifier = Modifier.size(72.dp)
                        )
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = if (selectedDayKey != null) "No reminders on this day" else "No Upcoming Reminders",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = if (selectedDayKey != null) "Tap the selected date again to view all upcoming reminders."
                            else "Schedule reminders inside any note to get notified on time.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.outline,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (isAgendaMode) {
                        groupedByAgenda.forEach { (sectionTitle, sectionNotes) ->
                            item(key = "header_$sectionTitle") {
                                Text(
                                    text = sectionTitle.uppercase(),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (sectionTitle == "Overdue") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                                )
                            }
                            items(sectionNotes, key = { it.id }) { note ->
                                ReminderItemCard(
                                    note = note,
                                    timeLabel = note.reminderAt?.let { timeFmt.format(Date(it)) } ?: "",
                                    onOpen = { onNoteClick(note.id) },
                                    onDone = { viewModel.markReminderDone(context, note) },
                                    onSnooze1h = { viewModel.snoozeReminder(context, note, ReminderScheduler.snoozeMinutesFromNow(60)) },
                                    onEdit = { noteForReminderEdit = note }
                                )
                            }
                        }
                    } else {
                        items(reminders, key = { it.id }) { note ->
                            ReminderItemCard(
                                note = note,
                                timeLabel = note.reminderAt?.let { timeFmt.format(Date(it)) } ?: "",
                                onOpen = { onNoteClick(note.id) },
                                onDone = { viewModel.markReminderDone(context, note) },
                                onSnooze1h = { viewModel.snoozeReminder(context, note, ReminderScheduler.snoozeMinutesFromNow(60)) },
                                onEdit = { noteForReminderEdit = note }
                            )
                        }
                    }
                }
            }
        }
    }

    noteForReminderEdit?.let { target ->
        ReminderPickerDialog(
            initialTimeMs = target.reminderAt,
            initialRepeatRule = target.reminderRepeat,
            initialCustomDays = target.reminderCustomDays,
            onConfirm = { newTime, repeat, customDays ->
                viewModel.setReminder(context, target, newTime, repeat, customDays)
            },
            onClearReminder = {
                viewModel.setReminder(context, target, null)
            },
            onDismiss = { noteForReminderEdit = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReminderItemCard(
    note: NoteEntity,
    timeLabel: String,
    onOpen: () -> Unit,
    onDone: () -> Unit,
    onSnooze1h: () -> Unit,
    onEdit: () -> Unit
) {
    val isOverdue = (note.reminderAt ?: Long.MAX_VALUE) < System.currentTimeMillis()
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isOverdue) {
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpen() }
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (note.isProtected) "Protected Note" else note.title.ifBlank { "Untitled Note" },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = CircleShape,
                    color = if (isOverdue) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (note.reminderRepeat != "none") Icons.Default.Repeat else Icons.Default.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                            tint = if (isOverdue) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = buildString {
                                append(timeLabel)
                                if (note.reminderRepeat != "none") append(" • ${note.reminderRepeat}")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isOverdue) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            if (!note.isProtected) {
                val snippet = RichTextRenderer.stripHtml(note.content).trim()
                if (snippet.isNotBlank()) {
                    Text(
                        text = snippet,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilledTonalButton(onClick = onDone) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Done")
                }
                OutlinedButton(onClick = onSnooze1h) {
                    Icon(Icons.Default.Snooze, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Snooze 1h")
                }
                TextButton(onClick = onEdit) {
                    Text("Reschedule")
                }
            }
        }
    }
}
