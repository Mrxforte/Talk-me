package uz.talkme.next

import org.junit.Assert.*
import org.junit.Test
import uz.talkme.next.domain.*

class TutorEmotionEngineTest {
    @Test fun includesOneHundredValidMoodsInTwentyFamilies() {
        val presets = (0 until 100).map(TutorEmotionEngine::preset)
        assertEquals(100, presets.distinctBy { it.emotionIndex }.size)
        assertEquals(20, presets.map { it.family }.distinct().size)
        assertTrue(presets.all { it.intensity in .2f..1f })
        assertEquals(EmotionFamily.NEUTRAL, TutorEmotionEngine.preset(-3).family)
        assertEquals(EmotionFamily.DETERMINED, TutorEmotionEngine.preset(300).family)
    }
    @Test fun idleSchedulerIncludesRealActivitiesAndIsDeterministic() {
        assertTrue(TutorEmotionEngine.gestures.contains(IdleGesture.HAIR_FIX))
        assertTrue(TutorEmotionEngine.gestures.contains(IdleGesture.HEAD_TOUCH))
        assertTrue(TutorEmotionEngine.gestures.contains(IdleGesture.YOGA_SIDE))
        assertEquals(TutorEmotionEngine.idleGesture(10, 4), TutorEmotionEngine.idleGesture(10, 4))
        assertEquals(10, (0L..9L).map { TutorEmotionEngine.idleGesture(it) }.distinct().size)
    }
    @Test fun wordShapesDriveApproximateVisemeSelection() {
        assertEquals(Viseme.M_B_P, TutorEmotionEngine.visemeFor("Make"))
        assertEquals(Viseme.TH, TutorEmotionEngine.visemeFor("Thanks"))
        assertEquals(Viseme.O, TutorEmotionEngine.visemeFor("Hello"))
        assertEquals(Viseme.REST, TutorEmotionEngine.visemeFor(""))
    }
    @Test fun naturalDialogueChoosesAppropriateBaseMood() {
        assertEquals(EmotionFamily.CURIOUS,
            TutorEmotionEngine.preset(TutorEmotionEngine.emotionForUtterance("Are you ready?", true)).family)
        assertEquals(EmotionFamily.ENCOURAGING,
            TutorEmotionEngine.preset(TutorEmotionEngine.emotionForUtterance("Great job!", true)).family)
    }
}
