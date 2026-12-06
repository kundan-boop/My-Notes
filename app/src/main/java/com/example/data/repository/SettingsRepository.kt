package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.File

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_settings")

class SettingsRepository(private val context: Context) {

    private val fastPrefs by lazy {
        context.applicationContext.getSharedPreferences("mynotes_fast_prefs", Context.MODE_PRIVATE)
    }

    companion object {
        val KEY_VIEW_MODE = stringPreferencesKey("view_mode") // "grid" or "list"
        val KEY_THEME_MODE = stringPreferencesKey("theme_mode") // "system", "light", "dark"
        val KEY_FONT_SIZE = stringPreferencesKey("font_size") // "small", "medium", "large"

        // App Lock & Biometrics
        val KEY_APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val KEY_LOCK_TYPE = stringPreferencesKey("lock_type") // "none", "pin", "biometric"
        val KEY_APP_LOCK_PIN = stringPreferencesKey("app_lock_pin")
        val KEY_AUTO_LOCK_MINUTES = intPreferencesKey("auto_lock_minutes")
        val KEY_SECURITY_QUESTION = stringPreferencesKey("security_question")
        val KEY_SECURITY_ANSWER = stringPreferencesKey("security_answer")
        val KEY_PROTECTED_NOTES_PASSWORD = stringPreferencesKey("protected_notes_password")
        val KEY_PINNED_ORDER = stringPreferencesKey("pinned_order")

        // User Profile
        val KEY_USER_NAME = stringPreferencesKey("user_name")
        val KEY_USER_EMAIL = stringPreferencesKey("user_email")
        val KEY_USER_AVATAR = stringPreferencesKey("user_avatar")

        // Rotating Google Drive / Cloud Backup & Local SAF Backup
        val KEY_LAST_BACKUP_TIME = longPreferencesKey("last_backup_time")
        val KEY_DRIVE_FOLDER_NAME = stringPreferencesKey("drive_folder_name")
        val KEY_DRIVE_FOLDER_SELECTED = booleanPreferencesKey("drive_folder_selected")
        val KEY_LAST_BACKUP_DATE_STRING = stringPreferencesKey("last_backup_date_string")
        val KEY_IS_DATA_DIRTY = booleanPreferencesKey("is_data_dirty")
        val KEY_SCHEMA_VERSION = intPreferencesKey("schema_version")

        // Phase A Backup Engine Keys
        val KEY_LOCAL_BACKUP_ENABLED = booleanPreferencesKey("local_backup_enabled")
        val KEY_LOCAL_BACKUP_TREE_URI = stringPreferencesKey("local_backup_tree_uri")
        val KEY_LOCAL_BACKUP_FOLDER_NAME = stringPreferencesKey("local_backup_folder_name")
        val KEY_DRIVE_BACKUP_ENABLED = booleanPreferencesKey("drive_backup_enabled")
        val KEY_DRIVE_FOLDER_ID = stringPreferencesKey("drive_folder_id")
        val KEY_DRIVE_ACCOUNT_EMAIL = stringPreferencesKey("drive_account_email")
        val KEY_DRIVE_NEEDS_REAUTH = booleanPreferencesKey("drive_needs_reauth")
        val KEY_BACKUP_ENCRYPT_ENABLED = booleanPreferencesKey("backup_encrypt_enabled")
        val KEY_BACKUP_ENCRYPTED_PASSPHRASE = stringPreferencesKey("backup_encrypted_passphrase")
        val KEY_BACKUP_STATE = stringPreferencesKey("backup_state")
        val KEY_BACKUP_STATE_REASON = stringPreferencesKey("backup_state_reason")
        val KEY_BACKUP_LAST_DESTINATIONS = stringPreferencesKey("backup_last_destinations")
        val KEY_BACKUP_RETRY_ATTEMPT = intPreferencesKey("backup_retry_attempt")
        val KEY_UNDO_RESTORE_EXPIRES_AT = longPreferencesKey("undo_restore_expires_at")
        val KEY_UNDO_RESTORE_LABEL = stringPreferencesKey("undo_restore_label")

        // Phase B Search & Sort Keys
        val KEY_SORT_ORDER = stringPreferencesKey("sort_order") // "modified", "created", "alphabetical", "manual"
        val KEY_RECENT_SEARCHES = stringPreferencesKey("recent_searches")
        val KEY_SAVED_SEARCHES = stringPreferencesKey("saved_searches")

        // Phase D Polish, Security & Onboarding Keys
        val KEY_ACCENT_COLOR = stringPreferencesKey("accent_color") // "dynamic", "indigo", "emerald", "amber", "rose", "sky", "violet"
        val KEY_CARD_DENSITY = stringPreferencesKey("card_density") // "comfortable", "compact"
        val KEY_AUTO_LOCK_SECONDS = intPreferencesKey("auto_lock_seconds") // 0, 60, 300, 900
        val KEY_HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val KEY_ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")

        @Volatile
        var isDirtyInMemory: Boolean = false

        private const val FAST_VIEW_MODE = "view_mode"
        private const val FAST_THEME_MODE = "theme_mode"
        private const val FAST_ACCENT_COLOR = "accent_color"
        private const val FAST_CARD_DENSITY = "card_density"
        private const val FAST_HAPTICS = "haptics_enabled"
        private const val FAST_APP_LOCK_ENABLED = "app_lock_enabled"
        private const val FAST_LOCK_TYPE = "lock_type"
        private const val FAST_APP_LOCK_PIN = "app_lock_pin"
        private const val FAST_AUTO_LOCK_SECONDS = "auto_lock_seconds"
        private const val FAST_SORT_ORDER = "sort_order"
        private const val FAST_ONBOARDING_COMPLETED = "onboarding_completed"
        private const val FAST_PROTECTED_PASSWORD = "protected_notes_password"
        private const val FAST_SECURITY_QUESTION = "security_question"
        private const val FAST_SECURITY_ANSWER = "security_answer"
        private const val FAST_IS_DATA_DIRTY = "is_data_dirty"
    }

