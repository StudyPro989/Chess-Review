package com.example.chess.coach

import android.content.Context
import android.media.AudioAttributes
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID

data class TtsVoiceOption(
    val name: String,
    val label: String,
    val localeTag: String
)

class CoachTtsManager(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var tts: TextToSpeech? = null
    private var isInitialized = false
    private var speechRate = 1.0f
    private var selectedVoiceName = ""
    private var lastVisualText = ""
    private var lastSpokenText = ""
    private var lastSpokenCharIndex = 0
    private var activeBatchPrefix = ""
    private var finalUtteranceId = ""
    private var segmentGlobalOffsets: Map<String, Int> = emptyMap()
    private var lipSyncJob: Job? = null
    private var onCompletedCallback: (() -> Unit)? = null

    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _isPaused = MutableStateFlow(false)
    val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

    private val _mouthOpenness = MutableStateFlow(0f)
    val mouthOpenness: StateFlow<Float> = _mouthOpenness.asStateFlow()

    private val _availableVoices = MutableStateFlow<List<TtsVoiceOption>>(emptyList())
    val availableVoices: StateFlow<List<TtsVoiceOption>> = _availableVoices.asStateFlow()

    init {
        tts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isInitialized = true
                tts?.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                tts?.language = Locale.US
                // Slightly warm, calm grandmaster vocal tone
                tts?.setPitch(0.94f)
                tts?.setSpeechRate((speechRate * 0.96f).coerceIn(0.6f, 1.8f))
                loadAvailableVoices()
                if (selectedVoiceName.isNotBlank()) {
                    applyVoice(selectedVoiceName)
                } else {
                    applyBestDefaultVoice()
                }
                attachProgressListener()
                _isReady.value = true
            }
        }
    }

    private fun scoreVoiceQuality(voice: Voice): Int {
        var score = 0
        if (voice.locale.language.equals("en", ignoreCase = true)) score += 100
        if (voice.locale.country.equals("US", ignoreCase = true) ||
            voice.locale.country.equals("GB", ignoreCase = true)
        ) {
            score += 20
        }
        if (!voice.isNetworkConnectionRequired) score += 45
        when {
            voice.quality >= Voice.QUALITY_VERY_HIGH -> score += 40
            voice.quality >= Voice.QUALITY_HIGH -> score += 28
            voice.quality >= Voice.QUALITY_NORMAL -> score += 12
        }
        if (voice.latency <= Voice.LATENCY_NORMAL) score += 10
        val lower = voice.name.lowercase()
        // Prefer natural / studio / male Google TTS voice profiles when available
        val preferredHints = listOf("iom", "iol", "tpd", "tpf", "rjs", "male", "studio", "neural", "natural")
        if (preferredHints.any { lower.contains(it) }) score += 25
        return score
    }

    private fun applyBestDefaultVoice() {
        val voices = runCatching { tts?.voices }.getOrNull().orEmpty()
        val best = voices
            .filter { it.locale.language.equals("en", ignoreCase = true) }
            .maxByOrNull { scoreVoiceQuality(it) }
        if (best != null) {
            runCatching { tts?.voice = best }
        }
    }

    private fun loadAvailableVoices() {
        val voices = runCatching { tts?.voices }.getOrNull().orEmpty()
        val englishVoices = voices
            .filter { it.locale.language.equals("en", ignoreCase = true) && !it.isNetworkConnectionRequired }
            .ifEmpty { voices.filter { it.locale.language.equals("en", ignoreCase = true) } }
            .sortedByDescending { scoreVoiceQuality(it) }
            .distinctBy { it.name }
            .take(10)
            .mapIndexed { idx, voice ->
                val country = voice.locale.displayCountry.takeIf { it.isNotBlank() } ?: voice.locale.language.uppercase()
                val qualityTag = when {
                    voice.quality >= Voice.QUALITY_VERY_HIGH -> "HD"
                    voice.quality >= Voice.QUALITY_HIGH -> "Natural"
                    else -> "Voice"
                }
                val genderHint = if (voice.name.contains("male", ignoreCase = true) ||
                    listOf("iom", "iol", "tpd", "rjs").any { voice.name.contains(it, ignoreCase = true) }
                ) " Male" else ""
                TtsVoiceOption(
                    name = voice.name,
                    label = "$qualityTag$genderHint ${idx + 1} ($country)",
                    localeTag = voice.locale.toLanguageTag()
                )
            }
        _availableVoices.value = englishVoices
    }

    private fun attachProgressListener() {
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                if (utteranceId != null && utteranceId.startsWith(activeBatchPrefix)) {
                    _isSpeaking.value = true
                    _isPaused.value = false
                    startLipSyncPulse()
                }
            }

            override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                if (utteranceId != null && utteranceId.startsWith(activeBatchPrefix)) {
                    val baseOffset = segmentGlobalOffsets[utteranceId] ?: 0
                    lastSpokenCharIndex = (baseOffset + start).coerceIn(0, lastSpokenText.length)
                    _mouthOpenness.value = 0.88f
                }
            }

            override fun onDone(utteranceId: String?) {
                if (utteranceId == finalUtteranceId) {
                    stopLipSyncPulse()
                    _isSpeaking.value = false
                    _isPaused.value = false
                    lastSpokenCharIndex = 0
                    scope.launch { onCompletedCallback?.invoke() }
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                if (utteranceId != null && utteranceId.startsWith(activeBatchPrefix)) {
                    stopLipSyncPulse()
                    _isSpeaking.value = false
                }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                if (utteranceId != null && utteranceId.startsWith(activeBatchPrefix)) {
                    stopLipSyncPulse()
                    _isSpeaking.value = false
                }
            }
        })
    }

    fun speak(text: String, onCompleted: (() -> Unit)? = null) {
        if (text.isBlank()) return
        lastVisualText = text
        val spoken = CoachExplanationGenerator.toSpokenText(text).ifBlank { text }
        lastSpokenText = spoken
        lastSpokenCharIndex = 0
        onCompletedCallback = onCompleted
        _isPaused.value = false
        speakInternal(spoken)
    }

    fun pause() {
        if (!_isSpeaking.value) return
        _isPaused.value = true
        _isSpeaking.value = false
        stopLipSyncPulse()
        runCatching { tts?.stop() }
    }

    fun resume() {
        if (!_isPaused.value || lastSpokenText.isBlank()) return
        val remaining = if (lastSpokenCharIndex in 1 until lastSpokenText.length) {
            lastSpokenText.substring(lastSpokenCharIndex).trimStart()
        } else {
            lastSpokenText
        }
        _isPaused.value = false
        speakInternal(remaining.ifBlank { lastSpokenText })
    }

    fun stop() {
        _isPaused.value = false
        _isSpeaking.value = false
        lastSpokenCharIndex = 0
        onCompletedCallback = null
        activeBatchPrefix = UUID.randomUUID().toString()
        finalUtteranceId = ""
        stopLipSyncPulse()
        runCatching { tts?.stop() }
    }

    fun replay() {
        if (lastSpokenText.isBlank()) return
        lastSpokenCharIndex = 0
        _isPaused.value = false
        speakInternal(lastSpokenText)
    }

    fun updateSettings(speed: Float, voiceName: String) {
        speechRate = speed.coerceIn(0.6f, 1.8f)
        if (isInitialized) {
            tts?.setSpeechRate((speechRate * 0.96f).coerceIn(0.6f, 1.8f))
            if (voiceName != selectedVoiceName) {
                selectedVoiceName = voiceName
                if (voiceName.isNotBlank()) {
                    applyVoice(voiceName)
                } else {
                    applyBestDefaultVoice()
                }
            }
        } else {
            selectedVoiceName = voiceName
        }
    }

    private fun applyVoice(voiceName: String) {
        val voice: Voice? = runCatching {
            tts?.voices?.firstOrNull { it.name == voiceName }
        }.getOrNull()
        if (voice != null) {
            runCatching { tts?.voice = voice }
        }
    }

    private fun speakInternal(text: String) {
        if (!isInitialized) return
        val batchPrefix = UUID.randomUUID().toString().take(12)
        activeBatchPrefix = batchPrefix

        // Split into crisp sentences so the coach pauses naturally between thoughts
        val sentences = text
            .split(Regex("""(?<=[.!?])\s+"""))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .ifEmpty { listOf(text) }

        val finalId = "${batchPrefix}_seg_${sentences.lastIndex}"
        finalUtteranceId = finalId

        val offsetMap = mutableMapOf<String, Int>()
        var searchFrom = 0
        sentences.forEachIndexed { index, sentence ->
            val foundAt = text.indexOf(sentence, startIndex = searchFrom).takeIf { it >= 0 } ?: searchFrom
            offsetMap["${batchPrefix}_seg_$index"] = foundAt
            searchFrom = (foundAt + sentence.length).coerceAtMost(text.length)
        }
        segmentGlobalOffsets = offsetMap

        tts?.setPitch(0.94f)
        tts?.setSpeechRate((speechRate * 0.96f).coerceIn(0.6f, 1.8f))

        var allOk = true
        sentences.forEachIndexed { index, sentence ->
            val segId = "${batchPrefix}_seg_$index"
            val params = Bundle().apply {
                putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, segId)
            }
            val queueMode = if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            val res = tts?.speak(sentence, queueMode, params, segId)
            if (res != TextToSpeech.SUCCESS) {
                allOk = false
            }
            if (index < sentences.lastIndex) {
                tts?.playSilentUtterance(150L, TextToSpeech.QUEUE_ADD, "${batchPrefix}_pause_$index")
            }
        }

        if (allOk) {
            _isSpeaking.value = true
            startLipSyncPulse()
        }
    }

    private fun startLipSyncPulse() {
        lipSyncJob?.cancel()
        lipSyncJob = scope.launch {
            var phase = 0
            while (isActive && _isSpeaking.value) {
                val target = when (phase % 4) {
                    0 -> 0.82f
                    1 -> 0.32f
                    2 -> 0.94f
                    else -> 0.24f
                }
                _mouthOpenness.value = target
                phase++
                val stepMs = (115f / speechRate).toLong().coerceIn(65L, 180L)
                delay(stepMs)
            }
            _mouthOpenness.value = 0f
        }
    }

    private fun stopLipSyncPulse() {
        lipSyncJob?.cancel()
        lipSyncJob = null
        _mouthOpenness.value = 0f
    }

    fun shutdown() {
        stop()
        runCatching { tts?.shutdown() }
        tts = null
    }
}
