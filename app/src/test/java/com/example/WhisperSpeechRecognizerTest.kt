package com.example

import com.example.core.speech.WhisperModelManager
import com.example.core.speech.WhisperSpeechRecognizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class WhisperSpeechRecognizerTest {

    private val context by lazy { RuntimeEnvironment.getApplication() }
    private val modelManager by lazy { WhisperModelManager(context) }
    private val recognizer by lazy { WhisperSpeechRecognizer(modelManager) }

    @Test
    fun `deduplicateOverlap removes duplicate trailing and leading words`() {
        val prev = "hello my name"
        val curr = "name is Azamat"
        val merged = recognizer.deduplicateOverlap(prev, curr)
        assertEquals("hello my name is Azamat", merged)
    }

    @Test
    fun `deduplicateOverlap handles multi word overlap`() {
        val prev = "I went to the market"
        val curr = "to the market yesterday"
        val merged = recognizer.deduplicateOverlap(prev, curr)
        assertEquals("I went to the market yesterday", merged)
    }

    @Test
    fun `deduplicateOverlap handles non overlapping speech chunks`() {
        val prev = "Good morning"
        val curr = "how are you"
        val merged = recognizer.deduplicateOverlap(prev, curr)
        assertEquals("Good morning how are you", merged)
    }

    @Test
    fun `cleanTranscriptText removes special bracket tags and trims whitespace`() {
        val raw = "  [MUSIC] Hello [NOISE] world  "
        val cleaned = recognizer.cleanTranscriptText(raw)
        assertEquals("Hello world", cleaned)
    }

    @Test
    fun `cleanTranscriptText preserves learner grammatical errors verbatim`() {
        val learnerSpeechWithMistakes = "Yesterday I go to school and I buys apples."
        val cleaned = recognizer.cleanTranscriptText(learnerSpeechWithMistakes)
        assertEquals("Yesterday I go to school and I buys apples.", cleaned)
    }

    @Test
    fun `modelManager reports not downloaded when file does not exist`() {
        assertFalse(modelManager.isModelDownloaded())
    }
}