    // Synchronous fast-path readers for frame-0 startup without waiting for DataStore
    fun getFastViewMode(): String = fastPrefs.getString(FAST_VIEW_MODE, "grid") ?: "grid"
    fun getFastThemeMode(): String = fastPrefs.getString(FAST_THEME_MODE, "system") ?: "system"
    fun getFastAccentColor(): String = fastPrefs.getString(FAST_ACCENT_COLOR, "indigo") ?: "indigo"
    fun getFastCardDensity(): String = fastPrefs.getString(FAST_CARD_DENSITY, "comfortable") ?: "comfortable"
    fun getFastHapticsEnabled(): Boolean = fastPrefs.getBoolean(FAST_HAPTICS, true)
    fun getFastAppLockEnabled(): Boolean = fastPrefs.getBoolean(FAST_APP_LOCK_ENABLED, false)
    fun getFastLockType(): String = fastPrefs.getString(FAST_LOCK_TYPE, if (getFastAppLockEnabled()) "pin" else "none") ?: "none"
    fun getFastAppLockPin(): String = fastPrefs.getString(FAST_APP_LOCK_PIN, "") ?: ""
    fun getFastAutoLockSeconds(): Int = fastPrefs.getInt(FAST_AUTO_LOCK_SECONDS, 0)
    fun getFastSortOrder(): String = fastPrefs.getString(FAST_SORT_ORDER, "modified") ?: "modified"
    fun getFastProtectedNotesPassword(): String = fastPrefs.getString(FAST_PROTECTED_PASSWORD, getFastAppLockPin().ifBlank { "1234" }) ?: "1234"
    fun getFastSecurityQuestion(): String = fastPrefs.getString(FAST_SECURITY_QUESTION, "What is your favorite book?") ?: "What is your favorite book?"
    fun getFastSecurityAnswer(): String = fastPrefs.getString(FAST_SECURITY_ANSWER, "") ?: ""
    fun getFastIsDataDirty(): Boolean = isDirtyInMemory || fastPrefs.getBoolean(FAST_IS_DATA_DIRTY, false)

