package com.example.chess.coach

import android.content.Context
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
    private var lastText = ""
    private var lastSpokenCharIndex = 0
    private var currentUtteranceId = ""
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
                tts?.language = Locale.US
                tts?.setSpeechRate(speechRate)
                loadAvailableVoices()
                if (selectedVoiceName.isNotBlank()) {
                    applyVoice(selectedVoiceName)
                }
                attachProgressListener()
                _isReady.value = true
            }
        }
    }

    private fun loadAvailableVoices() {
        val voices = runCatching { tts?.voices }.getOrNull().orEmpty()
        val englishVoices = voices
            .filter { it.locale.language.equals("en", ignoreCase = true) && !it.isNetworkConnectionRequired }
            .ifEmpty { voices.filter { it.locale.language.equals("en", ignoreCase = true) } }
            .sortedBy { it.name }
            .distinctBy { it.name }
            .take(12)
            .mapIndexed { idx, voice ->
                val country = voice.locale.displayCountry.takeIf { it.isNotBlank() } ?: voice.locale.language.uppercase()
                val tag = if (voice.name.contains("male", ignoreCase = true)) "Male" else "Voice ${idx + 1}"
                TtsVoiceOption(
                    name = voice.name,
                    label = "$tag ($country)",
                    localeTag = voice.locale.toLanguageTag()
                )
            }
        _availableVoices.value = englishVoices
    }

    private fun attachProgressListener() {
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                if (utteranceId == currentUtteranceId) {
                    _isSpeaking.value = true
                    _isPaused.value = false
                    startLipSyncPulse()
                }
            }

            override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                if (utteranceId == currentUtteranceId) {
                    lastSpokenCharIndex = start.coerceAtLeast(0)
                    _mouthOpenness.value = 0.88f
                }
            }

            override fun onDone(utteranceId: String?) {
                if (utteranceId == currentUtteranceId) {
                    stopLipSyncPulse()
                    _isSpeaking.value = false
                    _isPaused.value = false
                    lastSpokenCharIndex = 0
                    scope.launch { onCompletedCallback?.invoke() }
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                if (utteranceId == currentUtteranceId) {
                    stopLipSyncPulse()
                    _isSpeaking.value = false
                }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                if (utteranceId == currentUtteranceId) {
                    stopLipSyncPulse()
                    _isSpeaking.value = false
                }
            }
        })
    }

    fun speak(text: String, onCompleted: (() -> Unit)? = null) {
        if (text.isBlank()) return
        lastText = text
        lastSpokenCharIndex = 0
        onCompletedCallback = onCompleted
        _isPaused.value = false
        speakInternal(text)
    }

    fun pause() {
        if (!_isSpeaking.value) return
        _isPaused.value = true
        _isSpeaking.value = false
        stopLipSyncPulse()
        runCatching { tts?.stop() }
    }

    fun resume() {
        if (!_isPaused.value || lastText.isBlank()) return
        val remaining = if (lastSpokenCharIndex in 1 until lastText.length) {
            lastText.substring(lastSpokenCharIndex).trimStart()
        } else {
            lastText
        }
        _isPaused.value = false
        speakInternal(remaining.ifBlank { lastText })
    }

    fun stop() {
        _isPaused.value = false
        _isSpeaking.value = false
        lastSpokenCharIndex = 0
        onCompletedCallback = null
        stopLipSyncPulse()
        runCatching { tts?.stop() }
    }

    fun replay() {
        if (lastText.isBlank()) return
        lastSpokenCharIndex = 0
        _isPaused.value = false
        speakInternal(lastText)
    }

    fun updateSettings(speed: Float, voiceName: String) {
        speechRate = speed.coerceIn(0.6f, 1.8f)
        if (isInitialized) {
            tts?.setSpeechRate(speechRate)
            if (voiceName != selectedVoiceName) {
                selectedVoiceName = voiceName
                if (voiceName.isNotBlank()) applyVoice(voiceName)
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
        val uid = UUID.randomUUID().toString()
        currentUtteranceId = uid
        val params = Bundle().apply {
            putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, uid)
        }
        tts?.setSpeechRate(speechRate)
        val result = tts?.speak(text, TextToSpeech.QUEUE_FLUSH, params, uid)
        if (result == TextToSpeech.SUCCESS) {
            _isSpeaking.value = true
            startLipSyncPulse()
        }
    }

    private fun startLipSyncPulse() {
        lipSyncJob?.cancel()
        lipSyncJob = scope.launch {
            var phase = 0
            while (isActive && _isSpeaking.value) {
                // Natural syllable-like cadence modulated by speechRate
                val target = when (phase % 4) {
                    0 -> 0.85f
                    1 -> 0.35f
                    2 -> 0.95f
                    else -> 0.22f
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
