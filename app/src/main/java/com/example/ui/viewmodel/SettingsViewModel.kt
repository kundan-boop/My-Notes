package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    val repository = SettingsRepository(application)

    val themeMode: StateFlow<String> = repository.themeMode.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = repository.getFastThemeMode()
    )

    val fontSize: StateFlow<String> = repository.fontSize.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = "medium"
    )

    val appLockEnabled: StateFlow<Boolean> = repository.appLockEnabled.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = repository.getFastAppLockEnabled()
    )

    val lockType: StateFlow<String> = repository.lockType.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = repository.getFastLockType()
    )

    val appLockPin: StateFlow<String> = repository.appLockPin.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = repository.getFastAppLockPin()
    )

    val autoLockMinutes: StateFlow<Int> = repository.autoLockMinutes.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 5
    )

    val securityQuestion: StateFlow<String> = repository.securityQuestion.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = repository.getFastSecurityQuestion()
    )

    val securityAnswer: StateFlow<String> = repository.securityAnswer.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = repository.getFastSecurityAnswer()
    )

    val protectedNotesPassword: StateFlow<String> = repository.protectedNotesPassword.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = repository.getFastProtectedNotesPassword()
    )

    val userName: StateFlow<String> = repository.userName.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = "My Notes User"
    )

    val userEmail: StateFlow<String> = repository.userEmail.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ""
    )

    val userAvatar: StateFlow<String> = repository.userAvatar.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ""
    )

    val lastBackupTime: StateFlow<Long> = repository.lastBackupTime.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0L
    )

    val driveFolderName: StateFlow<String> = repository.driveFolderName.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = "MyNotesBackups"
    )

    val driveFolderSelected: StateFlow<Boolean> = repository.driveFolderSelected.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = false
    )

    val isDataDirty: StateFlow<Boolean> = repository.isDataDirty.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = repository.getFastIsDataDirty()
    )

    val lastBackupDateString: StateFlow<String> = repository.lastBackupDateString.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ""
    )

    val schemaVersion: StateFlow<Int> = repository.schemaVersion.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 4
    )

    val accentColor: StateFlow<String> = repository.accentColor.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = repository.getFastAccentColor()
    )

    val cardDensity: StateFlow<String> = repository.cardDensity.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = repository.getFastCardDensity()
    )

    val autoLockSeconds: StateFlow<Int> = repository.autoLockSeconds.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = repository.getFastAutoLockSeconds()
    )

    val hapticsEnabled: StateFlow<Boolean> = repository.hapticsEnabled.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = repository.getFastHapticsEnabled()
    )

    val onboardingState: StateFlow<Boolean?> = repository.onboardingCompleted.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = repository.getFastOnboardingCompletedOrNull()
    )

    fun setThemeMode(mode: String) {
        viewModelScope.launch {
            repository.setThemeMode(mode)
        }
    }

    fun setFontSize(size: String) {
        viewModelScope.launch {
            repository.setFontSize(size)
        }
    }

    fun setAppLock(enabled: Boolean, pin: String = "", lockType: String = if (enabled) "pin" else "none") {
        viewModelScope.launch {
            repository.setAppLockEnabled(enabled)
            repository.setLockType(lockType)
            if (pin.isNotBlank()) {
                repository.setAppLockPin(pin)
            }
        }
    }

    fun setLockType(type: String) {
        viewModelScope.launch {
            repository.setLockType(type)
        }
    }

    fun setAutoLockMinutes(minutes: Int) {
        viewModelScope.launch {
            repository.setAutoLockMinutes(minutes)
        }
    }

    fun setSecurityQuestionAndAnswer(question: String, answer: String) {
        viewModelScope.launch {
            repository.setSecurityQuestionAndAnswer(question, answer)
        }
    }

    fun setProtectedNotesPassword(password: String) {
        viewModelScope.launch {
            repository.setProtectedNotesPassword(password)
        }
    }

    fun setUserProfile(name: String, email: String, avatar: String) {
        viewModelScope.launch {
            repository.setUserProfile(name, email, avatar)
        }
    }

    fun setDriveFolderName(name: String) {
        viewModelScope.launch {
            repository.setDriveFolderName(name)
            repository.setDriveFolderSelected(true)
        }
    }

    fun setDriveFolderSelected(selected: Boolean) {
        viewModelScope.launch {
            repository.setDriveFolderSelected(selected)
        }
    }

    fun setDataDirty(isDirty: Boolean) {
        viewModelScope.launch {
            repository.setDataDirty(isDirty)
        }
    }

    fun updateLastBackupTime(time: Long) {
        viewModelScope.launch {
            repository.updateLastBackupTime(time)
        }
    }

    fun setAccentColor(accent: String) {
        viewModelScope.launch {
            repository.setAccentColor(accent)
        }
    }

    fun setCardDensity(density: String) {
        viewModelScope.launch {
            repository.setCardDensity(density)
        }
    }

    fun setAutoLockSeconds(seconds: Int) {
        viewModelScope.launch {
            repository.setAutoLockSeconds(seconds)
        }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setHapticsEnabled(enabled)
        }
    }

    fun setOnboardingCompleted(completed: Boolean) {
        viewModelScope.launch {
            repository.setOnboardingCompleted(completed)
        }
    }
}
