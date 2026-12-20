package com.example.jarvis.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.jarvis.ai.AiHealthCheckResult
import com.example.jarvis.ai.JarvisAiRepository
import com.example.jarvis.data.AiConnectionStatus
import com.example.jarvis.data.AssistantTask
import com.example.jarvis.data.ChatMessage
import com.example.jarvis.data.GeneratedReelBlueprint
import com.example.jarvis.data.JarvisActionCommand
import com.example.jarvis.data.JarvisDataRepository
import com.example.jarvis.data.JarvisStatus
import com.example.jarvis.data.PendingCallConfirmation
import com.example.jarvis.data.ReelLanguage
import com.example.jarvis.data.ReelProject
import com.example.jarvis.data.ReelStyle
import com.example.jarvis.data.SettingsRepository
import com.example.jarvis.data.TaskCategory
import com.example.jarvis.data.TaskPriority
import com.example.jarvis.data.UiState
import com.example.jarvis.data.VoiceLanguageMode
import com.example.jarvis.data.VoiceSettings
import com.example.jarvis.notifications.NotificationInbox
import com.example.jarvis.notifications.ReminderScheduler
import com.example.jarvis.service.WakeWordService
import com.example.jarvis.service.WakeWordState
import com.example.jarvis.utils.DeviceActions
import com.example.jarvis.voice.JarvisVoiceManager
import com.example.jarvis.voice.VoiceOption
import com.example.jarvis.vpn.SafeBrowsingState
import com.example.jarvis.vpn.SafeBrowsingVpnService
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "JarvisViewModel"

sealed interface JarvisUiEvent {
    data class ShowMessage(val text: String) : JarvisUiEvent
    data object OpenStudioTab : JarvisUiEvent
    data object OpenCoreTab : JarvisUiEvent
}

