package uz.talkme.next.domain

import kotlin.math.absoluteValue
import java.util.Locale

/**
 * 100 deterministic expression variants: 20 emotion families × 5 strength levels.
 * This is a reusable 2.5D expression controller, not 100 captured/rigged 3D performances.
 */
enum class EmotionFamily {
    NEUTRAL, HAPPY, JOY, EXCITED, ENCOURAGING, PROUD, CURIOUS, INTERESTED,
    THINKING, FOCUSED, SURPRISED, AMAZED, EMPATHETIC, CALM, PLAYFUL, CONFIDENT,
    CONCERNED, CONFUSED, SAD, DETERMINED
}

enum class IdleGesture {
    BREATHE, LOOK_AROUND, HAIR_FIX, HEAD_TOUCH, STRETCH, YOGA_SIDE,
    SHOULDER_ROLL, HAND_WAVE, WRIST_STRETCH, THOUGHTFUL
}

enum class Viseme { REST, A, E, I, O, U, F_V, M_B_P, L, S_Z, TH, W_R }

data class AvatarPose(
    val emotionIndex: Int,
    val family: EmotionFamily,
    val intensity: Float,
    val smile: Float,
    val browLift: Float,
    val browTilt: Float,
    val eyeOpen: Float,
    val headTilt: Float,
    val headYaw: Float,
    val leftArm: Float,
    val rightArm: Float,
    val kneeBend: Float,
    val fingerCurl: Float,
    val hairSway: Float,
    val viseme: Viseme = Viseme.REST,
    val idleGesture: IdleGesture = IdleGesture.BREATHE
)

/**
 * Pure domain animation decisions. Android rendering is handled by TutorAvatarStage,
 * while the original robot's existing view remains unchanged.
 */
object TutorEmotionEngine {
    const val PRESET_COUNT = 100
    val gestures: List<IdleGesture> = IdleGesture.entries.toList()

    fun preset(index: Int): AvatarPose {
        val safe = index.coerceIn(0, PRESET_COUNT - 1)
        val family = EmotionFamily.entries[safe / 5]
        val intensity = (safe % 5 + 1) / 5f
        val happy = family in setOf(EmotionFamily.HAPPY, EmotionFamily.JOY,
            EmotionFamily.EXCITED, EmotionFamily.ENCOURAGING, EmotionFamily.PROUD,
            EmotionFamily.PLAYFUL, EmotionFamily.CONFIDENT)
        val calm = family in setOf(EmotionFamily.CALM, EmotionFamily.NEUTRAL,
            EmotionFamily.EMPATHETIC)
        val concerned = family in setOf(EmotionFamily.CONCERNED, EmotionFamily.SAD,
            EmotionFamily.CONFUSED)
        val curious = family in setOf(EmotionFamily.CURIOUS, EmotionFamily.INTERESTED,
            EmotionFamily.THINKING, EmotionFamily.SURPRISED, EmotionFamily.AMAZED)
        val smile = when {
            happy -> .42f + intensity * .48f
            concerned -> -.12f - intensity * .28f
            calm -> .14f + intensity * .12f
            else -> .12f + intensity * .18f
        }
        val browLift = when {
            curious -> intensity * .8f
            concerned -> -intensity * .55f
            happy -> intensity * .4f
            else -> intensity * .1f
        }
        return AvatarPose(
            emotionIndex = safe,
            family = family,
            intensity = intensity,
            smile = smile,
            browLift = browLift,
            browTilt = when {
                concerned -> -intensity * .45f
                family == EmotionFamily.FOCUSED || family == EmotionFamily.DETERMINED -> intensity * .6f
                curious -> intensity * .2f
                else -> 0f
            },
            eyeOpen = when (family) {
                EmotionFamily.CALM -> .65f
                EmotionFamily.SURPRISED, EmotionFamily.AMAZED -> 1f + intensity * .28f
                EmotionFamily.SAD -> .78f
                else -> 1f
            },
            headTilt = when (family) {
                EmotionFamily.CURIOUS, EmotionFamily.THINKING -> -4f - 9f * intensity
                EmotionFamily.PLAYFUL -> 5f + 8f * intensity
                EmotionFamily.CONCERNED -> 4f * intensity
                else -> (safe % 3 - 1) * 3f * intensity
            },
            headYaw = if (curious) 5f * intensity else 0f,
            leftArm = if (happy) 3f + intensity * 22f else if (curious) 7f * intensity else 0f,
            rightArm = if (family == EmotionFamily.EXCITED || family == EmotionFamily.ENCOURAGING) -20f * intensity else 0f,
            kneeBend = if (family == EmotionFamily.PLAYFUL) .09f * intensity else 0f,
            fingerCurl = if (family == EmotionFamily.THINKING) .8f * intensity else .2f * intensity,
            hairSway = if (family == EmotionFamily.EXCITED) intensity else .2f * intensity
        )
    }

    fun idleGesture(slot: Long, avatarSeed: Int = 0): IdleGesture {
        val offset = (avatarSeed.toLong().absoluteValue % gestures.size).toInt()
        return gestures[((slot % gestures.size + gestures.size) % gestures.size).toInt()
            .let { (it + offset) % gestures.size }]
    }

    /** Low-cost word-shape approximation, NOT a phoneme alignment model. */
    fun visemeFor(text: String): Viseme {
        val word = text.trim().lowercase(Locale.ROOT)
        if (word.isEmpty()) return Viseme.REST
        return when {
            word.startsWith("th") -> Viseme.TH
            word.startsWith("f") || word.startsWith("v") -> Viseme.F_V
            word.startsWith("m") || word.startsWith("b") || word.startsWith("p") -> Viseme.M_B_P
            word.startsWith("w") || word.startsWith("r") -> Viseme.W_R
            word.startsWith("l") -> Viseme.L
            word.startsWith("s") || word.startsWith("z") -> Viseme.S_Z
            word.contains('o') -> Viseme.O
            word.contains('u') -> Viseme.U
            word.contains('e') -> Viseme.E
            word.contains('i') -> Viseme.I
            word.contains('a') -> Viseme.A
            else -> Viseme.REST
        }
    }

    fun emotionForUtterance(text: String, speaking: Boolean): Int {
        val t = text.lowercase(Locale.ROOT)
        val family = when {
            t.contains("congrat") || t.contains("well done") -> EmotionFamily.PROUD
            t.contains("great job") || t.contains("excellent") -> EmotionFamily.ENCOURAGING
            t.contains("sorry") || t.contains("difficult") -> EmotionFamily.EMPATHETIC
            t.contains("wow") || t.contains("amazing") -> EmotionFamily.AMAZED
            t.contains("!") -> EmotionFamily.EXCITED
            t.contains("?") -> EmotionFamily.CURIOUS
            speaking -> EmotionFamily.HAPPY
            else -> EmotionFamily.CALM
        }
        return family.ordinal * 5 + 2
    }
}
