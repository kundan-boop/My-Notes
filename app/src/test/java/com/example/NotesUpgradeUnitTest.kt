package com.example

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.BackupCrypto
import com.example.data.backup.BackupSerializer
import com.example.data.local.AppDatabase
import com.example.data.local.FolderEntity
import com.example.data.local.NoteEntity
import com.example.data.local.TagEntity
import com.example.data.repository.SettingsRepository
import com.example.ui.theme.AppAccentColors
import com.example.util.ReminderScheduler
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NotesUpgradeUnitTest {

    @Test
    fun `backup crypto encrypt and decrypt round trip and reject wrong passphrase`() {
        val secretPayload = "Sensitive backup JSON payload 🚀".toByteArray(Charsets.UTF_8)
        val passphrase = "correct-horse-battery-staple"
        val blob = BackupCrypto.encryptWithPassphrase(secretPayload, passphrase)

        val decrypted = BackupCrypto.decryptWithPassphrase(
            blob.saltBase64,
            blob.ivBase64,
            blob.cipherBase64,
            passphrase
        )
        assertEquals(String(secretPayload, Charsets.UTF_8), String(decrypted, Charsets.UTF_8))

        val wrongResult = runCatching {
            BackupCrypto.decryptWithPassphrase(
                blob.saltBase64,
                blob.ivBase64,
                blob.cipherBase64,
                "wrong-passphrase"
            )
        }
        assertTrue(wrongResult.isFailure)
    }

    @Test
    fun `protected note crypto seals content and rejects wrong password`() {
        val sealed = BackupCrypto.encryptProtectedNote(
            title = "Bank Vault PIN",
            content = "Top secret code 987654",
            checklistJson = "[]",
            password = "note-secret-password"
        )
        assertNull(
            BackupCrypto.decryptProtectedNote(
                sealed.saltBase64,
                sealed.ivBase64,
                sealed.cipherBase64,
                "wrong-password"
            )
        )
        val unsealed = BackupCrypto.decryptProtectedNote(
            sealed.saltBase64,
            sealed.ivBase64,
            sealed.cipherBase64,
            "note-secret-password"
        )
        assertNotNull(unsealed)
        assertEquals("Bank Vault PIN", unsealed?.title)
        assertEquals("Top secret code 987654", unsealed?.content)
    }

    @Test
    fun `backup serializer seals protected notes detects checksum tampering and supports passphrase`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val settingsRepo = SettingsRepository(context)
        val normalNote = NoteEntity(
            id = "n1",
            title = "Shopping List",
            content = "Milk and eggs",
            folderId = "f1"
        )
        val protectedNote = NoteEntity(
            id = "n2",
            title = "SecretDiaryTitle",
            content = "UltraSecretDiaryBodyContent",
            isProtected = true,
            protectedPassword = "vault-password"
        )
        val folder = FolderEntity(id = "f1", name = "Personal")
        val tag = TagEntity(name = "errands")

        val pkg = BackupSerializer.buildBackupPackage(
            context = context,
            notes = listOf(normalNote, protectedNote),
            tags = listOf(tag),
            settingsRepo = settingsRepo,
            passphrase = null,
            folders = listOf(folder)
        )

        assertTrue(BackupSerializer.isAppBackupFileName(pkg.fileName))
        val rawJson = String(pkg.bytes, Charsets.UTF_8)
        // Protected note plaintext and password must NEVER appear in plain text inside backup
        assertFalse(rawJson.contains("SecretDiaryTitle"))
        assertFalse(rawJson.contains("UltraSecretDiaryBodyContent"))
        assertFalse(rawJson.contains("vault-password"))

        // Clean inspection verifies checksum
        val preview = BackupSerializer.inspectBackupBytes(pkg.fileName, pkg.bytes).getOrThrow()
        assertTrue(preview.checksumValid)
        assertEquals(2, preview.noteCount)
        assertEquals(1, preview.folderCount)

        // Tampering payload invalidates SHA-256 checksum
        val tamperedBytes = rawJson.replace("Shopping List", "Tampered List").toByteArray(Charsets.UTF_8)
        val tamperedPreview = BackupSerializer.inspectBackupBytes(pkg.fileName, tamperedBytes).getOrThrow()
        assertFalse(tamperedPreview.checksumValid)

        // Encrypted backup flow
        val encPkg = BackupSerializer.buildBackupPackage(
            context = context,
            notes = listOf(normalNote),
            tags = listOf(tag),
            settingsRepo = settingsRepo,
            passphrase = "backup-lock-passphrase",
            folders = listOf(folder)
        )
        val previewLocked = BackupSerializer.inspectBackupBytes(encPkg.fileName, encPkg.bytes).getOrThrow()
        assertTrue(previewLocked.needsPassphrase)

        val previewWrong = BackupSerializer.inspectBackupBytes(encPkg.fileName, encPkg.bytes, "bad-pass")
        assertTrue(previewWrong.isFailure)

        val previewOk = BackupSerializer.inspectBackupBytes(encPkg.fileName, encPkg.bytes, "backup-lock-passphrase").getOrThrow()
        assertFalse(previewOk.needsPassphrase)
        assertTrue(previewOk.checksumValid)
        assertEquals(1, previewOk.noteCount)
    }

    @Test
    fun `database migration 3 to 4 preserves notes and creates phase B tables`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_test_3_4.db"
        context.deleteDatabase(dbName)

        val callback = object : SupportSQLiteOpenHelper.Callback(3) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE notes (
                        id TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        content TEXT NOT NULL,
                        type TEXT NOT NULL,
                        checklistJson TEXT NOT NULL,
                        colorHex TEXT NOT NULL,
                        tagsJson TEXT NOT NULL,
                        isPinned INTEGER NOT NULL,
                        isArchived INTEGER NOT NULL,
                        isTrashed INTEGER NOT NULL,
                        trashedAt INTEGER,
                        reminderAt INTEGER,
                        attachmentsJson TEXT NOT NULL,
                        audioPath TEXT,
                        audioDurationMs INTEGER NOT NULL,
                        isProtected INTEGER NOT NULL DEFAULT 0,
                        protectedPassword TEXT,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE TABLE tags (name TEXT NOT NULL PRIMARY KEY)")
                db.execSQL(
                    """
                    INSERT INTO notes (id, title, content, type, checklistJson, colorHex, tagsJson, isPinned, isArchived, isTrashed, attachmentsJson, audioDurationMs, isProtected, createdAt, updatedAt)
                    VALUES ('legacy-1', 'Existing Note', 'Preserved body', 'text', '[]', 'default', '[]', 0, 0, 0, '[]', 0, 0, 1000, 2000)
                    """.trimIndent()
                )
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
        }

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(callback)
                .build()
        )
        val db = helper.writableDatabase
        AppDatabase.MIGRATION_3_4.migrate(db)

        db.query("SELECT id, title, sortOrder, reminderRepeat, folderId FROM notes WHERE id = 'legacy-1'").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Existing Note", cursor.getString(1))
            assertEquals(0, cursor.getInt(2))
            assertEquals("none", cursor.getString(3))
            assertTrue(cursor.isNull(4))
        }

        val expectedTables = listOf("folders", "note_versions", "note_templates")
        expectedTables.forEach { table ->
            db.query("SELECT name FROM sqlite_master WHERE type='table' AND name='$table'").use { c ->
                assertTrue("Expected table $table to exist after MIGRATION_3_4", c.moveToFirst())
            }
        }
        helper.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `reminder scheduler computes next occurrences accurately`() {
        val now = System.currentTimeMillis()
        val pastBase = now - TimeUnit.HOURS.toMillis(2)

        val nextDaily = ReminderScheduler.computeNextOccurrence(pastBase, "daily")
        assertNotNull(nextDaily)
        assertTrue(nextDaily!! > now)
        assertTrue(nextDaily - now <= TimeUnit.DAYS.toMillis(1) + 1000)

        val nextWeekly = ReminderScheduler.computeNextOccurrence(pastBase, "weekly")
        assertNotNull(nextWeekly)
        assertTrue(nextWeekly!! > now)
        assertTrue(nextWeekly - now <= TimeUnit.DAYS.toMillis(7) + 1000)

        val nextMonthly = ReminderScheduler.computeNextOccurrence(pastBase, "monthly")
        assertNotNull(nextMonthly)
        assertTrue(nextMonthly!! > now)

        val nextCustom = ReminderScheduler.computeNextOccurrence(
            pastBase,
            "custom",
            "${Calendar.MONDAY},${Calendar.WEDNESDAY},${Calendar.FRIDAY}"
        )
        assertNotNull(nextCustom)
        assertTrue(nextCustom!! > now)
        val cal = Calendar.getInstance().apply { timeInMillis = nextCustom }
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        assertTrue(dow == Calendar.MONDAY || dow == Calendar.WEDNESDAY || dow == Calendar.FRIDAY)

        assertNull(ReminderScheduler.computeNextOccurrence(pastBase, "none"))
    }

    @Test
    fun `theme accent presets resolve cleanly`() {
        assertEquals("emerald", AppAccentColors.getPreset("emerald").id)
        assertEquals("indigo", AppAccentColors.getPreset("unknown_id").id)
    }

    @Test
    fun `settings repository fast cache reflects updates synchronously`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = SettingsRepository(context)
        repo.setThemeMode("dark")
        repo.setAccentColor("emerald")
        repo.setOnboardingCompleted(true)

        assertEquals("dark", repo.getFastThemeMode())
        assertEquals("emerald", repo.getFastAccentColor())
        assertEquals(true, repo.getFastOnboardingCompletedOrNull())
    }
}
