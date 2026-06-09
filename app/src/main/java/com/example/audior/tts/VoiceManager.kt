package com.example.audior.tts

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

interface VoiceEngine {
    val isReady: StateFlow<Boolean>
    val voices: StateFlow<List<VoiceOption>>
    val currentVoice: StateFlow<VoiceOption?>
    val playbackState: StateFlow<PlaybackState>
    val currentWordRange: StateFlow<Pair<Int, Int>?> // Start and end offsets in current sentence

    fun speak(text: String, utteranceId: String)
    fun stop()
    fun setSpeed(speed: Float)
    fun setPitch(pitch: Float)
    fun setVoice(voiceOption: VoiceOption)
    fun release()
}

enum class PlaybackState {
    IDLE,
    PLAYING,
    PAUSED,
    ERROR
}

data class VoiceOption(
    val id: String,
    val name: String,
    val locale: Locale,
    val isNeural: Boolean,
    val gender: String = "Unknown" // e.g., Male, Female
)

class AndroidTtsEngine(
    private val context: Context,
    private val onSentenceFinished: (utteranceId: String) -> Unit
) : VoiceEngine {

    private var tts: TextToSpeech? = null
    
    private val _isReady = MutableStateFlow(false)
    override val isReady = _isReady.asStateFlow()

    private val _voices = MutableStateFlow<List<VoiceOption>>(emptyList())
    override val voices = _voices.asStateFlow()

    private val _currentVoice = MutableStateFlow<VoiceOption?>(null)
    override val currentVoice = _currentVoice.asStateFlow()

    private val _playbackState = MutableStateFlow(PlaybackState.IDLE)
    override val playbackState = _playbackState.asStateFlow()

    private val _currentWordRange = MutableStateFlow<Pair<Int, Int>?>(null)
    override val currentWordRange = _currentWordRange.asStateFlow()

    private var currentSpeed = 1.0f
    private var currentPitch = 1.0f

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                setupVoices()
                _isReady.value = true
                Log.d("AndroidTtsEngine", "TTS Initialized successfully")
            } else {
                _playbackState.value = PlaybackState.ERROR
                Log.e("AndroidTtsEngine", "TTS Initialization failed")
            }
        }

        setupUtteranceListener()
    }

    private fun setupVoices() {
        val systemTts = tts ?: return
        val availableVoices = systemTts.voices
        if (availableVoices != null) {
            val list = availableVoices.map { voice ->
                // Determine if neural or high quality based on name/features
                val isNeural = voice.name.contains("network", ignoreCase = true) || 
                               voice.name.contains("local-high", ignoreCase = true)
                
                val gender = when {
                    voice.name.contains("male", ignoreCase = true) -> "Male"
                    voice.name.contains("female", ignoreCase = true) -> "Female"
                    else -> "Neutral"
                }

                VoiceOption(
                    id = voice.name,
                    name = formatVoiceName(voice.name, voice.locale),
                    locale = voice.locale,
                    isNeural = isNeural,
                    gender = gender
                )
            }.sortedWith(compareBy({ !it.isNeural }, { it.locale.displayName }))

            _voices.value = list

            // Select default voice
            val defaultTtsVoice = systemTts.defaultVoice
            if (defaultTtsVoice != null) {
                val found = list.find { it.id == defaultTtsVoice.name }
                _currentVoice.value = found ?: list.firstOrNull()
            } else {
                _currentVoice.value = list.firstOrNull()
            }
        }
    }

    private fun formatVoiceName(name: String, locale: Locale): String {
        val language = locale.displayLanguage
        val country = if (locale.displayCountry.isNotEmpty()) " (${locale.displayCountry})" else ""
        // Simplify long technical names: e.g., en-US-language -> US English Voice 1
        val simpleName = name.substringAfterLast(".").replace("_", " ").trim()
        return "$language$country - $simpleName"
    }

    private fun setupUtteranceListener() {
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                _playbackState.value = PlaybackState.PLAYING
                _currentWordRange.value = null
            }

            override fun onDone(utteranceId: String?) {
                _playbackState.value = PlaybackState.IDLE
                _currentWordRange.value = null
                if (utteranceId != null) {
                    onSentenceFinished(utteranceId)
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                _playbackState.value = PlaybackState.ERROR
            }

            override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                // Word boundary highlighted
                _currentWordRange.value = Pair(start, end)
            }
        })
    }

    override fun speak(text: String, utteranceId: String) {
        val systemTts = tts ?: return
        if (text.isBlank()) {
            onSentenceFinished(utteranceId)
            return
        }

        // Apply settings
        systemTts.setSpeechRate(currentSpeed)
        systemTts.setPitch(currentPitch)
        
        _currentVoice.value?.let { selected ->
            val actualVoice = systemTts.voices?.find { it.name == selected.id }
            if (actualVoice != null) {
                systemTts.voice = actualVoice
            }
        }

        systemTts.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    override fun stop() {
        tts?.stop()
        _playbackState.value = PlaybackState.IDLE
        _currentWordRange.value = null
    }

    override fun setSpeed(speed: Float) {
        currentSpeed = speed
        tts?.setSpeechRate(speed)
    }

    override fun setPitch(pitch: Float) {
        currentPitch = pitch
        tts?.setPitch(pitch)
    }

    override fun setVoice(voiceOption: VoiceOption) {
        _currentVoice.value = voiceOption
        tts?.voices?.find { it.name == voiceOption.id }?.let {
            tts?.voice = it
        }
    }

    override fun release() {
        tts?.shutdown()
        tts = null
    }
}
