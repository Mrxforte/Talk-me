package uz.talkme.next.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EmmaIdleSessionTest {
    @Test fun firstIdleGestureIsHairStroking() {
        val session = EmmaIdleSession()
        session.start(100000L)
        val pose = session.pose(102500L, NativeEmmaPhase.IDLE)
        assertEquals(EmmaIdleAction.HAIR_STROKE, EmmaIdleDirector.select(session.idleSeconds, 0L))
        assertTrue(pose.rightShoulderDeg < 0f)
        assertTrue(pose.rightElbowDeg > 0f)
    }

    @Test fun speakingResetsIdleAndCancelsYoga() {
        val session = EmmaIdleSession()
        session.start(0L)
        var t=0L
        while (t < 93000L) {
            t += 500L
            session.update(t, NativeEmmaPhase.IDLE)
        }
        assertTrue(session.idleSeconds >= 90f)
        val speaking = session.pose(t+100L, NativeEmmaPhase.SPEAKING, .8f)
        assertEquals(0f, session.idleSeconds, 0.0001f)
        assertTrue(speaking.jawOpen > 0f)
        session.update(t+200L, NativeEmmaPhase.IDLE)
        assertEquals(0f, session.idleSeconds, 0.0001f)
    }

    @Test fun pausedSessionDoesNotAccumulateIdleTime() {
        val session=EmmaIdleSession()
        session.start(0L)
        session.update(1000L, NativeEmmaPhase.IDLE)
        session.stop()
        session.start(100000L)
        session.update(100100L, NativeEmmaPhase.IDLE)
        assertTrue(session.idleSeconds < 2f)
    }
}