class JarvisViewModel(
    private val appContext: Context,
    private val dataRepo: JarvisDataRepository,
    private val aiRepo: JarvisAiRepository,
    private val settingsRepo: SettingsRepository,
    private val voiceManager: JarvisVoiceManager
) : ViewModel() {

    val voiceSettings: StateFlow<VoiceSettings> = settingsRepo.settings
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = VoiceSettings()
        )

    val isListening: StateFlow<Boolean> = voiceManager.isListening
    val isSpeaking: StateFlow<Boolean> = voiceManager.isSpeaking
    val audioLevel: StateFlow<Float> = voiceManager.audioLevel
    val partialTranscript: StateFlow<String> = voiceManager.partialTranscript
    val voiceError: StateFlow<String?> = voiceManager.voiceError
    val availableHindiVoices: StateFlow<List<VoiceOption>> = voiceManager.availableHindiVoices
    val activeVoiceLabel: StateFlow<String> = voiceManager.activeVoiceLabel

    val isWakeWordRunning: StateFlow<Boolean> = WakeWordState.isRunning
    val wakeWordStatusText: StateFlow<String> = WakeWordState.statusText

    val isSafeBrowsingActive: StateFlow<Boolean> = SafeBrowsingState.isActive
    val safeBrowsingBlockedCount: StateFlow<Int> = SafeBrowsingState.blockedCount
    val safeBrowsingStatus: StateFlow<String> = SafeBrowsingState.statusMessage

    val recentNotifications = NotificationInbox.recent

    private val _isThinking = MutableStateFlow(false)
    val isThinking: StateFlow<Boolean> = _isThinking.asStateFlow()

    private val _streamingReply = MutableStateFlow("")
    val streamingReply: StateFlow<String> = _streamingReply.asStateFlow()

    private val _aiError = MutableStateFlow<String?>(null)
    val aiError: StateFlow<String?> = _aiError.asStateFlow()

    private val _lastUserCommand = MutableStateFlow<String?>(null)
    val lastUserCommand: StateFlow<String?> = _lastUserCommand.asStateFlow()

    private val _aiConnectionStatus = MutableStateFlow(AiConnectionStatus.READY)
    val aiConnectionStatus: StateFlow<AiConnectionStatus> = _aiConnectionStatus.asStateFlow()

    private val _healthCheckState = MutableStateFlow<UiState<AiHealthCheckResult?>>(UiState.Success(null))
    val healthCheckState: StateFlow<UiState<AiHealthCheckResult?>> = _healthCheckState.asStateFlow()

    private val _lastActionBanner = MutableStateFlow<String?>(null)
    val lastActionBanner: StateFlow<String?> = _lastActionBanner.asStateFlow()

    private val _pendingCallConfirmation = MutableStateFlow<PendingCallConfirmation?>(null)
    val pendingCallConfirmation: StateFlow<PendingCallConfirmation?> = _pendingCallConfirmation.asStateFlow()

    private val _studioState = MutableStateFlow<UiState<GeneratedReelBlueprint?>>(UiState.Success(null))
    val studioState: StateFlow<UiState<GeneratedReelBlueprint?>> = _studioState.asStateFlow()

    private val _draftState = MutableStateFlow<UiState<String?>>(UiState.Success(null))
    val draftState: StateFlow<UiState<String?>> = _draftState.asStateFlow()

    private val _events = MutableSharedFlow<JarvisUiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<JarvisUiEvent> = _events.asSharedFlow()

    val jarvisStatus: StateFlow<JarvisStatus> = combine(
        isListening,
        isThinking,
        isSpeaking
    ) { listening, thinking, speaking ->
        when {
            listening -> JarvisStatus.LISTENING
            thinking -> JarvisStatus.THINKING
            speaking -> JarvisStatus.SPEAKING
            else -> JarvisStatus.STANDBY
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = JarvisStatus.STANDBY
    )

    val messagesState: StateFlow<UiState<List<ChatMessage>>> = dataRepo.observeMessages()
        .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(UiState.Error(fsError?.message ?: error.message ?: "Failed to load chat history."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val tasksState: StateFlow<UiState<List<AssistantTask>>> = dataRepo.observeTasks()
        .map<List<AssistantTask>, UiState<List<AssistantTask>>> { UiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(UiState.Error(fsError?.message ?: error.message ?: "Failed to load tasks."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val reelsState: StateFlow<UiState<List<ReelProject>>> = dataRepo.observeReels()
        .map<List<ReelProject>, UiState<List<ReelProject>>> { UiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(UiState.Error(fsError?.message ?: error.message ?: "Failed to load saved reels."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    init {
        viewModelScope.launch {
            settingsRepo.settings.collect { settings ->
                voiceManager.updateSettings(settings)
            }
        }
        viewModelScope.launch {
            WakeWordState.wakeEvents.collect { trailingCommand ->
                onWakeWordDetected(trailingCommand)
            }
        }
    }

    // -------------------- Wake Word --------------------

    private fun onWakeWordDetected(trailingCommand: String) {
        _events.tryEmit(JarvisUiEvent.OpenCoreTab)
        if (trailingCommand.isNotBlank()) {
            sendCommand(trailingCommand)
        } else {
            val greeting = if (voiceSettings.value.languageMode == VoiceLanguageMode.ENGLISH) {
                "Yes sir, I'm listening."
            } else {
                "जी सर, मैं सुन रहा हूँ। बताइए।"
            }
            _lastActionBanner.value = "Wake word \"Hello JARVIS\" detected"
            voiceManager.speak(greeting) {
                startVoiceCapture()
            }
        }
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        settingsRepo.setWakeWordPreferenceEnabled(enabled)
        if (enabled) {
            try {
                WakeWordService.start(appContext)
                _events.tryEmit(JarvisUiEvent.ShowMessage("Wake word service started (Hello JARVIS)."))
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start WakeWordService", e)
                _events.tryEmit(
                    JarvisUiEvent.ShowMessage("Could not start wake word service: ${e.localizedMessage ?: "error"}")
                )
            }
        } else {
            try {
                WakeWordService.stop(appContext)
            } catch (_: Exception) {
            }
            _events.tryEmit(JarvisUiEvent.ShowMessage("Wake word service stopped."))
        }
    }

    // -------------------- Safe Browsing VPN --------------------

    fun disableSafeBrowsing() {
        settingsRepo.setSafeBrowsingPreferenceEnabled(false)
        try {
            SafeBrowsingVpnService.stop(appContext)
        } catch (_: Exception) {
        }
        _events.tryEmit(JarvisUiEvent.ShowMessage("Safe Browsing Shield disabled."))
    }

    fun onVpnPermissionGranted() {
        settingsRepo.setSafeBrowsingPreferenceEnabled(true)
        try {
            SafeBrowsingVpnService.start(appContext)
            _events.tryEmit(JarvisUiEvent.ShowMessage("Safe Browsing Shield active."))
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start SafeBrowsingVpnService", e)
            _events.tryEmit(JarvisUiEvent.ShowMessage("Could not start VPN filter: ${e.localizedMessage ?: "error"}"))
        }
    }

    fun resetSafeBrowsingCounter() {
        SafeBrowsingState.resetCounter()
    }

    // -------------------- Voice Interactions --------------------

    fun toggleListening() {
        when {
            isSpeaking.value -> voiceManager.stopSpeaking()
            isListening.value -> voiceManager.stopListening()
            else -> startVoiceCapture()
        }
    }

    fun startVoiceCapture() {
        _aiError.value = null
        voiceManager.startListening(voiceSettings.value.languageMode) { transcript ->
            if (transcript.isNotBlank()) {
                sendCommand(transcript)
            }
        }
    }

    fun stopSpeaking() {
        voiceManager.stopSpeaking()
    }

    fun speakText(text: String) {
        voiceManager.speak(text, forcePlay = true)
    }

    fun clearVoiceError() {
        voiceManager.clearError()
    }

    fun clearAiError() {
        _aiError.value = null
    }

    fun clearActionBanner() {
        _lastActionBanner.value = null
    }

    fun retryLastCommand() {
        val last = _lastUserCommand.value
        if (!last.isNullOrBlank()) {
            sendCommand(last)
        }
    }

    // -------------------- Real Phone Call Confirmation --------------------

    fun confirmPendingCall() {
        val pending = _pendingCallConfirmation.value ?: return
        _pendingCallConfirmation.value = null
        val result = DeviceActions.openDialer(appContext, pending.phoneNumber)
        _lastActionBanner.value = result.message
        _events.tryEmit(JarvisUiEvent.ShowMessage(result.message))
    }

    fun dismissPendingCall() {
        _pendingCallConfirmation.value = null
        _lastActionBanner.value = "Call cancelled."
    }

    // -------------------- AI Brain & Health Check --------------------

    fun runAiHealthCheck() {
        _healthCheckState.value = UiState.Loading
        _aiConnectionStatus.value = AiConnectionStatus.CONNECTING
        viewModelScope.launch {
            val result = aiRepo.testConnection()
            _healthCheckState.value = UiState.Success(result)
            if (result.ok) {
                _aiConnectionStatus.value = AiConnectionStatus.CONNECTED
                _aiError.value = null
            } else {
                _aiConnectionStatus.value = AiConnectionStatus.ERROR
                _aiError.value = result.message
            }
        }
    }

    fun sendCommand(rawInput: String) {
        val text = rawInput.trim()
        if (text.isBlank() || _isThinking.value) return

        voiceManager.stopSpeaking()
        _aiError.value = null
        _lastActionBanner.value = null
        _lastUserCommand.value = text
        _streamingReply.value = ""
        _isThinking.value = true
        _aiConnectionStatus.value = AiConnectionStatus.CONNECTING

        val currentHistory = (messagesState.value as? UiState.Success)?.data.orEmpty()
        val settings = voiceSettings.value

        viewModelScope.launch {
            try {
                // Save user message immediately to local memory
                dataRepo.addMessage(
                    role = "user",
                    text = text,
                    language = aiRepo.detectLanguage(text)
                )

                val result = aiRepo.streamAssistantReply(
                    historyMessages = currentHistory,
                    userInput = text,
                    languageMode = settings.languageMode,
                    webSearchEnabled = settings.webSearchEnabled,
                    onPartialText = { partial ->
                        _streamingReply.value = partial
                    }
                )

                _aiConnectionStatus.value = AiConnectionStatus.CONNECTED

                val actionSummary = result.action?.let { executeAction(it) }
                if (actionSummary != null) {
                    _lastActionBanner.value = actionSummary
                }

                val finalReply = result.cleanText.ifBlank {
                    actionSummary ?: "जी सर, कार्य पूरा हुआ।"
                }

                dataRepo.addMessage(
                    role = "model",
                    text = finalReply,
                    language = result.detectedLanguage,
                    actionSummary = actionSummary,
                    sources = result.sources.takeIf { it.isNotEmpty() }
                )

                _streamingReply.value = ""
                _isThinking.value = false

                if (settings.autoSpeak && !settings.isMuted) {
                    voiceManager.speak(finalReply) {
                        if (voiceSettings.value.handsFreeLoop) {
                            startVoiceCapture()
                        }
                    }
                } else if (settings.handsFreeLoop) {
                    startVoiceCapture()
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI request timed out", e)
                val msg = JarvisAiRepository.formatUserFriendlyError(e)
                _streamingReply.value = ""
                _isThinking.value = false
                _aiConnectionStatus.value = AiConnectionStatus.ERROR
                _aiError.value = msg
            } catch (e: CancellationException) {
                _streamingReply.value = ""
                _isThinking.value = false
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI generation failed", e)
                val msg = JarvisAiRepository.formatUserFriendlyError(e)
                _streamingReply.value = ""
                _isThinking.value = false
                _aiConnectionStatus.value = AiConnectionStatus.ERROR
                _aiError.value = msg
            }
        }
    }

    private suspend fun executeAction(cmd: JarvisActionCommand): String? {
        return when (cmd.type) {
            "CREATE_TASK" -> {
                val title = cmd.title.ifBlank { "New Task" }
                val res = dataRepo.addTask(
                    title = title,
                    notes = cmd.notes.ifBlank { null },
                    category = TaskCategory.TASK,
                    priority = TaskPriority.fromRaw(cmd.priority),
                    dueTimeText = cmd.dueTimeText.ifBlank { null }
                )
                if (res.isSuccess) "Task created: $title" else "Could not save task."
            }

            "CREATE_REMINDER" -> {
                val title = cmd.title.ifBlank { "Reminder" }
                val dueEpoch = cmd.minutesFromNow?.let { mins ->
                    System.currentTimeMillis() + (mins * 60_000L)
                }
                val dueLabel = cmd.dueTimeText.ifBlank {
                    cmd.minutesFromNow?.let { "In $it min" }.orEmpty()
                }.ifBlank { null }
                val res = dataRepo.addTask(
                    title = title,
                    notes = cmd.notes.ifBlank { null },
                    category = TaskCategory.REMINDER,
                    priority = TaskPriority.fromRaw(cmd.priority),
                    dueTimeText = dueLabel,
                    dueEpochMs = dueEpoch
                )
                if (dueEpoch != null) {
                    ReminderScheduler.schedule(
                        context = appContext,
                        requestId = (dueEpoch / 1000L).toInt(),
                        title = title,
                        body = cmd.notes.ifBlank { "Scheduled by Jarvis" },
                        triggerAtMillis = dueEpoch
                    )
                }
                if (res.isSuccess) "Reminder set: $title${dueLabel?.let { " ($it)" } ?: ""}" else "Could not save reminder."
            }

            "SET_ALARM" -> {
                val label = cmd.title.ifBlank { "JARVIS Alarm" }
                when {
                    cmd.alarmHour != null && cmd.alarmMinute != null ->
                        DeviceActions.setSystemAlarm(appContext, cmd.alarmHour, cmd.alarmMinute, label).message
                    cmd.minutesFromNow != null && cmd.minutesFromNow > 0 ->
                        DeviceActions.setSystemTimer(appContext, cmd.minutesFromNow * 60, label).message
                    else -> DeviceActions.openApp(appContext, "clock").message
                }
            }

            "OPEN_APP" -> {
                val target = cmd.appName.ifBlank { cmd.urlOrSite.ifBlank { cmd.title } }
                if (target.isNotBlank()) DeviceActions.openApp(appContext, target).message else null
            }

            "OPEN_SITE" -> {
                val site = cmd.urlOrSite.ifBlank { cmd.appName.ifBlank { cmd.title } }
                if (site.isNotBlank()) {
                    val opened = DeviceActions.openWebsite(appContext, site)
                    if (opened) "Opened $site" else "Could not open $site"
                } else null
            }

            "CALL_CONTACT" -> {
                val label = cmd.recipient.ifBlank { cmd.title.ifBlank { "Selected contact" } }
                val number = cmd.phoneNumber.ifBlank { cmd.recipient.filter { it.isDigit() || it == '+' } }
                _pendingCallConfirmation.value = PendingCallConfirmation(
                    contactLabel = label,
                    phoneNumber = number
                )
                "Awaiting your confirmation to dial $label"
            }

            "READ_NOTIFICATIONS" -> {
                if (!NotificationInbox.isNotificationAccessEnabled(appContext)) {
                    DeviceActions.openNotificationAccessSettings(appContext)
                    "Enable Notification Access for JARVIS in Settings to read notifications"
                } else {
                    val items = NotificationInbox.recent.value
                    if (items.isEmpty()) {
                        "No recent notifications captured since access was enabled."
                    } else {
                        val summary = items.take(4).joinToString(" • ") { "${it.title}: ${it.text.take(60)}" }
                        if (voiceSettings.value.autoSpeak && !voiceSettings.value.isMuted) {
                            voiceManager.speak(summary)
                        }
                        "Recent (${items.size}): $summary"
                    }
                }
            }

            "COMPOSE_EMAIL" -> {
                val ok = DeviceActions.composeEmail(
                    context = appContext,
                    recipient = cmd.recipient,
                    subject = cmd.subject.ifBlank { cmd.title },
                    body = cmd.body.ifBlank { cmd.notes }
                )
                if (ok) "Email composer opened" else "Shared draft (no email app configured)"
            }

            "COMPOSE_MESSAGE" -> {
                val ok = DeviceActions.composeMessage(
                    context = appContext,
                    recipient = cmd.recipient,
                    body = cmd.body.ifBlank { cmd.notes.ifBlank { cmd.title } }
                )
                if (ok) "Message composer opened" else "Shared draft (no SMS app configured)"
            }

            "OPEN_INSTAGRAM_STUDIO" -> {
                _events.tryEmit(JarvisUiEvent.OpenStudioTab)
                "Opened Instagram AI Studio"
            }

            else -> null
        }
    }

    fun readNotificationsNow(): String {
        if (!NotificationInbox.isNotificationAccessEnabled(appContext)) {
            _events.tryEmit(JarvisUiEvent.ShowMessage("Please enable Notification Access first."))
            return "Notification access not granted."
        }
        val items = NotificationInbox.recent.value
        if (items.isEmpty()) {
            _events.tryEmit(JarvisUiEvent.ShowMessage("No new notifications captured yet."))
            return "No new notifications."
        }
        val spoken = items.take(5).joinToString(". ") { "${it.title}: ${it.text}" }
        voiceManager.speak(spoken, forcePlay = true)
        return "Reading ${items.size.coerceAtMost(5)} recent notifications."
    }

    fun clearNotificationBuffer() {
        NotificationInbox.clear()
        _events.tryEmit(JarvisUiEvent.ShowMessage("In-memory notifications cleared."))
    }

    fun clearChatHistory() {
        viewModelScope.launch {
            val res = dataRepo.clearMessages()
            if (res.isSuccess) {
                _events.emit(JarvisUiEvent.ShowMessage("Conversation memory cleared."))
            } else {
                _events.emit(JarvisUiEvent.ShowMessage("Could not clear memory."))
            }
        }
    }

    // -------------------- Tasks & Reminders --------------------

    fun addManualTask(
        title: String,
        notes: String,
        category: TaskCategory,
        priority: TaskPriority,
        dueTimeText: String,
        delayMinutes: Int?
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val dueEpoch = delayMinutes?.let { System.currentTimeMillis() + it * 60_000L }
            val res = dataRepo.addTask(
                title = title,
                notes = notes.ifBlank { null },
                category = category,
                priority = priority,
                dueTimeText = dueTimeText.ifBlank { null },
                dueEpochMs = dueEpoch
            )
            if (res.isSuccess) {
                if (category == TaskCategory.REMINDER && dueEpoch != null) {
                    ReminderScheduler.schedule(
                        context = appContext,
                        requestId = (dueEpoch / 1000L).toInt(),
                        title = title,
                        body = notes.ifBlank { "Jarvis scheduled reminder" },
                        triggerAtMillis = dueEpoch
                    )
                }
                _events.emit(JarvisUiEvent.ShowMessage("${category.label} added."))
            } else {
                _events.emit(JarvisUiEvent.ShowMessage("Failed to save ${category.label.lowercase()}."))
            }
        }
    }

    fun toggleTask(task: AssistantTask) {
        viewModelScope.launch {
            val res = dataRepo.toggleTaskCompleted(task.id, !task.completed)
            if (res.isFailure) {
                _events.emit(JarvisUiEvent.ShowMessage("Failed to update task."))
            }
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            val res = dataRepo.deleteTask(taskId)
            if (res.isFailure) {
                _events.emit(JarvisUiEvent.ShowMessage("Failed to delete task."))
            }
        }
    }

    // -------------------- Instagram AI Studio --------------------

    fun generateReel(
        topic: String,
        language: ReelLanguage,
        style: ReelStyle,
        durationSeconds: Int
    ) {
        if (topic.isBlank()) return
        _studioState.value = UiState.Loading
        viewModelScope.launch {
            try {
                val blueprint = aiRepo.generateReelBlueprint(
                    topic = topic.trim(),
                    language = language,
                    style = style,
                    durationSeconds = durationSeconds
                )
                _studioState.value = UiState.Success(blueprint)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Reel generation timed out", e)
                _studioState.value = UiState.Error(JarvisAiRepository.formatUserFriendlyError(e))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Reel generation failed", e)
                _studioState.value = UiState.Error(JarvisAiRepository.formatUserFriendlyError(e))
            }
        }
    }

    fun saveReelToLibrary(blueprint: GeneratedReelBlueprint) {
        viewModelScope.launch {
            val res = dataRepo.saveReel(blueprint)
            if (res.isSuccess) {
                _events.emit(JarvisUiEvent.ShowMessage("Saved to Studio Library."))
            } else {
                _events.emit(JarvisUiEvent.ShowMessage("Could not save blueprint."))
            }
        }
    }

    fun deleteSavedReel(reelId: String) {
        viewModelScope.launch {
            val res = dataRepo.deleteReel(reelId)
            if (res.isFailure) {
                _events.emit(JarvisUiEvent.ShowMessage("Could not delete blueprint."))
            }
        }
    }

    // -------------------- Tools Draft Composer --------------------

    fun generateDraft(kind: String, recipient: String, instructions: String) {
        if (instructions.isBlank()) return
        _draftState.value = UiState.Loading
        viewModelScope.launch {
            try {
                val draft = aiRepo.draftContent(
                    kind = kind,
                    recipient = recipient,
                    contextDetails = instructions,
                    languageMode = voiceSettings.value.languageMode
                )
                _draftState.value = UiState.Success(draft)
            } catch (e: TimeoutCancellationException) {
                _draftState.value = UiState.Error(JarvisAiRepository.formatUserFriendlyError(e))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _draftState.value = UiState.Error(JarvisAiRepository.formatUserFriendlyError(e))
            }
        }
    }

    // -------------------- Voice Settings --------------------

    fun setLanguageMode(mode: VoiceLanguageMode) {
        viewModelScope.launch { settingsRepo.updateLanguageMode(mode) }
    }

    fun setAutoSpeak(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateAutoSpeak(enabled) }
    }

    fun setMuted(muted: Boolean) {
        viewModelScope.launch { settingsRepo.updateMuted(muted) }
    }

    fun toggleMuted() {
        setMuted(!voiceSettings.value.isMuted)
    }

    fun setSpeechRate(rate: Float) {
        viewModelScope.launch { settingsRepo.updateSpeechRate(rate) }
    }

    fun setSpeechPitch(pitch: Float) {
        viewModelScope.launch { settingsRepo.updateSpeechPitch(pitch) }
    }

    fun setSpeechVolume(volume: Float) {
        viewModelScope.launch { settingsRepo.updateSpeechVolume(volume) }
    }

    fun setPreferredVoice(name: String) {
        viewModelScope.launch { settingsRepo.updatePreferredVoice(name) }
    }

    fun setWebSearchEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateWebSearchEnabled(enabled) }
    }

    fun setHandsFreeLoop(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateHandsFreeLoop(enabled) }
    }

    fun testVoiceGreeting() {
        val sample = when (voiceSettings.value.languageMode) {
            VoiceLanguageMode.ENGLISH -> "Good day, sir. All Jarvis systems are online and ready for your command."
            else -> "नमस्ते सर, मैं जार्विस हूँ। आपके सभी सिस्टम सक्रिय और तैयार हैं।"
        }
        voiceManager.speak(sample, forcePlay = true)
    }

    override fun onCleared() {
        super.onCleared()
        voiceManager.release()
    }
}
