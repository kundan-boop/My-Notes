package com.example.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.cache.PreloadedNotePreview
import com.example.data.local.Converters
import com.example.data.local.NoteEntity
import com.example.ui.theme.NoteColors
import com.example.util.RichTextRenderer
import com.example.util.ShareNoteHelper
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val CARD_REMINDER_DATE_FORMAT by lazy {
    SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault())
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun NoteCard(
    note: NoteEntity,
    isUnlocked: Boolean = false,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    isCompact: Boolean = false,
    hapticsEnabled: Boolean = true,
    searchQuery: String = "",
    folderName: String? = null,
    preloadedPreview: PreloadedNotePreview? = null,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onTogglePin: () -> Unit,
    onToggleArchive: () -> Unit,
    onMoveToTrash: () -> Unit,
    onColorPickRequest: () -> Unit,
    onDuplicate: (() -> Unit)? = null,
    onMovePinnedLeft: (() -> Unit)? = null,
    onMovePinnedRight: (() -> Unit)? = null,
    onMoveManualUp: (() -> Unit)? = null,
    onMoveManualDown: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var showMenu by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    val darkTheme = isSystemInDarkTheme()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    val preset = NoteColors.getPreset(note.colorHex)
    val cardBg = if (preset.id == "default") {
        MaterialTheme.colorScheme.surface
    } else {
        if (darkTheme) preset.darkBg else preset.lightBg
    }

    val cardBorder = when {
        isSelected -> MaterialTheme.colorScheme.primary
        preset.id == "default" -> MaterialTheme.colorScheme.outlineVariant
        else -> if (darkTheme) preset.darkBorder else preset.lightBorder
    }

    val textColor = if (preset.id == "default") {
        MaterialTheme.colorScheme.onSurface
    } else {
        if (darkTheme) Color(0xFFF1F5F9) else Color(0xFF0F172A)
    }

    val isMasked = note.isProtected && !isUnlocked
    val matchingPreview = preloadedPreview?.takeIf { it.updatedAt == note.updatedAt }

    val checklistItems = remember(note.checklistJson, matchingPreview) {
        matchingPreview?.checklistItems ?: Converters.jsonToChecklist(note.checklistJson)
    }

    val tagNames = remember(note.tagsJson, matchingPreview) {
        matchingPreview?.tagNames ?: Converters.jsonToStringList(note.tagsJson)
    }

    val attachmentPaths = remember(note.attachmentsJson, matchingPreview) {
        matchingPreview?.attachmentPaths ?: Converters.jsonToStringList(note.attachmentsJson)
    }

    val existingAttachmentFiles = remember(attachmentPaths) {
        attachmentPaths.take(3).map { File(it) }.filter { it.exists() }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(if (isSelected) 2.5.dp else 1.dp, cardBorder, RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("note_card_${note.id}"),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else cardBg
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 4.dp else 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(if (isCompact) 8.dp else 12.dp)
        ) {
            // Header: Title + Selection / Protected / Pin / Menu
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isSelectionMode) {
                        Icon(
                            imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                            contentDescription = if (isSelected) "Selected" else "Not selected",
                            tint = if (isSelected) MaterialTheme.colorScheme.primary else textColor.copy(alpha = 0.55f),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                    }

                    if (note.isProtected) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Protected note",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                    }

                    val displayTitle = when {
                        isMasked -> "Protected Note"
                        note.title.isNotBlank() -> note.title
                        else -> "Untitled Note"
                    }
                    val titleAnnotated = remember(displayTitle, searchQuery) {
                        highlightQuery(displayTitle, searchQuery)
                    }

                    Text(
                        text = titleAnnotated,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!isSelectionMode) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (note.isPinned && onMovePinnedLeft != null) {
                            IconButton(
                                onClick = onMovePinnedLeft,
                                modifier = Modifier.size(28.dp).testTag("move_pinned_left_${note.id}")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Move Pinned Left",
                                    tint = textColor.copy(alpha = 0.7f),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }

                        if (note.isPinned && onMovePinnedRight != null) {
                            IconButton(
                                onClick = onMovePinnedRight,
                                modifier = Modifier.size(28.dp).testTag("move_pinned_right_${note.id}")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = "Move Pinned Right",
                                    tint = textColor.copy(alpha = 0.7f),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }

                        if (!note.isPinned && onMoveManualUp != null) {
                            IconButton(
                                onClick = onMoveManualUp,
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(
                                    Icons.Default.ArrowUpward,
                                    contentDescription = "Move Up",
                                    tint = textColor.copy(alpha = 0.7f),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        if (!note.isPinned && onMoveManualDown != null) {
                            IconButton(
                                onClick = onMoveManualDown,
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(
                                    Icons.Default.ArrowDownward,
                                    contentDescription = "Move Down",
                                    tint = textColor.copy(alpha = 0.7f),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onTogglePin()
                            },
                            modifier = Modifier
                                .size(32.dp)
                                .testTag("pin_note_button_${note.id}")
                        ) {
                            Icon(
                                imageVector = if (note.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                contentDescription = if (note.isPinned) "Unpin Note" else "Pin Note",
                                tint = if (note.isPinned) MaterialTheme.colorScheme.primary else textColor.copy(alpha = 0.6f),
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        Box {
                            IconButton(
                                onClick = { showMenu = true },
                                modifier = Modifier
                                    .size(32.dp)
                                    .testTag("note_menu_button_${note.id}")
                            ) {
                                Icon(
                                    Icons.Default.MoreVert,
                                    contentDescription = "More Options",
                                    tint = textColor.copy(alpha = 0.6f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            DropdownMenu(
                                expanded = showMenu,
                                onDismissRequest = { showMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(if (note.isPinned) "Unpin" else "Pin") },
                                    onClick = {
                                        showMenu = false
                                        onTogglePin()
                                    },
                                    leadingIcon = { Icon(Icons.Filled.PushPin, contentDescription = null) }
                                )
                                if (onDuplicate != null && !isMasked) {
                                    DropdownMenuItem(
                                        text = { Text("Duplicate") },
                                        onClick = {
                                            showMenu = false
                                            onDuplicate()
                                        },
                                        leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text(if (note.isArchived) "Unarchive" else "Archive") },
                                    onClick = {
                                        showMenu = false
                                        onToggleArchive()
                                    },
                                    leadingIcon = {
                                        Icon(
                                            if (note.isArchived) Icons.Default.Unarchive else Icons.Default.Archive,
                                            contentDescription = null
                                        )
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Share Note") },
                                    onClick = {
                                        showMenu = false
                                        ShareNoteHelper.shareNote(context, note)
                                    },
                                    leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) }
                                )
                                DropdownMenuItem(
                                    text = { Text("Color Label") },
                                    onClick = {
                                        showMenu = false
                                        onColorPickRequest()
                                    },
                                    leadingIcon = { Icon(Icons.Default.Palette, contentDescription = null) }
                                )
                                DropdownMenuItem(
                                    text = { Text("Move to Trash") },
                                    onClick = {
                                        showMenu = false
                                        showDeleteConfirmDialog = true
                                    },
                                    leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) }
                                )
                            }
                        }
                    }
                }
            }

            if (isMasked) {
                Spacer(Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Locked content • Tap to unlock",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                // Image Preview Grid
                if (existingAttachmentFiles.isNotEmpty() && !isCompact) {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        existingAttachmentFiles.forEach { file ->
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(file)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = "Attachment preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(56.dp)
                                    .clip(RoundedCornerShape(6.dp))
                            )
                        }
                    }
                }

                // Voice Note Indicator
                if (note.type == "voice" && !note.audioPath.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Mic,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Voice Note",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                // Rich Text Content Preview (preloaded & memoized, with search highlight when searching)
                val previewText = remember(note.content, note.updatedAt, searchQuery, matchingPreview, textColor) {
                    if (note.content.isBlank()) {
                        AnnotatedString("")
                    } else if (searchQuery.isNotBlank()) {
                        val plain = matchingPreview?.plainBody ?: RichTextRenderer.stripHtmlPreview(note.content)
                        if (plain.isBlank()) AnnotatedString("") else highlightQuery(plain, searchQuery)
                    } else {
                        val rich = matchingPreview?.richBody ?: RichTextRenderer.parseRichText(note.content, Color.Unspecified)
                        if (rich.text.isBlank()) AnnotatedString("") else rich
                    }
                }
                if (previewText.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = previewText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = textColor.copy(alpha = 0.85f),
                        maxLines = if (isCompact) 2 else 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Checklist Preview Mode
                if (checklistItems.isNotEmpty()) {
                    val maxCheckPreview = if (isCompact) 1 else 2
                    Spacer(Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        checklistItems.take(maxCheckPreview).forEach { item ->
                            val itemAnnotated = remember(item.text, searchQuery) {
                                highlightQuery(item.text, searchQuery)
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = if (item.isChecked) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (item.isChecked) MaterialTheme.colorScheme.primary else textColor.copy(alpha = 0.5f),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = itemAnnotated,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None
                                    ),
                                    color = if (item.isChecked) textColor.copy(alpha = 0.5f) else textColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (checklistItems.size > maxCheckPreview) {
                            Text(
                                text = "+ ${checklistItems.size - maxCheckPreview} more items",
                                style = MaterialTheme.typography.labelSmall,
                                color = textColor.copy(alpha = 0.6f)
                            )
                        }
                    }
                }
            }

            // Folder, Tag Chips & Reminder Pill
            if (!folderName.isNullOrBlank() || tagNames.isNotEmpty() || note.reminderAt != null) {
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (!folderName.isNullOrBlank()) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Folder,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(10.dp)
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = folderName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }

                    if (note.reminderAt != null) {
                        val reminderFormatted = remember(note.reminderAt) {
                            synchronized(CARD_REMINDER_DATE_FORMAT) {
                                CARD_REMINDER_DATE_FORMAT.format(Date(note.reminderAt))
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    if (note.reminderRepeat != "none") Icons.Default.Repeat else Icons.Default.Notifications,
                                    contentDescription = null,
                                    modifier = Modifier.size(10.dp),
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = reminderFormatted,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }

                    tagNames.forEach { tagName ->
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest
                        ) {
                            Text(
                                text = "#$tagName",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            title = { Text("Move note to Trash?") },
            text = { Text("You can restore this note from the Trash within 30 days before it is permanently removed.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirmDialog = false
                        onMoveToTrash()
                    }
                ) {
                    Text("Move to Trash", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

private fun highlightQuery(source: String, query: String): AnnotatedString {
    val cleanQuery = query.trim()
    if (cleanQuery.isBlank() || source.isBlank()) return AnnotatedString(source)
    return buildAnnotatedString {
        append(source)
        val lowerSrc = source.lowercase()
        val lowerQ = cleanQuery.lowercase()
        var idx = lowerSrc.indexOf(lowerQ)
        while (idx >= 0) {
            addStyle(
                style = SpanStyle(
                    background = Color(0xFFFDE047),
                    color = Color(0xFF0F172A),
                    fontWeight = FontWeight.Bold
                ),
                start = idx,
                end = idx + lowerQ.length
            )
            idx = lowerSrc.indexOf(lowerQ, idx + lowerQ.length)
        }
    }
}
