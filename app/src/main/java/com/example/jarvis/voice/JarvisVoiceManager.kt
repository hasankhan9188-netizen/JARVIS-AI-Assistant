package com.example.jarvis.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import com.example.jarvis.data.VoiceLanguageMode
import com.example.jarvis.data.VoiceSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID

private const val TAG = "JarvisVoice"

data class VoiceOption(
    val name: String,
    val displayName: String,
    val localeTag: String,
    val isNetwork: Boolean
)

class JarvisVoiceManager(context: Context) {

    private val appContext = context.applicationContext
    private val mainScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var currentSettings = VoiceSettings()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _voiceError = MutableStateFlow<String?>(null)
    val voiceError: StateFlow<String?> = _voiceError.asStateFlow()

    private val _availableHindiVoices = MutableStateFlow<List<VoiceOption>>(emptyList())
    val availableHindiVoices: StateFlow<List<VoiceOption>> = _availableHindiVoices.asStateFlow()

    private val _activeVoiceLabel = MutableStateFlow("Default Hindi Male")
    val activeVoiceLabel: StateFlow<String> = _activeVoiceLabel.asStateFlow()

    private var onFinalTranscript: ((String) -> Unit)? = null
    private var onSpeechComplete: (() -> Unit)? = null

    init {
        initTextToSpeech()
    }

    fun updateSettings(settings: VoiceSettings) {
        currentSettings = settings
        if (ttsReady) {
            tts?.setSpeechRate(settings.speechRate)
            tts?.setPitch(settings.speechPitch)
        }
        if (settings.isMuted) {
            stopSpeaking()
        }
    }

