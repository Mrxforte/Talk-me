package uz.talkme.next.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import uz.talkme.next.domain.*
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val input: SpeechInput,
    private val output: SpeechOutput,
    private val tutor: TutorClient
) : ViewModel() {
    private val mutableState = MutableStateFlow(ChatState())
    val state = mutableState.asStateFlow()
    private val conversation = Conversation()
    private var job: Job? = null
    private var generation = 0L
    private var introduced = false

    fun introduce(script: String) {
        if (introduced || state.value.active || state.value.phase != Phase.IDLE || script.isBlank()) return
        introduced = true
        val token = generation
        job = viewModelScope.launch {
            try {
                delay(1550L)
                if (generation != token || state.value.active || state.value.phase != Phase.IDLE) return@launch
                try {
                    output.prepare()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    if (generation == token && !state.value.active) {
                        mutableState.update { it.copy(phase = Phase.SPEAKING, assistantText = script, spokenStart = -1, spokenEnd = -1) }
                        val words = Regex("\\S+").findAll(script).toList()
                        val stepMs = if (words.isEmpty()) 6500L else (6200L / words.size).coerceAtLeast(140L)
                        for (match in words) {
                            if (generation != token || state.value.active) break
                            mutableState.update {
                                it.copy(spokenStart = match.range.first, spokenEnd = match.range.last + 1)
                            }
                            delay(stepMs)
                        }
                        if (generation == token && !state.value.active) {
                            mutableState.update { it.copy(phase = Phase.IDLE, spokenStart = -1, spokenEnd = -1) }
                        }
                    }
                    return@launch
                }
                if (generation != token || state.value.active) return@launch
                mutableState.update { it.copy(phase = Phase.SPEAKING, assistantText = script, spokenStart = -1, spokenEnd = -1) }
                output.speak(
                    script,
                    onDone = {
                        viewModelScope.launch {
                            if (generation == token && !state.value.active) {
                                mutableState.update { it.copy(phase = Phase.IDLE, spokenStart = -1, spokenEnd = -1) }
                            }
                        }
                    },
                    onFailure = {
                        viewModelScope.launch {
                            if (generation == token && !state.value.active) {
                                mutableState.update { it.copy(phase = Phase.IDLE, spokenStart = -1, spokenEnd = -1) }
                            }
                        }
                    },
                    onRange = { start, end ->
                        viewModelScope.launch {
                            if (generation == token && !state.value.active && state.value.phase == Phase.SPEAKING) {
                                mutableState.update { it.copy(spokenStart = start, spokenEnd = end) }
                            }
                        }
                    }
                )
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    /**
     * Triggered when the learner taps a specific word in the conversation history to enter
     * Interactive Pronunciation Mode. Plays the native TTS audio reference for the selected word.
     */
    fun selectWordForPractice(rawWord: String) {
        val cleanKey = PronunciationScorer.cleanWord(rawWord)
        if (cleanKey.isBlank()) return
        val displayWord = rawWord.trim { !it.isLetter() }.ifBlank { cleanKey }
        introduced = true
        generation++
        job?.cancel()
        input.stop()
        output.stop()

        val existingScore = state.value.wordScores[cleanKey]
        mutableState.update {
            it.copy(
                phase = Phase.IDLE,
                active = false,
                partial = "",
                level = 0f,
                spokenStart = -1,
                spokenEnd = -1,
                practiceWord = displayWord,
                practiceSpoken = "",
                practiceScore = existingScore,
                practicingRecording = false,
                issue = null,
                diagnostic = null
            )
        }
        playPracticeReference()
    }

    /**
     * Plays the native TTS audio reference for the currently selected `practiceWord`.
     */
    fun playPracticeReference() {
        val target = state.value.practiceWord ?: return
        generation++
        job?.cancel()
        input.stop()
        output.stop()
        val token = generation
        job = viewModelScope.launch {
            try {
                try {
                    output.prepare()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    return@launch
                }
                if (generation != token) return@launch
                mutableState.update { it.copy(phase = Phase.SPEAKING, practicingRecording = false) }
                output.speak(
                    target,
                    onDone = {
                        viewModelScope.launch {
                            if (generation == token) {
                                mutableState.update { it.copy(phase = Phase.IDLE) }
                            }
                        }
                    },
                    onFailure = {
                        viewModelScope.launch {
                            if (generation == token) {
                                mutableState.update { it.copy(phase = Phase.IDLE) }
                            }
                        }
                    }
                )
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    /**
     * Starts local Whisper speech recognition to score the learner's pronunciation of `practiceWord` (0-100%).
     */
    fun startPronunciationPractice() {
        val target = state.value.practiceWord ?: return
        introduced = true
        generation++
        job?.cancel()
        input.stop()
        output.stop()
        val token = generation
        mutableState.update {
            it.copy(
                phase = Phase.PREPARING,
                active = false,
                partial = "",
                level = 0f,
                spokenStart = -1,
                spokenEnd = -1,
                practicingRecording = true,
                issue = null,
                diagnostic = null
            )
        }
        job = viewModelScope.launch {
            try {
                try {
                    input.prepare()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    throw ChatFailure(Issue.MODEL)
                } catch (_: LinkageError) {
                    throw ChatFailure(Issue.MODEL)
                }
                if (generation != token) return@launch
                input.listen(
                    onPartial = { text ->
                        viewModelScope.launch {
                            if (generation == token && state.value.practicingRecording) {
                                mutableState.update { it.copy(practiceSpoken = text) }
                            }
                        }
                    },
                    onFinal = { text ->
                        viewModelScope.launch {
                            if (generation == token && state.value.practicingRecording) {
                                input.stop()
                                recordPronunciationAttempt(target, text)
                            }
                        }
                    },
                    onLevel = { level ->
                        viewModelScope.launch {
                            if (generation == token && state.value.practicingRecording) {
                                mutableState.update { it.copy(level = level) }
                            }
                        }
                    },
                    onFailure = {
                        viewModelScope.launch {
                            if (generation == token) fail(Issue.MICROPHONE)
                        }
                    },
                    onReady = {
                        viewModelScope.launch {
                            if (generation == token && state.value.practicingRecording) {
                                mutableState.update { it.copy(phase = Phase.LISTENING) }
                            }
                        }
                    },
                    onProcessing = {
                        viewModelScope.launch {
                            if (generation == token && state.value.practicingRecording) {
                                mutableState.update { it.copy(phase = Phase.TRANSCRIBING, level = 0f) }
                            }
                        }
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: ChatFailure) {
                fail(e.issue, e.diagnostic)
            }
        }
    }

    /**
     * Scores a spoken Whisper transcript against `word` (0..100%) and stores the result in `wordScores`
     * so the visual score indicator appears next to the word in the chat history.
     */
    fun recordPronunciationAttempt(word: String, spokenTranscript: String): Int {
        val cleanKey = PronunciationScorer.cleanWord(word)
        if (cleanKey.isBlank()) return 0
        val displayWord = word.trim { !it.isLetter() }.ifBlank { cleanKey }
        val score = PronunciationScorer.score(cleanKey, spokenTranscript)
        mutableState.update {
            it.copy(
                phase = Phase.IDLE,
                level = 0f,
                practicingRecording = false,
                practiceWord = displayWord,
                practiceSpoken = spokenTranscript.trim(),
                practiceScore = score,
                wordScores = it.wordScores + (cleanKey to score)
            )
        }
        return score
    }

    /**
     * Closes the interactive pronunciation overlay while keeping all 0-100% `wordScores` visible
     * next to practiced words in the chat history.
     */
    fun dismissPronunciationPractice() {
        if (state.value.practicingRecording) {
            generation++
            job?.cancel()
            input.stop()
            output.stop()
        }
        mutableState.update {
            it.copy(
                phase = if (it.practicingRecording) Phase.IDLE else it.phase,
                level = if (it.practicingRecording) 0f else it.level,
                practiceWord = null,
                practiceSpoken = "",
                practiceScore = null,
                practicingRecording = false
            )
        }
    }

    fun start() {
        introduced = true
        val savedScores = state.value.wordScores
        stop()
        if (!tutor.isConfigured) { fail(Issue.SETUP); return }
        conversation.clear()
        mutableState.value = ChatState(phase = Phase.PREPARING, active = true, wordScores = savedScores)
        val token = generation
        job = viewModelScope.launch {
            try {
                try { input.prepare() } catch (e: CancellationException) { throw e }
                catch (_: Exception) { throw ChatFailure(Issue.MODEL) }
                catch (_: LinkageError) { throw ChatFailure(Issue.MODEL) }
                try { output.prepare() } catch (e: CancellationException) { throw e }
                catch (_: Exception) { throw ChatFailure(Issue.TTS) }
                if (generation == token) listen()
            } catch (e: CancellationException) { throw e }
            catch (e: ChatFailure) { fail(e.issue, e.diagnostic) }
        }
    }

    private fun listen() {
        if (!state.value.active) return
        val token = generation
        mutableState.update { it.copy(phase = Phase.PREPARING, partial = "", level = 0f, spokenStart = -1, spokenEnd = -1) }
        input.listen(
            onPartial = { text -> viewModelScope.launch {
                if (generation == token && state.value.active &&
                    state.value.phase in setOf(Phase.PREPARING, Phase.LISTENING, Phase.TRANSCRIBING)
                ) {
                    mutableState.update { it.copy(phase = Phase.LISTENING, partial = text) }
                }
            } },
            onFinal = { text -> viewModelScope.launch {
                if (generation == token && state.value.active &&
                    state.value.phase in setOf(Phase.PREPARING, Phase.LISTENING, Phase.TRANSCRIBING)
                ) {
                    answer(text)
                }
            } },
            onLevel = { level -> viewModelScope.launch {
                if (generation == token && state.value.phase == Phase.LISTENING)
                    mutableState.update { it.copy(level = level) }
            } },
            onFailure = { viewModelScope.launch { if (generation == token) fail(Issue.MICROPHONE) } },
            onReady = { viewModelScope.launch {
                if (generation == token && state.value.active)
                    mutableState.update { it.copy(phase = Phase.LISTENING) }
            } },
            onProcessing = { viewModelScope.launch {
                if (generation == token && state.value.active)
                    mutableState.update { it.copy(phase = Phase.TRANSCRIBING, level = 0f) }
            } }
        )
    }

    private fun answer(text: String) {
        input.stop()
        conversation.addUser(text)
        mutableState.update { it.copy(phase = Phase.THINKING, userText = text, partial = "", level = 0f,
            spokenStart = -1, spokenEnd = -1, messages = conversation.snapshot()) }
        val token = generation
        job = viewModelScope.launch {
            try {
                val reply = tutor.reply(MODEL, conversation.snapshot())
                if (generation != token || !state.value.active) return@launch
                conversation.addModel(reply.text)
                mutableState.update { it.copy(
                    phase = Phase.SPEAKING, assistantText = reply.text,
                    spokenStart = -1, spokenEnd = -1,
                    messages = conversation.snapshot(),
                    inputTokens = it.inputTokens + reply.inputTokens,
                    outputTokens = it.outputTokens + reply.outputTokens,
                    estimatedUsd = it.estimatedUsd + reply.inputTokens * 0.10 / 1_000_000 +
                        reply.outputTokens * 0.40 / 1_000_000
                ) }
                output.speak(
                    reply.text,
                    onDone = { viewModelScope.launch { if (generation == token) listen() } },
                    onFailure = { viewModelScope.launch { if (generation == token) fail(Issue.TTS) } },
                    onRange = { start, end ->
                        viewModelScope.launch {
                            if (generation == token && state.value.phase == Phase.SPEAKING) {
                                mutableState.update { it.copy(spokenStart = start, spokenEnd = end) }
                            }
                        }
                    }
                )
            } catch (e: CancellationException) { throw e }
            catch (e: ChatFailure) { if (generation == token) fail(e.issue, e.diagnostic) }
            catch (_: Exception) { if (generation == token) fail(Issue.NETWORK) }
        }
    }

    /** One button mutes listening, resumes it, or interrupts the current reply. */
    fun microphone() {
        if (!state.value.active || state.value.phase == Phase.PREPARING) return
        generation++
        job?.cancel()
        input.stop(); output.stop()
        when (state.value.phase) {
            Phase.LISTENING -> mutableState.update { it.copy(phase = Phase.MUTED, partial = "", level = 0f, spokenStart = -1, spokenEnd = -1) }
            else -> {
                conversation.removePendingUser()
                mutableState.update { it.copy(messages = conversation.snapshot(), spokenStart = -1, spokenEnd = -1) }
                listen()
            }
        }
    }

    fun stop() {
        generation++
        job?.cancel(); job = null
        input.stop(); output.stop()
        mutableState.update {
            it.copy(
                phase = Phase.IDLE,
                active = false,
                partial = "",
                level = 0f,
                spokenStart = -1,
                spokenEnd = -1,
                practicingRecording = false,
                issue = null,
                diagnostic = null
            )
        }
    }
    fun fail(issue: Issue, diagnostic: ApiDiagnostic? = null) {
        stop()
        mutableState.update { it.copy(phase = Phase.ERROR, issue = issue, diagnostic = diagnostic) }
    }
    override fun onCleared() {
        stop(); input.close(); output.close(); tutor.close()
    }
    companion object { const val MODEL = "gemini-2.5-flash-lite" }
}
