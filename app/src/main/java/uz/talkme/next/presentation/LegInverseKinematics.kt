package uz.talkme.next.presentation

import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Analytical 2-bone Inverse Kinematics (IK) solver for the TalkMe 3D robot legs.
 * Solves hip and knee joint angles and exact knee world coordinates so that each foot
 * sole target `(ankleTargetX, ankleTargetY)` remains pinned to the classroom floor plane
 * `floorY` without floating or sliding when the pelvis sways, breathes, crouches, or walks.
 */
internal object LegInverseKinematics {

    data class ChainSolution(
        val hipX: Float,
        val hipY: Float,
        val kneeX: Float,
        val kneeY: Float,
        val ankleX: Float,
        val ankleY: Float,
        val thighRotationDeg: Float,
        val shinRotationDeg: Float
    )

    /**
     * Solves a 2-segment limb from `(hipX, hipY)` to `(targetAnkleX, targetAnkleY)`.
     *
     * @param hipX Current world X of the hip joint (moves with pelvis sway/walk).
     * @param hipY Current world Y of the hip joint (moves with pelvis crouch/breath).
     * @param targetAnkleX World X where the foot sole is anchored on the classroom floor.
     * @param targetAnkleY World Y where the foot sole is anchored (`<= floorY`).
     * @param restHipX Neutral rest world X of the hip joint in the bind pose.
     * @param restHipY Neutral rest world Y of the hip joint in the bind pose.
     * @param restKneeX Neutral rest world X of the knee joint in the bind pose.
     * @param restKneeY Neutral rest world Y of the knee joint in the bind pose.
     * @param restAnkleX Neutral rest world X of the ankle/sole in the bind pose.
     * @param restAnkleY Neutral rest world Y of the ankle/sole in the bind pose.
     * @param bendDirection `+1f` or `-1f` selecting outward/forward anatomical knee bend direction.
     */
    fun solve(
        hipX: Float,
        hipY: Float,
        targetAnkleX: Float,
        targetAnkleY: Float,
        restHipX: Float,
        restHipY: Float,
        restKneeX: Float,
        restKneeY: Float,
        restAnkleX: Float,
        restAnkleY: Float,
        bendDirection: Float
    ): ChainSolution {
        val l1 = hypot(restKneeX - restHipX, restKneeY - restHipY).coerceAtLeast(1f)
        val l2 = hypot(restAnkleX - restKneeX, restAnkleY - restKneeY).coerceAtLeast(1f)

        val restThighAngle = atan2(restKneeY - restHipY, restKneeX - restHipX)
        val restShinAngle = atan2(restAnkleY - restKneeY, restAnkleX - restKneeX)

        val dx = targetAnkleX - hipX
        val dy = targetAnkleY - hipY
        val rawDist = hypot(dx, dy)
        val minReach = kotlin.math.abs(l1 - l2) + 0.5f
        val maxReach = (l1 + l2) * 0.9995f
        val dist = rawDist.coerceIn(minReach, maxReach)

        val baseAngle = atan2(dy, dx)
        val cosHipOffset = ((l1 * l1 + dist * dist - l2 * l2) / (2f * l1 * dist)).coerceIn(-1f, 1f)
        val hipOffset = acos(cosHipOffset)

        val solvedThighAngle = baseAngle + bendDirection * hipOffset
        val kneeX = hipX + l1 * cos(solvedThighAngle)
        val kneeY = hipY + l1 * sin(solvedThighAngle)

        // Pin the ankle strictly to the requested floor target so the boot sole never floats!
        val solvedShinAngle = atan2(targetAnkleY - kneeY, targetAnkleX - kneeX)

        val thighDeg = Math.toDegrees((solvedThighAngle - restThighAngle).toDouble()).toFloat()
        val shinDeg = Math.toDegrees((solvedShinAngle - restShinAngle).toDouble()).toFloat()

        return ChainSolution(
            hipX = hipX,
            hipY = hipY,
            kneeX = kneeX,
            kneeY = kneeY,
            ankleX = targetAnkleX,
            ankleY = targetAnkleY,
            thighRotationDeg = thighDeg,
            shinRotationDeg = shinDeg
        )
    }
}
