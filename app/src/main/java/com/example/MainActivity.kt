package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.IntentCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.components.AppLockOverlay
import com.example.ui.navigation.Screen
import com.example.ui.screens.ArchiveScreen
import com.example.ui.screens.BackupScreen
import com.example.ui.screens.NoteEditScreen
import com.example.ui.screens.NotesListScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.RemindersScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TrashScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.NotesViewModel
import com.example.ui.viewmodel.SettingsViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class MainActivity : FragmentActivity() {

    private val notesViewModel: NotesViewModel by viewModels()
    private val settingsViewModel: SettingsViewModel by viewModels()
    private val requestedNoteId = MutableStateFlow<String?>(null)
    private val requestedSearchFocus = MutableStateFlow(false)
    private val requestedPostOnboardingRoute = MutableStateFlow<String?>(null)
    private val backgroundLockEpoch = MutableStateFlow(0)
    private var lastBackgroundAtMs: Long = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        handleIncomingIntent(intent)

        setContent {
            val themeMode by settingsViewModel.themeMode.collectAsState()
            val accentColor by settingsViewModel.accentColor.collectAsState()
            val appLockEnabled by settingsViewModel.appLockEnabled.collectAsState()
            val appLockPin by settingsViewModel.appLockPin.collectAsState()
            val onboardingState by settingsViewModel.onboardingState.collectAsState()
            val relockEpoch by backgroundLockEpoch.collectAsState()

            var isUnlocked by remember { mutableStateOf(!appLockEnabled) }
            var isViewingProtectedNote by remember { mutableStateOf(false) }

            LaunchedEffect(appLockEnabled) {
                if (!appLockEnabled) {
                    isUnlocked = true
                }
            }

            LaunchedEffect(relockEpoch) {
                if (relockEpoch > 0 && settingsViewModel.appLockEnabled.value) {
                    isUnlocked = false
                }
            }

            LaunchedEffect(appLockEnabled, isUnlocked, isViewingProtectedNote) {
                val shouldSecure = (appLockEnabled && !isUnlocked) || isViewingProtectedNote
                if (shouldSecure) {
                    window.setFlags(
                        WindowManager.LayoutParams.FLAG_SECURE,
                        WindowManager.LayoutParams.FLAG_SECURE
                    )
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            MyApplicationTheme(
                themeMode = themeMode,
                accentColorId = accentColor
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    when {
                        onboardingState == null -> {
                            // Brief DataStore warm-up frame
                        }
                        onboardingState == false -> {
                            OnboardingScreen(
                                onFinish = {
                                    settingsViewModel.setOnboardingCompleted(true)
                                },
                                onSetupBackup = {
                                    requestedPostOnboardingRoute.value = Screen.Backup.route
                                    settingsViewModel.setOnboardingCompleted(true)
                                },
                                onSetupAppLock = {
                                    requestedPostOnboardingRoute.value = Screen.Settings.route
                                    settingsViewModel.setOnboardingCompleted(true)
                                }
                            )
                        }
                        appLockEnabled && !isUnlocked -> {
                            AppLockOverlay(
                                correctPin = appLockPin,
                                onUnlocked = { isUnlocked = true }
                            )
                        }
                        else -> {
                            MainAppNavigation(
                                notesViewModel = notesViewModel,
                                settingsViewModel = settingsViewModel,
                                requestedNoteIdFlow = requestedNoteId,
                                requestedSearchFocusFlow = requestedSearchFocus,
                                postOnboardingRouteFlow = requestedPostOnboardingRoute,
                                onNoteNavigated = { requestedNoteId.value = null },
                                onSearchFocusConsumed = { requestedSearchFocus.value = false },
                                onPostOnboardingRouteConsumed = { requestedPostOnboardingRoute.value = null },
                                onProtectedViewingChanged = { isViewingProtectedNote = it }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (lastBackgroundAtMs > 0L) {
            val elapsedMs = System.currentTimeMillis() - lastBackgroundAtMs
            val timeoutMs = settingsViewModel.autoLockSeconds.value * 1000L
            lastBackgroundAtMs = 0L
            if (elapsedMs >= timeoutMs) {
                notesViewModel.lockAllProtectedNotes()
                if (settingsViewModel.appLockEnabled.value) {
                    backgroundLockEpoch.value += 1
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val noteId = intent.getStringExtra("OPEN_NOTE_ID")
        if (!noteId.isNullOrBlank()) {
            requestedNoteId.value = noteId
            return
        }

        when (intent.action) {
            "com.example.SHORTCUT_NEW_NOTE" -> {
                requestedNoteId.value = "new_text"
            }
            "com.example.SHORTCUT_NEW_CHECKLIST" -> {
                requestedNoteId.value = "new_checklist"
            }
            "com.example.SHORTCUT_SEARCH" -> {
                requestedSearchFocus.value = true
            }
            Intent.ACTION_SEND -> {
                val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT).orEmpty()
                val text = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
                val imageUri = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                val images = if (imageUri != null) listOf(imageUri) else emptyList()
                if (subject.isNotBlank() || text.isNotBlank() || images.isNotEmpty()) {
                    notesViewModel.createNoteFromSharedContent(subject, text, images) { createdId ->
                        requestedNoteId.value = createdId
                    }
                }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT).orEmpty()
                val text = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
                val images = IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
                if (subject.isNotBlank() || text.isNotBlank() || images.isNotEmpty()) {
                    notesViewModel.createNoteFromSharedContent(subject, text, images) { createdId ->
                        requestedNoteId.value = createdId
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            lastBackgroundAtMs = System.currentTimeMillis()
        }
        // Automatically backup to local/Drive folder on app close/background if any data changed
        notesViewModel.performAutoBackupIfDirty()
    }
}

@Composable
fun MainAppNavigation(
    notesViewModel: NotesViewModel,
    settingsViewModel: SettingsViewModel,
    requestedNoteIdFlow: StateFlow<String?>,
    requestedSearchFocusFlow: StateFlow<Boolean>,
    postOnboardingRouteFlow: StateFlow<String?>,
    onNoteNavigated: () -> Unit,
    onSearchFocusConsumed: () -> Unit,
    onPostOnboardingRouteConsumed: () -> Unit,
    onProtectedViewingChanged: (Boolean) -> Unit
) {
    val navController = rememberNavController()
    val targetNoteId by requestedNoteIdFlow.collectAsState()
    val startSearchFocus by requestedSearchFocusFlow.collectAsState()
    val postOnboardingRoute by postOnboardingRouteFlow.collectAsState()

    val allNotes by notesViewModel.activeNotes.collectAsState()
    val archivedNotes by notesViewModel.archivedNotes.collectAsState()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val activeRoute = backStackEntry?.destination?.route
    val activeEditNoteId = if (activeRoute == Screen.NoteEdit.route) {
        backStackEntry?.arguments?.getString("noteId")
    } else null

    val viewingProtected = remember(activeEditNoteId, allNotes, archivedNotes) {
        activeEditNoteId != null && (allNotes + archivedNotes).any { it.id == activeEditNoteId && it.isProtected }
    }
    LaunchedEffect(viewingProtected) {
        onProtectedViewingChanged(viewingProtected)
    }

    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Unit) {
        notesViewModel.userMessage.collect { message ->
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(targetNoteId) {
        val noteId = targetNoteId
        if (!noteId.isNullOrBlank()) {
            navController.navigate(Screen.NoteEdit.createRoute(noteId)) {
                launchSingleTop = true
            }
            onNoteNavigated()
        }
    }

    LaunchedEffect(postOnboardingRoute) {
        val route = postOnboardingRoute
        if (!route.isNullOrBlank()) {
            navController.navigate(route) {
                launchSingleTop = true
            }
            onPostOnboardingRouteConsumed()
        }
    }

    val startDestination = Screen.NotesList.route

    NavHost(
        navController = navController,
        startDestination = startDestination,
        enterTransition = { fadeIn(animationSpec = tween(110)) },
        exitTransition = { fadeOut(animationSpec = tween(110)) },
        popEnterTransition = { fadeIn(animationSpec = tween(110)) },
        popExitTransition = { fadeOut(animationSpec = tween(110)) }
    ) {
        composable(Screen.NotesList.route) {
            NotesListScreen(
                viewModel = notesViewModel,
                onNoteClick = { noteId ->
                    navController.navigate(Screen.NoteEdit.createRoute(noteId)) {
                        launchSingleTop = true
                    }
                },
                onNewNoteClick = { type ->
                    navController.navigate(Screen.NoteEdit.createRoute("new_$type")) {
                        launchSingleTop = true
                    }
                },
                onNavigateToArchive = {
                    navController.navigate(Screen.Archive.route) {
                        launchSingleTop = true
                    }
                },
                onNavigateToTrash = {
                    navController.navigate(Screen.Trash.route) {
                        launchSingleTop = true
                    }
                },
                onNavigateToReminders = {
                    navController.navigate(Screen.Reminders.route) {
                        launchSingleTop = true
                    }
                },
                onNavigateToBackup = {
                    navController.navigate(Screen.Backup.route) {
                        launchSingleTop = true
                    }
                },
                onNavigateToSettings = {
                    navController.navigate(Screen.Settings.route) {
                        launchSingleTop = true
                    }
                },
                startSearchFocus = startSearchFocus,
                onSearchFocusConsumed = onSearchFocusConsumed
            )
        }

        composable(
            route = Screen.NoteEdit.route,
            arguments = listOf(navArgument("noteId") { type = NavType.StringType })
        ) { backStack ->
            val noteId = backStack.arguments?.getString("noteId") ?: "new"
            NoteEditScreen(
                noteId = noteId,
                viewModel = notesViewModel,
                onBack = { navController.popBackSafely(Screen.NoteEdit.route) }
            )
        }

        composable(Screen.Archive.route) {
            ArchiveScreen(
                viewModel = notesViewModel,
                onNoteClick = { noteId ->
                    navController.navigate(Screen.NoteEdit.createRoute(noteId)) {
                        launchSingleTop = true
                    }
                },
                onBack = { navController.popBackSafely(Screen.Archive.route) }
            )
        }

        composable(Screen.Trash.route) {
            TrashScreen(
                viewModel = notesViewModel,
                onBack = { navController.popBackSafely(Screen.Trash.route) }
            )
        }

        composable(Screen.Reminders.route) {
            RemindersScreen(
                viewModel = notesViewModel,
                onNoteClick = { noteId ->
                    navController.navigate(Screen.NoteEdit.createRoute(noteId)) {
                        launchSingleTop = true
                    }
                },
                onBack = { navController.popBackSafely(Screen.Reminders.route) }
            )
        }

        composable(Screen.Backup.route) {
            BackupScreen(
                notesViewModel = notesViewModel,
                settingsViewModel = settingsViewModel,
                onBack = { navController.popBackSafely(Screen.Backup.route) }
            )
        }

        composable(Screen.Settings.route) {
            SettingsScreen(
                settingsViewModel = settingsViewModel,
                notesViewModel = notesViewModel,
                onBack = { navController.popBackSafely(Screen.Settings.route) }
            )
        }
    }
}

private fun NavHostController.popBackSafely(expectedRoute: String? = null) {
    val current = currentBackStackEntry ?: return
    if (current.destination.route == Screen.NotesList.route) return
    if (expectedRoute != null && current.destination.route != expectedRoute) return
    if (!current.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return
    if (previousBackStackEntry != null) {
        popBackStack()
    }
}
