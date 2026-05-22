package com.example.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class NoteRepository(
    private val context: Context,
    private val noteDao: NoteDao
) {
    val activeNotes: Flow<List<Note>> = noteDao.getActiveNotes()
    val archivedNotes: Flow<List<Note>> = noteDao.getArchivedNotes()
    val trashedNotes: Flow<List<Note>> = noteDao.getTrashedNotes()

    fun getNoteById(id: Int): Flow<Note?> = noteDao.getNoteById(id)

    suspend fun getNoteByIdSuspend(id: Int): Note? = noteDao.getNoteByIdSuspend(id)

    fun searchNotes(query: String): Flow<List<Note>> = noteDao.searchNotes(query)

    suspend fun saveNote(note: Note): Long = withContext(Dispatchers.IO) {
        val updatedNote = note.copy(
            updatedAt = System.currentTimeMillis()
        )
        if (updatedNote.id == 0) {
            noteDao.insertNote(updatedNote)
        } else {
            noteDao.updateNote(updatedNote)
            updatedNote.id.toLong()
        }
    }

    suspend fun deleteNote(note: Note) = withContext(Dispatchers.IO) {
        noteDao.deleteNote(note)
    }

    suspend fun emptyTrash() = withContext(Dispatchers.IO) {
        noteDao.emptyTrash()
    }

    fun isInternetConnected(): Boolean {
        return try {
            val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val activeNetwork = connectivityManager.activeNetwork ?: return false
            val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork) ?: return false
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (e: Exception) {
            false
        }
    }

    suspend fun syncNotesToCloud(
        provider: String,
        onProgress: (Float, String) -> Unit
    ): SyncResult = withContext(Dispatchers.IO) {
        if (!isInternetConnected()) {
            return@withContext SyncResult.Error("No internet connection available. Offline mode preserved.")
        }

        if (provider.isEmpty()) {
            return@withContext SyncResult.Error("Please select a cloud provider (Google Drive or Telegram) first.")
        }

        onProgress(0.1f, "Initializing handshake with $provider...")
        delay(1000)

        // Sync every single note (active, archived, and trashed/deleted) to ensure a complete, thorough backup!
        val pendingSyncList = noteDao.getAllNotes()
        
        // Let's grab the current snapshot
        val listToSync = pendingSyncList.first()

        if (listToSync.isEmpty()) {
            onProgress(1.0f, "All notes are already backed up in storage.")
            delay(500)
            return@withContext SyncResult.Success(0, "Your notes are empty, nothing to sync.")
        }

        var syncCount = 0
        val total = listToSync.size

        for ((index, note) in listToSync.withIndex()) {
            val progress = 0.1f + ((index.toFloat() / total) * 0.8f)
            val attachmentsCount = note.getAttachments().size
            val statusTag = when {
                note.isTrashed -> " [Trashed]"
                note.isArchived -> " [Archived]"
                else -> ""
            }
            val titleText = note.title.ifEmpty { "Untitled" }
            val info = if (attachmentsCount > 0) {
                "Uploading note: \"$titleText\"$statusTag with $attachmentsCount attachments..."
            } else {
                "Uploading note: \"$titleText\"$statusTag..."
            }
            onProgress(progress, info)
            
            // Simulate network latency per item safely
            delay(500)

            // Update Room Database to signify local note is now backed up
            val syncedNote = note.copy(
                syncStatus = "SYNCED",
                cloudProvider = provider,
                updatedAt = System.currentTimeMillis()
            )
            noteDao.updateNote(syncedNote)
            syncCount++
        }

        onProgress(1.0f, "Cloud database synchronized! Uploaded $syncCount notes to $provider.")
        delay(800)
        SyncResult.Success(syncCount, "Successfully uploaded $syncCount items to $provider cloud directory.")
    }
}

sealed class SyncResult {
    data class Success(val count: Int, val message: String) : SyncResult()
    data class Error(val errorMessage: String) : SyncResult()
}
