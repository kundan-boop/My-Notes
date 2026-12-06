package com.example.ui.components

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReminderPickerDialog(
    initialTimeMs: Long?,
    initialRepeatRule: String,
    initialCustomDays: String,
    onConfirm: (timeMs: Long, repeatRule: String, customDays: String) -> Unit,
    onClearReminder: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val defaultTime = remember(initialTimeMs) {
        if (initialTimeMs != null && initialTimeMs > System.currentTimeMillis()) initialTimeMs
        else Calendar.getInstance().apply {
            add(Calendar.HOUR_OF_DAY, 1)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
        }.timeInMillis
    }

    var selectedTimeMs by remember { mutableLongStateOf(defaultTime) }
    var repeatRule by remember { mutableStateOf(initialRepeatRule.ifBlank { "none" }) }
    var selectedCustomDays by remember {
        mutableStateOf(
            initialCustomDays.split(",")
                .mapNotNull { it.trim().toIntOrNull() }
                .toSet()
        )
    }

    val dateStr = remember(selectedTimeMs) {
        SimpleDateFormat("EEE, MMM dd, yyyy", Locale.getDefault()).format(Date(selectedTimeMs))
    }
    val timeStr = remember(selectedTimeMs) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(selectedTimeMs))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("Schedule Reminder") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val cal = Calendar.getInstance().apply { timeInMillis = selectedTimeMs }
                            DatePickerDialog(
                                context,
                                { _, y, m, d ->
                                    cal.set(Calendar.YEAR, y)
                                    cal.set(Calendar.MONTH, m)
                                    cal.set(Calendar.DAY_OF_MONTH, d)
                                    selectedTimeMs = cal.timeInMillis
                                },
                                cal.get(Calendar.YEAR),
                                cal.get(Calendar.MONTH),
                                cal.get(Calendar.DAY_OF_MONTH)
                            ).show()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.CalendarToday, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(dateStr, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            val cal = Calendar.getInstance().apply { timeInMillis = selectedTimeMs }
                            TimePickerDialog(
                                context,
                                { _, h, min ->
                                    cal.set(Calendar.HOUR_OF_DAY, h)
                                    cal.set(Calendar.MINUTE, min)
                                    cal.set(Calendar.SECOND, 0)
                                    selectedTimeMs = cal.timeInMillis
                                },
                                cal.get(Calendar.HOUR_OF_DAY),
                                cal.get(Calendar.MINUTE),
                                true
                            ).show()
                        }
                    ) {
                        Icon(Icons.Default.Schedule, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(timeStr)
                    }
                }

                Text(
                    "Repeat",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        "none" to "Once",
                        "daily" to "Daily",
                        "weekly" to "Weekly",
                        "monthly" to "Monthly",
                        "custom" to "Custom"
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = repeatRule == key,
                            onClick = { repeatRule = key },
                            label = { Text(label) }
                        )
                    }
                }

                if (repeatRule == "custom") {
                    Text(
                        "Repeat on days:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val days = listOf(
                            Calendar.SUNDAY to "Sun",
                            Calendar.MONDAY to "Mon",
                            Calendar.TUESDAY to "Tue",
                            Calendar.WEDNESDAY to "Wed",
                            Calendar.THURSDAY to "Thu",
                            Calendar.FRIDAY to "Fri",
                            Calendar.SATURDAY to "Sat"
                        )
                        days.forEach { (dayConst, label) ->
                            val isSelected = selectedCustomDays.contains(dayConst)
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    selectedCustomDays = if (isSelected) selectedCustomDays - dayConst
                                    else selectedCustomDays + dayConst
                                },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                if (initialTimeMs != null && onClearReminder != null) {
                    Spacer(Modifier.height(4.dp))
                    TextButton(onClick = {
                        onClearReminder()
                        onDismiss()
                    }) {
                        Text("Remove Existing Reminder", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val customStr = selectedCustomDays.sorted().joinToString(",")
                    onConfirm(selectedTimeMs, repeatRule, customStr)
                    onDismiss()
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
