package uz.talkme.next.presentation

import uz.talkme.next.domain.NativeEmmaMotion
import uz.talkme.next.domain.NativeEmmaPhase
import uz.talkme.next.domain.NativeEmmaPose

/**
 * Maps the EXISTING robot kinematics into Emma's Kotlin-native motion controls.
 *
 * This adapter returns animation data only. It deliberately does not render
 * Emma's approved image as a rigid swaying bitmap or use the SVG/WebView rig.
 * A seam-free rigged visual asset is still required to draw this pose.
 */
internal object EmmaRobotRigBridge {
    data class LegBindPose(
        val hipX: Float, val hipY: Float,
        val kneeX: Float, val kneeY: Float,
        val ankleX: Float, val ankleY: Float,
        val bendDirection: Float
    )

    data class LegFrame(
        val thighRotationDeg: Float,
        val shinRotationDeg: Float,
        val kneeX: Float,
        val kneeY: Float,
        val ankleX: Float,
        val ankleY: Float
    )

    data class Frame(
        val pose: NativeEmmaPose,
        val leftLeg: LegFrame,
        val rightLeg: LegFrame,
        val leftArmRaised: Boolean,
        val rightArmRaised: Boolean
    )

    /** Reuse robot floor-anchored 2-bone IK, not a rotating whole-leg photograph. */
    private fun solveLeg(bind: LegBindPose, pelvisX: Float, pelvisY: Float,
                         footTargetX: Float, floorY: Float): LegFrame {
        val result = LegInverseKinematics.solve(
            hipX = bind.hipX + pelvisX,
            hipY = bind.hipY + pelvisY,
            targetAnkleX = footTargetX,
            targetAnkleY = floorY,
            restHipX = bind.hipX,
            restHipY = bind.hipY,
            restKneeX = bind.kneeX,
            restKneeY = bind.kneeY,
            restAnkleX = bind.ankleX,
            restAnkleY = bind.ankleY,
            bendDirection = bind.bendDirection
        )
        return LegFrame(
            result.thighRotationDeg, result.shinRotationDeg,
            result.kneeX, result.kneeY, result.ankleX, result.ankleY
        )
    }

    /**
     * @param floorY screen-space ground contact for both soles.
     * @param left and right neutral anatomical joint coordinates of Emma.
     * These coordinates MUST be measured from the final rig; do not reuse the
     * robot's pixel joints on a different body.
     */
    fun frame(seconds: Float, phase: NativeEmmaPhase, audioLevel: Float,
              left: LegBindPose, right: LegBindPose, floorY: Float,
              personaSeed: Int = 0): Frame {
        val robot = TutorCharacterView.computeIdleRandomVariation(seconds)
        val base = NativeEmmaMotion.frame(seconds, phase, audioLevel, personaSeed)
        val isIdle = phase == NativeEmmaPhase.IDLE
        val shift = if (isIdle) robot.pelvisShiftXFraction * (right.hipX - left.hipX) * 2f else 0f
        // The original robot's squash is specified as a fraction of leg length.
        val averageLegLength = ((left.ankleY - left.hipY) + (right.ankleY - right.hipY)) * .5f
        val dip = if (isIdle) robot.squatCompress * averageLegLength else 0f
        val leftResult = solveLeg(left, shift, dip, left.ankleX, floorY)
        val rightResult = solveLeg(right, shift, dip, right.ankleX, floorY)
        val pose = if (isIdle) base.copy(
            headRollDeg = (base.headRollDeg + robot.headRollOffsetDeg * .35f).coerceIn(-12f, 12f),
            torsoLeanDeg = (base.torsoLeanDeg + robot.torsoTiltOffsetDeg * .3f).coerceIn(-12f, 12f)
        ) else base
        return Frame(
            pose = pose,
            leftLeg = leftResult,
            rightLeg = rightResult,
            leftArmRaised = isIdle && robot.idleLeftArmRaiseTarget > .5f,
            rightArmRaised = isIdle && robot.idleRightArmRaiseTarget > .5f
        )
    }
}
