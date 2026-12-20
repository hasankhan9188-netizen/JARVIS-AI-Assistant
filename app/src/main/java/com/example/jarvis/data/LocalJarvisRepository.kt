package com.example.jarvis.data

import android.content.Context
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Date
import java.util.UUID

private const val LOCAL_USER_ID = "local_guest"

class LocalJarvisRepository(context: Context) : JarvisDataRepository {

    private val storageDir: File = context.applicationContext.filesDir
    private val messagesFile = File(storageDir, "jarvis_local_messages.json")
    private val tasksFile = File(storageDir, "jarvis_local_tasks.json")
    private val reelsFile = File(storageDir, "jarvis_local_reels.json")

    private val mutex = Mutex()

    private val messagesFlow = MutableStateFlow<List<ChatMessage>>(loadMessages())
    private val tasksFlow = MutableStateFlow<List<AssistantTask>>(loadTasks())
    private val reelsFlow = MutableStateFlow<List<ReelProject>>(loadReels())

    // -------------------- Messages --------------------

    override fun observeMessages(limit: Long): Flow<List<ChatMessage>> =
        messagesFlow.map { list ->
            val max = limit.coerceAtLeast(1L).toInt()
            if (list.size > max) list.takeLast(max) else list
        }

    override suspend fun addMessage(
        role: String,
        text: String,
        language: String,
        actionSummary: String?,
        sources: List<String>?
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val cleanText = text.trim().take(12000)
            require(cleanText.isNotEmpty()) { "Message text cannot be blank." }
            val safeRole = if (role == "model") "model" else "user"
            val safeLang = when (language) {
                "hi", "en", "mixed" -> language
                else -> "mixed"
            }
            val safeAction = actionSummary?.trim()?.takeIf { it.isNotEmpty() }?.take(300)
            val safeSources = sources
                ?.map { it.trim().take(500) }
                ?.filter { it.isNotEmpty() }
                ?.take(10)
                ?.takeIf { it.isNotEmpty() }

            val id = "msg_${UUID.randomUUID()}"
            val newMessage = ChatMessage(
                id = id,
                userId = LOCAL_USER_ID,
                role = safeRole,
                text = cleanText,
                language = safeLang,
                actionSummary = safeAction,
                sources = safeSources,
                createdAt = Timestamp.now()
            )
            mutex.withLock {
                val updated = messagesFlow.value + newMessage
                messagesFlow.value = updated
                persistMessages(updated)
            }
            Result.success(id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun clearMessages(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            mutex.withLock {
                messagesFlow.value = emptyList()
                persistMessages(emptyList())
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // -------------------- Tasks & Reminders --------------------

    override fun observeTasks(): Flow<List<AssistantTask>> = tasksFlow

    override suspend fun addTask(
        title: String,
        notes: String?,
        category: TaskCategory,
        priority: TaskPriority,
        dueTimeText: String?,
        dueEpochMs: Long?
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val cleanTitle = title.trim().take(200)
            require(cleanTitle.isNotEmpty()) { "Task title is required." }
            val now = Timestamp.now()
            val id = "task_${UUID.randomUUID()}"
            val newTask = AssistantTask(
                id = id,
                userId = LOCAL_USER_ID,
                title = cleanTitle,
                notes = notes?.trim()?.takeIf { it.isNotEmpty() }?.take(2000),
                category = category.name,
                priority = priority.name,
                dueTimeText = dueTimeText?.trim()?.takeIf { it.isNotEmpty() }?.take(80),
                dueEpochMs = dueEpochMs?.takeIf { it >= 0L },
                completed = false,
                createdAt = now,
                updatedAt = now
            )
            mutex.withLock {
                val updated = listOf(newTask) + tasksFlow.value
                tasksFlow.value = updated
                persistTasks(updated)
            }
            Result.success(id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun toggleTaskCompleted(taskId: String, completed: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                mutex.withLock {
                    val now = Timestamp.now()
                    val updated = tasksFlow.value.map { task ->
                        if (task.id == taskId) {
                            task.copy(completed = completed, updatedAt = now)
                        } else {
                            task
                        }
                    }
                    tasksFlow.value = updated
                    persistTasks(updated)
                }
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    override suspend fun deleteTask(taskId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            mutex.withLock {
                val updated = tasksFlow.value.filterNot { it.id == taskId }
                tasksFlow.value = updated
                persistTasks(updated)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // -------------------- Instagram AI Studio Reels --------------------

    override fun observeReels(): Flow<List<ReelProject>> = reelsFlow

    override suspend fun saveReel(blueprint: GeneratedReelBlueprint): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val now = Timestamp.now()
                val id = "reel_${UUID.randomUUID()}"
                val safeHashtags = blueprint.hashtags
                    .map { tag ->
                        val trimmed = tag.trim().take(80)
                        if (trimmed.isNotEmpty() && !trimmed.startsWith("#")) "#$trimmed" else trimmed
                    }
                    .filter { it.isNotEmpty() }
                    .take(30)
                val safeScenes = blueprint.scenes
                    .map { it.trim().take(600) }
                    .filter { it.isNotEmpty() }
                    .take(12)

                val project = ReelProject(
                    id = id,
                    userId = LOCAL_USER_ID,
                    title = blueprint.title.trim().take(200).ifEmpty { "Untitled Reel" },
                    topic = blueprint.topic.trim().take(400).ifEmpty { blueprint.title.take(200) },
                    language = blueprint.language.code,
                    style = blueprint.style.name,
                    durationSeconds = blueprint.durationSeconds.coerceIn(5, 180).toLong(),
                    hook = blueprint.hook.trim().take(600),
                    script = blueprint.script.trim().take(8000),
                    voiceoverPrompt = blueprint.voiceoverPrompt.trim().take(4000),
                    videoPrompt = blueprint.videoPrompt.trim().take(4000),
                    caption = blueprint.caption.trim().take(2200),
                    hashtags = safeHashtags,
                    scenes = safeScenes,
                    aspectRatio = "9:16",
                    createdAt = now,
                    updatedAt = now
                )
                mutex.withLock {
                    val updated = listOf(project) + reelsFlow.value
                    reelsFlow.value = updated
                    persistReels(updated)
                }
                Result.success(id)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    override suspend fun deleteReel(reelId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            mutex.withLock {
                val updated = reelsFlow.value.filterNot { it.id == reelId }
                reelsFlow.value = updated
                persistReels(updated)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // -------------------- JSON Persistence Helpers --------------------

    private fun loadMessages(): List<ChatMessage> = try {
        if (!messagesFile.exists()) return emptyList()
        val arr = JSONArray(messagesFile.readText())
        (0 until arr.length()).mapNotNull { idx ->
            val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
            val sourcesArr = obj.optJSONArray("sources")
            val sources = sourcesArr?.let { sa ->
                (0 until sa.length()).mapNotNull { i -> sa.optString(i).takeIf { it.isNotBlank() } }
            }?.takeIf { it.isNotEmpty() }
            ChatMessage(
                id = obj.optString("id"),
                userId = LOCAL_USER_ID,
                role = obj.optString("role", "user"),
                text = obj.optString("text"),
                language = obj.optString("language", "mixed"),
                actionSummary = obj.optString("actionSummary").takeIf { it.isNotBlank() },
                sources = sources,
                createdAt = Timestamp(Date(obj.optLong("createdAtMs", System.currentTimeMillis())))
            )
        }
    } catch (_: Exception) {
        emptyList()
    }

    private fun persistMessages(list: List<ChatMessage>) {
        val arr = JSONArray()
        for (msg in list) {
            val obj = JSONObject().apply {
                put("id", msg.id)
                put("role", msg.role)
                put("text", msg.text)
                put("language", msg.language)
                msg.actionSummary?.let { put("actionSummary", it) }
                msg.sources?.let { put("sources", JSONArray(it)) }
                put("createdAtMs", msg.createdAt?.toDate()?.time ?: System.currentTimeMillis())
            }
            arr.put(obj)
        }
        messagesFile.writeText(arr.toString())
    }

    private fun loadTasks(): List<AssistantTask> = try {
        if (!tasksFile.exists()) return emptyList()
        val arr = JSONArray(tasksFile.readText())
        (0 until arr.length()).mapNotNull { idx ->
            val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
            val dueMs = if (obj.has("dueEpochMs") && !obj.isNull("dueEpochMs")) {
                obj.optLong("dueEpochMs")
            } else {
                null
            }
            AssistantTask(
                id = obj.optString("id"),
                userId = LOCAL_USER_ID,
                title = obj.optString("title"),
                notes = obj.optString("notes").takeIf { it.isNotBlank() },
                category = obj.optString("category", TaskCategory.TASK.name),
                priority = obj.optString("priority", TaskPriority.MEDIUM.name),
                dueTimeText = obj.optString("dueTimeText").takeIf { it.isNotBlank() },
                dueEpochMs = dueMs,
                completed = obj.optBoolean("completed", false),
                createdAt = Timestamp(Date(obj.optLong("createdAtMs", System.currentTimeMillis()))),
                updatedAt = Timestamp(Date(obj.optLong("updatedAtMs", System.currentTimeMillis())))
            )
        }
    } catch (_: Exception) {
        emptyList()
    }

    private fun persistTasks(list: List<AssistantTask>) {
        val arr = JSONArray()
        for (task in list) {
            val obj = JSONObject().apply {
                put("id", task.id)
                put("title", task.title)
                task.notes?.let { put("notes", it) }
                put("category", task.category)
                put("priority", task.priority)
                task.dueTimeText?.let { put("dueTimeText", it) }
                task.dueEpochMs?.let { put("dueEpochMs", it) }
                put("completed", task.completed)
                put("createdAtMs", task.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                put("updatedAtMs", task.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
            }
            arr.put(obj)
        }
        tasksFile.writeText(arr.toString())
    }

    private fun loadReels(): List<ReelProject> = try {
        if (!reelsFile.exists()) return emptyList()
        val arr = JSONArray(reelsFile.readText())
        (0 until arr.length()).mapNotNull { idx ->
            val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
            ReelProject(
                id = obj.optString("id"),
                userId = LOCAL_USER_ID,
                title = obj.optString("title"),
                topic = obj.optString("topic"),
                language = obj.optString("language", ReelLanguage.HINDI.code),
                style = obj.optString("style", ReelStyle.STORYTELLING.name),
                durationSeconds = obj.optLong("durationSeconds", 45L),
                hook = obj.optString("hook"),
                script = obj.optString("script"),
                voiceoverPrompt = obj.optString("voiceoverPrompt"),
                videoPrompt = obj.optString("videoPrompt"),
                caption = obj.optString("caption"),
                hashtags = obj.optJSONArray("hashtags")?.toStringList().orEmpty(),
                scenes = obj.optJSONArray("scenes")?.toStringList().orEmpty(),
                aspectRatio = obj.optString("aspectRatio", "9:16"),
                createdAt = Timestamp(Date(obj.optLong("createdAtMs", System.currentTimeMillis()))),
                updatedAt = Timestamp(Date(obj.optLong("updatedAtMs", System.currentTimeMillis())))
            )
        }
    } catch (_: Exception) {
        emptyList()
    }

    private fun persistReels(list: List<ReelProject>) {
        val arr = JSONArray()
        for (reel in list) {
            val obj = JSONObject().apply {
                put("id", reel.id)
                put("title", reel.title)
                put("topic", reel.topic)
                put("language", reel.language)
                put("style", reel.style)
                put("durationSeconds", reel.durationSeconds)
                put("hook", reel.hook)
                put("script", reel.script)
                put("voiceoverPrompt", reel.voiceoverPrompt)
                put("videoPrompt", reel.videoPrompt)
                put("caption", reel.caption)
                put("hashtags", JSONArray(reel.hashtags))
                put("scenes", JSONArray(reel.scenes))
                put("aspectRatio", reel.aspectRatio)
                put("createdAtMs", reel.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                put("updatedAtMs", reel.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
            }
            arr.put(obj)
        }
        reelsFile.writeText(arr.toString())
    }

    private fun JSONArray.toStringList(): List<String> =
        (0 until length()).mapNotNull { i -> optString(i).takeIf { it.isNotBlank() } }
}
