package com.example.data.backup

import android.content.Context
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.File

/**
 * Crash-safe draft recovery (A10): writes an atomic temp file on every edit
 * and removes it once the note is cleanly persisted or exited blank.
 */
object DraftRecoveryManager {
    private const val DRAFT_FILE = "active_editor_draft.json"
    private const val DRAFT_TMP_FILE = "active_editor_draft.json.tmp"
    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val adapter = moshi.adapter(DraftRecoveryData::class.java)

    @Synchronized
    fun saveDraft(context: Context, draft: DraftRecoveryData) {
        runCatching {
            val tmp = File(context.filesDir, DRAFT_TMP_FILE)
            val target = File(context.filesDir, DRAFT_FILE)
            tmp.writeText(adapter.toJson(draft), Charsets.UTF_8)
            if (target.exists()) target.delete()
            tmp.renameTo(target)
        }
    }

    @Synchronized
    fun loadDraft(context: Context): DraftRecoveryData? {
        return runCatching {
            val file = File(context.filesDir, DRAFT_FILE)
            if (!file.exists()) return null
            adapter.fromJson(file.readText(Charsets.UTF_8))
        }.getOrNull()
    }

    @Synchronized
    fun clearDraft(context: Context) {
        runCatching {
            File(context.filesDir, DRAFT_FILE).delete()
            File(context.filesDir, DRAFT_TMP_FILE).delete()
        }
    }
}