    fun getFastOnboardingCompletedOrNull(): Boolean? {
        if (fastPrefs.contains(FAST_ONBOARDING_COMPLETED)) {
            return fastPrefs.getBoolean(FAST_ONBOARDING_COMPLETED, false)
        }
        val dsFile = File(context.applicationContext.filesDir, "datastore/user_settings.preferences_pb")
        return if (!dsFile.exists()) false else null
    }

    private fun mirrorSnapshotToFastPrefs(prefs: Preferences) {
        val lockEnabled = prefs[KEY_APP_LOCK_ENABLED] ?: false
        val lockTypeVal = prefs[KEY_LOCK_TYPE] ?: if (lockEnabled) "pin" else "none"
        val pinVal = prefs[KEY_APP_LOCK_PIN] ?: ""
        val dirtyVal = prefs[KEY_IS_DATA_DIRTY] ?: false
        isDirtyInMemory = isDirtyInMemory || dirtyVal
        fastPrefs.edit()
            .putString(FAST_VIEW_MODE, prefs[KEY_VIEW_MODE] ?: "grid")
            .putString(FAST_THEME_MODE, prefs[KEY_THEME_MODE] ?: "system")
            .putString(FAST_ACCENT_COLOR, prefs[KEY_ACCENT_COLOR] ?: "indigo")
            .putString(FAST_CARD_DENSITY, prefs[KEY_CARD_DENSITY] ?: "comfortable")
            .putBoolean(FAST_HAPTICS, prefs[KEY_HAPTICS_ENABLED] ?: true)
            .putBoolean(FAST_APP_LOCK_ENABLED, lockEnabled)
            .putString(FAST_LOCK_TYPE, lockTypeVal)
            .putString(FAST_APP_LOCK_PIN, pinVal)
            .putInt(FAST_AUTO_LOCK_SECONDS, prefs[KEY_AUTO_LOCK_SECONDS] ?: 0)
            .putString(FAST_SORT_ORDER, prefs[KEY_SORT_ORDER] ?: "modified")
            .putBoolean(FAST_ONBOARDING_COMPLETED, prefs[KEY_ONBOARDING_COMPLETED] ?: false)
            .putString(FAST_PROTECTED_PASSWORD, prefs[KEY_PROTECTED_NOTES_PASSWORD] ?: pinVal.ifBlank { "1234" })
            .putString(FAST_SECURITY_QUESTION, prefs[KEY_SECURITY_QUESTION] ?: "What is your favorite book?")
            .putString(FAST_SECURITY_ANSWER, prefs[KEY_SECURITY_ANSWER] ?: "")
            .putBoolean(FAST_IS_DATA_DIRTY, dirtyVal)
            .apply()
    }

    suspend fun warmUpIfNeeded() {
        val prefs = context.dataStore.data.first()
        mirrorSnapshotToFastPrefs(prefs)
    }

    val isDataDirty: Flow<Boolean> = context.dataStore.data.map { prefs ->
        val dirty = prefs[KEY_IS_DATA_DIRTY] ?: isDirtyInMemory
        fastPrefs.edit().putBoolean(FAST_IS_DATA_DIRTY, dirty).apply()
        dirty
    }

