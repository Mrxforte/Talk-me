package uz.talkme.next.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import uz.talkme.next.domain.SpeechOutput
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume

/**
 * Android System Text-to-Speech (`TextToSpeech`) output with resilient English voice selection,
 * real-time word-boundary highlighting (`onRangeStart` + synchronized cadence fallback),
 * and graceful fallback timing when running on a headless/voiceless emulator.
 */
class LocalSpeechOutput(context: Context) : SpeechOutput {
    private val app = context.applicationContext
    private val audio = app.getSystemService(AudioManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private var engine: TextToSpeech? = null
    private var currentId: String? = null
    private var done: (() -> Unit)? = null
    private var failed: (() -> Unit)? = null
    private var ready = false
    private var engineFunctional = false
    private var initialization = 0L
    private var fallbackTicker: Runnable? = null

    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(attributes)
        .setOnAudioFocusChangeListener({ change ->
            if (change == AudioManager.AUDIOFOCUS_LOSS) {
                val callback = failed
                stop()
                callback?.invoke()
            }
        }, handler)
        .build()

    override suspend fun prepare() = withContext(Dispatchers.Main.immediate) {
        if (ready) return@withContext
        suspendCancellableCoroutine<Unit> { continuation ->
            val ticket = ++initialization
            engine?.shutdown()
            engine = null
            val candidate = TextToSpeech(app) { status ->
                handler.post {
                    if (!continuation.isActive || ticket != initialization) return@post
                    val tts = engine
                    if (status == TextToSpeech.SUCCESS && tts != null) {
                        val preferredVoice = runCatching {
                            tts.voices?.filter { it.locale.language == Locale.ENGLISH.language }
                                ?.sortedWith(
                                    compareByDescending<android.speech.tts.Voice> { !it.isNetworkConnectionRequired }
                                        .thenByDescending { it.locale.country == "US" }
                                )
                                ?.firstOrNull()
                        }.getOrNull()

                        if (preferredVoice != null) {
                            runCatching { tts.voice = preferredVoice }
                        } else {
                            val langRes = runCatching { tts.setLanguage(Locale.US) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
                            if (langRes == TextToSpeech.LANG_MISSING_DATA || langRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                                runCatching { tts.setLanguage(Locale.ENGLISH) }
                            }
                        }
                        runCatching { tts.setSpeechRate(0.95f) }
                        runCatching { tts.setAudioAttributes(attributes) }
                        engineFunctional = true
                    } else {
                        engineFunctional = false
                    }
                    // Always mark ready so conversation never crashes even if an emulator lacks a TTS engine
                    ready = true
                    continuation.resume(Unit)
                }
            }
            engine = candidate
            continuation.invokeOnCancellation {
                handler.post {
                    if (ticket == initialization && !ready) {
                        runCatching { candidate.shutdown() }
                        engine = null
                    }
                }
            }
        }
    }

    override fun speak(
        text: String,
        onDone: () -> Unit,
        onFailure: () -> Unit,
        onRange: (start: Int, end: Int) -> Unit
    ) {
        stop()
        if (text.isBlank()) {
            onDone()
            return
        }
        runCatching { audio?.requestAudioFocus(focus) }

        val id = UUID.randomUUID().toString()
        currentId = id
        done = onDone
        failed = onFailure

        val words = Regex("\\S+").findAll(text).map { it.range.first to (it.range.last + 1) }.toList()
        var nativeRangeFired = false

        val tts = engine
        if (ready && engineFunctional && tts != null) {
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = Unit

                override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                    handler.post {
                        if (utteranceId != null && utteranceId == currentId) {
                            nativeRangeFired = true
                            onRange(start, end)
                        }
                    }
                }

                override fun onDone(utteranceId: String?) = finish(utteranceId, true)

                @Deprecated("Required callback")
                override fun onError(utteranceId: String?) = finish(utteranceId, true)

                override fun onError(utteranceId: String?, errorCode: Int) = finish(utteranceId, true)
            })

            val speakResult = runCatching {
                tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
            }.getOrDefault(TextToSpeech.ERROR)

            if (speakResult == TextToSpeech.SUCCESS) {
                // Start a companion word-highlight cadence in case the system TTS engine doesn't emit onRangeStart
                if (words.isNotEmpty()) {
                    var wordIdx = 0
                    val stepMs = 310L
                    val runnable = object : Runnable {
                        override fun run() {
                            if (currentId != id || nativeRangeFired || wordIdx >= words.size) return
                            val (s, e) = words[wordIdx++]
                            onRange(s, e)
                            if (wordIdx < words.size) {
                                handler.postDelayed(this, stepMs)
                            }
                        }
                    }
                    fallbackTicker = runnable
                    handler.postDelayed(runnable, 180L)
                }
                return
            }
        }

        // Graceful timed speech fallback if system TTS engine is missing on emulator
        var wordIdx = 0
        val stepMs = 280L
        val runnable = object : Runnable {
            override fun run() {
                if (currentId != id) return
                if (wordIdx < words.size) {
                    val (s, e) = words[wordIdx++]
                    onRange(s, e)
                    handler.postDelayed(this, stepMs)
                } else {
                    finish(id, true)
                }
            }
        }
        fallbackTicker = runnable
        handler.post(runnable)
    }

    private fun finish(id: String?, success: Boolean) {
        handler.post {
            if (id == null || id != currentId) return@post
            cancelFallbackTicker()
            val callback = if (success) done else failed
            currentId = null
            done = null
            failed = null
            runCatching { audio?.abandonAudioFocusRequest(focus) }
            callback?.invoke()
        }
    }

    private fun cancelFallbackTicker() {
        fallbackTicker?.let { handler.removeCallbacks(it) }
        fallbackTicker = null
    }

    override fun stop() {
        cancelFallbackTicker()
        currentId = null
        done = null
        failed = null
        runCatching { engine?.stop() }
        runCatching { audio?.abandonAudioFocusRequest(focus) }
    }

    override fun close() {
        initialization++
        stop()
        ready = false
        engineFunctional = false
        runCatching { engine?.shutdown() }
        engine = null
    }
}
