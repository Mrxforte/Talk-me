package uz.talkme.next.domain

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class Turn(val role: String, val text: String)

/** Bounds all repeated context, including the latest user message. No growing audio history. */
class Conversation(private val maximumCharacters: Int = 6000) {
    private val turns = mutableListOf<Turn>()
    fun addUser(text: String) {
        require(text.isNotBlank())
        turns += Turn("user", text.take(1800))
        trim()
    }
    fun addModel(text: String) {
        turns += Turn("model", text.take(1800))
        trim()
    }
    fun removePendingUser() { if (turns.lastOrNull()?.role == "user") turns.removeAt(turns.lastIndex) }
    fun snapshot(): List<Turn> = turns.toList()
    fun clear() = turns.clear()
    private fun trim() {
        // Remove complete oldest pairs; retain a user-led sequence for generateContent.
        while (turns.size > 2 && turns.sumOf { it.text.length } > maximumCharacters) {
            turns.removeAt(0)
            if (turns.firstOrNull()?.role == "model") turns.removeAt(0)
        }
    }
}

/**
 * Evaluates a learner's pronunciation accuracy (0..100%) by comparing a target word from the
 * conversation history against the utterance decoded by local Whisper.
 */
object PronunciationScorer {
    private val wordRegex = Regex("[A-Za-z'’]+")

    fun cleanWord(raw: String): String =
        raw.replace('’', '\'')
            .trim { !it.isLetter() }
            .lowercase()

    fun score(targetWord: String, spokenTranscript: String): Int {
        val cleanTarget = cleanWord(targetWord)
        if (cleanTarget.isEmpty()) return 0

        val tokens = wordRegex.findAll(spokenTranscript)
            .map { cleanWord(it.value) }
            .filter { it.isNotEmpty() }
            .toList()
        if (tokens.isEmpty()) return 0

        val candidates = if (tokens.size > 1) {
            tokens + listOf(tokens.joinToString(""))
        } else {
            tokens
        }

        val targetPhonetic = phoneticKey(cleanTarget)
        var bestScore = 0
        for (candidate in candidates) {
            if (candidate == cleanTarget) return 100
            val orthoSim = normalizedSimilarity(cleanTarget, candidate)
            val candPhonetic = phoneticKey(candidate)
            val phonSim = if (targetPhonetic.isNotEmpty() && candPhonetic.isNotEmpty()) {
                normalizedSimilarity(targetPhonetic, candPhonetic)
            } else {
                orthoSim
            }
            val combined = ((orthoSim * 0.65f + phonSim * 0.35f) * 100f).roundToInt().coerceIn(0, 100)
            if (combined > bestScore) {
                bestScore = combined
            }
        }
        return bestScore
    }

    private fun normalizedSimilarity(a: String, b: String): Float {
        val maxLen = max(a.length, b.length)
        if (maxLen == 0) return 1f
        val dist = levenshteinDistance(a, b)
        return (1f - dist.toFloat() / maxLen.toFloat()).coerceIn(0f, 1f)
    }

    private fun levenshteinDistance(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)
        for (i in a.indices) {
            curr[0] = i + 1
            for (j in b.indices) {
                val cost = if (a[i] == b[j]) 0 else 1
                curr[j + 1] = min(
                    min(curr[j] + 1, prev[j + 1] + 1),
                    prev[j] + cost
                )
            }
            System.arraycopy(curr, 0, prev, 0, prev.size)
        }
        return prev[b.length]
    }

    private fun phoneticKey(word: String): String {
        var s = word.lowercase().replace("'", "")
        if (s.length > 3 && s.endsWith("e")) {
            s = s.dropLast(1)
        }
        s = s.replace("ph", "f")
            .replace("gh", "")
            .replace("ck", "k")
            .replace("th", "t")
            .replace("sh", "s")
            .replace("ch", "c")
            .replace("wh", "w")
            .replace("qu", "kw")
        val sb = StringBuilder()
        var lastChar = '\u0000'
        for (ch in s) {
            val mapped = when (ch) {
                'c' -> 'k'
                'z' -> 's'
                'v' -> 'f'
                'y' -> 'i'
                else -> ch
            }
            if (mapped != lastChar) {
                sb.append(mapped)
                lastChar = mapped
            }
        }
        return sb.toString()
    }
}

enum class Phase { IDLE, PREPARING, LISTENING, TRANSCRIBING, THINKING, SPEAKING, MUTED, ERROR }
enum class Issue {
    PERMISSION, MODEL, MICROPHONE, NETWORK, AUTH, API_PERMISSION, GEMINI_MODEL,
    BILLING, REQUEST, SERVER, QUOTA, RESPONSE, TTS, FOCUS, SETUP
}
data class ApiDiagnostic(val httpCode: Int, val status: String, val reason: String = "")
data class ChatState(
    val phase: Phase = Phase.IDLE,
    val active: Boolean = false,
    val userText: String = "",
    val assistantText: String = "",
    val messages: List<Turn> = emptyList(),
    val partial: String = "",
    val level: Float = 0f,
    val spokenStart: Int = -1,
    val spokenEnd: Int = -1,
    val wordScores: Map<String, Int> = emptyMap(),
    val practiceWord: String? = null,
    val practiceSpoken: String = "",
    val practiceScore: Int? = null,
    val practicingRecording: Boolean = false,
    val issue: Issue? = null,
    val diagnostic: ApiDiagnostic? = null,
    val inputTokens: Long = 0,
    val outputTokens: Long = 0,
    val estimatedUsd: Double = 0.0
)

data class Reply(val text: String, val inputTokens: Long, val outputTokens: Long)
class ChatFailure(val issue: Issue, val diagnostic: ApiDiagnostic? = null) : Exception(issue.name)
interface TutorClient {
    val isConfigured: Boolean
    suspend fun reply(model: String, history: List<Turn>): Reply
    fun close()
}
interface SpeechInput {
    suspend fun prepare()
    fun listen(onPartial: (String) -> Unit, onFinal: (String) -> Unit,
               onLevel: (Float) -> Unit, onFailure: () -> Unit, onReady: () -> Unit, onProcessing: () -> Unit)
    fun stop()
    fun close()
}
interface SpeechOutput {
    suspend fun prepare()
    fun speak(
        text: String,
        onDone: () -> Unit,
        onFailure: () -> Unit,
        onRange: (start: Int, end: Int) -> Unit = { _, _ -> }
    )
    fun stop()
    fun close()
}
