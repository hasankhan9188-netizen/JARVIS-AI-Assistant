package com.example.jarvis.data

import kotlinx.coroutines.flow.Flow

interface JarvisDataRepository {
    fun observeMessages(limit: Long = 100L): Flow<List<ChatMessage>>
    suspend fun addMessage(
        role: String,
        text: String,
        language: String,
        actionSummary: String? = null,
        sources: List<String>? = null
    ): Result<String>
    suspend fun clearMessages(): Result<Unit>

    fun observeTasks(): Flow<List<AssistantTask>>
    suspend fun addTask(
        title: String,
        notes: String? = null,
        category: TaskCategory = TaskCategory.TASK,
        priority: TaskPriority = TaskPriority.MEDIUM,
        dueTimeText: String? = null,
        dueEpochMs: Long? = null
    ): Result<String>
    suspend fun toggleTaskCompleted(taskId: String, completed: Boolean): Result<Unit>
    suspend fun deleteTask(taskId: String): Result<Unit>

    fun observeReels(): Flow<List<ReelProject>>
    suspend fun saveReel(blueprint: GeneratedReelBlueprint): Result<String>
    suspend fun deleteReel(reelId: String): Result<Unit>
}
