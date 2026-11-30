package uz.talkme.next

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.talkme.next.domain.EmmaIdleAction
import uz.talkme.next.domain.EmmaIdleDirector
import uz.talkme.next.domain.NativeEmmaMotion
import uz.talkme.next.domain.NativeEmmaPhase

class EmmaIdleDirectorTest {
    @Test fun yogaNeverAppearsDuringShortWaits() {
        for (slot in 0L..200L) {
            val action = EmmaIdleDirector.select(89.9f, slot, 7)
            assertNotEquals(EmmaIdleAction.YOGA_SIDE, action)
            assertNotEquals(EmmaIdleAction.GENTLE_SQUAT, action)
        }
    }

    @Test fun yogaAppearsDuringLongWaitButNotContinuously() {
        assertEquals(EmmaIdleAction.YOGA_SIDE, EmmaIdleDirector.select(90f, 17L))
        assertEquals(EmmaIdleAction.BALANCE, EmmaIdleDirector.select(95.4f, 18L))
        assertEquals(EmmaIdleAction.GENTLE_SQUAT, EmmaIdleDirector.select(100.8f, 19L))
        assertEquals(EmmaIdleAction.HAIR_STROKE, EmmaIdleDirector.select(106.2f, 20L))
    }

    @Test fun speechOverridesIdleYogaAndControlsJaw() {
        val speaking = NativeEmmaMotion.frame(100f, NativeEmmaPhase.SPEAKING, .8f, idleSeconds = 100f)
        assertTrue(speaking.jawOpen > 0f)
        val freshIdle = EmmaIdleDirector.select(0f, 0L)
        assertNotEquals(EmmaIdleAction.YOGA_SIDE, freshIdle)
    }
}
