package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.Note
import com.example.data.NoteBlock
import com.example.data.NoteBlockType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun NoteEditorScreen(
    initialNote: Note,
    isExisting: Boolean,
    onSave: suspend (Note) -> Result<Unit>,
    onDelete: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var title by remember(initialNote.id) { mutableStateOf(initialNote.title) }
    var blocks by remember(initialNote.id) { mutableStateOf(initialNote.normalizedBlocks()) }
    var pinned by remember(initialNote.id) { mutableStateOf(initialNote.pinned) }
    var focusedBlockId by remember(initialNote.id) { mutableStateOf(blocks.firstOrNull()?.id) }
    var saveStatus by remember { mutableStateOf(if (isExisting) "Salvo" else "Novo rascunho") }
    var hasDirtyChange by remember { mutableStateOf(false) }
    var hasPersisted by remember(initialNote.id) { mutableStateOf(isExisting) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var voiceState by remember { mutableStateOf<LocalVoiceState>(LocalVoiceState.Idle) }

    fun currentNoteSnapshot(): Note {
        return initialNote.copy(
            title = title.trim().take(Note.MAX_TITLE_LEN),
            blocks = blocks,
            plainText = Note.buildPlainText(blocks),
            pinned = pinned
        )
    }

    fun isEffectivelyEmpty(): Boolean {
        return title.isBlank() && blocks.all { it.text.isBlank() }
    }

    suspend fun persistNow() {
        if (!hasDirtyChange && hasPersisted) return
        if (isEffectivelyEmpty() && !hasPersisted) return
        saveStatus = "Salvando…"
        val res = onSave(currentNoteSnapshot())
        if (res.isSuccess) {
            hasPersisted = true
            hasDirtyChange = false
            saveStatus = "Salvo"
        } else {
            saveStatus = "Erro ao salvar"
        }
    }

    LaunchedEffect(title, blocks, pinned) {
        if (!hasDirtyChange) return@LaunchedEffect
        delay(600)
        persistNow()
    }

    val speechHelper = remember(context) {
        OnDeviceSpeechHelper(
            context = context,
            onStateChange = { st -> voiceState = st },
            onFinalText = { spoken ->
                val targetId = focusedBlockId ?: blocks.lastOrNull()?.id
                blocks = if (targetId != null && blocks.any { it.id == targetId }) {
                    blocks.map { block ->
                        if (block.id == targetId) {
                            val sep = if (block.text.isBlank() || block.text.endsWith(" ")) "" else " "
                            block.copy(text = (block.text + sep + spoken).take(NoteBlock.MAX_BLOCK_TEXT_LEN))
                        } else {
                            block
                        }
                    }
                } else {
                    blocks + NoteBlock.create(NoteBlockType.TEXT, spoken)
                }
                hasDirtyChange = true
            }
        )
    }

    DisposableEffect(speechHelper) {
        onDispose { speechHelper.stopAndRelease() }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            speechHelper.startListening("pt-BR")
        } else {
            voiceState = LocalVoiceState.Error(
                message = "Permissão de microfone negada. Ative nas configurações do app para ditar notas offline.",
                showSettingsAction = false
            )
        }
    }

    fun handleVoiceButtonClick() {
        if (voiceState is LocalVoiceState.Listening) {
            speechHelper.stopListening()
            return
        }
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            speechHelper.startListening("pt-BR")
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun exitEditor() {
        speechHelper.stopAndRelease()
        scope.launch {
            persistNow()
            onBack()
        }
    }

    BackHandler { exitEditor() }

    fun setActiveBlockType(type: NoteBlockType) {
        val targetId = focusedBlockId ?: blocks.lastOrNull()?.id ?: return
        blocks = blocks.map { b ->
            if (b.id == targetId) {
                b.copy(
                    type = type.wireValue,
                    checked = if (type == NoteBlockType.CHECK) b.checked else false
                )
            } else {
                b
            }
        }
        hasDirtyChange = true
    }

    fun appendBlock(type: NoteBlockType) {
        if (blocks.size >= Note.MAX_BLOCKS) return
        val newBlock = NoteBlock.create(type)
        blocks = blocks + newBlock
        focusedBlockId = newBlock.id
        hasDirtyChange = true
    }

    fun updateBlockText(blockId: String, rawText: String) {
        // Intercept newline to smart-split list items just like a modern note app
        if (rawText.contains('\n')) {
            val parts = rawText.split('\n', limit = 2)
            val before = parts[0].take(NoteBlock.MAX_BLOCK_TEXT_LEN)
            val after = parts.getOrElse(1) { "" }.take(NoteBlock.MAX_BLOCK_TEXT_LEN)
            val index = blocks.indexOfFirst { it.id == blockId }
            if (index >= 0 && blocks.size < Note.MAX_BLOCKS) {
                val current = blocks[index]
                if (current.blockType != NoteBlockType.TEXT && before.isBlank() && after.isBlank()) {
                    // Enter on empty list item exits the list to plain text
                    blocks = blocks.toMutableList().apply {
                        this[index] = current.copy(type = NoteBlockType.TEXT.wireValue, checked = false)
                    }
                } else {
                    val created = NoteBlock.create(current.blockType, after)
                    blocks = blocks.toMutableList().apply {
                        this[index] = current.copy(text = before)
                        add(index + 1, created)
                    }
                    focusedBlockId = created.id
                }
                hasDirtyChange = true
                return
            }
        }
        blocks = blocks.map { b ->
            if (b.id == blockId) b.copy(text = rawText.take(NoteBlock.MAX_BLOCK_TEXT_LEN)) else b
        }
        hasDirtyChange = true
    }

    val activeType = blocks.firstOrNull { it.id == focusedBlockId }?.blockType ?: NoteBlockType.TEXT

    // Precompute sequential numbers for consecutive NUMBER blocks
    val numberedOrdinals = remember(blocks) {
        val map = mutableMapOf<String, Int>()
        var counter = 0
        for (b in blocks) {
            if (b.blockType == NoteBlockType.NUMBER) {
                counter++
                map[b.id] = counter
            } else {
                counter = 0
            }
        }
        map
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
    ) {
        // Editor Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { exitEditor() },
                modifier = Modifier.testTag("note_editor_back_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar às notas")
            }
            Text(
                text = saveStatus,
                style = MaterialTheme.typography.labelMedium,
                color = if (saveStatus == "Erro ao salvar") {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = {
                    pinned = !pinned
                    hasDirtyChange = true
                },
                modifier = Modifier.testTag("note_editor_pin_button")
            ) {
                Icon(
                    imageVector = if (pinned) Icons.Default.PushPin else Icons.Outlined.PushPin,
                    contentDescription = if (pinned) "Desafixar" else "Fixar no topo",
                    tint = if (pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (hasPersisted) {
                IconButton(
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier.testTag("note_editor_delete_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Excluir nota",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        // Local voice status banner
        AnimatedVisibility(visible = voiceState !is LocalVoiceState.Idle) {
            when (val st = voiceState) {
                is LocalVoiceState.Listening -> {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.error)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Ouvindo 100% no aparelho…",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                if (st.partialText.isNotBlank()) {
                                    Text(
                                        text = st.partialText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                    )
                                }
                            }
                            TextButton(onClick = { speechHelper.stopListening() }) {
                                Text("Parar")
                            }
                        }
                    }
                }
                is LocalVoiceState.Error -> {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = st.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (st.showSettingsAction) {
                                    TextButton(onClick = { OnDeviceSpeechHelper.openVoiceSettings(context) }) {
                                        Text("Abrir ajustes de voz")
                                    }
                                }
                                TextButton(onClick = { voiceState = LocalVoiceState.Idle }) {
                                    Text("Fechar")
                                }
                            }
                        }
                    }
                }
                LocalVoiceState.Idle -> Unit
            }
        }

        // Scrollable Title + Blocks
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            item(key = "title_field") {
                Box(modifier = Modifier.padding(top = 8.dp, bottom = 10.dp)) {
                    if (title.isEmpty()) {
                        Text(
                            text = "Título (opcional)",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                        )
                    }
                    BasicTextField(
                        value = title,
                        onValueChange = {
                            title = it.replace("\n", " ").take(Note.MAX_TITLE_LEN)
                            hasDirtyChange = true
                        },
                        textStyle = TextStyle(
                            color = MaterialTheme.colorScheme.onBackground,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("note_title_input")
                    )
                }
            }

            itemsIndexed(blocks, key = { _, b -> b.id }) { index, block ->
                val blockType = block.blockType
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    when (blockType) {
                        NoteBlockType.BULLET -> {
                            Text(
                                text = "•",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .width(34.dp)
                                    .padding(start = 10.dp)
                            )
                        }
                        NoteBlockType.NUMBER -> {
                            Text(
                                text = "${numberedOrdinals[block.id] ?: (index + 1)}.",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .width(34.dp)
                                    .padding(start = 4.dp)
                            )
                        }
                        NoteBlockType.CHECK -> {
                            Checkbox(
                                checked = block.checked,
                                onCheckedChange = { checked ->
                                    blocks = blocks.map {
                                        if (it.id == block.id) it.copy(checked = checked) else it
                                    }
                                    hasDirtyChange = true
                                },
                                modifier = Modifier.testTag("note_check_${block.id}")
                            )
                        }
                        NoteBlockType.TEXT -> Spacer(modifier = Modifier.width(2.dp))
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 8.dp)
                    ) {
                        if (block.text.isEmpty() && index == 0) {
                            Text(
                                text = "Escreva sua nota aqui…",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                            )
                        }
                        BasicTextField(
                            value = block.text,
                            onValueChange = { text ->
                                focusedBlockId = block.id
                                updateBlockText(block.id, text)
                            },
                            textStyle = TextStyle(
                                color = if (blockType == NoteBlockType.CHECK && block.checked) {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                } else {
                                    MaterialTheme.colorScheme.onBackground
                                },
                                fontSize = 16.sp,
                                textDecoration = if (blockType == NoteBlockType.CHECK && block.checked) {
                                    TextDecoration.LineThrough
                                } else {
                                    TextDecoration.None
                                }
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("note_block_input_$index")
                        )
                    }

                    if (blocks.size > 1) {
                        IconButton(
                            onClick = {
                                blocks = blocks.filterNot { it.id == block.id }
                                if (focusedBlockId == block.id) {
                                    focusedBlockId = blocks.lastOrNull()?.id
                                }
                                hasDirtyChange = true
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Remover linha",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            item(key = "add_block_row") {
                TextButton(
                    onClick = { appendBlock(activeType) },
                    modifier = Modifier
                        .padding(top = 6.dp, bottom = 18.dp)
                        .testTag("note_add_block_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Adicionar item")
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

        // Compact Formatting & Local Voice Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(
                    onClick = { setActiveBlockType(NoteBlockType.TEXT) },
                    modifier = Modifier.testTag("toolbar_text_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.TextFields,
                        contentDescription = "Texto simples",
                        tint = if (activeType == NoteBlockType.TEXT) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { setActiveBlockType(NoteBlockType.BULLET) },
                    modifier = Modifier.testTag("toolbar_bullet_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.FormatListBulleted,
                        contentDescription = "Lista com marcadores",
                        tint = if (activeType == NoteBlockType.BULLET) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { setActiveBlockType(NoteBlockType.NUMBER) },
                    modifier = Modifier.testTag("toolbar_number_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.FormatListNumbered,
                        contentDescription = "Lista numerada",
                        tint = if (activeType == NoteBlockType.NUMBER) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { setActiveBlockType(NoteBlockType.CHECK) },
                    modifier = Modifier.testTag("toolbar_check_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckBox,
                        contentDescription = "Checkpoint",
                        tint = if (activeType == NoteBlockType.CHECK) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            FilterChip(
                selected = voiceState is LocalVoiceState.Listening,
                onClick = { handleVoiceButtonClick() },
                leadingIcon = {
                    Icon(
                        imageVector = if (voiceState is LocalVoiceState.Listening) Icons.Default.Stop else Icons.Default.Mic,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                label = {
                    Text(
                        text = if (voiceState is LocalVoiceState.Listening) "Parar" else "Voz local",
                        maxLines = 1
                    )
                },
                modifier = Modifier.testTag("toolbar_local_voice_button")
            )
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Excluir nota?") },
            text = { Text("Esta nota será excluída da sua conta Google.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(initialNote.id)
                    }
                ) {
                    Text("Excluir", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}
