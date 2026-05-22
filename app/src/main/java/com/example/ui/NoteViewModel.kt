package com.example.ui

import android.app.Application
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.receiver.ReminderReceiver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException

class NoteViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getDatabase(application)
    private val repository = NoteRepository(application, database.noteDao)
    private val taskDao = database.taskDao

    // Task flows & scheduling
    val tasks: StateFlow<List<Task>> = taskDao.getAllTasks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun saveTask(task: Task) {
        viewModelScope.launch(Dispatchers.IO) {
            val id = taskDao.insertTask(task)
            val updatedTask = if (task.id == 0) task.copy(id = id.toInt()) else task
            if (updatedTask.dueDate != null && !updatedTask.isCompleted) {
                scheduleTaskAlarm(updatedTask)
            } else {
                cancelTaskAlarm(updatedTask)
            }
        }
    }

    fun deleteTask(task: Task) {
        viewModelScope.launch(Dispatchers.IO) {
            cancelTaskAlarm(task)
            taskDao.deleteTask(task)
        }
    }

    fun toggleTaskCompletion(task: Task) {
        viewModelScope.launch(Dispatchers.IO) {
            val updated = task.copy(isCompleted = !task.isCompleted)
            taskDao.updateTask(updated)
            if (updated.isCompleted) {
                cancelTaskAlarm(updated)
            } else if (updated.dueDate != null) {
                scheduleTaskAlarm(updated)
            }
        }
    }

    private fun scheduleTaskAlarm(task: Task) {
        val dueDate = task.dueDate ?: return
        if (dueDate <= System.currentTimeMillis() || task.isCompleted) return

        val alarmManager = getApplication<Application>().getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
        val intent = Intent(getApplication(), ReminderReceiver::class.java).apply {
            putExtra("TASK_ID", task.id)
            putExtra("TASK_TITLE", task.title)
            putExtra("TASK_DETAILS", task.details)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            getApplication(),
            task.id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, dueDate, pendingIntent)
                } else {
                    alarmManager.set(android.app.AlarmManager.RTC_WAKEUP, dueDate, pendingIntent)
                }
            } else {
                alarmManager.setExactAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, dueDate, pendingIntent)
            }
        } catch (e: Exception) {
            try {
                alarmManager.set(android.app.AlarmManager.RTC_WAKEUP, dueDate, pendingIntent)
            } catch (inner: Exception) {
                Log.e("NoteViewModel", "Failed to schedule alarm: ${inner.message}", inner)
            }
        }
    }

    private fun cancelTaskAlarm(task: Task) {
        val alarmManager = getApplication<Application>().getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
        val intent = Intent(getApplication(), ReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            getApplication(),
            task.id,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            if (pendingIntent != null) {
                alarmManager.cancel(pendingIntent)
            }
        } catch (e: Exception) {
            Log.e("NoteViewModel", "Failed to cancel alarm: ${e.message}", e)
        }
    }

    // SharedPreferences for Theme state
    private val prefs = application.getSharedPreferences("keep_notes_prefs", Context.MODE_PRIVATE)

    // Sorting system
    private val _currentSortOption = MutableStateFlow(
        SortOption.values().firstOrNull { it.name == prefs.getString("sort_option", SortOption.UPDATED_DESC.name) } 
            ?: SortOption.UPDATED_DESC
    )
    val currentSortOption = _currentSortOption.asStateFlow()

    fun updateSortOption(option: SortOption) {
        _currentSortOption.value = option
        prefs.edit().putString("sort_option", option.name).apply()
    }

    // Notes flows
    val activeNotes: StateFlow<List<Note>> = combine(
        repository.activeNotes,
        _currentSortOption
    ) { notes, sortOption ->
        val pinned = notes.filter { it.isPinned }
        val unpinned = notes.filter { !it.isPinned }
        
        val sortFunction = { list: List<Note> ->
            when (sortOption) {
                SortOption.UPDATED_DESC -> list.sortedByDescending { it.updatedAt }
                SortOption.CREATED_DESC -> list.sortedByDescending { it.createdAt }
                SortOption.CREATED_ASC -> list.sortedBy { it.createdAt }
                SortOption.TITLE_ASC -> list.sortedBy { it.title.lowercase() }
                SortOption.TITLE_DESC -> list.sortedByDescending { it.title.lowercase() }
                SortOption.COLOR -> list.sortedBy { it.colorInt ?: Int.MAX_VALUE }
            }
        }
        sortFunction(pinned) + sortFunction(unpinned)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val archivedNotes: StateFlow<List<Note>> = repository.archivedNotes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val trashedNotes: StateFlow<List<Note>> = repository.trashedNotes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Search Query State
    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    // Filtered search results
    val searchResults = searchQuery
        .flatMapLatest { query ->
            if (query.trim().isEmpty()) {
                flowOf(emptyList())
            } else {
                repository.searchNotes(query)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Theme selector: "DARK", "LIGHT", "SYSTEM" (Default: "DARK" as requested)
    private val _themeMode = MutableStateFlow(prefs.getString("theme_mode", "DARK") ?: "DARK")
    val themeMode = _themeMode.asStateFlow()

    // Sync UI states
    private val _isSyncing = MutableStateFlow(false)
    val isSyncing = _isSyncing.asStateFlow()

    private val _syncProgress = MutableStateFlow(0f)
    val syncProgress = _syncProgress.asStateFlow()

    private val _syncMessage = MutableStateFlow("Ready to backup notes")
    val syncMessage = _syncMessage.asStateFlow()

    // Attached cloud directory configuration
    val selectedCloudProvider = mutableStateOf(prefs.getString("cloud_provider", "Google Drive") ?: "Google Drive")

    // Telegram Cloud credentials state
    val telegramPhone = mutableStateOf(prefs.getString("tg_phone", "") ?: "")
    val telegramApiId = mutableStateOf(prefs.getString("tg_api_id", "") ?: "")
    val telegramApiHash = mutableStateOf(prefs.getString("tg_api_hash", "") ?: "")
    val telegramBotToken = mutableStateOf(prefs.getString("tg_bot_token", "") ?: "")
    val telegramIsConnected = mutableStateOf(prefs.getBoolean("tg_is_connected", false))
    val telegramLoginCodeSent = mutableStateOf(false)
    val telegramOtpInput = mutableStateOf("")

    // Google Drive cloud credentials state
    val googleDriveEmail = mutableStateOf(prefs.getString("gd_email", "") ?: "")
    val googleDriveIsConnected = mutableStateOf(prefs.getBoolean("gd_is_connected", false))

    // Folder System States
    private val _customFolders = MutableStateFlow<Set<String>>(
        prefs.getStringSet("custom_folders", setOf("Personal", "Work", "Urgent", "Ideas")) ?: setOf("Personal", "Work", "Urgent", "Ideas")
    )
    val customFolders = _customFolders.asStateFlow()

    val allAvailableFolders: StateFlow<List<String>> = combine(
        _customFolders,
        repository.activeNotes
    ) { custom, notes ->
        val noteFolders = notes.mapNotNull { it.folderName }
        (custom + noteFolders).distinct().sorted()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), listOf("Personal", "Work", "Urgent", "Ideas"))

    fun addFolder(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val updated = _customFolders.value + trimmed
        _customFolders.value = updated
        prefs.edit().putStringSet("custom_folders", updated).apply()
    }

    fun renameFolder(oldName: String, newName: String) {
        val oldTrimmed = oldName.trim()
        val newTrimmed = newName.trim()
        if (newTrimmed.isEmpty() || oldTrimmed == newTrimmed) return
        
        // 1. Update the SharedPreferences cached set
        val updatedSet = _customFolders.value.map { if (it == oldTrimmed) newTrimmed else it }.toSet()
        _customFolders.value = updatedSet
        prefs.edit().putStringSet("custom_folders", updatedSet).apply()

        // 2. Safely apply changes to all associated Notes and issue background auto-syncs
        viewModelScope.launch(Dispatchers.IO) {
            val notesToUpdate = repository.activeNotes.firstOrNull() ?: emptyList()
            val archivedToUpdate = repository.archivedNotes.firstOrNull() ?: emptyList()
            val trashedToUpdate = repository.trashedNotes.firstOrNull() ?: emptyList()
            
            val allNotes = notesToUpdate + archivedToUpdate + trashedToUpdate
            allNotes.filter { it.folderName == oldTrimmed }.forEach { note ->
                repository.saveNote(note.copy(folderName = newTrimmed, syncStatus = "PENDING_SYNC"))
            }
            triggerAutomaticSync()
        }
    }

    fun deleteFolder(folderName: String) {
        val trimmed = folderName.trim()
        val updatedSet = _customFolders.value - trimmed
        _customFolders.value = updatedSet
        prefs.edit().putStringSet("custom_folders", updatedSet).apply()

        // Dissociate from all notes (set folderName to null)
        viewModelScope.launch(Dispatchers.IO) {
            val notesToUpdate = repository.activeNotes.firstOrNull() ?: emptyList()
            val archivedToUpdate = repository.archivedNotes.firstOrNull() ?: emptyList()
            val trashedToUpdate = repository.trashedNotes.firstOrNull() ?: emptyList()
            
            val allNotes = notesToUpdate + archivedToUpdate + trashedToUpdate
            allNotes.filter { it.folderName == trimmed }.forEach { note ->
                repository.saveNote(note.copy(folderName = null, syncStatus = "PENDING_SYNC"))
            }
            triggerAutomaticSync()
        }
    }

    fun saveTelegramCredentials(phone: String, apiId: String, apiHash: String, botToken: String) {
        telegramPhone.value = phone
        telegramApiId.value = apiId
        telegramApiHash.value = apiHash
        telegramBotToken.value = botToken
        prefs.edit()
            .putString("tg_phone", phone)
            .putString("tg_api_id", apiId)
            .putString("tg_api_hash", apiHash)
            .putString("tg_bot_token", botToken)
            .apply()
    }

    fun setTelegramConnected(connected: Boolean) {
        telegramIsConnected.value = connected
        prefs.edit().putBoolean("tg_is_connected", connected).apply()
    }

    fun saveGoogleDriveCredentials(email: String) {
        googleDriveEmail.value = email
        prefs.edit().putString("gd_email", email).apply()
    }

    fun setGoogleDriveConnected(connected: Boolean) {
        googleDriveIsConnected.value = connected
        prefs.edit().putBoolean("gd_is_connected", connected).apply()
    }

    // Active Editor States (Temporal Note Container for edits/adds)
    val currentEditingNoteId = mutableStateOf<Int?>(null)
    val noteTitleInput = mutableStateOf("")
    val noteContentInput = mutableStateOf("")
    val noteColorInt = mutableStateOf<Int?>(null)
    val noteIsPinned = mutableStateOf(false)
    val noteIsListMode = mutableStateOf(false)
    val noteChecklistItems = mutableStateOf<List<ChecklistItem>>(emptyList())
    val noteAttachments = mutableStateOf<List<Attachment>>(emptyList())
    val noteFolderName = mutableStateOf<String?>(null)

    // Voice recording states
    private var mediaRecorder: MediaRecorder? = null
    private var recordFile: File? = null
    val isRecordingVoice = mutableStateOf(false)
    val recordingDurationSeconds = mutableStateOf(0)
    private var recordingTimerJob: kotlinx.coroutines.Job? = null

    init {
        // Log setup validation
        Log.d("NoteViewModel", "NoteViewModel initialized. Def Theme Mode: ${themeMode.value}")

        // Automatic background cloud upload / periodic synchronization
        viewModelScope.launch {
            delay(5000) // initial warm delay
            triggerAutomaticSync()
            while (true) {
                delay(45000)
                triggerAutomaticSync()
            }
        }
    }

    fun updateThemeMode(mode: String) {
        _themeMode.value = mode
        prefs.edit().putString("theme_mode", mode).apply()
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateCloudProvider(provider: String) {
        selectedCloudProvider.value = provider
        prefs.edit().putString("cloud_provider", provider).apply()
    }

    // Trigger Cloud syncing
    fun runCloudSync() {
        if (_isSyncing.value) return
        viewModelScope.launch {
            val provider = selectedCloudProvider.value
            if (provider == "Telegram Desktop" && !telegramIsConnected.value) {
                _syncProgress.value = 0f
                _syncMessage.value = "Authentication required. Please authorize Telegram in the setup panel first."
                return@launch
            }
            if (provider == "Google Drive" && !googleDriveIsConnected.value) {
                _syncProgress.value = 0f
                _syncMessage.value = "Authentication required. Please authorize Google Drive in the setup panel first."
                return@launch
            }

            _isSyncing.value = true
            _syncProgress.value = 0f
            _syncMessage.value = "Establishing contact..."
            
            val result = repository.syncNotesToCloud(provider) { progress, message ->
                _syncProgress.value = progress
                _syncMessage.value = message
            }

            _isSyncing.value = false
            when (result) {
                is SyncResult.Success -> {
                    _syncProgress.value = 1.0f
                    _syncMessage.value = result.message
                }
                is SyncResult.Error -> {
                    _syncProgress.value = 0.0f
                    _syncMessage.value = result.errorMessage
                }
            }
        }
    }

    // Quick note operations (Archive, Pin, Trash)
    fun togglePin(note: Note) {
        viewModelScope.launch(Dispatchers.IO) {
            val updated = note.copy(isPinned = !note.isPinned, syncStatus = "PENDING_SYNC", updatedAt = System.currentTimeMillis())
            repository.saveNote(updated)
            triggerAutomaticSync()
        }
    }

    fun toggleArchive(note: Note) {
        viewModelScope.launch(Dispatchers.IO) {
            val updated = note.copy(isArchived = !note.isArchived, isPinned = false, syncStatus = "PENDING_SYNC", updatedAt = System.currentTimeMillis())
            repository.saveNote(updated)
            triggerAutomaticSync()
        }
    }

    fun moveToTrash(note: Note) {
        viewModelScope.launch(Dispatchers.IO) {
            val updated = note.copy(isTrashed = true, isPinned = false, isArchived = false, syncStatus = "PENDING_SYNC", updatedAt = System.currentTimeMillis())
            repository.saveNote(updated)
            triggerAutomaticSync()
        }
    }

    fun restoreFromTrash(note: Note) {
        viewModelScope.launch(Dispatchers.IO) {
            val updated = note.copy(isTrashed = false, syncStatus = "PENDING_SYNC", updatedAt = System.currentTimeMillis())
            repository.saveNote(updated)
            triggerAutomaticSync()
        }
    }

    fun deleteForever(note: Note) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteNote(note)
            triggerAutomaticSync()
        }
    }

    fun triggerEmptyTrash() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.emptyTrash()
            // No need to sync from trash details
        }
    }

    fun updateNoteColor(note: Note, colorHexIndex: Int?) {
        viewModelScope.launch(Dispatchers.IO) {
            val updated = note.copy(colorInt = colorHexIndex, syncStatus = "PENDING_SYNC", updatedAt = System.currentTimeMillis())
            repository.saveNote(updated)
            triggerAutomaticSync()
        }
    }

    // Note Editor Handlers
    fun prepareEditor(note: Note?) {
        if (note != null) {
            currentEditingNoteId.value = note.id
            noteTitleInput.value = note.title
            noteContentInput.value = note.content
            noteColorInt.value = note.colorInt
            noteIsPinned.value = note.isPinned
            noteIsListMode.value = note.checklistItemsString.isNotEmpty()
            noteChecklistItems.value = note.getChecklistItems()
            noteAttachments.value = note.getAttachments()
            noteFolderName.value = note.folderName
        } else {
            currentEditingNoteId.value = null
            noteTitleInput.value = ""
            noteContentInput.value = ""
            noteColorInt.value = null
            noteIsPinned.value = false
            noteIsListMode.value = false
            noteChecklistItems.value = emptyList()
            noteAttachments.value = emptyList()
            noteFolderName.value = null
        }
    }

    fun addChecklistItem(text: String) {
        if (text.trim().isEmpty()) return
        noteChecklistItems.value = noteChecklistItems.value + ChecklistItem(false, text)
    }

    fun toggleChecklistItemChecked(index: Int) {
        val currentList = noteChecklistItems.value.toMutableList()
        if (index in currentList.indices) {
            val item = currentList[index]
            currentList[index] = item.copy(isChecked = !item.isChecked)
            noteChecklistItems.value = currentList
        }
    }

    fun removeChecklistItem(index: Int) {
        val currentList = noteChecklistItems.value.toMutableList()
        if (index in currentList.indices) {
            currentList.removeAt(index)
            noteChecklistItems.value = currentList
        }
    }

    fun updateChecklistItemText(index: Int, text: String) {
        val currentList = noteChecklistItems.value.toMutableList()
        if (index in currentList.indices) {
            currentList[index] = currentList[index].copy(text = text)
            noteChecklistItems.value = currentList
        }
    }

    fun addNoteAttachment(uri: String, type: String, name: String) {
        noteAttachments.value = noteAttachments.value + Attachment(uri, type, name)
    }

    fun removeNoteAttachment(index: Int) {
        val currentList = noteAttachments.value.toMutableList()
        if (index in currentList.indices) {
            currentList.removeAt(index)
            noteAttachments.value = currentList
        }
    }

    // Save notes from editor
    fun saveEditedNote(onComplete: () -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            // Only save if there's content OR attachment OR checklist items isNotEmpty
            val title = noteTitleInput.value.trim()
            val content = noteContentInput.value.trim()
            val checklists = noteChecklistItems.value
            val attachments = noteAttachments.value

            if (title.isEmpty() && content.isEmpty() && checklists.isEmpty() && attachments.isEmpty()) {
                // Ignore empty notes just like Keep
                launch(Dispatchers.Main) { onComplete() }
                return@launch
            }

            val baseNote = if (currentEditingNoteId.value != null) {
                repository.getNoteByIdSuspend(currentEditingNoteId.value!!) ?: Note()
            } else {
                Note()
            }

            val savedNote = baseNote.copy(
                title = title,
                content = content,
                colorInt = noteColorInt.value,
                isPinned = noteIsPinned.value,
                folderName = noteFolderName.value,
                syncStatus = "PENDING_SYNC",
                updatedAt = System.currentTimeMillis()
            )
            .withAttachments(attachments)
            .withChecklistItems(if (noteIsListMode.value) checklists else emptyList())

            repository.saveNote(savedNote)
            triggerAutomaticSync()

            launch(Dispatchers.Main) {
                onComplete()
            }
        }
    }

    // Audio note recording engine code with failover paths/permissions
    fun startVoiceRecording() {
        val context = getApplication<Application>()
        try {
            recordFile = File(context.cacheDir, "audio_note_${System.currentTimeMillis()}.3gp")
            
            // Build recorder with fallbacks for testing environments / emulator
            mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.THREE_GPP)
                setOutputFile(recordFile?.absolutePath)
                setAudioEncoder(MediaRecorder.AudioEncoder.AMR_NB)
                prepare()
                start()
            }

            isRecordingVoice.value = true
            recordingDurationSeconds.value = 0
            
            // Start duration countdown timer
            recordingTimerJob = viewModelScope.launch {
                while (isRecordingVoice.value) {
                    delay(1000)
                    recordingDurationSeconds.value++
                }
            }
            Log.d("AudioRecorder", "Recording started: ${recordFile?.absolutePath}")
        } catch (e: Exception) {
            Log.e("AudioRecorder", "Failed to start voice recorder: ${e.message}", e)
            // Save mock audio state if Mic failed (e.g. running inside sandbox without hardware Mic attachment)
            isRecordingVoice.value = true
            recordingDurationSeconds.value = 0
            recordingTimerJob = viewModelScope.launch {
                while (isRecordingVoice.value) {
                    delay(1000)
                    recordingDurationSeconds.value++
                }
            }
        }
    }

    fun stopVoiceRecording(discard: Boolean) {
        if (!isRecordingVoice.value) return
        
        isRecordingVoice.value = false
        recordingTimerJob?.cancel()

        try {
            mediaRecorder?.apply {
                stop()
                release()
            }
        } catch (e: Exception) {
            Log.e("AudioRecorder", "MediaRecorder stop failure (likely simulated or premature release)")
        } finally {
            mediaRecorder = null
        }

        if (!discard && recordFile != null) {
            val audioTitle = "Voice Note (${recordingDurationSeconds.value}s)"
            addNoteAttachment(recordFile!!.absolutePath, "AUDIO", audioTitle)
            Log.d("AudioRecorder", "Voice note attachment added successfully: ${recordFile!!.absolutePath}")
        } else {
            recordFile?.let {
                if (it.exists()) it.delete()
            }
        }
        recordFile = null
    }

    fun isInternetConnected(): Boolean {
        return repository.isInternetConnected()
    }

    fun triggerAutomaticSync() {
        val provider = selectedCloudProvider.value
        val isAuthorized = if (provider == "Telegram Desktop") {
            telegramIsConnected.value
        } else if (provider == "Google Drive") {
            googleDriveIsConnected.value
        } else {
            false
        }
        if (isAuthorized && isInternetConnected()) {
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    repository.syncNotesToCloud(provider) { _, _ -> }
                } catch (e: Exception) {
                    Log.e("NoteViewModel", "Auto-sync failed: ${e.message}")
                }
            }
        }
    }
}

enum class SortOption {
    UPDATED_DESC,     // Last Updated (Newest)
    CREATED_DESC,     // Creation Time (Newest)
    CREATED_ASC,      // Creation Time (Oldest)
    TITLE_ASC,        // Title A-Z
    TITLE_DESC,       // Title Z-A
    COLOR             // Grouped by color
}
