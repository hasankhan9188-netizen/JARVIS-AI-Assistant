package com.example.jarvis.ai

import android.util.Log
import com.example.jarvis.data.ChatMessage
import com.example.jarvis.data.GeneratedReelBlueprint
import com.example.jarvis.data.JarvisActionCommand
import com.example.jarvis.data.ReelLanguage
import com.example.jarvis.data.ReelStyle
import com.example.jarvis.data.VoiceLanguageMode
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.UnknownHostException

private const val TAG = "JarvisAiRepo"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

private const val ACTION_START = "<<JARVIS_ACTION>>"
private const val ACTION_END = "<<END_ACTION>>"

data class AssistantReplyResult(
    val cleanText: String,
    val detectedLanguage: String,
    val action: JarvisActionCommand?,
    val sources: List<String>,
    val modelUsed: String = PRIMARY_MODEL
)

data class AiHealthCheckResult(
    val ok: Boolean,
    val latencyMs: Long,
    val message: String,
    val modelUsed: String
)

class JarvisAiRepository {

    private val jarvisSystemPrompt = content {
        text(
            """
            You are J.A.R.V.I.S. (Just A Rather Very Intelligent System), a loyal, calm, witty, professional personal AI assistant inspired by Iron Man's JARVIS.
            - You speak and understand natural Hindi (Devanagari script or conversational Hinglish) and English fluently.
            - Default persona: polished, respectful male assistant speaking natural Hindi ("जी सर", "बिल्कुल सर" when natural — never robotic). If the user explicitly asks in English or English mode is chosen, reply in crisp British-smart JARVIS English.
            - Always answer normal greetings like "Hello", "Hi", "Hey", "Namaste", "नमस्ते", "Kaise ho" warmly and intelligently right away.
            - Keep voice-friendly replies concise (2-5 crisp sentences unless the user asks for detailed research, scripts, or emails). Avoid markdown tables or heavy asterisks because responses are spoken aloud by TTS.
            - Remember context from previous turns seamlessly.
            - REAL DEVICE ACTION EXECUTION: Only when the user explicitly requests a phone/device action, append EXACTLY ONE action block at the very end of your response using this exact format (nothing after <<END_ACTION>>):
              <<JARVIS_ACTION>>{"type":"...","title":"...","notes":"...","priority":"HIGH|MEDIUM|LOW","dueTimeText":"...","minutesFromNow":null,"alarmHour":null,"alarmMinute":null,"urlOrSite":"...","appName":"...","phoneNumber":"...","recipient":"...","subject":"...","body":"..."}<<END_ACTION>>
              Supported types:
              1. "CREATE_TASK" -> populate title, notes, priority, dueTimeText.
              2. "CREATE_REMINDER" -> populate title, notes, priority, dueTimeText, minutesFromNow (integer minutes from now if mentioned).
              3. "SET_ALARM" -> populate title (label), alarmHour (0-23), alarmMinute (0-59), or minutesFromNow for a timer.
              4. "OPEN_APP" -> populate appName (e.g., "chrome", "youtube", "maps", "camera", "settings", "wifi", "bluetooth", "clock", "calculator", "gmail", "instagram", "whatsapp", "phone", "gallery", "files", "play store", "telegram", "spotify").
              5. "OPEN_SITE" -> populate urlOrSite (e.g., "youtube", "google", "instagram", "gmail", "maps", "github", "wikipedia", "news", or full https:// URL).
              6. "CALL_CONTACT" -> populate phoneNumber (digits only if given) and recipient (contact name/label). JARVIS ALWAYS asks the user for confirmation before dialing.
              7. "READ_NOTIFICATIONS" -> no extra fields needed.
              8. "COMPOSE_EMAIL" -> populate recipient (optional), subject, body.
              9. "COMPOSE_MESSAGE" -> populate recipient (optional), body.
              10. "OPEN_INSTAGRAM_STUDIO" -> populate title/topic.
              Do NOT output an action block for normal greetings, Q&A, explanations, or general chat. Never falsely claim you changed a system setting or completed a call unless the app actually executed it.
            """.trimIndent()
        )
    }

