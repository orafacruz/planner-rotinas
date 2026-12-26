package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class NotesRepository(context: Context) {
    private val appContext = context.applicationContext
    private val databaseId = appContext.getString(R.string.firestore_database_id)
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(databaseId)

    private val knownNoteIds = mutableSetOf<String>()

    private fun requireUserId(): String {
        return Firebase.auth.currentUser?.uid
            ?: throw IllegalStateException("Usuário não autenticado no Google.")
    }

    private fun notesRef(uid: String) =
        db.collection("users").document(uid).collection("notes")

    fun observeNotes(uid: String): Flow<RemoteSnapshot<Note>> {
        val path = "users/$uid/notes"
        return notesRef(uid)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot: QuerySnapshot ->
                val list = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        Note::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                val sorted = Note.filterAndSort(list, "")
                synchronized(knownNoteIds) {
                    knownNoteIds.clear()
                    sorted.forEach { if (it.id.isNotBlank()) knownNoteIds.add(it.id) }
                }
                RemoteSnapshot(items = sorted, isFromCache = snapshot.metadata.isFromCache)
            }
            .catch { e ->
                if (e is CancellationException) throw e
                if (e.cause is CancellationException) throw e.cause as CancellationException
                FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, path)
                throw e
            }
    }

    suspend fun saveNote(note: Note): Result<Unit> {
        return try {
            val uid = requireUserId()
            val noteId = note.id.ifBlank { Note.newNoteId() }.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(128)
            val cleanTitle = note.title.trim().take(Note.MAX_TITLE_LEN)
            val safeBlocks = note.normalizedBlocks()
            val blocksPayload = safeBlocks.map { it.toFirestoreMap() }
            val plainText = Note.buildPlainText(safeBlocks)
            val path = "users/$uid/notes/$noteId"
            val docRef = notesRef(uid).document(noteId)

            val exists = synchronized(knownNoteIds) { noteId in knownNoteIds }
            if (exists) {
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "blocks" to blocksPayload,
                        "plainText" to plainText,
                        "pinned" to note.pinned,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to cleanTitle,
                        "blocks" to blocksPayload,
                        "plainText" to plainText,
                        "pinned" to note.pinned,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                synchronized(knownNoteIds) { knownNoteIds.add(noteId) }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val uid = Firebase.auth.currentUser?.uid ?: "unknown"
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, "users/$uid/notes/${note.id}")
            Result.failure(e)
        }
    }

    suspend fun togglePin(note: Note): Result<Unit> {
        return try {
            val uid = requireUserId()
            val path = "users/$uid/notes/${note.id}"
            notesRef(uid).document(note.id).update(
                mapOf(
                    "pinned" to !note.pinned,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val uid = Firebase.auth.currentUser?.uid ?: "unknown"
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "users/$uid/notes/${note.id}")
            Result.failure(e)
        }
    }

    suspend fun deleteNote(noteId: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            notesRef(uid).document(noteId).delete().await()
            synchronized(knownNoteIds) { knownNoteIds.remove(noteId) }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val uid = Firebase.auth.currentUser?.uid ?: "unknown"
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, "users/$uid/notes/$noteId")
            Result.failure(e)
        }
    }
}
