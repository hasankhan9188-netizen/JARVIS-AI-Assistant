package com.example.jarvis.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.jarvis.data.GeneratedReelBlueprint
import com.example.jarvis.data.ReelLanguage
import com.example.jarvis.data.ReelProject
import com.example.jarvis.data.ReelStyle
import com.example.jarvis.data.UiState
import com.example.jarvis.utils.DeviceActions
import com.example.jarvis.viewmodel.JarvisViewModel
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.ArcCyanBright
import com.example.ui.theme.DeepBlueContainer
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.HudOutline
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.PanelNavy
import com.example.ui.theme.SlateCyan
import com.example.ui.theme.StarkAmber
import com.example.ui.theme.VoidBlack

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InstagramStudioScreen(viewModel: JarvisViewModel) {
    val context = LocalContext.current
    val studioState by viewModel.studioState.collectAsStateWithLifecycle()
    val reelsState by viewModel.reelsState.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Create, 1 = Library
    var topic by remember { mutableStateOf("") }
    var language by remember { mutableStateOf(ReelLanguage.HINDI) }
    var style by remember { mutableStateOf(ReelStyle.STORYTELLING) }
    var duration by remember { mutableIntStateOf(45) }

    val durations = listOf(15, 30, 45, 60, 90)
    val savedReels = (reelsState as? UiState.Success)?.data.orEmpty()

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
            // Hero Studio Banner
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(142.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .border(1.dp, HudOutline, RoundedCornerShape(20.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_studio_banner_1797741235128),
                        contentDescription = "Instagram AI Studio banner",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        VoidBlack.copy(alpha = 0.92f),
                                        VoidBlack.copy(alpha = 0.55f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(18.dp)
                    ) {
                        Surface(
                            color = ArcCyan.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.border(1.dp, ArcCyan.copy(alpha = 0.6f), RoundedCornerShape(999.dp))
                        ) {
                            Text(
                                text = "9:16 VERTICAL WORKFLOW",
                                style = MaterialTheme.typography.labelSmall,
                                color = ArcCyanBright,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "INSTAGRAM AI STUDIO",
                            style = MaterialTheme.typography.headlineMedium,
                            color = IceWhite
                        )
                        Text(
                            text = "Hindi scripts • Storytelling voiceover • Video prompts",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlateCyan
                        )
                    }
                }
            }

            // Tab Switcher
            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = DeepBlueContainer,
                            activeContentColor = ArcCyan,
                            inactiveContainerColor = PanelNavy,
                            inactiveContentColor = SlateCyan,
                            activeBorderColor = ArcCyan,
                            inactiveBorderColor = HudOutline
                        )
                    ) {
                        Text("Create Reel")
                    }
                    SegmentedButton(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = DeepBlueContainer,
                            activeContentColor = ArcCyan,
                            inactiveContainerColor = PanelNavy,
                            inactiveContentColor = SlateCyan,
                            activeBorderColor = ArcCyan,
                            inactiveBorderColor = HudOutline
                        )
                    ) {
                        Text("Library (${savedReels.size})")
                    }
                }
            }

            if (selectedTab == 0) {
                item {
                    Surface(
                        color = PanelNavy,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, HudOutline, RoundedCornerShape(20.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedTextField(
                                value = topic,
                                onValueChange = { topic = it },
                                label = { Text("Reel Topic or Idea (Hindi / English)") },
                                placeholder = { Text("e.g., How AI is transforming Indian creators in 2026") },
                                maxLines = 3,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = ArcCyan,
                                    unfocusedBorderColor = HudOutline,
                                    focusedTextColor = IceWhite,
                                    unfocusedTextColor = IceWhite,
                                    focusedLabelColor = ArcCyan,
                                    unfocusedLabelColor = SlateCyan,
                                    focusedContainerColor = DeepNavy,
                                    unfocusedContainerColor = DeepNavy
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("reel_topic_input")
                            )

                            Text("Script Language", style = MaterialTheme.typography.labelMedium, color = SlateCyan)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ReelLanguage.entries.forEach { lang ->
                                    FilterChip(
                                        selected = language == lang,
                                        onClick = { language = lang },
                                        label = { Text(lang.label) },
                                        colors = studioChipColors(language == lang)
                                    )
                                }
                            }

                            Text("Story Style", style = MaterialTheme.typography.labelMedium, color = SlateCyan)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ReelStyle.entries.forEach { s ->
                                    FilterChip(
                                        selected = style == s,
                                        onClick = { style = s },
                                        label = { Text(s.label) },
                                        colors = studioChipColors(style == s)
                                    )
                                }
                            }

                            Text("Duration (Seconds)", style = MaterialTheme.typography.labelMedium, color = SlateCyan)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                durations.forEach { sec ->
                                    FilterChip(
                                        selected = duration == sec,
                                        onClick = { duration = sec },
                                        label = { Text("${sec}s") },
                                        colors = studioChipColors(duration == sec)
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    viewModel.generateReel(topic, language, style, duration)
                                },
                                enabled = topic.isNotBlank() && studioState !is UiState.Loading,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ArcCyan,
                                    contentColor = VoidBlack
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("generate_reel_button")
                            ) {
                                if (studioState is UiState.Loading) {
                                    CircularProgressIndicator(
                                        color = VoidBlack,
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text("Crafting 9:16 Blueprint…")
                                } else {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Generate 9:16 Blueprint")
                                }
                            }
                        }
                    }
                }

                when (val state = studioState) {
                    is UiState.Error -> {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = state.message,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }

                    is UiState.Success -> {
                        val blueprint = state.data
                        if (blueprint != null) {
                            item {
                                BlueprintOutputView(
                                    blueprint = blueprint,
                                    onSave = { viewModel.saveReelToLibrary(blueprint) },
                                    onSpeakScript = { viewModel.speakText(blueprint.script) },
                                    onCopy = { label, text -> DeviceActions.copyToClipboard(context, label, text) },
                                    onShare = { text -> DeviceActions.shareText(context, text, "Share Reel Script") },
                                    onOpenInstagram = { DeviceActions.openWebsite(context, "instagram") }
                                )
                            }
                        }
                    }

                    is UiState.Loading -> Unit
                }
            } else {
                if (savedReels.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MovieCreation,
                                contentDescription = null,
                                tint = ArcCyan.copy(alpha = 0.6f),
                                modifier = Modifier.size(54.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "No saved Reels yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = IceWhite
                            )
                            Text(
                                text = "Generate a 9:16 blueprint and save it here for shooting.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SlateCyan
                            )
                        }
                    }
                } else {
                    items(savedReels, key = { it.id }) { reel ->
                        SavedReelCard(
                            reel = reel,
                            onSpeak = { viewModel.speakText(reel.script) },
                            onCopy = {
                                val full = buildString {
                                    appendLine(reel.title)
                                    appendLine("\nHook: ${reel.hook}")
                                    appendLine("\nScript:\n${reel.script}")
                                    appendLine("\nVideo Prompt (9:16):\n${reel.videoPrompt}")
                                    appendLine("\nCaption:\n${reel.caption}")
                                    appendLine("\n${reel.hashtags.joinToString(" ")}")
                                }
                                DeviceActions.copyToClipboard(context, "reel blueprint", full)
                            },
                            onDelete = { viewModel.deleteSavedReel(reel.id) }
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BlueprintOutputView(
    blueprint: GeneratedReelBlueprint,
    onSave: () -> Unit,
    onSpeakScript: () -> Unit,
    onCopy: (String, String) -> Unit,
    onShare: (String) -> Unit,
    onOpenInstagram: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 9:16 Storyboard Preview Header Card
        Surface(
            color = PanelElevated,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, ArcCyan.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Vertical 9:16 frame indicator box
                Box(
                    modifier = Modifier
                        .width(68.dp)
                        .aspectRatio(9f / 16f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(DeepBlueContainer, VoidBlack)
                            )
                        )
                        .border(1.5.dp, ArcCyan, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.Videocam,
                            contentDescription = null,
                            tint = ArcCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "9:16",
                            style = MaterialTheme.typography.labelSmall,
                            color = ArcCyanBright
                        )
                        Text(
                            text = "${blueprint.durationSeconds}s",
                            style = MaterialTheme.typography.labelSmall,
                            color = SlateCyan
                        )
                    }
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = blueprint.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = IceWhite
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${blueprint.language.label} • ${blueprint.style.label} • Vertical 9:16",
                        style = MaterialTheme.typography.labelMedium,
                        color = ArcCyan
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onSave,
                            colors = ButtonDefaults.buttonColors(containerColor = ArcCyan, contentColor = VoidBlack),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("save_reel_button")
                        ) {
                            Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save")
                        }
                        OutlinedButton(
                            onClick = onOpenInstagram,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp), tint = ArcCyan)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Instagram", color = ArcCyan)
                        }
                    }
                }
            }
        }

        StudioSectionCard(
            icon = Icons.Rounded.AutoAwesome,
            title = "3-SECOND HOOK",
            content = blueprint.hook,
            accent = StarkAmber,
            onCopy = { onCopy("hook", blueprint.hook) }
        )

        StudioSectionCard(
            icon = Icons.Rounded.RecordVoiceOver,
            title = "SPOKEN SCRIPT (${blueprint.language.label.uppercase()})",
            content = blueprint.script,
            accent = ArcCyan,
            onCopy = { onCopy("script", blueprint.script) },
            extraAction = {
                IconButton(onClick = onSpeakScript) {
                    Icon(Icons.Rounded.VolumeUp, contentDescription = "Preview voiceover", tint = ArcCyan, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = { onShare(blueprint.script) }) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share script", tint = SlateCyan, modifier = Modifier.size(20.dp))
                }
            }
        )

        StudioSectionCard(
            icon = Icons.Rounded.RecordVoiceOver,
            title = "VOICEOVER DIRECTION",
            content = blueprint.voiceoverPrompt,
            accent = ArcCyanBright,
            onCopy = { onCopy("voiceover direction", blueprint.voiceoverPrompt) }
        )

        StudioSectionCard(
            icon = Icons.Rounded.Videocam,
            title = "AI VIDEO PROMPT (9:16 VERTICAL)",
            content = blueprint.videoPrompt,
            accent = ArcCyan,
            onCopy = { onCopy("video prompt", blueprint.videoPrompt) }
        )

        if (blueprint.scenes.isNotEmpty()) {
            Surface(
                color = PanelNavy,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, HudOutline, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "9:16 STORYBOARD SCENES",
                        style = MaterialTheme.typography.labelMedium,
                        color = ArcCyan
                    )
                    blueprint.scenes.forEachIndexed { idx, scene ->
                        Row(verticalAlignment = Alignment.Top) {
                            Surface(
                                color = DeepBlueContainer,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ArcCyanBright,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = scene,
                                style = MaterialTheme.typography.bodyMedium,
                                color = IceWhite
                            )
                        }
                    }
                }
            }
        }

        // Caption & Hashtags
        Surface(
            color = PanelNavy,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, HudOutline, RoundedCornerShape(16.dp))
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Tag, contentDescription = null, tint = ArcCyan, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "CAPTION & HASHTAGS",
                        style = MaterialTheme.typography.labelMedium,
                        color = ArcCyan,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            val combined = "${blueprint.caption}\n\n${blueprint.hashtags.joinToString(" ")}"
                            onCopy("caption & hashtags", combined)
                        }
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy caption and hashtags", tint = SlateCyan, modifier = Modifier.size(18.dp))
                    }
                }
                Text(
                    text = blueprint.caption,
                    style = MaterialTheme.typography.bodyMedium,
                    color = IceWhite
                )
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    blueprint.hashtags.forEach { tag ->
                        Surface(
                            color = DeepBlueContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (tag.startsWith("#")) tag else "#$tag",
                                style = MaterialTheme.typography.labelSmall,
                                color = ArcCyanBright,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioSectionCard(
    icon: ImageVector,
    title: String,
    content: String,
    accent: Color,
    onCopy: () -> Unit,
    extraAction: @Composable () -> Unit = {}
) {
    Surface(
        color = PanelNavy,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, HudOutline, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    modifier = Modifier.weight(1f)
                )
                extraAction()
                IconButton(onClick = onCopy) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy $title", tint = SlateCyan, modifier = Modifier.size(18.dp))
                }
            }
            Text(
                text = content,
                style = MaterialTheme.typography.bodyMedium,
                color = IceWhite,
                modifier = Modifier.padding(end = 8.dp)
            )
        }
    }
}

