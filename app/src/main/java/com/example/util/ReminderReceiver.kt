package com.example.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.data.local.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_DISMISS_REMINDER = "com.example.ACTION_DISMISS_REMINDER"
        const val ACTION_DONE_REMINDER = "com.example.ACTION_DONE_REMINDER"
        const val ACTION_SNOOZE_10M = "com.example.ACTION_SNOOZE_10M"
        const val ACTION_SNOOZE_1H = "com.example.ACTION_SNOOZE_1H"
        const val ACTION_SNOOZE_TOMORROW = "com.example.ACTION_SNOOZE_TOMORROW"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        when (intent.action) {
            ACTION_DISMISS_REMINDER -> {
                val notifId = intent.getIntExtra("NOTIFICATION_ID", 0)
                if (notifId != 0) notificationManager.cancel(notifId)
                return
            }
            ACTION_DONE_REMINDER -> {
                val noteId = intent.getStringExtra("NOTE_ID") ?: return
                val notifId = intent.getIntExtra("NOTIFICATION_ID", noteId.hashCode())
                notificationManager.cancel(notifId)
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val db = AppDatabase.getDatabase(context)
                        val note = db.noteDao().getNoteByIdSync(noteId)
                        if (note != null) {
                            val nextTime = if (note.reminderRepeat != "none") {
                                ReminderScheduler.computeNextOccurrence(
                                    baseTimeMs = note.reminderAt ?: System.currentTimeMillis(),
                                    repeatRule = note.reminderRepeat,
                                    customDays = note.reminderCustomDays
                                )
                            } else null

                            db.noteDao().insertNote(note.copy(reminderAt = nextTime, updatedAt = System.currentTimeMillis()))
                            if (nextTime != null) {
                                ReminderScheduler.scheduleReminder(context, note, nextTime)
                            } else {
                                ReminderScheduler.cancelReminder(context, noteId)
                            }
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
                return
            }
            ACTION_SNOOZE_10M, ACTION_SNOOZE_1H, ACTION_SNOOZE_TOMORROW -> {
                val noteId = intent.getStringExtra("NOTE_ID") ?: return
                val notifId = intent.getIntExtra("NOTIFICATION_ID", noteId.hashCode())
                notificationManager.cancel(notifId)
                val snoozeTime = when (intent.action) {
                    ACTION_SNOOZE_10M -> ReminderScheduler.snoozeMinutesFromNow(10)
                    ACTION_SNOOZE_1H -> ReminderScheduler.snoozeMinutesFromNow(60)
                    else -> ReminderScheduler.tomorrowMorningMillis()
                }
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val db = AppDatabase.getDatabase(context)
                        val note = db.noteDao().getNoteByIdSync(noteId)
                        if (note != null) {
                            val updated = note.copy(reminderAt = snoozeTime, updatedAt = System.currentTimeMillis())
                            db.noteDao().insertNote(updated)
                            ReminderScheduler.scheduleReminder(context, updated, snoozeTime)
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
                return
            }
        }

        val noteId = intent.getStringExtra("NOTE_ID") ?: return
        val noteTitle = intent.getStringExtra("NOTE_TITLE") ?: "Note Reminder"
        val rawSnippet = intent.getStringExtra("NOTE_SNIPPET") ?: ""
        val noteSnippet = RichTextRenderer.stripHtml(rawSnippet).trim()
        val notifId = noteId.hashCode()

        val channelId = "mynotes_reminders_channel_persistent"
        val defaultSoundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val audioAttributes = AudioAttributes.Builder()
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                .build()

            val channel = NotificationChannel(
                channelId,
                "Note Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Active notifications requiring manual acknowledgment for scheduled note reminders"
                enableLights(true)
                enableVibration(true)
                setSound(defaultSoundUri, audioAttributes)
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            }
            notificationManager.createNotificationChannel(channel)
        }

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("OPEN_NOTE_ID", noteId)
        }
        val pendingOpenIntent = PendingIntent.getActivity(
            context,
            notifId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        fun actionPendingIntent(action: String, reqOffset: Int): PendingIntent {
            val i = Intent(context, ReminderReceiver::class.java).apply {
                this.action = action
                putExtra("NOTE_ID", noteId)
                putExtra("NOTIFICATION_ID", notifId)
            }
            return PendingIntent.getBroadcast(
                context,
                notifId + reqOffset,
                i,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val displayText = if (noteSnippet.isNotBlank()) noteSnippet else "Scheduled reminder for this note"
        val displayTitle = if (noteTitle.isNotBlank()) noteTitle else "Note Reminder"

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(displayTitle)
            .setContentText(displayText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(displayText))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setSound(defaultSoundUri)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setOngoing(false)
            .setAutoCancel(false) // Requires manual Done / Snooze / Dismiss action
            .setContentIntent(pendingOpenIntent)
            .addAction(android.R.drawable.ic_menu_agenda, "Done", actionPendingIntent(ACTION_DONE_REMINDER, 1001))
            .addAction(android.R.drawable.ic_menu_recent_history, "Snooze 10m", actionPendingIntent(ACTION_SNOOZE_10M, 1002))
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Snooze 1h", actionPendingIntent(ACTION_SNOOZE_1H, 1003))
            .build()

        notificationManager.notify(notifId, notification)
    }
}
