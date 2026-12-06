package com.example.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.MainActivity
import com.example.data.local.NoteEntity
import java.util.Calendar
import java.util.concurrent.TimeUnit

object ReminderScheduler {

    fun scheduleReminder(context: Context, note: NoteEntity, timeMs: Long) {
        scheduleReminder(
            context = context,
            noteId = note.id,
            title = if (note.isProtected) "Protected Note" else note.title,
            content = if (note.isProtected) "Scheduled reminder" else note.content,
            timeMs = timeMs,
            repeatRule = note.reminderRepeat,
            customDays = note.reminderCustomDays
        )
    }

    fun scheduleReminder(
        context: Context,
        noteId: String,
        title: String,
        content: String,
        timeMs: Long,
        repeatRule: String = "none",
        customDays: String = ""
    ) {
        if (timeMs <= System.currentTimeMillis()) return

        // Always cancel existing pending alarm first to prevent duplicates
        cancelReminder(context, noteId)

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra("NOTE_ID", noteId)
            putExtra("NOTE_TITLE", title)
            putExtra("NOTE_SNIPPET", content.take(150))
            putExtra("REPEAT_RULE", repeatRule)
            putExtra("CUSTOM_DAYS", customDays)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            noteId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val showIntent = Intent(context, MainActivity::class.java).apply {
            putExtra("OPEN_NOTE_ID", noteId)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val showPendingIntent = PendingIntent.getActivity(
            context,
            noteId.hashCode(),
            showIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    val alarmClockInfo = AlarmManager.AlarmClockInfo(timeMs, showPendingIntent)
                    alarmManager.setAlarmClock(alarmClockInfo, pendingIntent)
                } else {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, timeMs, pendingIntent)
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val alarmClockInfo = AlarmManager.AlarmClockInfo(timeMs, showPendingIntent)
                alarmManager.setAlarmClock(alarmClockInfo, pendingIntent)
            } else {
                alarmManager.setExact(AlarmManager.RTC_WAKEUP, timeMs, pendingIntent)
            }
        }
    }

    fun cancelReminder(context: Context, noteId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            noteId.hashCode(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    fun computeNextOccurrence(baseTimeMs: Long, repeatRule: String, customDays: String = ""): Long? {
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance().apply { timeInMillis = maxOf(baseTimeMs, now) }

        return when (repeatRule.lowercase()) {
            "daily" -> {
                val next = Calendar.getInstance().apply { timeInMillis = baseTimeMs }
                while (next.timeInMillis <= now) {
                    next.add(Calendar.DAY_OF_YEAR, 1)
                }
                next.timeInMillis
            }
            "weekly" -> {
                val next = Calendar.getInstance().apply { timeInMillis = baseTimeMs }
                while (next.timeInMillis <= now) {
                    next.add(Calendar.WEEK_OF_YEAR, 1)
                }
                next.timeInMillis
            }
            "monthly" -> {
                val next = Calendar.getInstance().apply { timeInMillis = baseTimeMs }
                while (next.timeInMillis <= now) {
                    next.add(Calendar.MONTH, 1)
                }
                next.timeInMillis
            }
            "custom" -> {
                val daysSet = customDays.split(",")
                    .mapNotNull { it.trim().toIntOrNull() }
                    .filter { it in Calendar.SUNDAY..Calendar.SATURDAY }
                    .toSet()
                if (daysSet.isEmpty()) return null
                val next = Calendar.getInstance().apply {
                    timeInMillis = baseTimeMs
                    if (timeInMillis <= now) {
                        val templateHour = get(Calendar.HOUR_OF_DAY)
                        val templateMin = get(Calendar.MINUTE)
                        timeInMillis = now
                        set(Calendar.HOUR_OF_DAY, templateHour)
                        set(Calendar.MINUTE, templateMin)
                        set(Calendar.SECOND, 0)
                        if (timeInMillis <= now) add(Calendar.DAY_OF_YEAR, 1)
                    }
                }
                for (i in 0..14) {
                    if (daysSet.contains(next.get(Calendar.DAY_OF_WEEK)) && next.timeInMillis > now) {
                        return next.timeInMillis
                    }
                    next.add(Calendar.DAY_OF_YEAR, 1)
                }
                null
            }
            else -> null
        }
    }

    fun tomorrowMorningMillis(): Long {
        return Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun snoozeMinutesFromNow(minutes: Long): Long = System.currentTimeMillis() + TimeUnit.MINUTES.toMillis(minutes)
}
