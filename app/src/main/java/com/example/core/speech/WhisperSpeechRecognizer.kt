package com.example.core.speech

import android.os.SystemClock
import android.util.Log
import java.util.concurrent.Executors
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

private const val TAG = "WhisperSpeechRecognizer"

object WhisperNative {
    private var loaded = false

    init {
        loaded = runCatching {
            System.loadLibrary("talkme_whisper")
            true
        }.getOrElse { error ->
            Log.w(TAG, "Native library talkme_whisper not loaded (unit tests or missing lib): ${error.message}")
            false
        }
    }

    fun isNativeLoaded(): Boolean = loaded

    external fun initContext(modelPath: String): Long
    external fun freeContext(contextPtr: Long)
    external fun fullTranscribe(contextPtr: Long, numThreads: Int, audioData: FloatArray, language: String): Int
    external fun getTextSegmentCount(contextPtr: Long): Int
    external fun getTextSegment(contextPtr: Long, index: Int): String
    external fun getSystemInfo(): String
}

data class WhisperTranscriptionResult(
    val text: String,
    val isFinal: Boolean,
    val inferenceTimeMs: Long,
    val segmentCount: Int = 0
)

@Singleton
class WhisperSpeechRecognizer @Inject constructor(
    private val modelManager: WhisperModelManager
) {
    // Single-thread dispatcher enforces whisper.cpp invariant:
    // A context must not be accessed from multiple threads simultaneously.
    private val singleThreadDispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()

    private var contextPtr: Long = 0L

    private val _isInitialized = MutableStateFlow(false)
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

    private var previousChunkText: String = ""

    suspend fun initialize(): Boolean = withContext(singleThreadDispatcher) {
        if (_isInitialized.value && contextPtr != 0L) return@withContext true
        if (!WhisperNative.isNativeLoaded()) {
            Log.w(TAG, "WhisperNative JNI library is not loaded")
            return@withContext false
        }

        val modelFile = modelManager.getModelFile()
        if (!modelFile.exists() || modelFile.length() < 1000) {
            Log.w(TAG, "Whisper model file missing or incomplete: ${modelFile.absolutePath}")
            return@withContext false
        }

        try {
            val ptr = WhisperNative.initContext(modelFile.absolutePath)
            if (ptr != 0L) {
                contextPtr = ptr
                _isInitialized.value = true
                Log.i(TAG, "Whisper context initialized successfully from ${modelFile.name}")
                true
            } else {
                Log.e(TAG, "WhisperNative.initContext returned 0L")
                false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Exception initializing Whisper context", e)
            false
        }
    }

    fun isReady(): Boolean = _isInitialized.value && contextPtr != 0L

    /**
     * Transcribes 16kHz PCM float audio samples (`-1.0f..1.0f`) using Whisper offline STT.
     * Preserves exact learner's original speech and grammatical mistakes.
     */
    suspend fun transcribe(
        samples: FloatArray,
        isFinal: Boolean = true
    ): Result<WhisperTranscriptionResult> = withContext(singleThreadDispatcher) {
        if (!isReady()) {
            val autoInit = initialize()
            if (!autoInit) {
                return@withContext Result.failure(IllegalStateException("Whisper model is not initialized"))
            }
        }

        if (samples.isEmpty()) {
            return@withContext Result.success(
                WhisperTranscriptionResult(text = "", isFinal = isFinal, inferenceTimeMs = 0L)
            )
        }

        val startTime = SystemClock.elapsedRealtime()
        try {
            val threadCount = Runtime.getRuntime().availableProcessors().coerceIn(2, 4)
            val resCode = WhisperNative.fullTranscribe(contextPtr, threadCount, samples, "en")

            if (resCode != 0) {
                return@withContext Result.failure(IllegalStateException("Whisper native inference error: $resCode"))
            }

            val segmentCount = WhisperNative.getTextSegmentCount(contextPtr)
            val rawTextBuilder = StringBuilder()

            for (i in 0 until segmentCount) {
                val seg = WhisperNative.getTextSegment(contextPtr, i)
                if (seg.isNotBlank()) {
                    rawTextBuilder.append(seg.trim()).append(" ")
                }
            }

            val currentText = rawTextBuilder.toString().trim()
            val deduplicatedText = if (isFinal) {
                previousChunkText = ""
                cleanTranscriptText(currentText)
            } else {
                val clean = deduplicateOverlap(previousChunkText, cleanTranscriptText(currentText))
                previousChunkText = clean
                clean
            }

            val durationMs = SystemClock.elapsedRealtime() - startTime
            Result.success(
                WhisperTranscriptionResult(
                    text = deduplicatedText,
                    isFinal = isFinal,
                    inferenceTimeMs = durationMs,
                    segmentCount = segmentCount
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error during Whisper transcription", e)
            Result.failure(e)
        }
    }

    fun resetChunkMemory() {
        previousChunkText = ""
    }

    /**
     * Removes duplicate trailing/leading words across overlapping audio segments.
     */
    internal fun deduplicateOverlap(prev: String, current: String): String {
        if (prev.isBlank()) return current
        if (current.isBlank()) return prev

        val prevWords = prev.split("\\s+".toRegex())
        val currWords = current.split("\\s+".toRegex())

        var maxOverlap = 0
        val maxCheck = minOf(prevWords.size, currWords.size, 6)

        for (overlap in 1..maxCheck) {
            val prevSuffix = prevWords.takeLast(overlap).joinToString(" ").lowercase()
            val currPrefix = currWords.take(overlap).joinToString(" ").lowercase()
            if (prevSuffix == currPrefix) {
                maxOverlap = overlap
            }
        }

        return if (maxOverlap > 0) {
            val remainingNewWords = currWords.drop(maxOverlap)
            if (remainingNewWords.isEmpty()) prev
            else "$prev ${remainingNewWords.joinToString(" ")}"
        } else {
            "$prev $current"
        }
    }

    /**
     * Cleans whitespace without modifying words or correcting grammatical errors.
     */
    internal fun cleanTranscriptText(raw: String): String {
        return raw.replace("\\[.*?]".toRegex(), "") // Remove special Whisper tags like [MUSIC]
            .replace("\\s+".toRegex(), " ")
            .trim()
    }

    suspend fun release() = withContext(singleThreadDispatcher) {
        if (contextPtr != 0L) {
            WhisperNative.freeContext(contextPtr)
            contextPtr = 0L
            _isInitialized.value = false
            Log.i(TAG, "Whisper context released")
        }
    }
}
