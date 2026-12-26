package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import java.text.Normalizer
import java.util.UUID

enum class NoteBlockType(val wireValue: String) {
    TEXT("text"),
    BULLET("bullet"),
    NUMBER("number"),
    CHECK("check");

    companion object {
        fun fromWire(value: String?): NoteBlockType {
            return entries.firstOrNull { it.wireValue == value } ?: TEXT
        }
    }
}

@Keep
@IgnoreExtraProperties
data class NoteBlock(
    val id: String = newBlockId(),
    val type: String = NoteBlockType.TEXT.wireValue,
    val text: String = "",
    val checked: Boolean = false
) {
    val blockType: NoteBlockType
        get() = NoteBlockType.fromWire(type)

    fun toFirestoreMap(): Map<String, Any> {
        return mapOf(
            "id" to id.ifBlank { newBlockId() }.take(40),
            "type" to NoteBlockType.fromWire(type).wireValue,
            "text" to text.take(MAX_BLOCK_TEXT_LEN),
            "checked" to (if (blockType == NoteBlockType.CHECK) checked else false)
        )
    }

    companion object {
        const val MAX_BLOCK_TEXT_LEN = 2000

        fun newBlockId(): String {
            return "b_${UUID.randomUUID().toString().replace("-", "").take(10)}"
        }

        fun create(
            type: NoteBlockType = NoteBlockType.TEXT,
            text: String = "",
            checked: Boolean = false
        ): NoteBlock {
            return NoteBlock(
                id = newBlockId(),
                type = type.wireValue,
                text = text.take(MAX_BLOCK_TEXT_LEN),
                checked = if (type == NoteBlockType.CHECK) checked else false
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class Note(
    @DocumentId
    val id: String = "",
    val userId: String = "",
    val title: String = "",
    val blocks: List<NoteBlock> = emptyList(),
    val plainText: String = "",
    val pinned: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val checkpointStats: Pair<Int, Int>
        get() {
            val checks = blocks.filter { it.blockType == NoteBlockType.CHECK }
            return checks.count { it.checked } to checks.size
        }

    fun effectiveTitle(): String {
        val trimmed = title.trim()
        if (trimmed.isNotEmpty()) return trimmed
        val firstNonBlank = blocks.firstOrNull { it.text.isNotBlank() }?.text?.trim().orEmpty()
        return firstNonBlank.ifEmpty { "Sem título" }.take(60)
    }

    fun normalizedBlocks(): List<NoteBlock> {
        val safe = blocks.take(MAX_BLOCKS).map {
            NoteBlock(
                id = it.id.ifBlank { NoteBlock.newBlockId() }.take(40),
                type = it.blockType.wireValue,
                text = it.text.take(NoteBlock.MAX_BLOCK_TEXT_LEN),
                checked = if (it.blockType == NoteBlockType.CHECK) it.checked else false
            )
        }
        return safe.ifEmpty { listOf(NoteBlock.create(NoteBlockType.TEXT)) }
    }

    companion object {
        const val MAX_TITLE_LEN = 120
        const val MAX_BLOCKS = 250
        const val MAX_PLAIN_TEXT_LEN = 12000

        fun buildPlainText(blocks: List<NoteBlock>): String {
            return blocks
                .map { it.text.trim() }
                .filter { it.isNotEmpty() }
                .joinToString("\n")
                .take(MAX_PLAIN_TEXT_LEN)
        }

        fun normalizeForSearch(raw: String): String {
            return Normalizer.normalize(raw.lowercase(), Normalizer.Form.NFD)
                .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        }

        fun filterAndSort(notes: List<Note>, query: String): List<Note> {
            val cleanQuery = normalizeForSearch(query.trim())
            val filtered = if (cleanQuery.isEmpty()) {
                notes
            } else {
                notes.filter { note ->
                    normalizeForSearch(note.title).contains(cleanQuery) ||
                        normalizeForSearch(note.plainText.ifBlank { buildPlainText(note.blocks) }).contains(cleanQuery)
                }
            }
            return filtered.sortedWith(
                compareByDescending<Note> { it.pinned }
                    .thenByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }
            )
        }

        fun newNoteId(): String {
            return "n_${System.currentTimeMillis()}_${UUID.randomUUID().toString().replace("-", "").take(6)}"
        }

        fun emptyDraft(userId: String = ""): Note {
            return Note(
                id = newNoteId(),
                userId = userId,
                title = "",
                blocks = listOf(NoteBlock.create(NoteBlockType.TEXT)),
                plainText = "",
                pinned = false
            )
        }
    }
}