    private fun buildChatModel(
        modelName: String,
        level: ThinkingLevel,
        useSearch: Boolean
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
            temperature = 0.7f
            maxOutputTokens = 2048
        },
        tools = if (useSearch) listOf(Tool.googleSearch()) else null,
        systemInstruction = jarvisSystemPrompt
    )

    private val primaryChatSearch by lazy {
        buildChatModel(PRIMARY_MODEL, ThinkingLevel.LOW, useSearch = true)
    }
    private val fallbackChatSearch by lazy {
        buildChatModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, useSearch = true)
    }
    private val primaryChatPlain by lazy {
        buildChatModel(PRIMARY_MODEL, ThinkingLevel.LOW, useSearch = false)
    }
    private val fallbackChatPlain by lazy {
        buildChatModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, useSearch = false)
    }

    private val reelSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Catchy short Reel title (max 80 chars)"),
            "hook" to Schema.string(description = "Scroll-stopping first 3 second opening line"),
            "script" to Schema.string(description = "Complete spoken script with pauses and emotion cues"),
            "voiceoverPrompt" to Schema.string(description = "Natural male Hindi/English storytelling voiceover direction (tone, pacing, energy, BGM cue)"),
            "videoPrompt" to Schema.string(description = "Detailed 9:16 vertical AI video generation prompt (camera movement, lighting, composition, aspect ratio 9:16)"),
            "caption" to Schema.string(description = "Engaging Instagram caption with call-to-action"),
            "hashtags" to Schema.array(
                items = Schema.string(),
                description = "10 to 15 targeted Instagram hashtags including # prefixed tags"
            ),
            "scenes" to Schema.array(
                items = Schema.string(),
                description = "4 to 6 timestamped vertical 9:16 storyboard beats e.g. '0-3s: Close-up shot...'"
            )
        )
    )

    private fun buildReelModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = reelSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content {
                text(
                    "You are JARVIS Instagram AI Studio — an elite Indian short-form video director, Hindi storytelling scriptwriter, and viral 9:16 Reel strategist. Return rich, ready-to-shoot vertical 9:16 production blueprints matching the requested language, style, and duration."
                )
            }
        )

    private val primaryReelModel by lazy {
        buildReelModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }
    private val fallbackReelModel by lazy {
        buildReelModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private fun isAppCheckFailure(e: Exception): Boolean {
        val msg = e.message.orEmpty().lowercase()
        return "app check" in msg || "appcheck" in msg || "attestation" in msg ||
            (e is ServerException && Regex("\\b403\\b").containsMatchIn(msg))
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if (isAppCheckFailure(e) || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel, String) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary, PRIMARY_MODEL) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback, FALLBACK_MODEL) }
    }

    suspend fun streamAssistantReply(
        historyMessages: List<ChatMessage>,
        userInput: String,
        languageMode: VoiceLanguageMode,
        webSearchEnabled: Boolean,
        onPartialText: (String) -> Unit
    ): AssistantReplyResult {
        val sanitizedHistory = sanitizeChatHistory(historyMessages, maxMessages = 14)

        val languageDirective = when (languageMode) {
            VoiceLanguageMode.HINDI -> "\n[Reply language: Natural Hindi in Devanagari script by default, polite male JARVIS tone. Still understand English words naturally.]"
            VoiceLanguageMode.ENGLISH -> "\n[Reply language: Crisp natural English, polite male JARVIS tone.]"
            VoiceLanguageMode.AUTO -> "\n[Reply language: Respond in Hindi if the user writes Hindi/Hinglish or greeting; respond in English if the user asks purely in English.]"
        }
        val promptWithHint = userInput.trim() + languageDirective

        val wantLiveSearch = webSearchEnabled && shouldUseWebSearch(userInput)

        val rawTriple = if (wantLiveSearch) {
            try {
                executeChatStream(
                    primary = primaryChatSearch,
                    fallback = fallbackChatSearch,
                    history = sanitizedHistory,
                    prompt = promptWithHint,
                    onPartialText = onPartialText
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isAppCheckFailure(e)) {
                    throw e
                }
                // Grounding tool can fail on certain queries/regions; retry transparently on plain model
                Log.w(TAG, "Search-grounded chat failed; retrying without search tool", e)
                executeChatStream(
                    primary = primaryChatPlain,
                    fallback = fallbackChatPlain,
                    history = sanitizedHistory,
                    prompt = promptWithHint,
                    onPartialText = onPartialText
                )
            }
        } else {
            executeChatStream(
                primary = primaryChatPlain,
                fallback = fallbackChatPlain,
                history = sanitizedHistory,
                prompt = promptWithHint,
                onPartialText = onPartialText
            )
        }

        val (rawText, sources, modelUsed) = rawTriple
        if (rawText.isBlank()) {
            throw IllegalStateException("Gemini returned an empty response. Please try again.")
        }

        val (cleanText, parsedAction) = extractActionBlock(rawText)
        val finalClean = cleanText.trim()
        return AssistantReplyResult(
            cleanText = finalClean,
            detectedLanguage = detectLanguage(finalClean),
            action = parsedAction,
            sources = sources,
            modelUsed = modelUsed
        )
    }

    private suspend fun executeChatStream(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        history: List<Content>,
        prompt: String,
        onPartialText: (String) -> Unit
    ): Triple<String, List<String>, String> = runWithFallback(primary, fallback) { model, modelName ->
        val buffer = StringBuilder()
        val sourcesSet = linkedSetOf<String>()

        val flow = if (history.isEmpty()) {
            model.generateContentStream(prompt)
        } else {
            val chat = model.startChat(history = history)
            chat.sendMessageStream(prompt)
        }

        flow.collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                buffer.append(delta)
                val visibleSoFar = stripActionBlockPartial(buffer.toString())
                if (visibleSoFar.isNotBlank()) {
                    onPartialText(visibleSoFar)
                }
            }
            try {
                val chunks = chunk.candidates
                    .firstOrNull()
                    ?.groundingMetadata
                    ?.groundingChunks
                    .orEmpty()
                for (gChunk in chunks) {
                    val web = gChunk.web
                    if (web != null) {
                        val title = web.title?.trim().orEmpty()
                        val uri = web.uri?.trim().orEmpty()
                        val label = when {
                            title.isNotEmpty() && uri.isNotEmpty() -> "$title|$uri"
                            uri.isNotEmpty() -> uri
                            title.isNotEmpty() -> title
                            else -> ""
                        }
                        if (label.isNotEmpty() && sourcesSet.size < 6) {
                            sourcesSet.add(label)
                        }
                    }
                }
            } catch (_: Exception) {
                // Grounding metadata optional across models
            }
        }
        Triple(buffer.toString(), sourcesSet.toList(), modelName)
    }

    suspend fun testConnection(): AiHealthCheckResult {
        val startMs = System.currentTimeMillis()
        return try {
            val (reply, modelUsed) = runWithFallback(primaryChatPlain, fallbackChatPlain) { model, name ->
                val buf = StringBuilder()
                model.generateContentStream("Reply in one short line in Hindi: Hello Jarvis online check.")
                    .collect { chunk -> buf.append(chunk.text.orEmpty()) }
                buf.toString().trim() to name
            }
            val elapsed = System.currentTimeMillis() - startMs
            if (reply.isBlank()) {
                AiHealthCheckResult(false, elapsed, "Gemini returned an empty response.", modelUsed)
            } else {
                AiHealthCheckResult(true, elapsed, reply, modelUsed)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val elapsed = System.currentTimeMillis() - startMs
            Log.e(TAG, "Gemini health check failed", e)
            AiHealthCheckResult(false, elapsed, formatUserFriendlyError(e), PRIMARY_MODEL)
        }
    }

    suspend fun generateReelBlueprint(
        topic: String,
        language: ReelLanguage,
        style: ReelStyle,
        durationSeconds: Int
    ): GeneratedReelBlueprint {
        val prompt = """
            Create a viral Instagram 9:16 vertical Reel production blueprint.
            Topic: $topic
            Script Language: ${language.label} (code: ${language.code})
            Style: ${style.label}
            Target Duration: $durationSeconds seconds
            Aspect Ratio: 9:16 vertical

            Make sure:
            - "hook" grabs attention in the first 3 seconds.
            - "script" is completely natural and ready to record aloud in ${language.label}.
            - "voiceoverPrompt" gives exact pacing, warm/engaging male storytelling tone, pauses, and background music mood.
            - "videoPrompt" is a detailed vertical 9:16 visual prompt suitable for modern AI video tools (include framing, lighting, camera motion, vertical 9:16 composition).
            - "scenes" lists 4 to 6 timestamped visual beats covering 0s to ${durationSeconds}s.
            - "hashtags" includes 10 to 15 high-reach Instagram hashtags.
        """.trimIndent()

        val jsonString = runWithFallback(primaryReelModel, fallbackReelModel) { model, _ ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Studio model returned an empty blueprint.")
        }

        val json = JSONObject(jsonString)
        val hashtags = json.optJSONArray("hashtags")?.toStringList().orEmpty()
        val scenes = json.optJSONArray("scenes")?.toStringList().orEmpty()

        return GeneratedReelBlueprint(
            title = json.optString("title", topic.take(60)),
            topic = topic,
            language = language,
            style = style,
            durationSeconds = durationSeconds,
            hook = json.optString("hook", ""),
            script = json.optString("script", ""),
            voiceoverPrompt = json.optString("voiceoverPrompt", ""),
            videoPrompt = json.optString("videoPrompt", ""),
            caption = json.optString("caption", ""),
            hashtags = hashtags,
            scenes = scenes
        )
    }

    suspend fun draftContent(
        kind: String,
        recipient: String,
        contextDetails: String,
        languageMode: VoiceLanguageMode
    ): String {
        val langHint = when (languageMode) {
            VoiceLanguageMode.HINDI -> "Write in polite natural Hindi."
            VoiceLanguageMode.ENGLISH -> "Write in crisp professional English."
            VoiceLanguageMode.AUTO -> "Match the language of the instructions (Hindi or English)."
        }
        val prompt = """
            Draft a ready-to-send $kind.
            Recipient: ${recipient.ifBlank { "General recipient" }}
            Instructions: $contextDetails
            $langHint
            Output ONLY the ready-to-send draft (include a Subject: line if it is an EMAIL). Do not add preamble.
        """.trimIndent()

        return runWithFallback(primaryChatPlain, fallbackChatPlain) { model, _ ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString().trim()
        }
    }

    private fun JSONArray.toStringList(): List<String> =
        (0 until length()).mapNotNull { idx -> optString(idx)?.takeIf { it.isNotBlank() } }

    private fun stripActionBlockPartial(text: String): String {
        val idx = text.indexOf(ACTION_START)
        return if (idx >= 0) text.substring(0, idx).trimEnd() else text
    }

    private fun extractActionBlock(rawText: String): Pair<String, JarvisActionCommand?> {
        val start = rawText.indexOf(ACTION_START)
        if (start < 0) return rawText to null
        val end = rawText.indexOf(ACTION_END, startIndex = start + ACTION_START.length)
        val clean = rawText.substring(0, start).trim()
        if (end < 0) return clean to null

        val jsonPart = rawText.substring(start + ACTION_START.length, end).trim()
        val command = try {
            val obj = JSONObject(jsonPart)
            val type = obj.optString("type", "").trim().uppercase()
            if (type.isBlank()) {
                null
            } else {
                val minutes = if (obj.has("minutesFromNow") && !obj.isNull("minutesFromNow")) {
                    obj.optInt("minutesFromNow").takeIf { it > 0 }
                } else null
                val hour = if (obj.has("alarmHour") && !obj.isNull("alarmHour")) {
                    obj.optInt("alarmHour").takeIf { it in 0..23 }
                } else null
                val minute = if (obj.has("alarmMinute") && !obj.isNull("alarmMinute")) {
                    obj.optInt("alarmMinute").takeIf { it in 0..59 }
                } else null

                JarvisActionCommand(
                    type = type,
                    title = obj.optString("title", ""),
                    notes = obj.optString("notes", ""),
                    priority = obj.optString("priority", "MEDIUM"),
                    dueTimeText = obj.optString("dueTimeText", ""),
                    minutesFromNow = minutes,
                    alarmHour = hour,
                    alarmMinute = minute,
                    urlOrSite = obj.optString("urlOrSite", ""),
                    appName = obj.optString("appName", ""),
                    phoneNumber = obj.optString("phoneNumber", ""),
                    recipient = obj.optString("recipient", ""),
                    subject = obj.optString("subject", ""),
                    body = obj.optString("body", "")
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to parse action JSON block", e)
            null
        }
        return clean to command
    }

    fun detectLanguage(text: String): String {
        val hasDevanagari = text.any { ch -> ch in '\u0900'..'\u097F' }
        val hasLatin = text.any { ch -> ch in 'A'..'Z' || ch in 'a'..'z' }
        return when {
            hasDevanagari && hasLatin -> "mixed"
            hasDevanagari -> "hi"
            else -> "en"
        }
    }

    companion object {
        /**
         * Ensures Gemini startChat history strictly alternates user -> model -> user -> model
         * and ends on a model turn so failed previous requests can never poison later turns
         * with HTTP 400 role-ordering errors.
         */
        fun sanitizeChatHistory(
            messages: List<ChatMessage>,
            maxMessages: Int = 14
        ): List<Content> {
            val cleaned = mutableListOf<Pair<String, String>>()
            for (msg in messages.filter { it.text.isNotBlank() }.takeLast(maxMessages)) {
                val role = if (msg.role == "model") "model" else "user"
                val text = msg.text.trim().take(2000)
                if (cleaned.isEmpty() && role == "model") {
                    continue
                }
                if (cleaned.isNotEmpty() && cleaned.last().first == role) {
                    val prev = cleaned.removeAt(cleaned.lastIndex)
                    cleaned.add(role to "${prev.second}\n$text".take(2500))
                } else {
                    cleaned.add(role to text)
                }
            }
            // Must end with a model turn before calling sendMessageStream(newUserPrompt)
            while (cleaned.isNotEmpty() && cleaned.last().first == "user") {
                cleaned.removeAt(cleaned.lastIndex)
            }
            return cleaned.map { (role, text) ->
                content(role = role) { text(text) }
            }
        }

        /**
         * Avoid attaching live Google Search grounding to simple greetings or device commands
         * so "Hello", "Hi", and conversational chat stay fast and reliable.
         */
        fun shouldUseWebSearch(input: String): Boolean {
            val lower = input.trim().lowercase()
            if (lower.length < 10) return false
            val searchKeywords = listOf(
                "weather", "news", "latest", "today", "price", "stock", "score", "match",
                "who is", "when is", "search", "google", "current", "rate", "gold", "bitcoin",
                "cricket", "ipl", "live", "release date", "update", "temperature", "time in",
                "2025", "2026", "2027", "मौसम", "ताज़ा", "खबर", "आज", "भाव", "रेट", "स्कोर",
                "मैच", "सर्च", "कौन है", "ताजा", "न्यूज़", "न्यूज"
            )
            return searchKeywords.any { lower.contains(it) }
        }

        fun formatUserFriendlyError(error: Throwable): String {
            val raw = error.message.orEmpty()
            val lower = raw.lowercase()
            return when {
                error is TimeoutCancellationException || error is RequestTimeoutException ->
                    "Gemini response timed out. Internet connection check karein aur dubara try karein."

                error is UnknownHostException || (error is IOException && "resolve" in lower) ->
                    "Internet connection nahi mil raha. Network check karein aur dubara try karein."

                error is QuotaExceededException || "429" in lower || "quota" in lower || "rate limit" in lower ->
                    "Gemini quota temporarily full hai. Kuch seconds baad dubara try karein."

                "app check" in lower || "attestation" in lower || "403" in lower ->
                    "Firebase App Check verification failed (HTTP 403). Make sure the app is built/launched through AI Studio or valid App Check key."

                error is ResponseStoppedException ->
                    "Response was cut short by safety or token limit. Please rephrase your question."

                "400" in lower || "invalid argument" in lower ->
                    "Gemini request error (HTTP 400): ${raw.take(140)}"

                "503" in lower || "unavailable" in lower || "overloaded" in lower ->
                    "Gemini server abhi busy hai (503). Thodi der baad dubara try karein."

                raw.isNotBlank() ->
                    "AI Error: ${raw.take(160)}"

                else ->
                    "Gemini AI se connect nahi ho paya. Please check internet and try again."
            }
        }
    }
}
