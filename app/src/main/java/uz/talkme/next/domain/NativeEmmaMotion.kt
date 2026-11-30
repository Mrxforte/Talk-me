package uz.talkme.next.domain

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Kotlin-native, renderer-independent motion signals for a future rigged Emma.
 * Does NOT cut, distort, or replace her approved artwork.
 *
 * The rendering layer must provide real skinned meshes or deformation-ready assets.
 * One immutable pose per frame; no WebView or JavaScript dependency.
 */
data class NativeEmmaPose(
    val headPitchDeg: Float = 0f,
    val headRollDeg: Float = 0f,
    val headYawDeg: Float = 0f,
    val leftShoulderDeg: Float = 0f,
    val rightShoulderDeg: Float = 0f,
    val leftElbowDeg: Float = 0f,
    val rightElbowDeg: Float = 0f,
    val leftWristDeg: Float = 0f,
    val rightWristDeg: Float = 0f,
    val leftKneeDeg: Float = 0f,
    val rightKneeDeg: Float = 0f,
    val leftAnkleDeg: Float = 0f,
    val rightAnkleDeg: Float = 0f,
    val torsoLeanDeg: Float = 0f,
    val eyeClosure: Float = 0f,
    val browLift: Float = 0f,
    val smile: Float = 0f,
    val jawOpen: Float = 0f,
    val hairFollowDeg: Float = 0f,
    val gestureId: Int = 0
)

enum class NativeEmmaPhase { IDLE, SPEAKING, LISTENING }

enum class EmmaIdleAction {
    BREATHE, LOOK_AROUND, HAIR_STROKE, THINK, SHOULDER_STRETCH,
    YOGA_SIDE, WRIST_STRETCH, HEAD_TOUCH, BALANCE, GENTLE_SQUAT
}

/**
 * Brief waits use subtle daily gestures. Yoga is only permitted after 90
 * uninterrupted idle seconds and is interleaved with ordinary poses.
 * The calling screen resets idleSeconds to zero on speech/listening.
 */
object EmmaIdleDirector {
    const val YOGA_AFTER_SECONDS = 90f

    fun select(idleSeconds: Float, slot: Long, personaSeed: Int = 0): EmmaIdleAction {
        val safe = idleSeconds.coerceAtLeast(0f)
        val seed = Math.floorMod(personaSeed, 10)
        if (safe < YOGA_AFTER_SECONDS) {
            // First idle slot deliberately prioritizes the approved hair-stroking pose.
            if (slot == 0L && safe < 5.4f) return EmmaIdleAction.HAIR_STROKE
            val everyday = arrayOf(
                EmmaIdleAction.BREATHE, EmmaIdleAction.LOOK_AROUND,
                EmmaIdleAction.HAIR_STROKE, EmmaIdleAction.THINK,
                EmmaIdleAction.SHOULDER_STRETCH, EmmaIdleAction.WRIST_STRETCH,
                EmmaIdleAction.HEAD_TOUCH
            )
            return everyday[Math.floorMod(slot + seed.toLong(), everyday.size.toLong()).toInt()]
        }
        val longWaitSlot = ((safe - YOGA_AFTER_SECONDS) / 5.4f).toLong()
        if (longWaitSlot % 4L == 0L) return EmmaIdleAction.YOGA_SIDE
        if (longWaitSlot % 4L == 1L) return EmmaIdleAction.BALANCE
        if (longWaitSlot % 4L == 2L) return EmmaIdleAction.GENTLE_SQUAT
        return EmmaIdleAction.HAIR_STROKE
    }
}

/**
 * Ten authored motion families, ten distinct phase/amplitude/side variants each.
 * These are 100 procedural variations, not motion captured clips.
 */
object NativeEmmaMotion {
    const val VARIANTS = 100
    private const val SLOT_SECONDS = 5.4f
    private fun wave(time: Float, speed: Float = 1f): Float =
        sin((time * speed * 2f * PI).toDouble()).toFloat()
    private fun clamp(value: Float, min: Float, max: Float) = value.coerceIn(min, max)

    fun gestureFor(slot: Long, seed: Int = 0): Int {
        val safeSlot = Math.floorMod(slot, 100L).toInt()
        val offset = Math.floorMod(seed, 100)
        return (safeSlot * 37 + offset) % VARIANTS
    }

