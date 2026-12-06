package com.example.feature.notes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.i18n.LocalStrings
import com.example.core.time.DateTimeUtils
import com.example.data.local.entity.NoteEntity
import com.example.ui.MamoUiState
import com.example.ui.components.EmptyLuxuryState
import com.example.ui.components.GlassCard
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.theme.*

@Composable
fun NotesScreen(
    state: MamoUiState.Ready,
    openEditorSignal: Int,
    onSaveNote: (NoteEntity) -> Unit,
    onDeleteNote: (NoteEntity) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val mamo = LocalMamoColors.current
    val is24Hour = android.text.format.DateFormat.is24HourFormat(context)

    var query by remember { mutableStateOf("") }
    var showArchived by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<NoteEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    LaunchedEffect(openEditorSignal) {
        if (openEditorSignal > 0) {
            editingNote = null
            showEditor = true
        }
    }

    val filteredNotes = remember(state.notes, query, showArchived) {
        state.notes.filter { note ->
            val matchesArchive = note.isArchived == showArchived
            val matchesSearch = query.isBlank() ||
                note.title.contains(query, ignoreCase = true) ||
                note.content.contains(query, ignoreCase = true)
            matchesArchive && matchesSearch
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(strings.moduleNotes, style = MaterialTheme.typography.headlineMedium, color = mamo.textPrimary)
                FilterChip(
                    selected = showArchived,
                    onClick = { showArchived = !showArchived },
                    label = { Text(strings.showArchived) }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(strings.searchNotesHint) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = strings.searchNotesHint, tint = mamo.goldAccent) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("notes_search_input")
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (filteredNotes.isEmpty()) {
                EmptyLuxuryState(
                    icon = Icons.Default.NoteAlt,
                    title = strings.moduleNotes,
                    subtitle = strings.noteBody
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredNotes, key = { it.id }) { note ->
                        val accentColor = noteTokenToAccent(note.colorToken)
                        GlassCard(
                            cornerRadius = 20.dp,
                            contentPadding = PaddingValues(16.dp),
                            onClick = {
                                editingNote = note
                                showEditor = true
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(accentColor)
                                    )
                                    Text(
                                        text = note.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = mamo.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row {
                                    IconButton(onClick = { onSaveNote(note.copy(isPinned = !note.isPinned)) }) {
                                        Icon(
                                            imageVector = Icons.Default.PushPin,
                                            contentDescription = strings.pinNote,
                                            tint = if (note.isPinned) mamo.goldBright else mamo.textSecondary
                                        )
                                    }
                                    IconButton(onClick = { onSaveNote(note.copy(isArchived = !note.isArchived)) }) {
                                        Icon(
                                            imageVector = if (note.isArchived) Icons.Default.Unarchive else Icons.Default.Archive,
                                            contentDescription = if (note.isArchived) strings.unarchiveNote else strings.archiveNote,
                                            tint = mamo.textSecondary
                                        )
                                    }
                                    IconButton(onClick = { onDeleteNote(note) }) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = strings.delete, tint = mamo.textSecondary)
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            val bodyPreview = if (note.isSensitive && state.security.hideSensitiveContent) {
                                "••••••••••••"
                            } else {
                                note.content
                            }
                            Text(
                                text = bodyPreview,
                                style = MaterialTheme.typography.bodyMedium,
                                color = mamo.textSecondary,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "${DateTimeUtils.formatShortDate(note.updatedAtUtc, strings.isArabic)} • ${DateTimeUtils.formatTime(note.updatedAtUtc, strings.isArabic, is24Hour)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = mamo.goldAccent
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingNote = null
                showEditor = true
            },
            containerColor = mamo.goldBright,
            contentColor = DarkNavy,
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("add_note_fab")
        ) {
            Icon(Icons.Default.Add, contentDescription = strings.addNote)
        }
    }

    if (showEditor) {
        NoteEditorDialog(
            initial = editingNote,
            onDismiss = { showEditor = false },
            onSave = { note ->
                onSaveNote(note)
                showEditor = false
            }
        )
    }
}

@Composable
fun NoteEditorDialog(
    initial: NoteEntity?,
    onDismiss: () -> Unit,
    onSave: (NoteEntity) -> Unit
) {
    val strings = LocalStrings.current
    val mamo = LocalMamoColors.current

    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var content by remember { mutableStateOf(initial?.content.orEmpty()) }
    var colorToken by remember { mutableStateOf(initial?.colorToken ?: "GOLD") }
    var isSensitive by remember { mutableStateOf(initial?.isSensitive ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) strings.addNote else strings.editNote, color = mamo.goldBright) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(strings.noteTitle) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("note_title_input")
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text(strings.noteBody) },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("note_content_input")
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    listOf("GOLD", "EMERALD", "SAPPHIRE", "ROSE", "OBSIDIAN").forEach { token ->
                        val c = noteTokenToAccent(token)
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(
                                    width = if (colorToken == token) 2.5.dp else 1.dp,
                                    color = if (colorToken == token) Color.White else mamo.glassBorder,
                                    shape = CircleShape
                                )
                                .clickable { colorToken = token }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.sensitiveNote, style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isSensitive, onCheckedChange = { isSensitive = it })
                }
            }
        },
        confirmButton = {
            GoldPrimaryButton(
                text = strings.save,
                enabled = title.isNotBlank() || content.isNotBlank(),
                onClick = {
                    val now = System.currentTimeMillis()
                    onSave(
                        (initial ?: NoteEntity(title = "", content = "", createdAtUtc = now)).copy(
                            title = title.trim().ifBlank { content.trim().take(24) },
                            content = content.trim(),
                            colorToken = colorToken,
                            isSensitive = isSensitive,
                            updatedAtUtc = now
                        )
                    )
                },
                modifier = Modifier.testTag("save_note_button")
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

private fun noteTokenToAccent(token: String): Color = when (token) {
    "EMERALD" -> EmeraldSuccess
    "SAPPHIRE" -> SkyAccent
    "ROSE" -> Color(0xFFF472B6)
    "OBSIDIAN" -> SoftGray
    else -> ChampagneGold
}
