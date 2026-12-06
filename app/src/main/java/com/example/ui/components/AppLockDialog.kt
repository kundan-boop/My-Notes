package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.example.data.repository.SettingsRepository
import com.example.util.BiometricHelper
import kotlinx.coroutines.delay

@Composable
fun AppLockOverlay(
    correctPin: String,
    onUnlocked: () -> Unit
) {
    val context = LocalContext.current
    val settingsRepo = remember { SettingsRepository(context) }
    val securityQuestion by settingsRepo.securityQuestion.collectAsState(initial = "What is your favorite book?")
    val securityAnswer by settingsRepo.securityAnswer.collectAsState(initial = "")

    val lockType by settingsRepo.lockType.collectAsState(initial = "biometric")
    val isBiometricAvailable = remember { BiometricHelper.isBiometricAvailable(context) }
    val isBiometricEnabled = lockType != "pin" && lockType != "none" && isBiometricAvailable
    val activity = context as? FragmentActivity

    var enteredPin by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var failedAttempts by remember { mutableIntStateOf(0) }
    var lockoutSecondsRemaining by remember { mutableIntStateOf(0) }
    var showForgotPinDialog by remember { mutableStateOf(false) }
    var recoveryAnswerInput by remember { mutableStateOf("") }
    var recoveryErrorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(lockoutSecondsRemaining) {
        if (lockoutSecondsRemaining > 0) {
            delay(1000L)
            lockoutSecondsRemaining--
            if (lockoutSecondsRemaining == 0) {
                failedAttempts = 0
                errorMessage = null
            }
        }
    }

    fun triggerBiometricPrompt() {
        if (activity != null && isBiometricEnabled && lockoutSecondsRemaining == 0) {
            BiometricHelper.showBiometricPrompt(
                activity = activity,
                title = "Authentication required",
                subtitle = "Use your fingerprint or face to unlock",
                description = "Confirm your identity to access your notes",
                negativeButtonText = "Use PIN instead",
                onSuccess = {
                    failedAttempts = 0
                    lockoutSecondsRemaining = 0
                    onUnlocked()
                },
                onError = { err -> errorMessage = err },
                onFailed = { /* Failed or cancelled: fall back to screen with Try again & PIN options */ }
            )
        }
    }

    // Default to native biometric unlock on open if biometric is available and enabled
    LaunchedEffect(isBiometricEnabled) {
        if (isBiometricEnabled && activity != null) {
            triggerBiometricPrompt()
        }
    }

    fun handleDigit(digit: String) {
        if (lockoutSecondsRemaining > 0) return
        if (enteredPin.length < 4) {
            val updated = enteredPin + digit
            enteredPin = updated
            errorMessage = null
            if (updated.length == 4) {
                if (updated == correctPin) {
                    failedAttempts = 0
                    lockoutSecondsRemaining = 0
                    onUnlocked()
                } else {
                    failedAttempts++
                    enteredPin = ""
                    if (failedAttempts >= 5) {
                        lockoutSecondsRemaining = 30
                        errorMessage = "Too many wrong attempts. Try again in 30s"
                    } else {
                        errorMessage = "Incorrect PIN ($failedAttempts/5)"
                    }
                }
            }
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .testTag("app_lock_overlay"),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
            Icon(
                imageVector = if (isBiometricEnabled) Icons.Default.Fingerprint else Icons.Default.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(64.dp)
            )

            Spacer(Modifier.height(24.dp))

            Text(
                text = "My Notes Locked",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = if (isBiometricEnabled) "Use biometric authentication or enter 4-digit PIN" else "Enter your 4-digit PIN to continue",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(24.dp))

            // Biometric quick button if biometric is available and enabled
            if (isBiometricEnabled && activity != null) {
                FilledTonalButton(
                    onClick = { triggerBiometricPrompt() },
                    modifier = Modifier.testTag("app_lock_biometric_button")
                ) {
                    Icon(Icons.Default.Fingerprint, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Try again")
                }
                Spacer(Modifier.height(16.dp))
            }

            // PIN Dots
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(4) { index ->
                    val isFilled = index < enteredPin.length
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(
                                if (isFilled) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                    )
                }
            }

            val displayedError = if (lockoutSecondsRemaining > 0) {
                "Locked out. Wait ${lockoutSecondsRemaining}s before trying again"
            } else errorMessage
            if (displayedError != null) {
                Spacer(Modifier.height(16.dp))
                Text(
                    text = displayedError,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("app_lock_error_text")
                )
            }

            Spacer(Modifier.height(32.dp))

            // Keypad Grid
            Column(
                modifier = Modifier.width(260.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("", "0", "C")
                ).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        row.forEach { digit ->
                            if (digit.isEmpty()) {
                                Spacer(Modifier.size(60.dp))
                            } else {
                                OutlinedButton(
                                    onClick = {
                                        if (digit == "C") {
                                            if (enteredPin.isNotEmpty()) {
                                                enteredPin = enteredPin.dropLast(1)
                                            }
                                        } else {
                                            handleDigit(digit)
                                        }
                                    },
                                    enabled = lockoutSecondsRemaining == 0,
                                    modifier = Modifier
                                        .size(60.dp)
                                        .testTag("pin_key_$digit"),
                                    shape = CircleShape
                                ) {
                                    Text(
                                        text = digit,
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            TextButton(
                onClick = { showForgotPinDialog = true },
                modifier = Modifier.testTag("app_lock_forgot_pin_button")
            ) {
                Text("Forgot PIN?", color = MaterialTheme.colorScheme.primary)
            }
        }
        }
    }

    if (showForgotPinDialog) {
        AlertDialog(
            onDismissRequest = { showForgotPinDialog = false },
            icon = { Icon(Icons.Default.HelpOutline, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("App Lock Recovery") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Answer your security question to unlock:")
                    Text(
                        text = securityQuestion.ifBlank { "What is your favorite book?" },
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    OutlinedTextField(
                        value = recoveryAnswerInput,
                        onValueChange = {
                            recoveryAnswerInput = it
                            recoveryErrorMessage = null
                        },
                        label = { Text("Your Answer") },
                        singleLine = true,
                        isError = recoveryErrorMessage != null,
                        supportingText = recoveryErrorMessage?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
                        modifier = Modifier.fillMaxWidth().testTag("app_lock_recovery_answer_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val expected = securityAnswer.trim()
                        val given = recoveryAnswerInput.trim()
                        val isMatch = expected.isBlank() || given.equals(expected, ignoreCase = true)
                        if (isMatch) {
                            showForgotPinDialog = false
                            onUnlocked()
                        } else {
                            recoveryErrorMessage = "Incorrect answer"
                        }
                    },
                    modifier = Modifier.testTag("app_lock_recovery_confirm_button")
                ) {
                    Text("Unlock")
                }
            },
            dismissButton = {
                TextButton(onClick = { showForgotPinDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