@Composable
private fun SavedReelCard(
    reel: ReelProject,
    onSpeak: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Surface(
        color = PanelNavy,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, HudOutline, RoundedCornerShape(16.dp))
            .clickable { expanded = !expanded }
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = reel.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = IceWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${reel.language.uppercase()} • ${reel.style} • ${reel.durationSeconds}s • ${reel.aspectRatio}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ArcCyan
                    )
                }
                IconButton(onClick = onSpeak) {
                    Icon(Icons.Rounded.VolumeUp, contentDescription = "Listen to script", tint = ArcCyan, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onCopy) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy blueprint", tint = SlateCyan, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete reel", tint = MutedSlate, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = reel.hook,
                style = MaterialTheme.typography.bodyMedium,
                color = StarkAmber,
                maxLines = if (expanded) 10 else 2,
                overflow = TextOverflow.Ellipsis
            )
            if (expanded) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = reel.script, style = MaterialTheme.typography.bodyMedium, color = IceWhite)
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = "Video Prompt: ${reel.videoPrompt}", style = MaterialTheme.typography.bodyMedium, color = SlateCyan)
                Spacer(modifier = Modifier.height(6.dp))
                Text(text = reel.hashtags.joinToString(" "), style = MaterialTheme.typography.labelSmall, color = ArcCyanBright)
            }
        }
    }
}

@Composable
private fun studioChipColors(selected: Boolean) = FilterChipDefaults.filterChipColors(
    selectedContainerColor = DeepBlueContainer,
    selectedLabelColor = ArcCyan,
    containerColor = DeepNavy,
    labelColor = SlateCyan
)
