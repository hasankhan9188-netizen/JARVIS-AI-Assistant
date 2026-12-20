package com.example.jarvis.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class JarvisStatus(val label: String) {
    STANDBY("STANDBY"),
    LISTENING("LISTENING"),
    THINKING("THINKING"),
    SPEAKING("SPEAKING")
}

enum class AiConnectionStatus(val label: String) {
    READY("AI READY"),
    CONNECTED("AI LIVE"),
    CONNECTING("CONNECTING"),
    ERROR("AI ERROR")
}

enum class VoiceLanguageMode(val code: String, val displayLabel: String, val localeTag: String) {
    HINDI("hi", "हिन्दी (Hindi)", "hi-IN"),
    AUTO("auto", "Auto (HI/EN)", "hi-IN"),
    ENGLISH("en", "English", "en-IN")
}

enum class TaskCategory(val label: String) {
    TASK("Task"),
    REMINDER("Reminder"),
    MESSAGE("Message"),
    EMAIL("Email"),
    CONTENT("Content");

    companion object {
        fun fromRaw(raw: String?): TaskCategory =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: TASK
    }
}

enum class TaskPriority(val label: String) {
    HIGH("High"),
    MEDIUM("Medium"),
    LOW("Low");

    companion object {
        fun fromRaw(raw: String?): TaskPriority =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MEDIUM
    }
}

enum class ReelStyle(val label: String) {
    STORYTELLING("Storytelling"),
    TUTORIAL("Tutorial"),
    MOTIVATIONAL("Motivational"),
    TECH("Tech"),
    LIFESTYLE("Lifestyle");

    companion object {
        fun fromRaw(raw: String?): ReelStyle =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: STORYTELLING
    }
}

enum class ReelLanguage(val code: String, val label: String) {
    HINDI("hi", "Hindi"),
    HINGLISH("hinglish", "Hinglish"),
    ENGLISH("en", "English");

    companion object {
        fun fromCode(raw: String?): ReelLanguage =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: HINDI
    }
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val text: String = "",
    val language: String = "hi",
    val actionSummary: String? = null,
    val sources: List<String>? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AssistantTask(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val notes: String? = null,
    val category: String = TaskCategory.TASK.name,
    val priority: String = TaskPriority.MEDIUM.name,
    val dueTimeText: String? = null,
    val dueEpochMs: Long? = null,
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ReelProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val topic: String = "",
    val language: String = ReelLanguage.HINDI.code,
    val style: String = ReelStyle.STORYTELLING.name,
    val durationSeconds: Long = 45L,
    val hook: String = "",
    val script: String = "",
    val voiceoverPrompt: String = "",
    val videoPrompt: String = "",
    val caption: String = "",
    val hashtags: List<String> = emptyList(),
    val scenes: List<String> = emptyList(),
    val aspectRatio: String = "9:16",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class GeneratedReelBlueprint(
    val title: String,
    val topic: String,
    val language: ReelLanguage,
    val style: ReelStyle,
    val durationSeconds: Int,
    val hook: String,
    val script: String,
    val voiceoverPrompt: String,
    val videoPrompt: String,
    val caption: String,
    val hashtags: List<String>,
    val scenes: List<String>
)

data class JarvisActionCommand(
    val type: String,
    val title: String = "",
    val notes: String = "",
    val priority: String = "MEDIUM",
    val dueTimeText: String = "",
    val minutesFromNow: Int? = null,
    val alarmHour: Int? = null,
    val alarmMinute: Int? = null,
    val urlOrSite: String = "",
    val appName: String = "",
    val phoneNumber: String = "",
    val recipient: String = "",
    val subject: String = "",
    val body: String = ""
)

data class PendingCallConfirmation(
    val contactLabel: String,
    val phoneNumber: String
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class VoiceSettings(
    val languageMode: VoiceLanguageMode = VoiceLanguageMode.HINDI,
    val autoSpeak: Boolean = true,
    val isMuted: Boolean = false,
    val speechRate: Float = 0.96f,
    val speechPitch: Float = 0.90f,
    val speechVolume: Float = 1.0f,
    val preferredVoiceName: String = "",
    val webSearchEnabled: Boolean = true,
    val handsFreeLoop: Boolean = false
)
