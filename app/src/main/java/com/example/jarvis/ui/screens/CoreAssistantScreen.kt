package com.example.jarvis.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.jarvis.data.AiConnectionStatus
import com.example.jarvis.data.ChatMessage
import com.example.jarvis.data.JarvisStatus
import com.example.jarvis.data.UiState
import com.example.jarvis.data.VoiceLanguageMode
import com.example.jarvis.ui.components.JarvisArcCore
import com.example.jarvis.utils.DeviceActions
import com.example.jarvis.viewmodel.JarvisViewModel
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.ArcCyanBright
import com.example.ui.theme.DeepBlueContainer
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.HudOutline
import com.example.ui.theme.HudOutlineBright
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.PanelNavy
import com.example.ui.theme.SlateCyan
import com.example.ui.theme.StarkAmber
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.VoidBlack

@Composable
fun CoreAssistantScreen(
    viewModel: JarvisViewModel,
    onRequestMicPermission: () -> Unit,
    hasMicPermission: Boolean,
    onToggleWakeWord: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val status by viewModel.jarvisStatus.collectAsStateWithLifecycle()
    val aiStatus by viewModel.aiConnectionStatus.collectAsStateWithLifecycle()
    val audioLevel by viewModel.audioLevel.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val voiceError by viewModel.voiceError.collectAsStateWithLifecycle()
    val aiError by viewModel.aiError.collectAsStateWithLifecycle()
    val actionBanner by viewModel.lastActionBanner.collectAsStateWithLifecycle()
    val streamingReply by viewModel.streamingReply.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val settings by viewModel.voiceSettings.collectAsStateWithLifecycle()
    val isListening by viewModel.isListening.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val isThinking by viewModel.isThinking.collectAsStateWithLifecycle()
    val isWakeRunning by viewModel.isWakeWordRunning.collectAsStateWithLifecycle()
    val isShieldActive by viewModel.isSafeBrowsingActive.collectAsStateWithLifecycle()
    val pendingCall by viewModel.pendingCallConfirmation.collectAsStateWithLifecycle()

    var inputText by remember { mutableStateOf("") }
    var showClearDialog by remember { mutableStateOf(false) }

    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, streamingReply.isNotEmpty()) {
        val total = messages.size + if (streamingReply.isNotEmpty()) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    val onMicTap: () -> Unit = {
        if (isSpeaking) {
            viewModel.stopSpeaking()
        } else if (hasMicPermission) {
            viewModel.toggleListening()
        } else {
            onRequestMicPermission()
        }
    }

    val quickPrompts = remember {
        listOf(
            "Hello JARVIS",
            "नमस्ते जार्विस, कैसे हो?",
            "Open Chrome",
            "Open YouTube",
            "Open Camera",
            "Set alarm for 7 AM",
            "Read my notifications",
            "आज की ताज़ा खबर बताओ"
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(VoidBlack, DeepNavy, Color(0xFF071326))
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ArcCyan.copy(alpha = 0.08f), Color.Transparent),
                    center = Offset(size.width / 2f, size.height * 0.24f),
                    radius = size.minDimension * 0.72f
                )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .widthIn(max = 680.dp)
                .align(Alignment.Center)
        ) {
            // Top HUD Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "J.A.R.V.I.S.",
                        style = MaterialTheme.typography.headlineMedium,
                        color = IceWhite
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusPill(status = status)
                        AiStatusBadge(aiStatus = aiStatus)
                        if (isShieldActive) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = "Safe Browsing Shield active",
                                tint = SuccessEmerald,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }

                // Cycle language mode pill (default: Hindi)
                Surface(
                    color = PanelElevated,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(999.dp))
                        .border(1.dp, HudOutlineBright, RoundedCornerShape(999.dp))
                        .clickable {
                            val next = when (settings.languageMode) {
                                VoiceLanguageMode.HINDI -> VoiceLanguageMode.AUTO
                                VoiceLanguageMode.AUTO -> VoiceLanguageMode.ENGLISH
                                VoiceLanguageMode.ENGLISH -> VoiceLanguageMode.HINDI
                            }
                            viewModel.setLanguageMode(next)
                        }
                        .testTag("language_mode_toggle")
                ) {
                    Text(
                        text = when (settings.languageMode) {
                            VoiceLanguageMode.HINDI -> "हिन्दी"
                            VoiceLanguageMode.AUTO -> "HI/EN"
                            VoiceLanguageMode.ENGLISH -> "EN"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = ArcCyan,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                IconButton(
                    onClick = { viewModel.toggleMuted() },
                    modifier = Modifier.testTag("mute_toggle_button")
                ) {
                    Icon(
                        imageVector = if (settings.isMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                        contentDescription = if (settings.isMuted) "Unmute JARVIS voice" else "Mute JARVIS voice",
                        tint = if (settings.isMuted) StarkAmber else ArcCyan,
                        modifier = Modifier.size(22.dp)
                    )
                }

                IconButton(
                    onClick = { showClearDialog = true },
                    modifier = Modifier.testTag("clear_memory_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = "Clear conversation memory",
                        tint = SlateCyan,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // Hero Animated JARVIS Core
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = if (messages.isEmpty()) 10.dp else 4.dp),
                contentAlignment = Alignment.Center
            ) {
                JarvisArcCore(
                    status = status,
                    audioLevel = audioLevel,
                    size = if (messages.isEmpty()) 206.dp else 124.dp,
                    onClick = onMicTap
                )
            }

            // Compact Mode Chips: Wake Word & Voice Conversation Loop
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HudModeChip(
                    icon = Icons.Rounded.Hearing,
                    label = if (isWakeRunning) "Wake: ON" else "Hello JARVIS",
                    active = isWakeRunning,
                    onClick = { onToggleWakeWord(!isWakeRunning) },
                    testTag = "wake_word_chip"
                )
                HudModeChip(
                    icon = Icons.Rounded.GraphicEq,
                    label = if (settings.handsFreeLoop) "Voice Loop: ON" else "Voice Loop",
                    active = settings.handsFreeLoop,
                    onClick = { viewModel.setHandsFreeLoop(!settings.handsFreeLoop) },
                    testTag = "voice_loop_chip"
                )
            }

            // Live partial transcript when listening
            AnimatedVisibility(visible = isListening || partialTranscript.isNotBlank(), enter = fadeIn(), exit = fadeOut()) {
                Surface(
                    color = SuccessEmerald.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .border(1.dp, SuccessEmerald.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = SuccessEmerald,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = partialTranscript.ifBlank { "सुन रहा हूँ… Hindi या English में बोलिए" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = IceWhite
                        )
                    }
                }
            }

            // Executed action confirmation banner
            AnimatedVisibility(visible = actionBanner != null, enter = fadeIn(), exit = fadeOut()) {
                Surface(
                    color = DeepBlueContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .border(1.dp, ArcCyan.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = ArcCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = actionBanner.orEmpty(),
                            style = MaterialTheme.typography.labelLarge,
                            color = ArcCyanBright,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { viewModel.clearActionBanner() }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss action notice",
                                tint = SlateCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Voice or AI Error banner with Retry button
            val activeError = voiceError ?: aiError
            AnimatedVisibility(visible = activeError != null, enter = fadeIn(), exit = fadeOut()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .testTag("core_error_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = activeError.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        if (aiError != null && !isThinking) {
                            IconButton(
                                onClick = { viewModel.retryLastCommand() },
                                modifier = Modifier.testTag("retry_ai_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Retry last command",
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                viewModel.clearVoiceError()
                                viewModel.clearAiError()
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss error",
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Main conversation timeline or welcome suggestions
            Box(modifier = Modifier.weight(1f)) {
                when (messagesState) {
                    is UiState.Loading -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = ArcCyan)
                        }
                    }

                    is UiState.Error -> {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = (messagesState as UiState.Error).message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    is UiState.Success -> {
                        if (messages.isEmpty() && streamingReply.isBlank() && !isThinking) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = "नमस्ते सर, मैं तैयार हूँ।",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = IceWhite
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Tap the glowing core to speak in Hindi or English, or try a command below.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SlateCyan
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    contentPadding = PaddingValues(horizontal = 4.dp)
                                ) {
                                    items(quickPrompts) { prompt ->
                                        Surface(
                                            color = PanelNavy,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .clip(RoundedCornerShape(14.dp))
                                                .border(1.dp, HudOutline, RoundedCornerShape(14.dp))
                                                .clickable { viewModel.sendCommand(prompt) }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.AutoAwesome,
                                                    contentDescription = null,
                                                    tint = ArcCyan,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = prompt,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = IceWhite
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(messages, key = { it.id.ifBlank { it.hashCode().toString() } }) { msg ->
                                    ChatBubble(
                                        message = msg,
                                        onSpeak = { viewModel.speakText(msg.text) },
                                        onCopy = { DeviceActions.copyToClipboard(context, "response", msg.text) },
                                        onOpenSource = { url -> DeviceActions.openWebsite(context, url) }
                                    )
                                }

                                if (isThinking || streamingReply.isNotBlank()) {
                                    item(key = "streaming_turn") {
                                        ChatBubble(
                                            message = ChatMessage(
                                                id = "streaming_turn",
                                                role = "model",
                                                text = streamingReply.ifBlank { "Analyzing neural context…" }
                                            ),
                                            isStreaming = true,
                                            onSpeak = {},
                                            onCopy = {},
                                            onOpenSource = {}
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Voice + Text Command Composer
            Surface(
                color = PanelNavy.copy(alpha = 0.96f),
                shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = 1.dp,
                        color = HudOutline,
                        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = {
                            Text(
                                text = "Ask Jarvis (Hindi / English)…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedSlate,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        maxLines = 3,
                        singleLine = false,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (inputText.isNotBlank()) {
                                    viewModel.sendCommand(inputText)
                                    inputText = ""
                                }
                            }
                        ),
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ArcCyan,
                            unfocusedBorderColor = HudOutline,
                            focusedTextColor = IceWhite,
                            unfocusedTextColor = IceWhite,
                            cursorColor = ArcCyan,
                            focusedContainerColor = DeepNavy,
                            unfocusedContainerColor = DeepNavy
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("command_input_field")
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    val micBg by animateColorAsState(
                        targetValue = when {
                            isListening -> SuccessEmerald
                            isSpeaking -> StarkAmber
                            else -> DeepBlueContainer
                        },
                        label = "mic_bg"
                    )
                    Surface(
                        color = micBg,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .border(
                                1.5.dp,
                                if (isListening) SuccessEmerald else ArcCyan,
                                CircleShape
                            )
                            .clickable(onClick = onMicTap)
                            .testTag("mic_button")
                            .semantics {
                                contentDescription = if (isListening) "Stop listening" else "Start voice listening"
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = when {
                                    isListening || isSpeaking -> Icons.Rounded.Stop
                                    else -> Icons.Rounded.Mic
                                },
                                contentDescription = null,
                                tint = if (isListening || isSpeaking) VoidBlack else ArcCyan,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    val canSend = inputText.isNotBlank() && !isThinking
                    Surface(
                        color = if (canSend) ArcCyan else PanelElevated,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .clickable(enabled = canSend) {
                                viewModel.sendCommand(inputText)
                                inputText = ""
                            }
                            .testTag("send_button")
                            .semantics { contentDescription = "Send command" }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = null,
                                tint = if (canSend) VoidBlack else MutedSlate,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // Explicit user confirmation before opening the Phone Dialer
    pendingCall?.let { call ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissPendingCall() },
            containerColor = PanelElevated,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Call,
                    contentDescription = null,
                    tint = SuccessEmerald
                )
            },
            title = { Text("Confirm Phone Call", color = IceWhite) },
            text = {
                Text(
                    text = if (call.phoneNumber.isNotBlank()) {
                        "Open the Phone Dialer for ${call.contactLabel} (${call.phoneNumber})? You will press Call yourself."
                    } else {
                        "Open the Phone Dialer so you can call ${call.contactLabel}?"
                    },
                    color = SlateCyan
                )
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.confirmPendingCall() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SuccessEmerald,
                        contentColor = VoidBlack
                    ),
                    modifier = Modifier.testTag("confirm_call_button")
                ) {
                    Text("Open Dialer")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.dismissPendingCall() },
                    modifier = Modifier.testTag("cancel_call_button")
                ) {
                    Text("Cancel", color = ArcCyan)
                }
            }
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = PanelElevated,
            title = { Text("Clear Jarvis Memory?", color = IceWhite) },
            text = {
                Text(
                    "This deletes your saved chat history from local memory. Tasks and Instagram studio reels stay safe.",
                    color = SlateCyan
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        viewModel.clearChatHistory()
                    }
                ) {
                    Text("Clear", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancel", color = ArcCyan)
                }
            }
        )
    }
}

@Composable
private fun StatusPill(status: JarvisStatus) {
    val color = when (status) {
        JarvisStatus.STANDBY -> ArcCyan
        JarvisStatus.LISTENING -> SuccessEmerald
        JarvisStatus.THINKING -> StarkAmber
        JarvisStatus.SPEAKING -> ArcCyanBright
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = status.label,
            style = MaterialTheme.typography.labelMedium,
            color = color
        )
    }
}

@Composable
private fun AiStatusBadge(aiStatus: AiConnectionStatus) {
    val color = when (aiStatus) {
        AiConnectionStatus.CONNECTED -> SuccessEmerald
        AiConnectionStatus.CONNECTING -> StarkAmber
        AiConnectionStatus.ERROR -> MaterialTheme.colorScheme.error
        AiConnectionStatus.READY -> ArcCyan.copy(alpha = 0.85f)
    }
    Text(
        text = aiStatus.label,
        style = MaterialTheme.typography.labelSmall,
        color = color
    )
}

@Composable
private fun HudModeChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        color = if (active) SuccessEmerald.copy(alpha = 0.16f) else PanelNavy,
        shape = RoundedCornerShape(999.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(999.dp))
            .border(
                1.dp,
                if (active) SuccessEmerald.copy(alpha = 0.7f) else HudOutline,
                RoundedCornerShape(999.dp)
            )
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) SuccessEmerald else SlateCyan,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (active) SuccessEmerald else IceWhite
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChatBubble(
    message: ChatMessage,
    isStreaming: Boolean = false,
    onSpeak: () -> Unit,
    onCopy: () -> Unit,
    onOpenSource: (String) -> Unit
) {
    val isUser = message.role == "user"
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Surface(
            color = if (isUser) DeepBlueContainer else PanelNavy,
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            modifier = Modifier
                .widthIn(max = 340.dp)
                .border(
                    width = 1.dp,
                    color = if (isUser) ArcCyan.copy(alpha = 0.45f) else HudOutline,
                    shape = RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = if (isUser) 18.dp else 4.dp,
                        bottomEnd = if (isUser) 4.dp else 18.dp
                    )
                )
        ) {
            Column(modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = if (isUser || isStreaming) 12.dp else 4.dp)) {
                Text(
                    text = if (isUser) "YOU" else if (isStreaming) "J.A.R.V.I.S. • STREAMING" else "J.A.R.V.I.S.",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isUser) ArcCyanBright else ArcCyan
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = IceWhite
                )

                if (!message.actionSummary.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = ArcCyan.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = ArcCyan,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = message.actionSummary,
                                style = MaterialTheme.typography.labelSmall,
                                color = ArcCyanBright
                            )
                        }
                    }
                }

                if (!message.sources.isNullOrEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        message.sources.forEach { entry ->
                            val parts = entry.split("|", limit = 2)
                            val label = parts.firstOrNull().orEmpty().take(28)
                            val url = if (parts.size > 1) parts[1] else parts[0]
                            Surface(
                                color = PanelElevated,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onOpenSource(url) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Link,
                                        contentDescription = null,
                                        tint = ArcCyan,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SlateCyan,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                if (!isUser && !isStreaming) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        IconButton(onClick = onSpeak) {
                            Icon(
                                imageVector = Icons.Rounded.VolumeUp,
                                contentDescription = "Speak reply aloud",
                                tint = ArcCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = onCopy) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Copy reply",
                                tint = SlateCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
