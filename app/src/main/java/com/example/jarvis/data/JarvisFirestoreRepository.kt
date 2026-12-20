package com.example.jarvis.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class JarvisFirestoreRepository(private val db: FirebaseFirestore) : JarvisDataRepository {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google before accessing Jarvis memory.")

    private fun userMessages(uid: String) =
        db.collection("users").document(uid).collection("messages")

    private fun userTasks(uid: String) =
        db.collection("users").document(uid).collection("tasks")

    private fun userReels(uid: String) =
        db.collection("users").document(uid).collection("reels")

    // -------------------- Messages (Conversation Memory) --------------------

    override fun observeMessages(limit: Long): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/messages"
        emitAll(
            userMessages(uid)
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limitToLast(limit)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun addMessage(
        role: String,
        text: String,
        language: String,
        actionSummary: String?,
        sources: List<String>?
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/messages"
        return try {
            val uid = requireUserId()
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

            val docRef = userMessages(uid).document()
            docPath = docRef.path
            val payload = mapOf<String, Any?>(
                "userId" to uid,
                "role" to safeRole,
                "text" to cleanText,
                "language" to safeLang,
                "actionSummary" to safeAction,
                "sources" to safeSources,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun clearMessages(): Result<Unit> {
        val path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/messages"
        return try {
            val uid = requireUserId()
            val snapshot = userMessages(uid).get().await()
            val batch = db.batch()
            for (doc in snapshot.documents) {
                batch.delete(doc.reference)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // -------------------- Tasks & Reminders --------------------

    override fun observeTasks(): Flow<List<AssistantTask>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/tasks"
        emitAll(
            userTasks(uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AssistantTask::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun addTask(
        title: String,
        notes: String?,
        category: TaskCategory,
        priority: TaskPriority,
        dueTimeText: String?,
        dueEpochMs: Long?
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tasks"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(200)
            require(cleanTitle.isNotEmpty()) { "Task title is required." }
            val cleanNotes = notes?.trim()?.takeIf { it.isNotEmpty() }?.take(2000)
            val cleanDueText = dueTimeText?.trim()?.takeIf { it.isNotEmpty() }?.take(80)
            val cleanDueEpoch = dueEpochMs?.takeIf { it >= 0L }

            val docRef = userTasks(uid).document()
            docPath = docRef.path
            val payload = mapOf<String, Any?>(
                "userId" to uid,
                "title" to cleanTitle,
                "notes" to cleanNotes,
                "category" to category.name,
                "priority" to priority.name,
                "dueTimeText" to cleanDueText,
                "dueEpochMs" to cleanDueEpoch,
                "completed" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun toggleTaskCompleted(taskId: String, completed: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tasks/$taskId"
        return try {
            val uid = requireUserId()
            require(taskId.isNotBlank()) { "Task ID is required." }
            val docRef = userTasks(uid).document(taskId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "completed" to completed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteTask(taskId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tasks/$taskId"
        return try {
            val uid = requireUserId()
            require(taskId.isNotBlank()) { "Task ID is required." }
            val docRef = userTasks(uid).document(taskId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // -------------------- Instagram AI Studio Reels --------------------

    override fun observeReels(): Flow<List<ReelProject>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/reels"
        emitAll(
            userReels(uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ReelProject::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun saveReel(blueprint: GeneratedReelBlueprint): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/reels"
        return try {
            val uid = requireUserId()
            val cleanTitle = blueprint.title.trim().take(200).ifEmpty { "Untitled Reel" }
            val cleanTopic = blueprint.topic.trim().take(400).ifEmpty { cleanTitle }
            val safeDuration = blueprint.durationSeconds.coerceIn(5, 180)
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

            val docRef = userReels(uid).document()
            docPath = docRef.path
            val payload = mapOf<String, Any>(
                "userId" to uid,
                "title" to cleanTitle,
                "topic" to cleanTopic,
                "language" to blueprint.language.code,
                "style" to blueprint.style.name,
                "durationSeconds" to safeDuration.toLong(),
                "hook" to blueprint.hook.trim().take(600),
                "script" to blueprint.script.trim().take(8000),
                "voiceoverPrompt" to blueprint.voiceoverPrompt.trim().take(4000),
                "videoPrompt" to blueprint.videoPrompt.trim().take(4000),
                "caption" to blueprint.caption.trim().take(2200),
                "hashtags" to safeHashtags,
                "scenes" to safeScenes,
                "aspectRatio" to "9:16",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteReel(reelId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/reels/$reelId"
        return try {
            val uid = requireUserId()
            require(reelId.isNotBlank()) { "Reel ID is required." }
            val docRef = userReels(uid).document(reelId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
