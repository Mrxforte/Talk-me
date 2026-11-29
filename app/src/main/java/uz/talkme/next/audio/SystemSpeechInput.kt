package uz.talkme.next.audio

import android.content.Context
import android.content.Intent
import android.os.Build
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
 * (`en-US`, partial + final results streamed directly to the chat UI).
 * Supports standard `RecognitionService` and API 31+ on-device `SpeechRecognizer`, reuses the
 * recognizer cleanly to avoid bind races, handles language/busy errors gracefully, and only falls back
 * to on-device `WhisperSpeechInput` if no functioning system recognizer exists.
 */
class SystemSpeechInput(context: Context) : SpeechInput {
    private val app = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val whisperFallback by lazy { WhisperSpeechInput(app) }
    private val generation = AtomicLong(0L)
    private val useWhisperFallback = AtomicBoolean(false)

    private var recognizer: SpeechRecognizer? = null
    private var usingOnDeviceRecognizer = false
    private var latestPartialText: String = ""
    private var silentRetryCount: Int = 0
    private var transientErrorCount: Int = 0
    private var forceEnglishLocale: Boolean = true

    override suspend fun prepare() = withContext(Dispatchers.Main.immediate) {
        val standardAvailable = runCatching {
            SpeechRecognizer.isRecognitionAvailable(app)
        }.getOrDefault(false)
        val onDeviceAvailable = Build.VERSION.SDK_INT >= 31 && runCatching {
            SpeechRecognizer.isOnDeviceRecognitionAvailable(app)
        }.getOrDefault(false)

        if (!standardAvailable && !onDeviceAvailable) {
            useWhisperFallback.set(true)
            whisperFallback.prepare()
        } else {
            useWhisperFallback.set(false)
            usingOnDeviceRecognizer = !standardAvailable && onDeviceAvailable
            forceEnglishLocale = true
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
            silentRetryCount = 0
            transientErrorCount = 0
            startSystemListening(
                token = token,
                recreateRecognizer = recognizer == null,
                onPartial = onPartial,
                onFinal = onFinal,
                onLevel = onLevel,
                onFailure = onFailure,
                onReady = onReady,
                onProcessing = onProcessing
            )
        }
    }

    private fun createBestRecognizer(): SpeechRecognizer? {
        if (usingOnDeviceRecognizer && Build.VERSION.SDK_INT >= 31) {
            runCatching { SpeechRecognizer.createOnDeviceSpeechRecognizer(app) }.getOrNull()?.let { return it }
        }
        if (runCatching { SpeechRecognizer.isRecognitionAvailable(app) }.getOrDefault(false)) {
            runCatching { SpeechRecognizer.createSpeechRecognizer(app) }.getOrNull()?.let { return it }
        }
        if (Build.VERSION.SDK_INT >= 31 && runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(app) }.getOrDefault(false)) {
            usingOnDeviceRecognizer = true
            runCatching { SpeechRecognizer.createOnDeviceSpeechRecognizer(app) }.getOrNull()?.let { return it }
        }
        return runCatching { SpeechRecognizer.createSpeechRecognizer(app) }.getOrNull()
    }

    private fun startSystemListening(
        token: Long,
        recreateRecognizer: Boolean,
        onPartial: (String) -> Unit,
        onFinal: (String) -> Unit,
        onLevel: (Float) -> Unit,
        onFailure: () -> Unit,
        onReady: () -> Unit,
        onProcessing: () -> Unit
    ) {
        if (generation.get() != token) return
        if (recreateRecognizer || recognizer == null) {
            destroyRecognizerOnMain()
            val created = createBestRecognizer()
            if (created == null) {
                switchToWhisperFallback(token, onPartial, onFinal, onLevel, onFailure, onReady, onProcessing)
                return
            }
            recognizer = created
        } else {
            runCatching { recognizer?.cancel() }
        }

        val sr = recognizer ?: return
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, app.packageName)
            if (forceEnglishLocale) {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "en-US")
            }
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1200L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2400L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
        }

        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                if (generation.get() != token) return
                onReady()
            }

            override fun onBeginningOfSpeech() {
                if (generation.get() != token) return
                latestPartialText = ""
                silentRetryCount = 0
                transientErrorCount = 0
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
                    restartListeningAfterSilence(token, recreate = false, onPartial, onFinal, onLevel, onFailure, onReady, onProcessing)
                }
            }

            override fun onError(error: Int) {
                if (generation.get() != token) return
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
                        restartListeningAfterSilence(token, recreate = false, onPartial, onFinal, onLevel, onFailure, onReady, onProcessing)
                    }
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                        if (++transientErrorCount <= 3) {
                            mainHandler.postDelayed({
                                if (generation.get() == token) {
                                    startSystemListening(token, recreateRecognizer = true, onPartial, onFinal, onLevel, onFailure, onReady, onProcessing)
                                }
                            }, 320L)
                        } else {
                            switchToWhisperFallback(token, onPartial, onFinal, onLevel, onFailure, onReady, onProcessing)
                        }
                    }
                    12, 13 -> { // ERROR_LANGUAGE_NOT_SUPPORTED / ERROR_LANGUAGE_UNAVAILABLE
                        if (forceEnglishLocale) {
                            forceEnglishLocale = false
                            startSystemListening(token, recreateRecognizer = true, onPartial, onFinal, onLevel, onFailure, onReady, onProcessing)
                        } else {
                            switchToWhisperFallback(token, onPartial, onFinal, onLevel, onFailure, onReady, onProcessing)
                        }
                    }
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                    SpeechRecognizer.ERROR_SERVER -> {
                        if (!usingOnDeviceRecognizer && Build.VERSION.SDK_INT >= 31 &&
                            runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(app) }.getOrDefault(false)
                        ) {
                            usingOnDeviceRecognizer = true
                            startSystemListening(token, recreateRecognizer = true, onPartial, onFinal, onLevel, onFailure, onReady, onProcessing)
                        } else {
                            switchToWhisperFallback(token, onPartial, onFinal, onLevel, onFailure, onReady, onProcessing)
                        }
                    }
                    SpeechRecognizer.ERROR_CLIENT -> {
                        if (++transientErrorCount <= 1) {
                            mainHandler.postDelayed({
                                if (generation.get() == token) {
                                    startSystemListening(token, recreateRecognizer = true, onPartial, onFinal, onLevel, onFailure, onReady, onProcessing)
                                }
                            }, 220L)
                        } else {
                            switchToWhisperFallback(token, onPartial, onFinal, onLevel, onFailure, onReady, onProcessing)
                        }
                    }
                    else -> {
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
        recreate: Boolean,
        onPartial: (String) -> Unit,
        onFinal: (String) -> Unit,
        onLevel: (Float) -> Unit,
        onFailure: () -> Unit,
        onReady: () -> Unit,
        onProcessing: () -> Unit
    ) {
        if (generation.get() != token) return
        if (++silentRetryCount > 30) {
            onFailure()
            return
        }
        mainHandler.postDelayed({
            if (generation.get() == token) {
                startSystemListening(token, recreateRecognizer = recreate, onPartial, onFinal, onLevel, onFailure, onReady, onProcessing)
            }
        }, 200L)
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
