package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.Normalizer
import java.util.Locale
import java.util.zip.CRC32

@Keep
@IgnoreExtraProperties
data class SyncedRoutineCategory(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val colorKey: String = "mint",
    val iconKey: String = "favorite",
    val order: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SyncedRoutine(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val dailyGoal: Long = 1L,
    val weeklyGoal: Long = 7L,
    val negative: Boolean = false,
    val eligibleDays: List<Long> = listOf(1L, 2L, 3L, 4L, 5L, 6L, 7L),
    val categoryId: String = RoutineCategory.ID_HEALTH,
    val order: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SyncedRoutineLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateStr: String = "",
    val routineId: String = "",
    val routineName: String = "",
    val count: Long = 0L,
    val comment: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

object RoutineSyncIds {
    private val validIdRegex = Regex("^[a-zA-Z0-9_\\-]+$")
    private val allowedColors = setOf("mint", "amber", "indigo", "sky", "lavender", "rose")

    fun sanitizeColorKey(colorKey: String): String {
        val lower = colorKey.trim().lowercase(Locale.ROOT)
        return if (lower in allowedColors) lower else "lavender"
    }

    fun sanitizeCategoryId(raw: String): String {
        val normalized = slugify(raw, maxLen = 48)
        if (normalized.matches(validIdRegex) && normalized.isNotBlank()) {
            return normalized
        }
        return "cat_${shortHash(raw)}"
    }

    fun stableRoutineId(name: String): String {
        val base = slugify(name, maxLen = 36)
        val hash = shortHash(name.trim().lowercase(Locale.ROOT))
        return "${base}_$hash"
    }

    fun logDocId(dateStr: String, routineId: String): String {
        val cleanDate = dateStr.trim().replace(Regex("[^0-9\\-]"), "")
        val cleanRoutine = routineId.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val combined = "${cleanDate}__${cleanRoutine}"
        return if (combined.length <= 128) combined else "${cleanDate}__${shortHash(cleanRoutine)}"
    }

    private fun slugify(input: String, maxLen: Int): String {
        val decomposed = Normalizer.normalize(input.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
        val ascii = decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        return ascii
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(maxLen)
            .trim('_')
            .ifEmpty { "item" }
    }

    private fun shortHash(input: String): String {
        val crc = CRC32()
        crc.update(input.toByteArray(Charsets.UTF_8))
        return crc.value.toString(36).padStart(6, '0').take(8)
    }
}