    private fun initTextToSpeech() {
        try {
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    ttsReady = true
                    tts?.setSpeechRate(currentSettings.speechRate)
                    tts?.setPitch(currentSettings.speechPitch)
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            mainScope.launch {
                                _isSpeaking.value = true
                                _audioLevel.value = 0.6f
                            }
                        }

                        override fun onDone(utteranceId: String?) {
                            mainScope.launch {
                                _isSpeaking.value = false
                                _audioLevel.value = 0f
                                onSpeechComplete?.invoke()
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            mainScope.launch {
                                _isSpeaking.value = false
                                _audioLevel.value = 0f
                            }
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            mainScope.launch {
                                _isSpeaking.value = false
                                _audioLevel.value = 0f
                            }
                        }
                    })
                    discoverVoices()
                } else {
                    Log.w(TAG, "TextToSpeech init failed with status=$status")
                    _voiceError.value = "Text-to-Speech engine unavailable on this device."
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize TextToSpeech", e)
        }
    }

    private fun discoverVoices() {
        val engine = tts ?: return
        val voices = try {
            engine.voices.orEmpty()
        } catch (_: Exception) {
            emptySet()
        }
        val hindiVoices = voices
            .filter { v ->
                v.locale.language.equals("hi", ignoreCase = true) ||
                    v.name.contains("hin", ignoreCase = true) ||
                    v.name.contains("hi-in", ignoreCase = true)
            }
            .sortedByDescending { scoreMaleHindiVoice(it) }

        val options = hindiVoices.map { voice ->
            val genderHint = when {
                isLikelyMaleVoice(voice) -> "Male"
                isLikelyFemaleVoice(voice) -> "Female"
                else -> "Natural"
            }
            VoiceOption(
                name = voice.name,
                displayName = "Hindi • $genderHint${if (voice.isNetworkConnectionRequired) " HD" else ""}",
                localeTag = voice.locale.toLanguageTag(),
                isNetwork = voice.isNetworkConnectionRequired
            )
        }
        _availableHindiVoices.value = options

        val bestHindi = hindiVoices.firstOrNull()
        if (bestHindi != null) {
            val gender = if (isLikelyMaleVoice(bestHindi)) "Male Hindi" else "Hindi (Pitch-tuned)"
            _activeVoiceLabel.value = "$gender • ${bestHindi.name.takeLast(10)}"
        } else {
            _activeVoiceLabel.value = "System Voice (Install Hindi TTS for best quality)"
        }
    }

    private fun isLikelyMaleVoice(voice: Voice): Boolean {
        val n = voice.name.lowercase(Locale.ROOT)
        return (n.contains("male") && !n.contains("female")) ||
            n.contains("hi-in-x-hid") ||
            n.contains("hi-in-x-hie") ||
            n.contains("hin-ind-x-hid") ||
            n.contains("hin-ind-x-hie") ||
            n.contains("madhur") ||
            n.contains("prabhat") ||
            n.contains("arjun")
    }

    private fun isLikelyFemaleVoice(voice: Voice): Boolean {
        val n = voice.name.lowercase(Locale.ROOT)
        return n.contains("female") ||
            n.contains("hia") ||
            n.contains("hib") ||
            n.contains("hic") ||
            n.contains("swara")
    }

    private fun scoreMaleHindiVoice(voice: Voice): Int {
        var score = 0
        if (voice.locale.country.equals("IN", ignoreCase = true)) score += 30
        if (isLikelyMaleVoice(voice)) score += 100
        if (isLikelyFemaleVoice(voice)) score -= 40
        if (voice.quality >= Voice.QUALITY_HIGH) score += 25
        if (!voice.isNetworkConnectionRequired) score += 10
        return score
    }

    fun startListening(
        languageMode: VoiceLanguageMode,
        onResult: (String) -> Unit
    ) {
        mainScope.launch {
            _voiceError.value = null
            stopSpeaking()

            if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
                _voiceError.value = "Speech recognition service is not available on this device."
                return@launch
            }

            onFinalTranscript = onResult
            try {
                speechRecognizer?.destroy()
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
                    setRecognitionListener(object : RecognitionListener {
                        override fun onReadyForSpeech(params: Bundle?) {
                            _isListening.value = true
                            _partialTranscript.value = ""
                        }

                        override fun onBeginningOfSpeech() {
                            _isListening.value = true
                        }

                        override fun onRmsChanged(rmsdB: Float) {
                            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                            _audioLevel.value = normalized
                        }

                        override fun onBufferReceived(buffer: ByteArray?) = Unit

                        override fun onEndOfSpeech() {
                            _isListening.value = false
                            _audioLevel.value = 0f
                        }

                        override fun onError(error: Int) {
                            _isListening.value = false
                            _audioLevel.value = 0f
                            val msg = when (error) {
                                SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
                                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                                SpeechRecognizer.ERROR_NETWORK,
                                SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network error during speech recognition."
                                SpeechRecognizer.ERROR_NO_MATCH -> "Aawaz samajh nahi aayi. Dubara boliye."
                                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Koi aawaz nahi sunai di."
                                else -> "Voice listener stopped."
                            }
                            if (error != SpeechRecognizer.ERROR_CLIENT) {
                                _voiceError.value = msg
                            }
                        }

                        override fun onResults(results: Bundle?) {
                            _isListening.value = false
                            _audioLevel.value = 0f
                            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            val best = matches?.firstOrNull()?.trim().orEmpty()
                            _partialTranscript.value = ""
                            if (best.isNotEmpty()) {
                                onFinalTranscript?.invoke(best)
                            }
                        }

                        override fun onPartialResults(partialResults: Bundle?) {
                            val partial = partialResults
                                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                                ?.firstOrNull()
                                .orEmpty()
                            if (partial.isNotBlank()) {
                                _partialTranscript.value = partial
                            }
                        }

                        override fun onEvent(eventType: Int, params: Bundle?) = Unit
                    })
                }

                val localeTag = when (languageMode) {
                    VoiceLanguageMode.HINDI, VoiceLanguageMode.AUTO -> "hi-IN"
                    VoiceLanguageMode.ENGLISH -> "en-IN"
                }

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                    )
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, localeTag)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                }

                speechRecognizer?.startListening(intent)
                _isListening.value = true
            } catch (e: Exception) {
                Log.e(TAG, "SpeechRecognizer start failed", e)
                _isListening.value = false
                _voiceError.value = "Unable to start microphone: ${e.localizedMessage ?: "error"}"
            }
        }
    }

    fun stopListening() {
        mainScope.launch {
            try {
                speechRecognizer?.stopListening()
                speechRecognizer?.cancel()
            } catch (_: Exception) {
            }
            _isListening.value = false
            _audioLevel.value = 0f
        }
    }

    fun speak(
        text: String,
        forcePlay: Boolean = false,
        onComplete: (() -> Unit)? = null
    ) {
        if (!forcePlay && (currentSettings.isMuted || currentSettings.speechVolume <= 0.01f)) {
            onComplete?.invoke()
            return
        }
        if (!ttsReady) {
            onComplete?.invoke()
            return
        }
        val clean = sanitizeForSpeech(text)
        if (clean.isBlank()) {
            onComplete?.invoke()
            return
        }
        onSpeechComplete = onComplete

        mainScope.launch {
            try {
                val engine = tts ?: return@launch
                val useHindi = currentSettings.languageMode == VoiceLanguageMode.HINDI ||
                    clean.any { it in '\u0900'..'\u097F' } ||
                    (currentSettings.languageMode == VoiceLanguageMode.AUTO && looksLikeHinglish(clean))

                val voices = engine.voices.orEmpty()
                val preferred = currentSettings.preferredVoiceName
                    .takeIf { it.isNotBlank() }
                    ?.let { name -> voices.firstOrNull { it.name == name } }

                if (useHindi) {
                    val chosen = preferred ?: voices
                        .filter {
                            it.locale.language.equals("hi", ignoreCase = true) ||
                                it.name.contains("hi-in", ignoreCase = true)
                        }
                        .maxByOrNull { scoreMaleHindiVoice(it) }
                    if (chosen != null) {
                        engine.voice = chosen
                    } else {
                        engine.language = Locale.Builder().setLanguage("hi").setRegion("IN").build()
                    }
                } else {
                    val chosen = voices
                        .filter { it.locale.language.equals("en", ignoreCase = true) }
                        .maxByOrNull { v ->
                            var s = 0
                            if (v.locale.country.equals("GB", true) || v.locale.country.equals("IN", true)) s += 30
                            if (isLikelyMaleVoice(v)) s += 100
                            if (v.quality >= Voice.QUALITY_HIGH) s += 20
                            s
                        }
                    if (chosen != null) {
                        engine.voice = chosen
                    } else {
                        engine.language = Locale.Builder().setLanguage("en").setRegion("IN").build()
                    }
                }

                engine.setSpeechRate(currentSettings.speechRate)
                engine.setPitch(currentSettings.speechPitch)
                val params = Bundle().apply {
                    putFloat(
                        TextToSpeech.Engine.KEY_PARAM_VOLUME,
                        currentSettings.speechVolume.coerceIn(0f, 1f)
                    )
                }
                engine.speak(clean, TextToSpeech.QUEUE_FLUSH, params, UUID.randomUUID().toString())
            } catch (e: Exception) {
                Log.e(TAG, "TTS speak failed", e)
                _isSpeaking.value = false
            }
        }
    }

    fun stopSpeaking() {
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
        _isSpeaking.value = false
        _audioLevel.value = 0f
    }

    fun clearError() {
        _voiceError.value = null
    }

    fun release() {
        try {
            speechRecognizer?.destroy()
            speechRecognizer = null
        } catch (_: Exception) {
        }
        try {
            tts?.stop()
            tts?.shutdown()
            tts = null
        } catch (_: Exception) {
        }
    }

    private fun sanitizeForSpeech(input: String): String =
        input
            .replace(Regex("```[\\s\\S]*?```"), " ")
            .replace(Regex("[*_`#~]+"), "")
            .replace(Regex("https?://\\S+"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(1500)

    private fun looksLikeHinglish(text: String): Boolean {
        val lower = text.lowercase(Locale.ROOT)
        val markers = listOf(" ji ", " sir", "namaste", "bilkul", "aap", "kya ", "hai ", "kar ", "mein ", "nahi ")
        return markers.count { lower.contains(it) } >= 2
    }
}
