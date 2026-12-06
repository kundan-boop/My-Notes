package com.example.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.local.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == "android.intent.action.QUICKBOOT_POWERON" ||
            intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val db = AppDatabase.getDatabase(context)
                    val allWithReminders = db.noteDao().getAllNotesForBackup()
                        .filter { !it.isTrashed && !it.isArchived && it.reminderAt != null }

                    val now = System.currentTimeMillis()
                    allWithReminders.forEach { note ->
                        val time = note.reminderAt ?: return@forEach
                        if (time > now) {
                            ReminderScheduler.scheduleReminder(context, note, time)
                        } else if (note.reminderRepeat != "none") {
                            val next = ReminderScheduler.computeNextOccurrence(time, note.reminderRepeat, note.reminderCustomDays)
                            if (next != null) {
                                db.noteDao().insertNote(note.copy(reminderAt = next))
                                ReminderScheduler.scheduleReminder(context, note, next)
                            }
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
