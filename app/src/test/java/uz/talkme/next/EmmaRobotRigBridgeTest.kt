package uz.talkme.next.presentation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.talkme.next.domain.NativeEmmaPhase

class EmmaRobotRigBridgeTest {
    private val left = EmmaRobotRigBridge.LegBindPose(
        hipX = 100f, hipY = 240f, kneeX = 105f, kneeY = 320f,
        ankleX = 100f, ankleY = 400f, bendDirection = 1f
    )
    private val right = EmmaRobotRigBridge.LegBindPose(
        hipX = 160f, hipY = 240f, kneeX = 155f, kneeY = 320f,
        ankleX = 160f, ankleY = 400f, bendDirection = -1f
    )

    @Test fun solesStayPinnedWhileRobotMotionChanges() {
        for (index in 0..40) {
            val pose = EmmaRobotRigBridge.frame(
                index * .23f, NativeEmmaPhase.IDLE, 0f, left, right, 400f
            )
            assertEquals(400f, pose.leftLeg.ankleY, 0.001f)
            assertEquals(400f, pose.rightLeg.ankleY, 0.001f)
            assertEquals(100f, pose.leftLeg.ankleX, 0.001f)
            assertEquals(160f, pose.rightLeg.ankleX, 0.001f)
        }
    }

    @Test fun speakingPoseIsDrivenByNativeEmmaController() {
        val frame = EmmaRobotRigBridge.frame(1.2f, NativeEmmaPhase.SPEAKING,
            .8f, left, right, 400f)
        assertTrue(frame.pose.jawOpen > 0f)
        assertTrue(frame.pose.leftShoulderDeg != 0f || frame.pose.rightShoulderDeg != 0f)
    }
}
