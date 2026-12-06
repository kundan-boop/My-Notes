package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.MergeType
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LibraryAdd
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.example.data.backup.BackupEngineState
import com.example.data.backup.BackupSerializer
import com.example.data.local.FolderEntity
import com.example.data.local.NoteEntity
import com.example.ui.components.ColorPicker
import com.example.ui.components.NoteCard
import com.example.ui.theme.NoteColors
import com.example.ui.viewmodel.NotesViewModel
import com.example.util.BiometricHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NotesListScreen(
    viewModel: NotesViewModel,
    onNoteClick: (String) -> Unit,
    onNewNoteClick: (type: String) -> Unit,
    onNavigateToArchive: () -> Unit,
    onNavigateToTrash: () -> Unit,
    onNavigateToReminders: () -> Unit,
    onNavigateToBackup: () -> Unit,
    onNavigateToSettings: () -> Unit,
    startSearchFocus: Boolean = false,
    onSearchFocusConsumed: () -> Unit = {}
) {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val activeNotes by viewModel.activeNotes.collectAsState()
    val hasLoadedNotes by viewModel.hasLoadedNotes.collectAsState()
    val preloadedPreviews by viewModel.preloadedPreviews.collectAsState()
    val viewMode by viewModel.viewMode.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val allTags by viewModel.allTags.collectAsState()
    val allFolders by viewModel.allFolders.collectAsState()
    val allTemplates by viewModel.allTemplates.collectAsState()
    val recentSearches by viewModel.recentSearches.collectAsState()
    val savedSearches by viewModel.savedSearches.collectAsState()
    val selectedTagFilter by viewModel.selectedTagFilter.collectAsState()
    val selectedColorFilter by viewModel.selectedColorFilter.collectAsState()
    val selectedTypeFilter by viewModel.selectedTypeFilter.collectAsState()
    val selectedFolderFilter by viewModel.selectedFolderFilter.collectAsState()
    val hasImageFilter by viewModel.hasImageFilter.collectAsState()
    val hasReminderFilter by viewModel.hasReminderFilter.collectAsState()
    val dateRangeFilter by viewModel.dateRangeFilter.collectAsState()
    val sortOrder by viewModel.sortOrder.collectAsState()
    val unlockedNoteIds by viewModel.unlockedNoteIds.collectAsState()
    val selectedNoteIds by viewModel.selectedNoteIds.collectAsState()
    val backupStatus by viewModel.backupStatus.collectAsState()
    val pendingDraftRecovery by viewModel.pendingDraftRecovery.collectAsState()

    val isSelectionMode = selectedNoteIds.isNotEmpty()
    val folderNameMap = remember(allFolders) { allFolders.associate { it.id to it.name } }

    val settingsRepo = viewModel.settingsRepository
    val haptic = LocalHapticFeedback.current
    val masterNotesPassword by settingsRepo.protectedNotesPassword.collectAsState(initial = settingsRepo.getFastProtectedNotesPassword())
    val appLockPin by settingsRepo.appLockPin.collectAsState(initial = settingsRepo.getFastAppLockPin())
    val securityQuestion by settingsRepo.securityQuestion.collectAsState(initial = settingsRepo.getFastSecurityQuestion())
    val securityAnswer by settingsRepo.securityAnswer.collectAsState(initial = settingsRepo.getFastSecurityAnswer())
    val cardDensity by settingsRepo.cardDensity.collectAsState(initial = settingsRepo.getFastCardDensity())
    val hapticsEnabled by settingsRepo.hapticsEnabled.collectAsState(initial = settingsRepo.getFastHapticsEnabled())
    val isCompactCards = cardDensity == "compact"

    var colorPickNoteId by remember { mutableStateOf<String?>(null) }
    var noteToUnlock by remember { mutableStateOf<NoteEntity?>(null) }
    var unlockPasswordInput by remember { mutableStateOf("") }
    var unlockErrorMessage by remember { mutableStateOf<String?>(null) }
    var failedUnlockAttempts by remember { mutableIntStateOf(0) }
    var unlockCooldownSeconds by remember { mutableIntStateOf(0) }
    var showSecurityRecovery by remember { mutableStateOf(false) }
    var recoveryAnswerInput by remember { mutableStateOf("") }
    var recoveryErrorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(unlockCooldownSeconds) {
        if (unlockCooldownSeconds > 0) {
            delay(1000L)
            unlockCooldownSeconds--
            if (unlockCooldownSeconds == 0) {
                failedUnlockAttempts = 0
                unlockErrorMessage = null
            }
        }
    }
    var showSortMenu by remember { mutableStateOf(false) }
    var showColorFilterDialog by remember { mutableStateOf(false) }
    var showFiltersPanel by remember { mutableStateOf(false) }
    var showTemplatesDialog by remember { mutableStateOf(false) }

    // Folder CRUD dialogs
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var folderToEdit by remember { mutableStateOf<FolderEntity?>(null) }
    var editFolderName by remember { mutableStateOf("") }
    var folderToDelete by remember { mutableStateOf<FolderEntity?>(null) }

    // Multi-select & swipe confirmation dialogs
    var showBulkFolderDialog by remember { mutableStateOf(false) }
    var showBulkColorDialog by remember { mutableStateOf(false) }
    var showBulkTagDialog by remember { mutableStateOf(false) }
    var bulkTagInput by remember { mutableStateOf("") }
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }
    var showBulkMergeConfirm by remember { mutableStateOf(false) }
    var swipeTrashNoteId by remember { mutableStateOf<String?>(null) }

    val searchFocusRequester = remember { FocusRequester() }
    LaunchedEffect(startSearchFocus) {
        if (startSearchFocus) {
            showFiltersPanel = true
            runCatching { searchFocusRequester.requestFocus() }
            onSearchFocusConsumed()
        }
    }

    BackHandler(enabled = colorPickNoteId != null || drawerState.isOpen || isSelectionMode) {
        when {
            colorPickNoteId != null -> colorPickNoteId = null
            drawerState.isOpen -> scope.launch { drawerState.close() }
            isSelectionMode -> viewModel.clearSelection()
        }
    }

    val pinnedNotes = remember(activeNotes) { activeNotes.filter { it.isPinned } }
    val otherNotes = remember(activeNotes) { activeNotes.filter { !it.isPinned } }

    fun handleNoteClick(note: NoteEntity) {
        if (isSelectionMode) {
            viewModel.toggleNoteSelection(note.id)
            return
        }
        if (note.isProtected && !unlockedNoteIds.contains(note.id)) {
            noteToUnlock = note
            unlockPasswordInput = ""
            unlockErrorMessage = null
        } else {
            onNoteClick(note.id)
        }
    }

    val activeFilterCount = listOf(
        selectedTagFilter != null,
        selectedColorFilter != null,
        selectedTypeFilter != null,
        selectedFolderFilter != null,
        hasImageFilter,
        hasReminderFilter,
        dateRangeFilter != "all"
    ).count { it }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = !isSelectionMode,
        drawerContent = {
            ModalDrawerSheet {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 16.dp)
                ) {
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "My Notes",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 28.dp, vertical = 12.dp)
                    )

                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.Description, contentDescription = null) },
                        label = { Text("All Notes") },
                        selected = selectedTypeFilter == null && selectedTagFilter == null && selectedFolderFilter == null,
                        onClick = {
                            viewModel.clearAllFilters()
                            viewModel.setSearchQuery("")
                            scope.launch { drawerState.close() }
                        },
                        modifier = Modifier
                            .padding(NavigationDrawerItemDefaults.ItemPadding)
                            .testTag("drawer_all_notes")
                    )

                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.Notifications, contentDescription = null) },
                        label = { Text("Reminders") },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            onNavigateToReminders()
                        },
                        modifier = Modifier
                            .padding(NavigationDrawerItemDefaults.ItemPadding)
                            .testTag("drawer_reminders")
                    )

                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.Archive, contentDescription = null) },
                        label = { Text("Archive") },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            onNavigateToArchive()
                        },
                        modifier = Modifier
                            .padding(NavigationDrawerItemDefaults.ItemPadding)
                            .testTag("drawer_archive")
                    )

                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.Delete, contentDescription = null) },
                        label = { Text("Trash") },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            onNavigateToTrash()
                        },
                        modifier = Modifier
                            .padding(NavigationDrawerItemDefaults.ItemPadding)
                            .testTag("drawer_trash")
                    )

                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 28.dp))
                    Spacer(Modifier.height(8.dp))

                    // Folders Section
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 28.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Folders",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(
                            onClick = {
                                newFolderName = ""
                                showNewFolderDialog = true
                            },
                            modifier = Modifier.testTag("drawer_new_folder_button")
                        ) {
                            Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New")
                        }
                    }

                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.FolderOpen, contentDescription = null) },
                        label = { Text("Unfiled Notes") },
                        selected = selectedFolderFilter == "__unfiled__",
                        onClick = {
                            viewModel.setSelectedFolderFilter("__unfiled__")
                            scope.launch { drawerState.close() }
                        },
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                    )

                    allFolders.forEach { folder ->
                        NavigationDrawerItem(
                            icon = { Icon(Icons.Default.Folder, contentDescription = null) },
                            label = {
                                Text(folder.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            },
                            badge = {
                                Row {
                                    IconButton(
                                        onClick = {
                                            folderToEdit = folder
                                            editFolderName = folder.name
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = "Rename Folder", modifier = Modifier.size(15.dp))
                                    }
                                    IconButton(
                                        onClick = { folderToDelete = folder },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete Folder", modifier = Modifier.size(15.dp))
                                    }
                                }
                            },
                            selected = selectedFolderFilter == folder.id,
                            onClick = {
                                viewModel.setSelectedFolderFilter(folder.id)
                                scope.launch { drawerState.close() }
                            },
                            modifier = Modifier
                                .padding(NavigationDrawerItemDefaults.ItemPadding)
                                .testTag("drawer_folder_${folder.id}")
                        )
                    }

                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 28.dp))
                    Spacer(Modifier.height(8.dp))

                    Text(
                        text = "Tags",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 28.dp, vertical = 6.dp)
                    )

                    allTags.forEach { tag ->
                        NavigationDrawerItem(
                            icon = { Icon(Icons.Default.Tag, contentDescription = null) },
                            label = { Text("#${tag.name}") },
                            selected = selectedTagFilter == tag.name,
                            onClick = {
                                viewModel.setSelectedTagFilter(tag.name)
                                scope.launch { drawerState.close() }
                            },
                            modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 28.dp))
                    Spacer(Modifier.height(8.dp))

                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.Storage, contentDescription = null) },
                        label = { Text("Backup & Restore") },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            onNavigateToBackup()
                        },
                        modifier = Modifier
                            .padding(NavigationDrawerItemDefaults.ItemPadding)
                            .testTag("drawer_backup")
                    )

                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                        label = { Text("Settings") },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            onNavigateToSettings()
                        },
                        modifier = Modifier
                            .padding(NavigationDrawerItemDefaults.ItemPadding)
                            .testTag("drawer_settings")
                    )
                }
            }
        }
    ) {
        Scaffold(
            topBar = {
                if (isSelectionMode) {
                    // Multi-select contextual TopAppBar
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            navigationIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            actionIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        navigationIcon = {
                            IconButton(
                                onClick = { viewModel.clearSelection() },
                                modifier = Modifier.testTag("selection_clear_button")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Exit Selection")
                            }
                        },
                        title = {
                            Text(
                                "${selectedNoteIds.size}",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        },
                        actions = {
                            IconButton(onClick = { viewModel.selectAllVisibleNotes() }) {
                                Icon(Icons.Default.SelectAll, contentDescription = "Select All")
                            }
                            IconButton(onClick = { viewModel.bulkTogglePin() }) {
                                Icon(Icons.Default.PushPin, contentDescription = "Pin / Unpin Selected")
                            }
                            IconButton(onClick = { viewModel.bulkArchive() }) {
                                Icon(Icons.Default.Archive, contentDescription = "Archive Selected")
                            }
                            IconButton(onClick = { showBulkFolderDialog = true }) {
                                Icon(Icons.Default.DriveFileMove, contentDescription = "Move to Folder")
                            }
                            IconButton(onClick = {
                                bulkTagInput = ""
                                showBulkTagDialog = true
                            }) {
                                Icon(Icons.Default.Tag, contentDescription = "Tag Selected")
                            }
                            IconButton(onClick = { showBulkColorDialog = true }) {
                                Icon(Icons.Default.Palette, contentDescription = "Color Selected")
                            }
                            if (selectedNoteIds.size >= 2) {
                                IconButton(onClick = { showBulkMergeConfirm = true }) {
                                    Icon(Icons.AutoMirrored.Filled.MergeType, contentDescription = "Merge Notes")
                                }
                            }
                            IconButton(onClick = { showBulkDeleteConfirm = true }) {
                                Icon(Icons.Default.Delete, contentDescription = "Trash Selected")
                            }
                        }
                    )
                } else {
                    Surface(
                        tonalElevation = 3.dp,
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.statusBarsPadding()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            // Search bar row
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = { scope.launch { drawerState.open() } },
                                        modifier = Modifier.testTag("menu_drawer_button")
                                    ) {
                                        Icon(Icons.Default.Menu, contentDescription = "Open Drawer")
                                    }

                                    OutlinedTextField(
                                        value = searchQuery,
                                        onValueChange = { viewModel.setSearchQuery(it) },
                                        placeholder = { Text("Search notes...", maxLines = 1) },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                        keyboardActions = KeyboardActions(
                                            onSearch = { viewModel.submitSearchQuery(searchQuery) }
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .focusRequester(searchFocusRequester)
                                            .testTag("search_notes_input"),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = Color.Transparent,
                                            unfocusedBorderColor = Color.Transparent
                                        )
                                    )

                                    if (searchQuery.isNotEmpty()) {
                                        val isSavedSearch = savedSearches.any { it.equals(searchQuery.trim(), ignoreCase = true) }
                                        IconButton(
                                            onClick = { viewModel.toggleSavedSearch(searchQuery) },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isSavedSearch) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                                contentDescription = "Save Search",
                                                tint = if (isSavedSearch) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { viewModel.setSearchQuery("") },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(Icons.Default.Close, contentDescription = "Clear search", modifier = Modifier.size(18.dp))
                                        }
                                    }

                                    IconButton(
                                        onClick = { viewModel.toggleViewMode() },
                                        modifier = Modifier
                                            .size(38.dp)
                                            .testTag("toggle_view_mode_button")
                                    ) {
                                        Icon(
                                            imageVector = if (viewMode == "grid") Icons.AutoMirrored.Filled.List else Icons.Default.GridView,
                                            contentDescription = "Toggle View Mode",
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }

                                    // Compact Backup Status Indicator Chip (A7)
                                    val (backupIcon, backupTint, backupDesc) = when {
                                        backupStatus.driveNeedsReauth || backupStatus.state == BackupEngineState.FAILED -> Triple(
                                            Icons.Default.Error,
                                            MaterialTheme.colorScheme.error,
                                            "Backup issue — tap to fix"
                                        )
                                        backupStatus.state == BackupEngineState.SYNCING -> Triple(
                                            Icons.Default.CloudUpload,
                                            MaterialTheme.colorScheme.primary,
                                            "Backing up"
                                        )
                                        backupStatus.isDirty || backupStatus.state == BackupEngineState.PENDING -> Triple(
                                            Icons.Default.Schedule,
                                            MaterialTheme.colorScheme.tertiary,
                                            "Changes pending backup"
                                        )
                                        else -> Triple(
                                            Icons.Default.CloudDone,
                                            Color(0xFF16A34A),
                                            "Backup up to date"
                                        )
                                    }
                                    IconButton(
                                        onClick = onNavigateToBackup,
                                        modifier = Modifier
                                            .size(38.dp)
                                            .testTag("header_backup_status_button")
                                    ) {
                                        Icon(
                                            imageVector = backupIcon,
                                            contentDescription = backupDesc,
                                            tint = backupTint,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }

                                    Box {
                                        IconButton(
                                            onClick = { showSortMenu = true },
                                            modifier = Modifier
                                                .size(38.dp)
                                                .testTag("sort_menu_button")
                                        ) {
                                            Icon(Icons.Default.Sort, contentDescription = "Sort Notes", modifier = Modifier.size(20.dp))
                                        }
                                        DropdownMenu(
                                            expanded = showSortMenu,
                                            onDismissRequest = { showSortMenu = false }
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("Date Modified") },
                                                onClick = {
                                                    viewModel.setSortOrder("modified")
                                                    showSortMenu = false
                                                },
                                                trailingIcon = if (sortOrder == "modified") { { Icon(Icons.Default.Check, contentDescription = null) } } else null
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Date Created") },
                                                onClick = {
                                                    viewModel.setSortOrder("created")
                                                    showSortMenu = false
                                                },
                                                trailingIcon = if (sortOrder == "created") { { Icon(Icons.Default.Check, contentDescription = null) } } else null
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Alphabetical") },
                                                onClick = {
                                                    viewModel.setSortOrder("alphabetical")
                                                    showSortMenu = false
                                                },
                                                trailingIcon = if (sortOrder == "alphabetical") { { Icon(Icons.Default.Check, contentDescription = null) } } else null
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Manual Order") },
                                                onClick = {
                                                    viewModel.setSortOrder("manual")
                                                    showSortMenu = false
                                                },
                                                trailingIcon = if (sortOrder == "manual") { { Icon(Icons.Default.Check, contentDescription = null) } } else null
                                            )
                                        }
                                    }
                                }
                            }

                            // Filter chips row: All, Notes, Checklist, Filters toggle, Color, Folders, Tags
                            Spacer(Modifier.height(6.dp))
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                item {
                                    FilterChip(
                                        selected = activeFilterCount == 0,
                                        onClick = { viewModel.clearAllFilters() },
                                        label = { Text("All") }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = showFiltersPanel || hasImageFilter || hasReminderFilter || dateRangeFilter != "all",
                                        onClick = { showFiltersPanel = !showFiltersPanel },
                                        label = { Text(if (activeFilterCount > 0) "Filters ($activeFilterCount)" else "Filters") },
                                        leadingIcon = { Icon(Icons.Default.FilterList, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                        modifier = Modifier.testTag("toggle_filters_chip")
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = selectedTypeFilter == "text",
                                        onClick = { viewModel.setSelectedTypeFilter("text") },
                                        label = { Text("Notes") }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = selectedTypeFilter == "checklist",
                                        onClick = { viewModel.setSelectedTypeFilter("checklist") },
                                        label = { Text("Checklist") },
                                        leadingIcon = { Icon(Icons.Default.CheckBox, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    )
                                }

                                // Active folder pill if chosen
                                if (selectedFolderFilter != null) {
                                    val folderTitle = if (selectedFolderFilter == "__unfiled__") "Unfiled" else folderNameMap[selectedFolderFilter] ?: "Folder"
                                    item {
                                        FilterChip(
                                            selected = true,
                                            onClick = { viewModel.setSelectedFolderFilter(null) },
                                            label = { Text(folderTitle) },
                                            leadingIcon = { Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                            trailingIcon = { Icon(Icons.Default.Close, contentDescription = "Clear folder filter", modifier = Modifier.size(14.dp)) }
                                        )
                                    }
                                }

                                // Color Filter Chip with Palette Picker
                                item {
                                    if (selectedColorFilter == null) {
                                        FilterChip(
                                            selected = false,
                                            onClick = { showColorFilterDialog = true },
                                            label = { Text("Color") },
                                            leadingIcon = { Icon(Icons.Default.Palette, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                            modifier = Modifier.testTag("filter_chip_color_picker")
                                        )
                                    } else {
                                        val activePreset = NoteColors.getPreset(selectedColorFilter!!)
                                        FilterChip(
                                            selected = true,
                                            onClick = { showColorFilterDialog = true },
                                            label = { Text(activePreset.name) },
                                            leadingIcon = {
                                                Box(
                                                    modifier = Modifier
                                                        .size(14.dp)
                                                        .clip(CircleShape)
                                                        .background(activePreset.lightBg)
                                                        .border(1.dp, activePreset.lightBorder, CircleShape)
                                                )
                                            },
                                            trailingIcon = {
                                                IconButton(
                                                    onClick = { viewModel.setSelectedColorFilter(null) },
                                                    modifier = Modifier.size(18.dp)
                                                ) {
                                                    Icon(Icons.Default.Close, contentDescription = "Clear color filter", modifier = Modifier.size(14.dp))
                                                }
                                            },
                                            modifier = Modifier.testTag("filter_chip_color_active")
                                        )
                                    }
                                }

                                allTags.forEach { tag ->
                                    item {
                                        FilterChip(
                                            selected = selectedTagFilter == tag.name,
                                            onClick = { viewModel.setSelectedTagFilter(tag.name) },
                                            label = { Text("#${tag.name}") }
                                        )
                                    }
                                }
                            }

                            // Expandable Filters & Saved/Recent Search Strip
                            AnimatedVisibility(visible = showFiltersPanel) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        item {
                                            FilterChip(
                                                selected = hasImageFilter,
                                                onClick = { viewModel.hasImageFilter.value = !hasImageFilter },
                                                label = { Text("Has Image") },
                                                leadingIcon = { Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(15.dp)) }
                                            )
                                        }
                                        item {
                                            FilterChip(
                                                selected = hasReminderFilter,
                                                onClick = { viewModel.hasReminderFilter.value = !hasReminderFilter },
                                                label = { Text("Has Reminder") },
                                                leadingIcon = { Icon(Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(15.dp)) }
                                            )
                                        }
                                        listOf("today" to "Today", "week" to "7 Days", "month" to "30 Days").forEach { (key, label) ->
                                            item {
                                                FilterChip(
                                                    selected = dateRangeFilter == key,
                                                    onClick = {
                                                        viewModel.dateRangeFilter.value = if (dateRangeFilter == key) "all" else key
                                                    },
                                                    label = { Text(label) }
                                                )
                                            }
                                        }
                                        if (activeFilterCount > 0) {
                                            item {
                                                TextButton(onClick = { viewModel.clearAllFilters() }) {
                                                    Text("Clear All")
                                                }
                                            }
                                        }
                                    }

                                    if (savedSearches.isNotEmpty() || recentSearches.isNotEmpty()) {
                                        LazyRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            savedSearches.forEach { saved ->
                                                item(key = "saved_$saved") {
                                                    InputChip(
                                                        selected = searchQuery == saved,
                                                        onClick = { viewModel.submitSearchQuery(saved) },
                                                        label = { Text(saved) },
                                                        leadingIcon = {
                                                            Icon(
                                                                Icons.Default.Bookmark,
                                                                contentDescription = null,
                                                                modifier = Modifier.size(14.dp)
                                                            )
                                                        },
                                                        trailingIcon = {
                                                            Icon(
                                                                Icons.Default.Close,
                                                                contentDescription = "Unsave",
                                                                modifier = Modifier
                                                                    .size(14.dp)
                                                                    .clickable { viewModel.toggleSavedSearch(saved) }
                                                            )
                                                        }
                                                    )
                                                }
                                            }
                                            recentSearches.filterNot { r -> savedSearches.any { it.equals(r, ignoreCase = true) } }
                                                .forEach { recent ->
                                                    item(key = "recent_$recent") {
                                                        InputChip(
                                                            selected = searchQuery == recent,
                                                            onClick = { viewModel.submitSearchQuery(recent) },
                                                            label = { Text(recent) },
                                                            leadingIcon = {
                                                                Icon(
                                                                    Icons.Default.History,
                                                                    contentDescription = null,
                                                                    modifier = Modifier.size(14.dp)
                                                                )
                                                            },
                                                            trailingIcon = {
                                                                Icon(
                                                                    Icons.Default.Close,
                                                                    contentDescription = "Remove recent",
                                                                    modifier = Modifier
                                                                        .size(14.dp)
                                                                        .clickable { viewModel.removeRecentSearch(recent) }
                                                                )
                                                            }
                                                        )
                                                    }
                                                }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            floatingActionButton = {
                if (!isSelectionMode) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.navigationBarsPadding()
                    ) {
                        SmallFloatingActionButton(
                            onClick = { showTemplatesDialog = true },
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.testTag("fab_new_from_template")
                        ) {
                            Icon(Icons.Default.LibraryAdd, contentDescription = "New from Template")
                        }
                        FloatingActionButton(
                            onClick = { onNewNoteClick("text") },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("fab_add_note")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Create Note")
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {

                    // A10: Unsaved Crash-Safe Draft Recovery Banner
                    pendingDraftRecovery?.let { draft ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "Unsaved draft found",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Text(
                                        draft.title.ifBlank { "Untitled note draft" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                                        maxLines = 1
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(onClick = { viewModel.discardUnsavedDraft() }) {
                                        Text("Discard")
                                    }
                                    Button(
                                        onClick = {
                                            viewModel.recoverUnsavedDraft { recoveredId ->
                                                onNoteClick(recoveredId)
                                            }
                                        },
                                        modifier = Modifier.testTag("recover_draft_button")
                                    ) {
                                        Text("Restore")
                                    }
                                }
                            }
                        }
                    }

                    // Empty state (wait until initial Room query has loaded to avoid empty-list flash)
                    if (activeNotes.isEmpty() && hasLoadedNotes) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Default.Description,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                                    modifier = Modifier.size(72.dp)
                                )
                                Spacer(Modifier.height(16.dp))
                                Text(
                                    text = if (searchQuery.isBlank() && activeFilterCount == 0) "No notes yet" else "No matching notes",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = if (searchQuery.isBlank() && activeFilterCount == 0) {
                                        "Tap + to create your first note, or use a template."
                                    } else {
                                        "Try adjusting your search terms or clearing active filters."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.outline,
                                    textAlign = TextAlign.Center
                                )
                                if (activeFilterCount > 0) {
                                    Spacer(Modifier.height(12.dp))
                                    TextButton(onClick = { viewModel.clearAllFilters() }) {
                                        Text("Clear Filters")
                                    }
                                }
                            }
                        }
                    } else {
                        if (viewMode == "grid") {
                            LazyVerticalStaggeredGrid(
                                columns = StaggeredGridCells.Adaptive(minSize = 150.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalItemSpacing = 8.dp,
                                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 120.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                if (pinnedNotes.isNotEmpty()) {
                                    item(span = StaggeredGridItemSpan.FullLine) {
                                        Text(
                                            text = "PINNED",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(vertical = 2.dp)
                                        )
                                    }
                                    itemsIndexed(pinnedNotes, key = { _, note -> note.id }) { index, note ->
                                        NoteCard(
                                            note = note,
                                            isUnlocked = unlockedNoteIds.contains(note.id),
                                            isSelectionMode = isSelectionMode,
                                            isSelected = selectedNoteIds.contains(note.id),
                                            isCompact = isCompactCards,
                                            hapticsEnabled = hapticsEnabled,
                                            searchQuery = searchQuery,
                                            folderName = note.folderId?.let { folderNameMap[it] },
                                            preloadedPreview = preloadedPreviews[note.id],
                                            onClick = { handleNoteClick(note) },
                                            onLongClick = { viewModel.toggleNoteSelection(note.id) },
                                            onTogglePin = { viewModel.togglePin(note.id) },
                                            onToggleArchive = { viewModel.toggleArchive(note.id) },
                                            onMoveToTrash = { viewModel.moveToTrash(note.id) },
                                            onColorPickRequest = { colorPickNoteId = note.id },
                                            onDuplicate = { viewModel.duplicateNote(note.id) },
                                            onMovePinnedLeft = if (index > 0) { { viewModel.movePinnedNote(note.id, -1) } } else null,
                                            onMovePinnedRight = if (index < pinnedNotes.size - 1) { { viewModel.movePinnedNote(note.id, 1) } } else null
                                        )
                                    }
                                    item(span = StaggeredGridItemSpan.FullLine) {
                                        Text(
                                            text = "OTHERS",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.outline,
                                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                                        )
                                    }
                                }

                                itemsIndexed(otherNotes, key = { _, note -> note.id }) { index, note ->
                                    NoteCard(
                                        note = note,
                                        isUnlocked = unlockedNoteIds.contains(note.id),
                                        isSelectionMode = isSelectionMode,
                                        isSelected = selectedNoteIds.contains(note.id),
                                        isCompact = isCompactCards,
                                        hapticsEnabled = hapticsEnabled,
                                        searchQuery = searchQuery,
                                        folderName = note.folderId?.let { folderNameMap[it] },
                                        preloadedPreview = preloadedPreviews[note.id],
                                        onClick = { handleNoteClick(note) },
                                        onLongClick = { viewModel.toggleNoteSelection(note.id) },
                                        onTogglePin = { viewModel.togglePin(note.id) },
                                        onToggleArchive = { viewModel.toggleArchive(note.id) },
                                        onMoveToTrash = { viewModel.moveToTrash(note.id) },
                                        onColorPickRequest = { colorPickNoteId = note.id },
                                        onDuplicate = { viewModel.duplicateNote(note.id) },
                                        onMoveManualUp = if (sortOrder == "manual" && index > 0) { { viewModel.moveManualNote(note.id, -1) } } else null,
                                        onMoveManualDown = if (sortOrder == "manual" && index < otherNotes.size - 1) { { viewModel.moveManualNote(note.id, 1) } } else null
                                    )
                                }
                            }
                        } else {
                            // Single Column List with Swipe-to-Archive (right) and Swipe-to-Trash w/ Confirm (left)
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 120.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                if (pinnedNotes.isNotEmpty()) {
                                    item {
                                        Text(
                                            text = "PINNED",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(vertical = 2.dp)
                                        )
                                    }
                                    itemsIndexed(pinnedNotes, key = { _, note -> note.id }) { index, note ->
                                        SwipeableNoteListRow(
                                            enabled = !isSelectionMode,
                                            onSwipeArchive = {
                                                if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                viewModel.toggleArchive(note.id)
                                            },
                                            onSwipeTrashRequest = {
                                                if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                swipeTrashNoteId = note.id
                                            }
                                        ) {
                                            NoteCard(
                                                note = note,
                                                isUnlocked = unlockedNoteIds.contains(note.id),
                                                isSelectionMode = isSelectionMode,
                                                isSelected = selectedNoteIds.contains(note.id),
                                                isCompact = isCompactCards,
                                                hapticsEnabled = hapticsEnabled,
                                                searchQuery = searchQuery,
                                                folderName = note.folderId?.let { folderNameMap[it] },
                                                preloadedPreview = preloadedPreviews[note.id],
                                                onClick = { handleNoteClick(note) },
                                                onLongClick = { viewModel.toggleNoteSelection(note.id) },
                                                onTogglePin = { viewModel.togglePin(note.id) },
                                                onToggleArchive = { viewModel.toggleArchive(note.id) },
                                                onMoveToTrash = { viewModel.moveToTrash(note.id) },
                                                onColorPickRequest = { colorPickNoteId = note.id },
                                                onDuplicate = { viewModel.duplicateNote(note.id) },
                                                onMovePinnedLeft = if (index > 0) { { viewModel.movePinnedNote(note.id, -1) } } else null,
                                                onMovePinnedRight = if (index < pinnedNotes.size - 1) { { viewModel.movePinnedNote(note.id, 1) } } else null
                                            )
                                        }
                                    }
                                    item {
                                        Text(
                                            text = "OTHERS",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.outline,
                                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                                        )
                                    }
                                }

                                itemsIndexed(otherNotes, key = { _, note -> note.id }) { index, note ->
                                    SwipeableNoteListRow(
                                        enabled = !isSelectionMode,
                                        onSwipeArchive = {
                                            if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            viewModel.toggleArchive(note.id)
                                        },
                                        onSwipeTrashRequest = {
                                            if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            swipeTrashNoteId = note.id
                                        }
                                    ) {
                                        NoteCard(
                                            note = note,
                                            isUnlocked = unlockedNoteIds.contains(note.id),
                                            isSelectionMode = isSelectionMode,
                                            isSelected = selectedNoteIds.contains(note.id),
                                            isCompact = isCompactCards,
                                            hapticsEnabled = hapticsEnabled,
                                            searchQuery = searchQuery,
                                            folderName = note.folderId?.let { folderNameMap[it] },
                                            preloadedPreview = preloadedPreviews[note.id],
                                            onClick = { handleNoteClick(note) },
                                            onLongClick = { viewModel.toggleNoteSelection(note.id) },
                                            onTogglePin = { viewModel.togglePin(note.id) },
                                            onToggleArchive = { viewModel.toggleArchive(note.id) },
                                            onMoveToTrash = { viewModel.moveToTrash(note.id) },
                                            onColorPickRequest = { colorPickNoteId = note.id },
                                            onDuplicate = { viewModel.duplicateNote(note.id) },
                                            onMoveManualUp = if (sortOrder == "manual" && index > 0) { { viewModel.moveManualNote(note.id, -1) } } else null,
                                            onMoveManualDown = if (sortOrder == "manual" && index < otherNotes.size - 1) { { viewModel.moveManualNote(note.id, 1) } } else null
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Quick Color Picker Dialog / Sheet
                if (colorPickNoteId != null) {
                    val note = activeNotes.find { it.id == colorPickNoteId }
                    if (note != null) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(16.dp)
                                .clip(RoundedCornerShape(24.dp)),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            tonalElevation = 8.dp
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Pick Color Label", style = MaterialTheme.typography.titleMedium)
                                    IconButton(onClick = { colorPickNoteId = null }) {
                                        Icon(Icons.Default.Close, contentDescription = "Close")
                                    }
                                }
                                ColorPicker(
                                    selectedColorId = note.colorHex,
                                    onColorSelected = { newColor ->
                                        colorPickNoteId = null
                                        viewModel.updateNoteColorFast(note, newColor)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Swipe-to-Trash Confirmation Dialog (never deletes without confirmation)
    swipeTrashNoteId?.let { noteId ->
        AlertDialog(
            onDismissRequest = { swipeTrashNoteId = null },
            title = { Text("Move note to Trash?") },
            text = { Text("You can restore this note from the Trash within 30 days.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.moveToTrash(noteId)
                        swipeTrashNoteId = null
                    }
                ) {
                    Text("Move to Trash", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { swipeTrashNoteId = null }) { Text("Cancel") }
            }
        )
    }

    // Templates Picker Dialog
    if (showTemplatesDialog) {
        AlertDialog(
            onDismissRequest = { showTemplatesDialog = false },
            icon = { Icon(Icons.Default.LibraryAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("New Note from Template") },
            text = {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(allTemplates, key = { it.id }) { tpl ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    showTemplatesDialog = false
                                    viewModel.createNoteFromTemplate(tpl) { createdId ->
                                        onNoteClick(createdId)
                                    }
                                }
                                .testTag("template_item_${tpl.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        tpl.name,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        if (tpl.isBuiltIn) "Built-in • ${tpl.type}" else "Custom • ${tpl.type}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (!tpl.isBuiltIn) {
                                    IconButton(onClick = { viewModel.deleteCustomTemplate(tpl.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete Template", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTemplatesDialog = false }) { Text("Close") }
            }
        )
    }

    // New Folder Dialog
    if (showNewFolderDialog) {
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text("Create Folder") },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    label = { Text("Folder Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("new_folder_name_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.createFolder(newFolderName)
                        showNewFolderDialog = false
                    },
                    enabled = newFolderName.isNotBlank()
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Rename Folder Dialog
    folderToEdit?.let { folder ->
        AlertDialog(
            onDismissRequest = { folderToEdit = null },
            title = { Text("Rename Folder") },
            text = {
                OutlinedTextField(
                    value = editFolderName,
                    onValueChange = { editFolderName = it },
                    label = { Text("Folder Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.renameFolder(folder, editFolderName)
                        folderToEdit = null
                    },
                    enabled = editFolderName.isNotBlank()
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { folderToEdit = null }) { Text("Cancel") }
            }
        )
    }

    // Delete Folder Confirmation Dialog
    folderToDelete?.let { folder ->
        AlertDialog(
            onDismissRequest = { folderToDelete = null },
            title = { Text("Delete folder '${folder.name}'?") },
            text = { Text("Notes inside this folder will NOT be deleted — they will become Unfiled.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteFolder(folder.id)
                        folderToDelete = null
                    }
                ) { Text("Delete Folder", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { folderToDelete = null }) { Text("Cancel") }
            }
        )
    }

    // Bulk Move to Folder Dialog
    if (showBulkFolderDialog) {
        AlertDialog(
            onDismissRequest = { showBulkFolderDialog = false },
            title = { Text("Move ${selectedNoteIds.size} notes to Folder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(
                        onClick = {
                            viewModel.bulkMoveToFolder(null)
                            showBulkFolderDialog = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Unfiled (No Folder)") }
                    allFolders.forEach { folder ->
                        TextButton(
                            onClick = {
                                viewModel.bulkMoveToFolder(folder.id)
                                showBulkFolderDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(folder.name) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBulkFolderDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Bulk Add Tag Dialog
    if (showBulkTagDialog) {
        AlertDialog(
            onDismissRequest = { showBulkTagDialog = false },
            title = { Text("Add Tag to ${selectedNoteIds.size} notes") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = bulkTagInput,
                        onValueChange = { bulkTagInput = it },
                        label = { Text("Tag name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (allTags.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            allTags.forEach { tag ->
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        viewModel.bulkAddTag(tag.name)
                                        showBulkTagDialog = false
                                    },
                                    label = { Text("#${tag.name}") }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.bulkAddTag(bulkTagInput.trim())
                        showBulkTagDialog = false
                    },
                    enabled = bulkTagInput.isNotBlank()
                ) { Text("Apply Tag") }
            },
            dismissButton = {
                TextButton(onClick = { showBulkTagDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Bulk Color Picker Dialog
    if (showBulkColorDialog) {
        AlertDialog(
            onDismissRequest = { showBulkColorDialog = false },
            title = { Text("Set Color for ${selectedNoteIds.size} notes") },
            text = {
                ColorPicker(
                    selectedColorId = "default",
                    onColorSelected = { colorId ->
                        viewModel.bulkChangeColor(colorId)
                        showBulkColorDialog = false
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = { showBulkColorDialog = false }) { Text("Close") }
            }
        )
    }

    // Bulk Merge Confirmation Dialog
    if (showBulkMergeConfirm) {
        AlertDialog(
            onDismissRequest = { showBulkMergeConfirm = false },
            title = { Text("Merge ${selectedNoteIds.size} selected notes?") },
            text = { Text("Combines titles, body text, checklists, tags, and images into one new note.") },
            confirmButton = {
                Button(
                    onClick = {
                        showBulkMergeConfirm = false
                        viewModel.mergeSelectedNotes { mergedId ->
                            onNoteClick(mergedId)
                        }
                    }
                ) { Text("Merge") }
            },
            dismissButton = {
                TextButton(onClick = { showBulkMergeConfirm = false }) { Text("Cancel") }
            }
        )
    }

    // Bulk Trash Confirmation Dialog
    if (showBulkDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showBulkDeleteConfirm = false },
            title = { Text("Move ${selectedNoteIds.size} notes to Trash?") },
            text = { Text("You can restore them from the Trash within 30 days.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showBulkDeleteConfirm = false
                        viewModel.bulkMoveToTrash()
                    }
                ) { Text("Move to Trash", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showBulkDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }

    // Protected Note Unlock Password Dialog
    if (noteToUnlock != null) {
        val target = noteToUnlock!!
        val fragmentActivity = context as? FragmentActivity

        LaunchedEffect(target.id) {
            if (fragmentActivity != null && BiometricHelper.isBiometricAvailable(context)) {
                BiometricHelper.showBiometricPrompt(
                    activity = fragmentActivity,
                    title = "Unlock Protected Note",
                    subtitle = "Use fingerprint or face unlock to open note",
                    onSuccess = {
                        viewModel.unlockNote(target.id)
                        val destId = target.id
                        noteToUnlock = null
                        onNoteClick(destId)
                    }
                )
            }
        }

        if (showSecurityRecovery) {
            AlertDialog(
                onDismissRequest = {
                    showSecurityRecovery = false
                    recoveryAnswerInput = ""
                    recoveryErrorMessage = null
                },
                icon = { Icon(Icons.Default.HelpOutline, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                title = { Text("Note Lock Recovery") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Answer your security question to unlock this note:")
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
                            modifier = Modifier.fillMaxWidth().testTag("unlock_recovery_answer_input")
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            val expected = securityAnswer.trim()
                            val given = recoveryAnswerInput.trim()
                            val isMatch = expected.isBlank() || given.equals(expected, ignoreCase = true)
                            if (isMatch) {
                                viewModel.unlockNote(target.id)
                                val destId = target.id
                                showSecurityRecovery = false
                                recoveryAnswerInput = ""
                                noteToUnlock = null
                                onNoteClick(destId)
                            } else {
                                recoveryErrorMessage = "Incorrect answer"
                            }
                        },
                        modifier = Modifier.testTag("unlock_recovery_confirm_button")
                    ) {
                        Text("Unlock Note")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            showSecurityRecovery = false
                            recoveryAnswerInput = ""
                            recoveryErrorMessage = null
                        }
                    ) {
                        Text("Back")
                    }
                }
            )
        } else {
            AlertDialog(
                onDismissRequest = { noteToUnlock = null },
                icon = { Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                title = { Text("Unlock Protected Note") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Enter password or PIN to view this protected note.")
                        OutlinedTextField(
                            value = unlockPasswordInput,
                            onValueChange = {
                                unlockPasswordInput = it
                                if (unlockCooldownSeconds == 0) unlockErrorMessage = null
                            },
                            enabled = unlockCooldownSeconds == 0,
                            label = { Text("Password / PIN") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            isError = unlockErrorMessage != null || unlockCooldownSeconds > 0,
                            supportingText = {
                                val errText = if (unlockCooldownSeconds > 0) {
                                    "Too many wrong attempts. Wait ${unlockCooldownSeconds}s"
                                } else unlockErrorMessage
                                if (errText != null) {
                                    Text(errText, color = MaterialTheme.colorScheme.error)
                                }
                            },
                            modifier = Modifier.fillMaxWidth().testTag("unlock_password_input")
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = unlockCooldownSeconds == 0,
                        onClick = {
                            if (unlockCooldownSeconds > 0) return@TextButton
                            if (BackupSerializer.isSealedEncryptedNote(target)) {
                                scope.launch {
                                    val unsealed = viewModel.tryUnlockAndUnsealNote(target, unlockPasswordInput)
                                    if (unsealed) {
                                        failedUnlockAttempts = 0
                                        unlockCooldownSeconds = 0
                                        val destId = target.id
                                        noteToUnlock = null
                                        onNoteClick(destId)
                                    } else {
                                        failedUnlockAttempts++
                                        if (failedUnlockAttempts >= 5) {
                                            unlockCooldownSeconds = 30
                                            unlockErrorMessage = "Locked out for 30s"
                                        } else {
                                            unlockErrorMessage = "Incorrect password ($failedUnlockAttempts/5)"
                                        }
                                    }
                                }
                            } else {
                                val notePass = target.protectedPassword
                                val isValid = when {
                                    !notePass.isNullOrBlank() -> unlockPasswordInput == notePass
                                    masterNotesPassword.isNotBlank() -> unlockPasswordInput == masterNotesPassword
                                    appLockPin.isNotBlank() -> unlockPasswordInput == appLockPin
                                    else -> unlockPasswordInput.isNotBlank()
                                }

                                if (isValid) {
                                    failedUnlockAttempts = 0
                                    unlockCooldownSeconds = 0
                                    viewModel.unlockNote(target.id)
                                    val destId = target.id
                                    noteToUnlock = null
                                    onNoteClick(destId)
                                } else {
                                    failedUnlockAttempts++
                                    if (failedUnlockAttempts >= 5) {
                                        unlockCooldownSeconds = 30
                                        unlockErrorMessage = "Locked out for 30s"
                                    } else {
                                        unlockErrorMessage = "Incorrect password ($failedUnlockAttempts/5)"
                                    }
                                }
                            }
                        },
                        modifier = Modifier.testTag("unlock_confirm_button")
                    ) {
                        Text("Unlock")
                    }
                },
                dismissButton = {
                    Row {
                        TextButton(
                            onClick = { showSecurityRecovery = true },
                            modifier = Modifier.testTag("unlock_forgot_password_button")
                        ) {
                            Text("Forgot?")
                        }
                        TextButton(onClick = { noteToUnlock = null }) {
                            Text("Cancel")
                        }
                    }
                }
            )
        }
    }

    // Filter Notes by Color Dialog
    if (showColorFilterDialog) {
        AlertDialog(
            onDismissRequest = { showColorFilterDialog = false },
            icon = { Icon(Icons.Default.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("Filter Notes by Color") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Select a color label to show only matching notes:",
                        style = MaterialTheme.typography.bodyMedium
                    )

                    ColorPicker(
                        selectedColorId = selectedColorFilter ?: "default",
                        onColorSelected = { colorId ->
                            if (colorId == "default") {
                                viewModel.setSelectedColorFilter(null)
                            } else {
                                viewModel.setSelectedColorFilter(colorId)
                            }
                            showColorFilterDialog = false
                        }
                    )
                }
            },
            confirmButton = {
                if (selectedColorFilter != null) {
                    TextButton(
                        onClick = {
                            viewModel.setSelectedColorFilter(null)
                            showColorFilterDialog = false
                        }
                    ) {
                        Text("Clear Color Filter")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showColorFilterDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableNoteListRow(
    enabled: Boolean,
    onSwipeArchive: () -> Unit,
    onSwipeTrashRequest: () -> Unit,
    content: @Composable () -> Unit
) {
    if (!enabled) {
        content()
        return
    }
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    onSwipeArchive()
                    false
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    onSwipeTrashRequest()
                    false
                }
                SwipeToDismissBoxValue.Settled -> false
            }
        }
    )
    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {
            val dir = dismissState.dismissDirection
            val bgColor = when (dir) {
                SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.secondaryContainer
                SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.errorContainer
                else -> Color.Transparent
            }
            val align = when (dir) {
                SwipeToDismissBoxValue.StartToEnd -> Alignment.CenterStart
                SwipeToDismissBoxValue.EndToStart -> Alignment.CenterEnd
                else -> Alignment.Center
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(16.dp))
                    .background(bgColor)
                    .padding(horizontal = 20.dp),
                contentAlignment = align
            ) {
                when (dir) {
                    SwipeToDismissBoxValue.StartToEnd -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Archive, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                        Spacer(Modifier.width(6.dp))
                        Text("Archive", color = MaterialTheme.colorScheme.onSecondaryContainer, fontWeight = FontWeight.Bold)
                    }
                    SwipeToDismissBoxValue.EndToStart -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Trash", color = MaterialTheme.colorScheme.onErrorContainer, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                    }
                    else -> Unit
                }
            }
        },
        content = { content() }
    )
}
