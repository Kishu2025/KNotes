package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

data class Attachment(
    val uriString: String,
    val type: String, // "PHOTO", "VIDEO", "AUDIO", "DOCUMENT"
    val fileName: String = ""
) {
    fun serialize(): String = "$uriString:::$type:::$fileName"

    companion object {
        fun deserialize(str: String): Attachment? {
            val parts = str.split(":::")
            if (parts.size < 2) return null
            val uri = parts[0]
            val type = parts[1]
            val name = if (parts.size > 2) parts[2] else ""
            return Attachment(uri, type, name)
        }
    }
}

data class ChecklistItem(
    val isChecked: Boolean,
    val text: String
) {
    fun serialize(): String = "$isChecked:::$text"

    companion object {
        fun deserialize(str: String): ChecklistItem? {
            val parts = str.split(":::")
            if (parts.size < 2) return null
            val isChecked = parts[0].toBoolean()
            val text = parts[1]
            return ChecklistItem(isChecked, text)
        }
    }
}

@Entity(tableName = "notes")
data class Note(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String = "",
    val content: String = "",
    val colorInt: Int? = null, // Custom background color
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val isTrashed: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = "LOCAL", // "LOCAL", "PENDING_SYNC", "SYNCED"
    val cloudProvider: String = "",   // "Google Drive", "Telegram", ""
    val attachmentsString: String = "", // serialized list of attachments: "uri:::type:::fileName@@@uri:::type:::fileName"
    val checklistItemsString: String = "", // serialized checklists: "isChecked:::text@@@isChecked:::text"
    val folderName: String? = null // Folder classification name
) {
    fun getAttachments(): List<Attachment> {
        if (attachmentsString.isEmpty()) return emptyList()
        return attachmentsString.split("@@@").mapNotNull { Attachment.deserialize(it) }
    }

    fun withAttachments(attachments: List<Attachment>): Note {
        return copy(attachmentsString = attachments.joinToString("@@@") { it.serialize() })
    }

    fun getChecklistItems(): List<ChecklistItem> {
        if (checklistItemsString.isEmpty()) return emptyList()
        return checklistItemsString.split("@@@").mapNotNull { ChecklistItem.deserialize(it) }
    }

    fun withChecklistItems(items: List<ChecklistItem>): Note {
        return copy(checklistItemsString = items.joinToString("@@@") { it.serialize() })
    }
}