    val driveFolderSelected: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_DRIVE_FOLDER_SELECTED] ?: false
    }

    val lastBackupDateString: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_LAST_BACKUP_DATE_STRING] ?: ""
    }

    val viewMode: Flow<String> = context.dataStore.data.map { prefs ->
        val v = prefs[KEY_VIEW_MODE] ?: "grid"
        fastPrefs.edit().putString(FAST_VIEW_MODE, v).apply()
        v
    }

    val themeMode: Flow<String> = context.dataStore.data.map { prefs ->
        val v = prefs[KEY_THEME_MODE] ?: "system"
        fastPrefs.edit().putString(FAST_THEME_MODE, v).apply()
        v
    }

    val fontSize: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_FONT_SIZE] ?: "medium"
    }

    val appLockEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        val v = prefs[KEY_APP_LOCK_ENABLED] ?: false
        fastPrefs.edit().putBoolean(FAST_APP_LOCK_ENABLED, v).apply()
        v
    }

    val lockType: Flow<String> = context.dataStore.data.map { prefs ->
        val v = prefs[KEY_LOCK_TYPE] ?: if (prefs[KEY_APP_LOCK_ENABLED] == true) "pin" else "none"
        fastPrefs.edit().putString(FAST_LOCK_TYPE, v).apply()
        v
    }

    val appLockPin: Flow<String> = context.dataStore.data.map { prefs ->
        val v = prefs[KEY_APP_LOCK_PIN] ?: ""
        fastPrefs.edit().putString(FAST_APP_LOCK_PIN, v).apply()
        v
    }

    val autoLockMinutes: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[KEY_AUTO_LOCK_MINUTES] ?: 5
    }

    val securityQuestion: Flow<String> = context.dataStore.data.map { prefs ->
        val v = prefs[KEY_SECURITY_QUESTION] ?: "What is your favorite book?"
        fastPrefs.edit().putString(FAST_SECURITY_QUESTION, v).apply()
        v
    }

    val securityAnswer: Flow<String> = context.dataStore.data.map { prefs ->
        val v = prefs[KEY_SECURITY_ANSWER] ?: ""
        fastPrefs.edit().putString(FAST_SECURITY_ANSWER, v).apply()
        v
    }

    val protectedNotesPassword: Flow<String> = context.dataStore.data.map { prefs ->
        val v = prefs[KEY_PROTECTED_NOTES_PASSWORD] ?: (prefs[KEY_APP_LOCK_PIN] ?: "1234")
        fastPrefs.edit().putString(FAST_PROTECTED_PASSWORD, v).apply()
        v
    }

    val pinnedOrder: Flow<List<String>> = context.dataStore.data.map { prefs ->
        val raw = prefs[KEY_PINNED_ORDER] ?: ""
        if (raw.isBlank()) emptyList() else raw.split(",").filter { it.isNotBlank() }
    }

    val userName: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_USER_NAME] ?: "My Notes User"
    }

    val userEmail: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_USER_EMAIL] ?: ""
    }

    val userAvatar: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_USER_AVATAR] ?: ""
    }

    val lastBackupTime: Flow<Long> = context.dataStore.data.map { prefs ->
        prefs[KEY_LAST_BACKUP_TIME] ?: 0L
    }

    val driveFolderName: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_DRIVE_FOLDER_NAME] ?: "MyNotesBackups"
    }

    val schemaVersion: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[KEY_SCHEMA_VERSION] ?: 4
    }

    val localBackupEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_LOCAL_BACKUP_ENABLED] ?: true
    }

    val localBackupTreeUri: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_LOCAL_BACKUP_TREE_URI] ?: ""
    }

    val localBackupFolderName: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_LOCAL_BACKUP_FOLDER_NAME] ?: "App Private Backup Folder"
    }

    val driveBackupEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_DRIVE_BACKUP_ENABLED] ?: false
    }

    val driveFolderId: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_DRIVE_FOLDER_ID] ?: ""
    }

    val driveAccountEmail: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_DRIVE_ACCOUNT_EMAIL] ?: ""
    }

    val driveNeedsReauth: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_DRIVE_NEEDS_REAUTH] ?: false
    }

    val backupEncryptEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_BACKUP_ENCRYPT_ENABLED] ?: false
    }

    val backupEncryptedPassphrase: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_BACKUP_ENCRYPTED_PASSPHRASE] ?: ""
    }

    val backupState: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_BACKUP_STATE] ?: "IDLE"
    }

    val backupStateReason: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_BACKUP_STATE_REASON] ?: ""
    }

    val backupLastDestinations: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_BACKUP_LAST_DESTINATIONS] ?: ""
    }

    val backupRetryAttempt: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[KEY_BACKUP_RETRY_ATTEMPT] ?: 0
    }

    val undoRestoreExpiresAt: Flow<Long> = context.dataStore.data.map { prefs ->
        prefs[KEY_UNDO_RESTORE_EXPIRES_AT] ?: 0L
    }

    val undoRestoreLabel: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_UNDO_RESTORE_LABEL] ?: ""
    }

    val sortOrder: Flow<String> = context.dataStore.data.map { prefs ->
        val v = prefs[KEY_SORT_ORDER] ?: "modified"
        fastPrefs.edit().putString(FAST_SORT_ORDER, v).apply()
        v
    }

    val recentSearches: Flow<List<String>> = context.dataStore.data.map { prefs ->
        val raw = prefs[KEY_RECENT_SEARCHES] ?: ""
        if (raw.isBlank()) emptyList() else raw.split("\u001F").filter { it.isNotBlank() }
    }

    val savedSearches: Flow<List<String>> = context.dataStore.data.map { prefs ->
        val raw = prefs[KEY_SAVED_SEARCHES] ?: ""
        if (raw.isBlank()) emptyList() else raw.split("\u001F").filter { it.isNotBlank() }
    }

    val accentColor: Flow<String> = context.dataStore.data.map { prefs ->
        val v = prefs[KEY_ACCENT_COLOR] ?: "indigo"
        fastPrefs.edit().putString(FAST_ACCENT_COLOR, v).apply()
        v
    }

    val cardDensity: Flow<String> = context.dataStore.data.map { prefs ->
        val v = prefs[KEY_CARD_DENSITY] ?: "comfortable"
        fastPrefs.edit().putString(FAST_CARD_DENSITY, v).apply()
        v
    }

    val autoLockSeconds: Flow<Int> = context.dataStore.data.map { prefs ->
        val v = prefs[KEY_AUTO_LOCK_SECONDS] ?: 0
        fastPrefs.edit().putInt(FAST_AUTO_LOCK_SECONDS, v).apply()
        v
    }

    val hapticsEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        val v = prefs[KEY_HAPTICS_ENABLED] ?: true
        fastPrefs.edit().putBoolean(FAST_HAPTICS, v).apply()
        v
    }

    val onboardingCompleted: Flow<Boolean> = context.dataStore.data.map { prefs ->
        val v = prefs[KEY_ONBOARDING_COMPLETED] ?: false
        fastPrefs.edit().putBoolean(FAST_ONBOARDING_COMPLETED, v).apply()
        v
    }

    suspend fun setViewMode(mode: String) {
        fastPrefs.edit().putString(FAST_VIEW_MODE, mode).apply()
        context.dataStore.edit { prefs -> prefs[KEY_VIEW_MODE] = mode }
    }

    suspend fun setThemeMode(mode: String) {
        fastPrefs.edit().putString(FAST_THEME_MODE, mode).apply()
        context.dataStore.edit { prefs -> prefs[KEY_THEME_MODE] = mode }
    }

    suspend fun setFontSize(size: String) {
        context.dataStore.edit { prefs -> prefs[KEY_FONT_SIZE] = size }
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        fastPrefs.edit().putBoolean(FAST_APP_LOCK_ENABLED, enabled).apply()
        context.dataStore.edit { prefs ->
            prefs[KEY_APP_LOCK_ENABLED] = enabled
            if (!enabled) prefs[KEY_LOCK_TYPE] = "none"
            else if (prefs[KEY_LOCK_TYPE] == null || prefs[KEY_LOCK_TYPE] == "none") {
                prefs[KEY_LOCK_TYPE] = "pin"
            }
        }
    }

    suspend fun setLockType(type: String) {
        fastPrefs.edit()
            .putString(FAST_LOCK_TYPE, type)
            .putBoolean(FAST_APP_LOCK_ENABLED, type != "none")
            .apply()
        context.dataStore.edit { prefs ->
            prefs[KEY_LOCK_TYPE] = type
            prefs[KEY_APP_LOCK_ENABLED] = (type != "none")
        }
    }

    suspend fun setAppLockPin(pin: String) {
        fastPrefs.edit().putString(FAST_APP_LOCK_PIN, pin).apply()
        context.dataStore.edit { prefs -> prefs[KEY_APP_LOCK_PIN] = pin }
    }

    suspend fun setAutoLockMinutes(minutes: Int) {
        context.dataStore.edit { prefs -> prefs[KEY_AUTO_LOCK_MINUTES] = minutes }
    }

    suspend fun setSecurityQuestionAndAnswer(question: String, answer: String) {
        fastPrefs.edit()
            .putString(FAST_SECURITY_QUESTION, question)
            .putString(FAST_SECURITY_ANSWER, answer)
            .apply()
        context.dataStore.edit { prefs ->
            prefs[KEY_SECURITY_QUESTION] = question
            prefs[KEY_SECURITY_ANSWER] = answer
        }
    }

    suspend fun setProtectedNotesPassword(password: String) {
        fastPrefs.edit().putString(FAST_PROTECTED_PASSWORD, password).apply()
        context.dataStore.edit { prefs -> prefs[KEY_PROTECTED_NOTES_PASSWORD] = password }
    }

    suspend fun setUserProfile(name: String, email: String, avatar: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_USER_NAME] = name
            prefs[KEY_USER_EMAIL] = email
            prefs[KEY_USER_AVATAR] = avatar
        }
    }

    suspend fun updateLastBackupTime(time: Long) {
        context.dataStore.edit { prefs -> prefs[KEY_LAST_BACKUP_TIME] = time }
    }

    suspend fun setDriveFolderName(name: String) {
        context.dataStore.edit { prefs -> prefs[KEY_DRIVE_FOLDER_NAME] = name }
    }

    suspend fun setDriveFolderSelected(selected: Boolean) {
        context.dataStore.edit { prefs -> prefs[KEY_DRIVE_FOLDER_SELECTED] = selected }
    }

    suspend fun setLastBackupDateString(dateStr: String) {
        context.dataStore.edit { prefs -> prefs[KEY_LAST_BACKUP_DATE_STRING] = dateStr }
    }

    suspend fun setDataDirty(isDirty: Boolean) {
        isDirtyInMemory = isDirty
        fastPrefs.edit().putBoolean(FAST_IS_DATA_DIRTY, isDirty).apply()
        context.dataStore.edit { prefs -> prefs[KEY_IS_DATA_DIRTY] = isDirty }
    }

    suspend fun setPinnedOrder(orderedIds: List<String>) {
        context.dataStore.edit { prefs ->
            prefs[KEY_PINNED_ORDER] = orderedIds.joinToString(",")
        }
    }

    suspend fun setLocalBackupConfig(enabled: Boolean, treeUri: String? = null, folderName: String? = null) {
        context.dataStore.edit { prefs ->
            prefs[KEY_LOCAL_BACKUP_ENABLED] = enabled
            if (treeUri != null) prefs[KEY_LOCAL_BACKUP_TREE_URI] = treeUri
            if (folderName != null) prefs[KEY_LOCAL_BACKUP_FOLDER_NAME] = folderName
        }
    }

    suspend fun setDriveBackupConfig(
        enabled: Boolean? = null,
        folderId: String? = null,
        folderName: String? = null,
        accountEmail: String? = null,
        needsReauth: Boolean? = null
    ) {
        context.dataStore.edit { prefs ->
            if (enabled != null) prefs[KEY_DRIVE_BACKUP_ENABLED] = enabled
            if (folderId != null) {
                prefs[KEY_DRIVE_FOLDER_ID] = folderId
                prefs[KEY_DRIVE_FOLDER_SELECTED] = folderId.isNotBlank()
            }
            if (folderName != null) prefs[KEY_DRIVE_FOLDER_NAME] = folderName
            if (accountEmail != null) prefs[KEY_DRIVE_ACCOUNT_EMAIL] = accountEmail
            if (needsReauth != null) prefs[KEY_DRIVE_NEEDS_REAUTH] = needsReauth
        }
    }

    suspend fun setBackupEncryption(enabled: Boolean, wrappedPassphrase: String? = null) {
        context.dataStore.edit { prefs ->
            prefs[KEY_BACKUP_ENCRYPT_ENABLED] = enabled
            if (wrappedPassphrase != null) {
                prefs[KEY_BACKUP_ENCRYPTED_PASSPHRASE] = wrappedPassphrase
            } else if (!enabled) {
                prefs[KEY_BACKUP_ENCRYPTED_PASSPHRASE] = ""
            }
        }
    }

    suspend fun setBackupStatus(
        state: String,
        reason: String,
        destinations: String? = null,
        retryAttempt: Int? = null
    ) {
        context.dataStore.edit { prefs ->
            prefs[KEY_BACKUP_STATE] = state
            prefs[KEY_BACKUP_STATE_REASON] = reason
            if (destinations != null) prefs[KEY_BACKUP_LAST_DESTINATIONS] = destinations
            if (retryAttempt != null) prefs[KEY_BACKUP_RETRY_ATTEMPT] = retryAttempt
        }
    }

    suspend fun setUndoRestoreSnapshot(expiresAt: Long, label: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_UNDO_RESTORE_EXPIRES_AT] = expiresAt
            prefs[KEY_UNDO_RESTORE_LABEL] = label
        }
    }

    suspend fun setSortOrder(order: String) {
        fastPrefs.edit().putString(FAST_SORT_ORDER, order).apply()
        context.dataStore.edit { prefs -> prefs[KEY_SORT_ORDER] = order }
    }

    suspend fun addRecentSearch(query: String) {
        val clean = query.trim()
        if (clean.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = (prefs[KEY_RECENT_SEARCHES] ?: "")
                .split("\u001F")
                .filter { it.isNotBlank() && !it.equals(clean, ignoreCase = true) }
            val updated = (listOf(clean) + current).take(8)
            prefs[KEY_RECENT_SEARCHES] = updated.joinToString("\u001F")
        }
    }

    suspend fun removeRecentSearch(query: String) {
        context.dataStore.edit { prefs ->
            val current = (prefs[KEY_RECENT_SEARCHES] ?: "")
                .split("\u001F")
                .filter { it.isNotBlank() && it != query }
            prefs[KEY_RECENT_SEARCHES] = current.joinToString("\u001F")
        }
    }

    suspend fun clearRecentSearches() {
        context.dataStore.edit { prefs -> prefs[KEY_RECENT_SEARCHES] = "" }
    }

    suspend fun toggleSavedSearch(query: String) {
        val clean = query.trim()
        if (clean.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = (prefs[KEY_SAVED_SEARCHES] ?: "")
                .split("\u001F")
                .filter { it.isNotBlank() }
                .toMutableList()
            val existingIdx = current.indexOfFirst { it.equals(clean, ignoreCase = true) }
            if (existingIdx >= 0) current.removeAt(existingIdx) else current.add(0, clean)
            prefs[KEY_SAVED_SEARCHES] = current.take(12).joinToString("\u001F")
        }
    }

    suspend fun setAccentColor(accent: String) {
        fastPrefs.edit().putString(FAST_ACCENT_COLOR, accent).apply()
        context.dataStore.edit { prefs -> prefs[KEY_ACCENT_COLOR] = accent }
    }

    suspend fun setCardDensity(density: String) {
        fastPrefs.edit().putString(FAST_CARD_DENSITY, density).apply()
        context.dataStore.edit { prefs -> prefs[KEY_CARD_DENSITY] = density }
    }

    suspend fun setAutoLockSeconds(seconds: Int) {
        fastPrefs.edit().putInt(FAST_AUTO_LOCK_SECONDS, seconds).apply()
        context.dataStore.edit { prefs -> prefs[KEY_AUTO_LOCK_SECONDS] = seconds }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        fastPrefs.edit().putBoolean(FAST_HAPTICS, enabled).apply()
        context.dataStore.edit { prefs -> prefs[KEY_HAPTICS_ENABLED] = enabled }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        fastPrefs.edit().putBoolean(FAST_ONBOARDING_COMPLETED, completed).apply()
        context.dataStore.edit { prefs -> prefs[KEY_ONBOARDING_COMPLETED] = completed }
    }
}
