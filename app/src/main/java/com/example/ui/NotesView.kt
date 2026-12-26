package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Note
import com.example.data.NoteBlockType
import com.example.data.NotesRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun NotesView(
    cloudUid: String?,
    onOpenSettings: () -> Unit,
    openCreateSignal: Int = 0,
    onEditorVisibilityChange: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    if (cloudUid.isNullOrBlank()) {
        LaunchedEffect(Unit) { onEditorVisibilityChange(false) }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Description,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = "Suas Notas na Nuvem",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Conecte sua conta Google nas Configurações para criar e sincronizar notas, listas e checkpoints entre celular e navegador.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("notes_connect_google_button")
                    ) {
                        Text("Abrir Configurações")
                    }
                }
            }
        }
        return
    }

    key(cloudUid) {
        val repository = remember(cloudUid) { NotesRepository(context) }
        var notes by remember { mutableStateOf<List<Note>>(emptyList()) }
        var isLoading by remember { mutableStateOf(true) }
        var loadError by remember { mutableStateOf<String?>(null) }
        var searchQuery by rememberSaveable { mutableStateOf("") }
        var activeNote by remember { mutableStateOf<Note?>(null) }
        var notePendingDelete by remember { mutableStateOf<Note?>(null) }
        var lastHandledSignal by remember { mutableStateOf(openCreateSignal) }

        LaunchedEffect(activeNote) {
            onEditorVisibilityChange(activeNote != null)
        }

        LaunchedEffect(openCreateSignal) {
            if (openCreateSignal > lastHandledSignal) {
                lastHandledSignal = openCreateSignal
                activeNote = Note.emptyDraft(cloudUid)
            }
        }

        LaunchedEffect(cloudUid) {
            isLoading = true
            loadError = null
            repository.observeNotes(cloudUid)
                .catch { e ->
                    if (e is CancellationException) throw e
                    loadError = e.localizedMessage ?: "Não foi possível carregar suas notas."
                    isLoading = false
                }
                .collect { snap ->
                    notes = snap.items
                    isLoading = false
                    loadError = null
                }
        }

        AnimatedContent(
            targetState = activeNote,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "notes_list_editor_transition"
        ) { editing ->
            if (editing != null) {
                NoteEditorScreen(
                    initialNote = editing,
                    isExisting = notes.any { it.id == editing.id },
                    onSave = { updated -> repository.saveNote(updated) },
                    onDelete = { noteId ->
                        scope.launch {
                            repository.deleteNote(noteId)
                        }
                        activeNote = null
                    },
                    onBack = { activeNote = null }
                )
            } else {
                val filtered = remember(notes, searchQuery) {
                    Note.filterAndSort(notes, searchQuery)
                }
                val pinned = remember(filtered) { filtered.filter { it.pinned } }
                val recent = remember(filtered) { filtered.filterNot { it.pinned } }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Buscar por título ou conteúdo...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Limpar busca")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("notes_search_input")
                    )

                    when {
                        isLoading -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                        loadError != null -> {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = loadError ?: "Erro ao carregar notas.",
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                        filtered.isEmpty() -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Description,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                        modifier = Modifier.size(48.dp)
                                    )
                                    Text(
                                        text = if (searchQuery.isBlank()) {
                                            "Nenhuma nota ainda"
                                        } else {
                                            "Nenhuma nota encontrada para \"$searchQuery\""
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (searchQuery.isBlank()) {
                                        Text(
                                            text = "Crie textos simples, listas numeradas, bullets, checkpoints ou dite por voz 100% local.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Button(
                                            onClick = { activeNote = Note.emptyDraft(cloudUid) },
                                            modifier = Modifier.testTag("empty_new_note_button")
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Nova nota")
                                        }
                                    }
                                }
                            }
                        }
                        else -> {
                            LazyColumn(
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(bottom = 96.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (pinned.isNotEmpty()) {
                                    item(key = "header_pinned") {
                                        Text(
                                            text = "FIXADAS",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                                        )
                                    }
                                    items(pinned, key = { it.id }) { note ->
                                        NoteListCard(
                                            note = note,
                                            onClick = { activeNote = note },
                                            onTogglePin = {
                                                scope.launch { repository.togglePin(note) }
                                            },
                                            onDelete = { notePendingDelete = note }
                                        )
                                    }
                                }
                                if (recent.isNotEmpty()) {
                                    item(key = "header_recent") {
                                        Text(
                                            text = if (pinned.isNotEmpty()) "RECENTES" else "SUAS NOTAS",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(top = if (pinned.isNotEmpty()) 10.dp else 4.dp, bottom = 2.dp)
                                        )
                                    }
                                    items(recent, key = { it.id }) { note ->
                                        NoteListCard(
                                            note = note,
                                            onClick = { activeNote = note },
                                            onTogglePin = {
                                                scope.launch { repository.togglePin(note) }
                                            },
                                            onDelete = { notePendingDelete = note }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (notePendingDelete != null) {
            val target = notePendingDelete!!
            AlertDialog(
                onDismissRequest = { notePendingDelete = null },
                title = { Text("Excluir nota?") },
                text = { Text("A nota \"${target.effectiveTitle()}\" será removida da sua conta Google.") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            scope.launch { repository.deleteNote(target.id) }
                            notePendingDelete = null
                        },
                        modifier = Modifier.testTag("confirm_delete_note_button")
                    ) {
                        Text("Excluir", color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { notePendingDelete = null }) {
                        Text("Cancelar")
                    }
                }
            )
        }
    }
}

@Composable
private fun NoteListCard(
    note: Note,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit
) {
    val (checksDone, checksTotal) = note.checkpointStats
    val dateLabel = remember(note.updatedAt, note.createdAt) {
        val ts = note.updatedAt?.toDate() ?: note.createdAt?.toDate() ?: Date()
        SimpleDateFormat("dd MMM · HH:mm", Locale("pt", "BR")).format(ts)
    }
    val preview = remember(note.blocks, note.plainText) {
        val lines = note.blocks.filter { it.text.isNotBlank() }.take(3)
        if (lines.isEmpty()) {
            "Nota vazia"
        } else {
            lines.mapIndexed { idx, b ->
                when (b.blockType) {
                    NoteBlockType.BULLET -> "• ${b.text}"
                    NoteBlockType.NUMBER -> "${idx + 1}. ${b.text}"
                    NoteBlockType.CHECK -> "${if (b.checked) "☑" else "☐"} ${b.text}"
                    NoteBlockType.TEXT -> b.text
                }
            }.joinToString("\n")
        }
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (note.pinned) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (note.pinned) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("note_card_${note.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = note.effectiveTitle(),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onTogglePin,
                    modifier = Modifier.testTag("pin_note_${note.id}")
                ) {
                    Icon(
                        imageVector = if (note.pinned) Icons.Default.PushPin else Icons.Outlined.PushPin,
                        contentDescription = if (note.pinned) "Desafixar nota" else "Fixar nota",
                        tint = if (note.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_note_${note.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Excluir nota",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Text(
                text = preview,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 8.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp, top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = dateLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )
                if (checksTotal > 0) {
                    Surface(
                        color = if (checksDone == checksTotal) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "$checksDone/$checksTotal",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}
