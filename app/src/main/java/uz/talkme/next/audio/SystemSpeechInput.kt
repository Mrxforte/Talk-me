package uz.talkme.next.audio

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uz.talkme.next.domain.SpeechInput
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Android System Speech-to-Text (`SpeechRecognizer`) input for live English voice transcription
 * (`en-US`, partial + final results streamed directly to the chat UI), with automatic fallback to
 * on-device `WhisperSpeechInput` when an emulator or device lacks a system speech service.
 */
class SystemSpeechInput(context: Context) : SpeechInput {
    private val app = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val whisperFallback by lazy { WhisperSpeechInput(app) }
    private val generation = AtomicLong(0L)
    private val useWhisperFallback = AtomicBoolean(false)

    private var recognizer: SpeechRecognizer? = null
    private var latestPartialText: String = ""
    private var retryCount: Int = 0

    override suspend fun prepare() = withContext(Dispatchers.Main.immediate) {
        val systemAvailable = runCatching {
            SpeechRecognizer.isRecognitionAvailable(app)
        }.getOrDefault(false)

        if (!systemAvailable) {
            useWhisperFallback.set(true)
            whisperFallback.prepare()
        } else {
            useWhisperFallback.set(false)
        }
    }

    override fun listen(
        onPartial: (String) -> Unit,
        onFinal: (String) -> Unit,
        onLevel: (Float) -> Unit,
        onFailure: () -> Unit,
        onReady: () -> Unit,
        onProcessing: () -> Unit
    ) {
        if (useWhisperFallback.get()) {
            whisperFallback.listen(onPartial, onFinal, onLevel, onFailure, onReady, onProcessing)
            return
        }

        val token = generation.incrementAndGet()
        mainHandler.post {
            if (generation.get() != token) return@post
            latestPartialText = ""
            retryCount = 0
            startSystemListening(token, onPartial, onFinal, onLevel, onFailure, onReady, onProcessing)
        }
    }

    private fun startSystemListening(
        token: Long,
        onPartial: (String) -> Unit,
        onFinal: (String) -> Unit,
        onLevel: (Float) -> Unit,
        onFailure: () -> Unit,
        onReady: () -> Unit,
        onProcessing: () -> Unit
    ) {
        if (generation.get() != token) return
        destroyRecognizerOnMain()

        val sr = runCatching { SpeechRecognizer.createSpeechRecognizer(app) }.getOrNull()
        if (sr == null) {
            switchToWhisperFallback(token, onPartial, onFinal, onLevel, onFailure, onReady, onProcessing)
            return
        }
        recognizer = sr

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "en-US")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1400L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1100L)
        }

        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                if (generation.get() != token) return
                onReady()
            }

            override fun onBeginningOfSpeech() {
                if (generation.get() != token) return
                latestPartialText = ""
            }

            override fun onRmsChanged(rmsdB: Float) {
                if (generation.get() != token) return
                val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                onLevel(normalized)
            }

            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                if (generation.get() != token) return
                onLevel(0f)
                onProcessing()
            }

            override fun onPartialResults(partialResults: Bundle?) {
                if (generation.get() != token) return
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val text = matches?.firstOrNull { it.isNotBlank() }?.trim().orEmpty()
                if (text.isNotEmpty()) {
                    latestPartialText = text
                    onPartial(text)
                }
            }

            override fun onResults(results: Bundle?) {
                if (generation.get() != token) return
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val finalText = matches?.firstOrNull { it.isNotBlank() }?.trim()
                    ?.ifBlank { latestPartialText }
                    ?: latestPartialText

                if (finalText.isNotBlank()) {
                    latestPartialText = ""
                    onFinal(finalText)
                } else {
                    restartListeningAfterSilence(token, onPartial, onFinal, onLevel, onFailure, onReady, onProcessing)
                }
            }

            override fun onError(error: Int) {
                if (generation.get() != token) return
                // If we already captured partial words before silence/no-match, commit them as the user's utterance!
                if (latestPartialText.isNotBlank() &&
                    (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT)
                ) {
                    val committed = latestPartialText
                    latestPartialText = ""
                    onFinal(committed)
                    return
                }

                when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                        // User hasn't spoken yet; keep listening seamlessly instead of failing!
                        restartListeningAfterSilence(token, onPartial, onFinal, onLevel, onFailure, onReady, onProcessing)
                    }
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                        mainHandler.postDelayed({
                            if (generation.get() == token) {
                                restartListeningAfterSilence(token, onPartial, onFinal, onLevel, onFailure, onReady, onProcessing)
                            }
                        }, 250L)
                    }
                    else -> {
                        // System recognizer unavailable or failed on this device/emulator -> fall back to local Whisper!
                        switchToWhisperFallback(token, onPartial, onFinal, onLevel, onFailure, onReady, onProcessing)
                    }
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        runCatching {
            onReady()
            sr.startListening(intent)
        }.onFailure {
            switchToWhisperFallback(token, onPartial, onFinal, onLevel, onFailure, onReady, onProcessing)
        }
    }

    private fun restartListeningAfterSilence(
        token: Long,
        onPartial: (String) -> Unit,
        onFinal: (String) -> Unit,
        onLevel: (Float) -> Unit,
        onFailure: () -> Unit,
        onReady: () -> Unit,
        onProcessing: () -> Unit
    ) {
        if (generation.get() != token) return
        if (++retryCount > 15) {
            onFailure()
            return
        }
        mainHandler.postDelayed({
            if (generation.get() == token) {
                startSystemListening(token, onPartial, onFinal, onLevel, onFailure, onReady, onProcessing)
            }
        }, 180L)
    }

    private fun switchToWhisperFallback(
        token: Long,
        onPartial: (String) -> Unit,
        onFinal: (String) -> Unit,
        onLevel: (Float) -> Unit,
        onFailure: () -> Unit,
        onReady: () -> Unit,
        onProcessing: () -> Unit
    ) {
        if (generation.get() != token) return
        destroyRecognizerOnMain()
        useWhisperFallback.set(true)
        Thread {
            runCatching {
                kotlinx.coroutines.runBlocking {
                    whisperFallback.prepare()
                }
                if (generation.get() == token) {
                    whisperFallback.listen(onPartial, onFinal, onLevel, onFailure, onReady, onProcessing)
                }
            }.onFailure {
                if (generation.get() == token) onFailure()
            }
        }.start()
    }

    private fun destroyRecognizerOnMain() {
        val current = recognizer
        recognizer = null
        if (current != null) {
            runCatching { current.cancel() }
            runCatching { current.destroy() }
        }
    }

    override fun stop() {
        generation.incrementAndGet()
        if (useWhisperFallback.get()) {
            whisperFallback.stop()
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            destroyRecognizerOnMain()
        } else {
            mainHandler.post { destroyRecognizerOnMain() }
        }
    }

    override fun close() {
        stop()
        whisperFallback.close()
    }
}
