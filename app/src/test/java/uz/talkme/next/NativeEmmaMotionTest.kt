package uz.talkme.next.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeEmmaMotionTest {
    @Test fun hundredVariationsCoverAllIdsWithoutRepeatingInFirstCycle() {
        val ids = (0L until 100L).map { NativeEmmaMotion.gestureFor(it, 7) }
        assertEquals(100, ids.distinct().size)
        assertTrue(ids.all { it in 0 until NativeEmmaMotion.VARIANTS })
    }

    @Test fun deterministicForSameInputs() {
        val a = NativeEmmaMotion.frame(8.5f, NativeEmmaPhase.IDLE, personaSeed = 12)
        assertEquals(a, NativeEmmaMotion.frame(8.5f, NativeEmmaPhase.IDLE, personaSeed = 12))
    }

    @Test fun speakingControlsJawAndDoesNotMoveWholeImage() {
        val speaking = NativeEmmaMotion.frame(2.1f, NativeEmmaPhase.SPEAKING, .8f)
        val idle = NativeEmmaMotion.frame(2.1f, NativeEmmaPhase.IDLE, 0f)
        assertTrue(speaking.jawOpen > idle.jawOpen)
        assertTrue(speaking.leftShoulderDeg != 0f || speaking.rightShoulderDeg != 0f)
    }

    @Test fun allJointAndBlendshapeValuesRemainBounded() {
        for (phase in NativeEmmaPhase.entries) {
            for (frameIndex in 0..1000) {
                val pose = NativeEmmaMotion.frame(frameIndex * .1f, phase, .85f, 5)
                assertTrue(pose.leftKneeDeg in 0f..20f)
                assertTrue(pose.rightKneeDeg in 0f..20f)
                assertTrue(pose.jawOpen in 0f..1f)
                assertTrue(pose.eyeClosure in 0f..1f)
                assertTrue(kotlin.math.abs(pose.headRollDeg) < 25f)
            }
        }
    }

    @Test fun seniorsHaveGentlerIdleRange() {
        val young = NativeEmmaMotion.frame(12.2f, NativeEmmaPhase.IDLE, personaSeed = 10)
        val older = NativeEmmaMotion.frame(12.2f, NativeEmmaPhase.IDLE, personaSeed = 10, senior = true)
        assertTrue(kotlin.math.abs(older.leftShoulderDeg) <= kotlin.math.abs(young.leftShoulderDeg))
        assertTrue(kotlin.math.abs(older.rightShoulderDeg) <= kotlin.math.abs(young.rightShoulderDeg))
    }
}
