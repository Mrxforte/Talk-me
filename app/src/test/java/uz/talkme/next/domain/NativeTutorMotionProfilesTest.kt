package uz.talkme.next.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeTutorMotionProfilesTest {
    @Test fun allTwentyNonRobotTutorsHaveExactlyOneProfile() {
        val expected = TutorCatalog.items.filterNot { it.isOriginal }.map { it.id }.toSet()
        assertEquals(20, expected.size)
        assertEquals(expected, NativeTutorMotionProfiles.all.map { it.id }.toSet())
        assertEquals(20, NativeTutorMotionProfiles.all.size)
    }

    @Test fun emmaFirstIdlesByTuckingHair() {
        val profile = NativeTutorMotionProfiles.forAvatar(TutorCatalog.byId("emma"))
        assertEquals(TutorEverydayGesture.HAIR_TUCK,
            NativeTutorMotionProfiles.idleGesture(profile, 2f, 0L))
        val pose = NativeTutorMotionProfiles.pose(profile, 2f,
            NativeEmmaPhase.IDLE, 0f, 2f)
        assertTrue(pose.rightShoulderDeg < 0f)
        assertTrue(pose.rightElbowDeg > 0f)
    }

    @Test fun onlyLongWaitingAllowedCharactersDoYoga() {
        val grandma = NativeTutorMotionProfiles.forAvatar(TutorCatalog.byId("grandma"))
        val coach = NativeTutorMotionProfiles.forAvatar(TutorCatalog.byId("coach"))
        assertFalse(grandma.yogaAllowed)
        assertEquals(TutorEverydayGesture.YOGA_SIDE,
            NativeTutorMotionProfiles.idleGesture(coach, 90f, 16L))
        assertTrue(NativeTutorMotionProfiles.idleGesture(grandma, 90f, 16L) !=
            TutorEverydayGesture.YOGA_SIDE)
    }

    @Test fun olderTutorsUseGentlerAmplitudes() {
        val grandma = NativeTutorMotionProfiles.forAvatar(TutorCatalog.byId("grandma"))
        val coach = NativeTutorMotionProfiles.forAvatar(TutorCatalog.byId("coach"))
        assertTrue(grandma.ageScale < coach.ageScale)
    }
}