    /** Deterministic function; calling it twice with identical arguments gives identical poses. */
    fun frame(seconds: Float, phase: NativeEmmaPhase, soundLevel: Float = 0f,
              personaSeed: Int = 0, senior: Boolean = false,
              idleSeconds: Float = seconds): NativeEmmaPose {
        val time = seconds.coerceAtLeast(0f)
        val motionTime = if (phase == NativeEmmaPhase.IDLE) idleSeconds.coerceAtLeast(0f) else time
        val slot = (motionTime / SLOT_SECONDS).toLong()
        val id = gestureFor(slot, personaSeed)
        val cycle = motionTime % SLOT_SECONDS / SLOT_SECONDS
        val envelope = sin((PI * cycle).toDouble()).toFloat().let { it * it }
        val age = if (senior) .52f else 1f
        val variant = (id / 10) / 9f
        val side = if ((id / 10) % 2 == 0) 1f else -1f
        val strength = (.55f + variant * .45f) * envelope * age
        val breath = wave(time, .31f) * .55f
        // Controls are expressed in joint angles, never a whole-image translation.
        val idle = if (phase == NativeEmmaPhase.IDLE) strength else 0f
        val speech = if (phase == NativeEmmaPhase.SPEAKING)
            (0.25f + clamp(soundLevel, 0f, 1f) * .75f) else 0f
        val listening = phase == NativeEmmaPhase.LISTENING
        val action = EmmaIdleDirector.select(idleSeconds, slot, personaSeed)
        val family = action.ordinal
        var left = 0f; var right = 0f; var leftElbow = 0f; var rightElbow = 0f
        var kneeL = 0f; var kneeR = 0f; var torso = breath; var wristL = 0f
        var wristR = 0f; var head = 0f
        if (phase == NativeEmmaPhase.IDLE) {
            when (family) {
                0 -> { /* quiet breathing */ }
                1 -> { head = side * 7f * idle }
                2 -> { right = -63f * idle; rightElbow = 42f * idle; wristR = 10f * idle } // hair
                3 -> { left = -56f * idle; leftElbow = 55f * idle } // thoughtful
                4 -> { left = 15f * idle; right = -16f * idle; torso = 5f * idle }
                5 -> { left = -29f * idle; right = 24f * idle; torso = side * 8f * idle; kneeL = 5f * idle; kneeR = 5f * idle } // yoga
                6 -> { left = 12f * idle; right = -12f * idle; wristL = 8f * idle }
                7 -> { head = -8f * idle; rightElbow = 28f * idle }
                8 -> { kneeL = 13f * idle; kneeR = 6f * idle; torso = side * 2f * idle }
                else -> { kneeL = 7f * idle; kneeR = 9f * idle; left = 9f * idle }
            }
        } else if (phase == NativeEmmaPhase.SPEAKING) {
            val beat = ((time / 2.8f).toInt() + personaSeed).let { Math.floorMod(it, 4) }
            left = when (beat) { 1 -> -17f; 3 -> 14f; else -> 2f } * speech
            right = when (beat) { 0 -> -34f; 2 -> -20f; else -> 5f } * speech
            leftElbow = 18f * speech
            rightElbow = 12f * speech
            head = wave(time, .55f) * 3f * speech
        } else if (listening) head = wave(time, .18f) * 3f
        val blink = if (wave(time + personaSeed * .17f, .21f) > .985f) .94f else 0f
        val roll = head + wave(time, .12f) * 1.5f * age
        return NativeEmmaPose(
            headPitchDeg = if (listening) 2f else 0f,
            headRollDeg = roll,
            headYawDeg = side * 2f * idle,
            leftShoulderDeg = left,
            rightShoulderDeg = right,
            leftElbowDeg = leftElbow,
            rightElbowDeg = rightElbow,
            leftWristDeg = wristL,
            rightWristDeg = wristR,
            leftKneeDeg = kneeL,
            rightKneeDeg = kneeR,
            leftAnkleDeg = -kneeL * .25f,
            rightAnkleDeg = -kneeR * .25f,
            torsoLeanDeg = torso,
            eyeClosure = blink,
            browLift = if (listening) .18f else speech * .2f,
            smile = if (phase == NativeEmmaPhase.SPEAKING) .35f else .18f,
            jawOpen = clamp(soundLevel, 0f, 1f) * speech,
            hairFollowDeg = -roll * .4f,
            gestureId = id
        )
    }
}
