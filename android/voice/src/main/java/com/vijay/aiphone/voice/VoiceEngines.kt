package com.vijay.aiphone.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import com.vijay.aiphone.core.model.AppLanguage
import com.vijay.aiphone.domain.contract.TextToSpeechEngine
import com.vijay.aiphone.domain.contract.VoiceRecognitionEngine
import com.vijay.aiphone.domain.contract.VoiceUiState
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Push-to-talk SpeechRecognizer wrapper supporting Hindi (hi-IN), English (en-IN), and Hinglish.
 * Does NOT perform silent background or always-on listening.
 * All SpeechRecognizer operations are dispatched on the main thread per Android framework requirements.
 */
@Singleton
class AndroidSpeechRecognizerEngine @Inject constructor(
    @ApplicationContext private val context: Context,
) : VoiceRecognitionEngine {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val _state = MutableStateFlow<VoiceUiState>(VoiceUiState.Idle)
    override val state: StateFlow<VoiceUiState> = _state.asStateFlow()

    private var recognizer: SpeechRecognizer? = null

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    override fun startListening(language: AppLanguage) {
        runOnMain {
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                _state.value = VoiceUiState.Error(
                    message = "Speech recognition service is unavailable on this device. Use text input instead.",
                    isRecoverable = true,
                )
                return@runOnMain
            }

            destroyRecognizer()
            val instance = SpeechRecognizer.createSpeechRecognizer(context)
            recognizer = instance
            instance.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _state.value = VoiceUiState.Listening
                }

                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() = Unit

                override fun onError(error: Int) {
                    val message = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Voice service needs network or offline speech pack."
                        SpeechRecognizer.ERROR_NO_MATCH -> "Could not understand. Please try speaking again."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected."
                        else -> "Voice recognition failed (code $error)."
                    }
                    _state.value = VoiceUiState.Error(message)
                }

                override fun onResults(results: Bundle?) {
                    val text = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                    _state.value = if (text.isNullOrEmpty()) {
                        VoiceUiState.Error("No text recognized. Please try again.")
                    } else {
                        VoiceUiState.FinalResult(text)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val text = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                    if (!text.isNullOrEmpty()) {
                        _state.value = VoiceUiState.Partial(text)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.speechLocaleTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            _state.value = VoiceUiState.Listening
            try {
                instance.startListening(intent)
            } catch (e: Exception) {
                destroyRecognizer()
                _state.value = VoiceUiState.Error("Could not start speech recognizer: ${e.localizedMessage}")
            }
        }
    }

    override fun stopListening() {
        runOnMain { recognizer?.stopListening() }
    }

    override fun cancel() {
        runOnMain {
            recognizer?.cancel()
            destroyRecognizer()
            _state.value = VoiceUiState.Idle
        }
    }

    private fun destroyRecognizer() {
        recognizer?.destroy()
        recognizer = null
    }
}

@Singleton
class AndroidTextToSpeechEngine @Inject constructor(
    @ApplicationContext private val context: Context,
) : TextToSpeechEngine {

    private var tts: TextToSpeech? = null
    @Volatile private var ready: Boolean = false
    @Volatile private var initializing: Boolean = false
    @Volatile private var pendingUtterance: Triple<Long, String, AppLanguage>? = null
    private val generation = AtomicLong(0L)

    @Synchronized
    override fun speak(text: String, language: AppLanguage) {
        if (text.isBlank()) return
        val token = generation.incrementAndGet()
        val current = tts
        if (current != null && ready) {
            speakInternal(current, text, language)
            return
        }

        // Queue only the latest utterance while TTS is initializing; cancelled by stop()/shutdown()
        pendingUtterance = Triple(token, text, language)
        if (!initializing) {
            initializing = true
            tts = TextToSpeech(context) { status ->
                onTtsInitialized(status)
            }
        }
    }

    @Synchronized
    private fun onTtsInitialized(status: Int) {
        initializing = false
        ready = status == TextToSpeech.SUCCESS
        val pending = pendingUtterance
        pendingUtterance = null
        val engine = tts
        if (ready && engine != null && pending != null && pending.first == generation.get()) {
            speakInternal(engine, pending.second, pending.third)
        }
    }

    private fun speakInternal(engine: TextToSpeech, text: String, language: AppLanguage) {
        try {
            engine.language = Locale.forLanguageTag(language.speechLocaleTag)
            engine.speak(text.take(400), TextToSpeech.QUEUE_FLUSH, null, "vijay_tts_${System.currentTimeMillis()}")
        } catch (_: Exception) {
            // Ignore transient TTS engine failures gracefully; text reply remains visible.
        }
    }

    @Synchronized
    override fun stop() {
        // Invalidate any pending async onInit utterance so STOP ALL guarantees silence.
        generation.incrementAndGet()
        pendingUtterance = null
        try {
            tts?.stop()
        } catch (_: Exception) {
            // Safe stop guard
        }
    }

    @Synchronized
    override fun shutdown() {
        generation.incrementAndGet()
        pendingUtterance = null
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
            // Safe shutdown guard
        }
        tts = null
        ready = false
        initializing = false
    }
}
