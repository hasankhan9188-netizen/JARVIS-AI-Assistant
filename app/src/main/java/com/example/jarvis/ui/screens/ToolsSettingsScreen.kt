package com.example.jarvis.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Message
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.jarvis.data.UiState
import com.example.jarvis.data.VoiceLanguageMode
import com.example.jarvis.notifications.NotificationInbox
import com.example.jarvis.utils.DeviceActions
import com.example.jarvis.viewmodel.JarvisViewModel
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.DeepBlueContainer
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.HudOutline
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.PanelNavy
import com.example.ui.theme.SlateCyan
import com.example.ui.theme.StarkAmber
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.VoidBlack

private data class QuickControl(
    val label: String,
    val appKey: String,
    val icon: ImageVector
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ToolsSettingsScreen(
    viewModel: JarvisViewModel,
    hasMicPermission: Boolean,
    onToggleWakeWord: (Boolean) -> Unit,
    onToggleSafeBrowsing: (Boolean) -> Unit,
    onReturnToWelcome: () -> Unit
) {
    val context = LocalContext.current
    val settings by viewModel.voiceSettings.collectAsStateWithLifecycle()
    val availableVoices by viewModel.availableHindiVoices.collectAsStateWithLifecycle()
    val activeVoiceLabel by viewModel.activeVoiceLabel.collectAsStateWithLifecycle()
    val draftState by viewModel.draftState.collectAsStateWithLifecycle()
    val healthCheckState by viewModel.healthCheckState.collectAsStateWithLifecycle()

    val isWakeRunning by viewModel.isWakeWordRunning.collectAsStateWithLifecycle()
    val wakeStatus by viewModel.wakeWordStatusText.collectAsStateWithLifecycle()

    val isSafeBrowsingActive by viewModel.isSafeBrowsingActive.collectAsStateWithLifecycle()
    val blockedCount by viewModel.safeBrowsingBlockedCount.collectAsStateWithLifecycle()
    val vpnStatus by viewModel.safeBrowsingStatus.collectAsStateWithLifecycle()

    val recentNotifications by viewModel.recentNotifications.collectAsStateWithLifecycle()
    val notifAccessGranted = NotificationInbox.isNotificationAccessEnabled(context)

    var draftKind by remember { mutableStateOf("EMAIL") }
    var recipient by remember { mutableStateOf("") }
    var instructions by remember { mutableStateOf("") }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    val phoneControls = remember {
        listOf(
            QuickControl("Chrome", "chrome", Icons.Rounded.Public),
            QuickControl("YouTube", "youtube", Icons.Rounded.PlayCircle),
            QuickControl("Maps", "maps", Icons.Rounded.Map),
            QuickControl("Camera", "camera", Icons.Rounded.CameraAlt),
            QuickControl("Settings", "settings", Icons.Rounded.Settings),
            QuickControl("Wi-Fi", "wifi", Icons.Rounded.Wifi),
            QuickControl("Alarms", "clock", Icons.Rounded.Alarm),
            QuickControl("Dialer", "phone", Icons.Rounded.Call),
            QuickControl("Calculator", "calculator", Icons.Rounded.Calculate),
            QuickControl("Instagram", "instagram", Icons.Rounded.PhotoCamera),
            QuickControl("WhatsApp", "whatsapp", Icons.Rounded.Message),
            QuickControl("Gmail", "gmail", Icons.Rounded.Email)
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(VoidBlack, DeepNavy)))
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = "CONTROL HUB & VOICE",
                    style = MaterialTheme.typography.headlineMedium,
                    color = IceWhite
                )
                Text(
                    text = "Real phone controls, wake word, Safe Browsing & Hindi voice",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateCyan
                )
            }

            // 1. Gemini AI Brain Health & Diagnostics
            item {
                SectionContainer(title = "GEMINI AI BRAIN & CONNECTION", icon = Icons.Rounded.Psychology) {
                    Text(
                        text = "Secured via Firebase AI Logic + App Check (zero secret API keys bundled in APK).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateCyan
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { viewModel.runAiHealthCheck() },
                        enabled = healthCheckState !is UiState.Loading,
                        colors = ButtonDefaults.buttonColors(containerColor = ArcCyan, contentColor = VoidBlack),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("test_gemini_button")
                    ) {
                        if (healthCheckState is UiState.Loading) {
                            CircularProgressIndicator(color = VoidBlack, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Test Gemini Connection")
                        }
                    }

                    when (val hs = healthCheckState) {
                        is UiState.Success -> {
                            val res = hs.data
                            if (res != null) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Surface(
                                    color = if (res.ok) SuccessEmerald.copy(alpha = 0.12f) else MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = if (res.ok) "Connected • ${res.modelUsed} • ${res.latencyMs}ms" else "Connection Failed (${res.latencyMs}ms)",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (res.ok) SuccessEmerald else MaterialTheme.colorScheme.onErrorContainer
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = res.message,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (res.ok) IceWhite else MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                }
                            }
                        }

                        is UiState.Error -> {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(hs.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                        }

                        is UiState.Loading -> Unit
                    }
                }
            }

            // 2. Always-On Wake Word ("Hello JARVIS")
            item {
                SectionContainer(title = "WAKE WORD (\"HELLO JARVIS\")", icon = Icons.Rounded.Hearing) {
                    SettingSwitchRow(
                        title = "Background Wake Listener",
                        subtitle = if (isWakeRunning) "Active: $wakeStatus" else "Uses Android microphone foreground service with persistent notification",
                        checked = isWakeRunning,
                        onCheckedChange = { onToggleWakeWord(it) },
                        testTag = "wake_word_switch"
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (hasMicPermission) {
                            "Mic permission granted. Note: Android shows a persistent notification while listening; standard SpeechRecognizer pauses between utterances and uses battery."
                        } else {
                            "Microphone permission required — toggling ON will request it."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSlate
                    )
                }
            }

            // 3. Real Phone Control Launcher Grid
            item {
                SectionContainer(title = "REAL PHONE CONTROLS", icon = Icons.Rounded.Public) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        phoneControls.forEach { ctrl ->
                            Surface(
                                color = DeepNavy,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.dp, HudOutline, RoundedCornerShape(12.dp))
                                    .clickable {
                                        val res = DeviceActions.openApp(context, ctrl.appKey)
                                        statusNotice = res.message
                                    }
                                    .testTag("control_${ctrl.appKey}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = ctrl.icon,
                                        contentDescription = null,
                                        tint = ArcCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = ctrl.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = IceWhite
                                    )
                                }
                            }
                        }
                    }
                    if (!statusNotice.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = statusNotice.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = ArcCyan
                        )
                    }
                }
            }

            // 4. Safe Browsing VPN/DNS Adult-Content Filter
            item {
                SectionContainer(title = "SAFE BROWSING SHIELD (VPN / DNS)", icon = Icons.Rounded.Shield) {
                    SettingSwitchRow(
                        title = "Block Adult & Explicit Sites",
                        subtitle = if (isSafeBrowsingActive) "$vpnStatus • Blocked this session: $blockedCount" else "Uses optional local DNS-only Android VPN + Cloudflare Family DNS (1.1.1.3)",
                        checked = isSafeBrowsingActive,
                        onCheckedChange = { onToggleSafeBrowsing(it) },
                        testTag = "safe_browsing_switch"
                    )
                    if (isSafeBrowsingActive && blockedCount > 0) {
                        TextButton(onClick = { viewModel.resetSafeBrowsingCounter() }) {
                            Text("Reset Blocked Counter", color = ArcCyan)
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Privacy & Limits: No browsing history is stored or sent anywhere. Educational, medical, and normal sites stay allowed. Because browsers may use encrypted DNS (DoH) or new domains appear daily, DNS filtering cannot guarantee blocking 100% of explicit content or search results.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSlate
                    )
                }
            }

            // 5. Notification Reader (Permission-gated)
            item {
                SectionContainer(title = "NOTIFICATION READER", icon = Icons.Rounded.NotificationsActive) {
                    Text(
                        text = if (notifAccessGranted) {
                            "Access granted • ${recentNotifications.size} recent notification(s) held in temporary memory only."
                        } else {
                            "Permission not granted. Enable \"JARVIS Notification Reader\" in Android Settings to let JARVIS read notifications aloud."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (notifAccessGranted) SuccessEmerald else SlateCyan
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { DeviceActions.openNotificationAccessSettings(context) },
                            modifier = Modifier.testTag("open_notif_settings_button")
                        ) {
                            Text(if (notifAccessGranted) "Manage Access" else "Enable Access", color = ArcCyan)
                        }
                        if (notifAccessGranted) {
                            Button(
                                onClick = { statusNotice = viewModel.readNotificationsNow() },
                                colors = ButtonDefaults.buttonColors(containerColor = DeepBlueContainer, contentColor = ArcCyan)
                            ) {
                                Text("Read Aloud")
                            }
                            TextButton(onClick = { viewModel.clearNotificationBuffer() }) {
                                Text("Clear", color = MutedSlate)
                            }
                        }
                    }
                }
            }

            // 6. Hindi Male Voice & AI Controls
            item {
                SectionContainer(title = "MALE HINDI VOICE & AUDIO", icon = Icons.Rounded.RecordVoiceOver) {
                    Text(
                        text = "Active Voice: $activeVoiceLabel",
                        style = MaterialTheme.typography.labelMedium,
                        color = ArcCyan
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Text("Response Language (Default: Hindi)", style = MaterialTheme.typography.labelMedium, color = SlateCyan)
                    Spacer(modifier = Modifier.height(4.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VoiceLanguageMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.languageMode == mode,
                                onClick = { viewModel.setLanguageMode(mode) },
                                label = { Text(mode.displayLabel) }
                            )
                        }
                    }

                    if (availableVoices.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Installed Hindi Voices", style = MaterialTheme.typography.labelMedium, color = SlateCyan)
                        Spacer(modifier = Modifier.height(4.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            availableVoices.take(6).forEach { voice ->
                                FilterChip(
                                    selected = settings.preferredVoiceName == voice.name,
                                    onClick = { viewModel.setPreferredVoice(voice.name) },
                                    label = { Text(voice.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Speech Speed: ${"%.2f".format(settings.speechRate)}x",
                        style = MaterialTheme.typography.labelMedium,
                        color = SlateCyan
                    )
                    Slider(
                        value = settings.speechRate,
                        onValueChange = { viewModel.setSpeechRate(it) },
                        valueRange = 0.70f..1.30f,
                        colors = SliderDefaults.colors(thumbColor = ArcCyan, activeTrackColor = ArcCyan)
                    )

                    Text(
                        text = "Voice Pitch (Lower = Deeper Male): ${"%.2f".format(settings.speechPitch)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = SlateCyan
                    )
                    Slider(
                        value = settings.speechPitch,
                        onValueChange = { viewModel.setSpeechPitch(it) },
                        valueRange = 0.72f..1.20f,
                        colors = SliderDefaults.colors(thumbColor = StarkAmber, activeTrackColor = StarkAmber)
                    )

                    Text(
                        text = "Voice Volume: ${(settings.speechVolume * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = SlateCyan
                    )
                    Slider(
                        value = settings.speechVolume,
                        onValueChange = { viewModel.setSpeechVolume(it) },
                        valueRange = 0.0f..1.0f,
                        colors = SliderDefaults.colors(thumbColor = SuccessEmerald, activeTrackColor = SuccessEmerald),
                        modifier = Modifier.testTag("voice_volume_slider")
                    )

                    OutlinedButton(
                        onClick = { viewModel.testVoiceGreeting() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("test_voice_button")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, tint = ArcCyan)
                        Spacer(Modifier.width(6.dp))
                        Text("Test Hindi Male Voice", color = ArcCyan)
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    SettingSwitchRow(
                        title = "Mute Voice Output",
                        subtitle = "Keep replies text-only without speaking aloud",
                        checked = settings.isMuted,
                        onCheckedChange = { viewModel.setMuted(it) },
                        testTag = "mute_switch"
                    )
                    SettingSwitchRow(
                        title = "Auto-Speak Responses",
                        subtitle = "Read replies aloud automatically",
                        checked = settings.autoSpeak,
                        onCheckedChange = { viewModel.setAutoSpeak(it) }
                    )
                    SettingSwitchRow(
                        title = "Live Web Search Grounding",
                        subtitle = "Use Google Search for weather, news, scores & live info",
                        checked = settings.webSearchEnabled,
                        onCheckedChange = { viewModel.setWebSearchEnabled(it) }
                    )
                    SettingSwitchRow(
                        title = "Hands-Free Voice Loop",
                        subtitle = "Automatically listen again after Jarvis finishes speaking",
                        checked = settings.handsFreeLoop,
                        onCheckedChange = { viewModel.setHandsFreeLoop(it) }
                    )
                }
            }

            // 7. Smart Message & Email Writer
            item {
                SectionContainer(title = "SMART MESSAGE & EMAIL WRITER", icon = Icons.Rounded.Email) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = draftKind == "EMAIL",
                            onClick = { draftKind = "EMAIL" },
                            label = { Text("Email") },
                            leadingIcon = { Icon(Icons.Rounded.Email, null, Modifier.size(16.dp)) }
                        )
                        FilterChip(
                            selected = draftKind == "MESSAGE",
                            onClick = { draftKind = "MESSAGE" },
                            label = { Text("Message") },
                            leadingIcon = { Icon(Icons.Rounded.Message, null, Modifier.size(16.dp)) }
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = recipient,
                        onValueChange = { recipient = it },
                        label = { Text(if (draftKind == "EMAIL") "Recipient email or name" else "Recipient phone or name") },
                        singleLine = true,
                        colors = fieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = instructions,
                        onValueChange = { instructions = it },
                        label = { Text("What should Jarvis write? (Hindi / English)") },
                        maxLines = 3,
                        colors = fieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { viewModel.generateDraft(draftKind, recipient, instructions) },
                        enabled = instructions.isNotBlank() && draftState !is UiState.Loading,
                        colors = ButtonDefaults.buttonColors(containerColor = ArcCyan, contentColor = VoidBlack),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("generate_draft_button")
                    ) {
                        if (draftState is UiState.Loading) {
                            CircularProgressIndicator(color = VoidBlack, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Generate Draft")
                        }
                    }

                    when (val ds = draftState) {
                        is UiState.Error -> {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(ds.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                        }

                        is UiState.Success -> {
                            val draft = ds.data
                            if (!draft.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Surface(
                                    color = DeepNavy,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, ArcCyan.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(draft, style = MaterialTheme.typography.bodyMedium, color = IceWhite)
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(
                                                onClick = { DeviceActions.copyToClipboard(context, "draft", draft) }
                                            ) {
                                                Icon(Icons.Rounded.ContentCopy, null, Modifier.size(16.dp), tint = ArcCyan)
                                                Spacer(Modifier.width(4.dp))
                                                Text("Copy", color = ArcCyan)
                                            }
                                            Button(
                                                onClick = {
                                                    if (draftKind == "EMAIL") {
                                                        val lines = draft.lines()
                                                        val subjectLine = lines.firstOrNull { it.startsWith("Subject:", true) }
                                                            ?.substringAfter(":")?.trim().orEmpty()
                                                        val body = lines.filterNot { it.startsWith("Subject:", true) }
                                                            .joinToString("\n").trim()
                                                        DeviceActions.composeEmail(context, recipient, subjectLine, body)
                                                    } else {
                                                        DeviceActions.composeMessage(context, recipient, draft)
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = DeepBlueContainer, contentColor = ArcCyan)
                                            ) {
                                                Icon(Icons.Rounded.Send, null, Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Open App")
                                            }
                                            IconButton(onClick = { DeviceActions.shareText(context, draft) }) {
                                                Icon(Icons.Rounded.Share, contentDescription = "Share draft", tint = SlateCyan, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        is UiState.Loading -> Unit
                    }
                }
            }

            // 8. Private Local Mode card
            item {
                Surface(
                    color = PanelElevated,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, HudOutline, RoundedCornerShape(18.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Private Local Mode",
                                style = MaterialTheme.typography.titleMedium,
                                color = IceWhite
                            )
                            Text(
                                text = "Guest session • Stored privately on this device",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SlateCyan
                            )
                        }
                        OutlinedButton(
                            onClick = onReturnToWelcome,
                            modifier = Modifier.testTag("return_welcome_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, null, Modifier.size(16.dp), tint = ArcCyan)
                            Spacer(Modifier.width(6.dp))
                            Text("Welcome", color = ArcCyan)
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun SectionContainer(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        color = PanelNavy,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, HudOutline, RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = ArcCyan, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.labelMedium, color = ArcCyan)
            }
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = IceWhite)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MutedSlate)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = VoidBlack,
                checkedTrackColor = ArcCyan,
                uncheckedThumbColor = SlateCyan,
                uncheckedTrackColor = DeepNavy
            ),
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier
        )
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = ArcCyan,
    unfocusedBorderColor = HudOutline,
    focusedTextColor = IceWhite,
    unfocusedTextColor = IceWhite,
    focusedLabelColor = ArcCyan,
    unfocusedLabelColor = SlateCyan,
    focusedContainerColor = DeepNavy,
    unfocusedContainerColor = DeepNavy
)
