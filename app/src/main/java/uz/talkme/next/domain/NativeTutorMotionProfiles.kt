package uz.talkme.next.domain

/**
 * Personality-specific Kotlin motion mapping for the 20 non-robot tutors.
 * Builds on Emma's native joint signals; these are motion instructions, not
 * substitute artwork or a working character renderer.
 */
enum class TutorMotionStyle {
    TEACHER, CONVERSATION, SENIOR, ACADEMIC, MEDICAL, AVIATION,
    TECHNOLOGY, COOKING, TRAVEL, TEEN, BUSINESS, CREATIVE, SCIENCE,
    MUSIC, FITNESS, SPACE, MASCOT
}

enum class TutorEverydayGesture {
    HAIR_TUCK, LOOK_AROUND, THOUGHTFUL, OPEN_PALM, WRIST_ROLL,
    GLASSES_ADJUST, CHECK_NOTES, SALUTE, EXPLAIN, SHOULDER_RELAX,
    BALANCE, GENTLE_STRETCH, YOGA_SIDE
}

data class TutorMotionProfile(
    val id: String,
    val style: TutorMotionStyle,
    val ageScale: Float,
    val gestures: List<TutorEverydayGesture>,
    val yogaAllowed: Boolean
)

/** Lookup is based on stable catalog IDs; no role/name string parsing in the renderer. */
object NativeTutorMotionProfiles {
    private fun profile(id: String, style: TutorMotionStyle, ageScale: Float = 1f,
                        yogaAllowed: Boolean = true,
                        vararg gestures: TutorEverydayGesture) =
        TutorMotionProfile(id, style, ageScale, gestures.toList(), yogaAllowed)

    val all = listOf(
        profile("emma", TutorMotionStyle.TEACHER, gestures = *arrayOf(TutorEverydayGesture.HAIR_TUCK, TutorEverydayGesture.LOOK_AROUND, TutorEverydayGesture.OPEN_PALM)),
        profile("noah", TutorMotionStyle.CONVERSATION, gestures = *arrayOf(TutorEverydayGesture.OPEN_PALM, TutorEverydayGesture.SHOULDER_RELAX, TutorEverydayGesture.LOOK_AROUND)),
        profile("grandma", TutorMotionStyle.SENIOR, .48f, false, TutorEverydayGesture.THOUGHTFUL, TutorEverydayGesture.GENTLE_STRETCH, TutorEverydayGesture.LOOK_AROUND),
        profile("professor", TutorMotionStyle.ACADEMIC, .75f, false, TutorEverydayGesture.GLASSES_ADJUST, TutorEverydayGesture.CHECK_NOTES, TutorEverydayGesture.EXPLAIN),
        profile("doctor", TutorMotionStyle.MEDICAL, .8f, false, TutorEverydayGesture.CHECK_NOTES, TutorEverydayGesture.THOUGHTFUL, TutorEverydayGesture.OPEN_PALM),
        profile("pilot", TutorMotionStyle.AVIATION, 1f, false, TutorEverydayGesture.SALUTE, TutorEverydayGesture.LOOK_AROUND, TutorEverydayGesture.SHOULDER_RELAX),
        profile("developer", TutorMotionStyle.TECHNOLOGY, gestures = *arrayOf(TutorEverydayGesture.WRIST_ROLL, TutorEverydayGesture.THOUGHTFUL, TutorEverydayGesture.OPEN_PALM)),
        profile("chef", TutorMotionStyle.COOKING, gestures = *arrayOf(TutorEverydayGesture.WRIST_ROLL, TutorEverydayGesture.OPEN_PALM, TutorEverydayGesture.CHECK_NOTES)),
        profile("traveler", TutorMotionStyle.TRAVEL, gestures = *arrayOf(TutorEverydayGesture.LOOK_AROUND, TutorEverydayGesture.OPEN_PALM, TutorEverydayGesture.GENTLE_STRETCH)),
        profile("grandpa", TutorMotionStyle.SENIOR, .48f, false, TutorEverydayGesture.THOUGHTFUL, TutorEverydayGesture.LOOK_AROUND, TutorEverydayGesture.GENTLE_STRETCH),
        profile("teen", TutorMotionStyle.TEEN, 1.1f, true, TutorEverydayGesture.SHOULDER_RELAX, TutorEverydayGesture.OPEN_PALM, TutorEverydayGesture.LOOK_AROUND),
        profile("schoolgirl", TutorMotionStyle.TEEN, 1.1f, true, TutorEverydayGesture.LOOK_AROUND, TutorEverydayGesture.OPEN_PALM, TutorEverydayGesture.GENTLE_STRETCH),
        profile("businessmentor", TutorMotionStyle.BUSINESS, .88f, false, TutorEverydayGesture.CHECK_NOTES, TutorEverydayGesture.OPEN_PALM, TutorEverydayGesture.THOUGHTFUL),
        profile("businessman", TutorMotionStyle.BUSINESS, .88f, false, TutorEverydayGesture.THOUGHTFUL, TutorEverydayGesture.CHECK_NOTES, TutorEverydayGesture.OPEN_PALM),
        profile("artist", TutorMotionStyle.CREATIVE, gestures = *arrayOf(TutorEverydayGesture.HAIR_TUCK, TutorEverydayGesture.WRIST_ROLL, TutorEverydayGesture.LOOK_AROUND)),
        profile("scientist", TutorMotionStyle.SCIENCE, .8f, false, TutorEverydayGesture.CHECK_NOTES, TutorEverydayGesture.THOUGHTFUL, TutorEverydayGesture.EXPLAIN),
        profile("music", TutorMotionStyle.MUSIC, gestures = *arrayOf(TutorEverydayGesture.WRIST_ROLL, TutorEverydayGesture.HAIR_TUCK, TutorEverydayGesture.SHOULDER_RELAX)),
        profile("coach", TutorMotionStyle.FITNESS, 1.15f, true, TutorEverydayGesture.GENTLE_STRETCH, TutorEverydayGesture.BALANCE, TutorEverydayGesture.SHOULDER_RELAX),
        profile("astronaut", TutorMotionStyle.SPACE, 1f, false, TutorEverydayGesture.SALUTE, TutorEverydayGesture.LOOK_AROUND, TutorEverydayGesture.EXPLAIN),
        profile("fox", TutorMotionStyle.MASCOT, 1f, true, TutorEverydayGesture.LOOK_AROUND, TutorEverydayGesture.BALANCE, TutorEverydayGesture.OPEN_PALM)
    )

    private val byId = all.associateBy { it.id }

    fun forAvatar(avatar: TutorAvatar): TutorMotionProfile =
        requireNotNull(byId[avatar.id]) { "No native motion profile for ${avatar.id}" }

    fun idleGesture(profile: TutorMotionProfile, idleSeconds: Float, slot: Long): TutorEverydayGesture {
        if (idleSeconds >= EmmaIdleDirector.YOGA_AFTER_SECONDS && profile.yogaAllowed) {
            val lateSlot = ((idleSeconds - EmmaIdleDirector.YOGA_AFTER_SECONDS) / 5.4f).toLong()
            if (lateSlot % 4L == 0L) return TutorEverydayGesture.YOGA_SIDE
            if (lateSlot % 4L == 1L) return TutorEverydayGesture.BALANCE
        }
        return profile.gestures[Math.floorMod(slot, profile.gestures.size.toLong()).toInt()]
    }

    fun pose(profile: TutorMotionProfile, timeSeconds: Float, phase: NativeEmmaPhase,
             audioLevel: Float, idleSeconds: Float): NativeEmmaPose {
        val base = NativeEmmaMotion.frame(
            seconds = timeSeconds,
            phase = phase,
            soundLevel = audioLevel,
            personaSeed = profile.id.hashCode(),
            idleSeconds = idleSeconds
        )
        val idle = phase == NativeEmmaPhase.IDLE
        val slot = (idleSeconds.coerceAtLeast(0f) / 5.4f).toLong()
        val gesture = idleGesture(profile, idleSeconds, slot)
        val scale = profile.ageScale
        if (!idle) return base.copy(
            leftShoulderDeg = base.leftShoulderDeg * scale,
            rightShoulderDeg = base.rightShoulderDeg * scale
        )
        // Apply only subtle role-specific deltas, never a permanent hand-up pose.
        val phase01 = (idleSeconds.coerceAtLeast(0f) % 5.4f) / 5.4f
        val envelope = kotlin.math.sin(Math.PI * phase01).toFloat().let { it * it } * scale
        return base.copy(
            leftShoulderDeg = when (gesture) {
                TutorEverydayGesture.GENTLE_STRETCH, TutorEverydayGesture.YOGA_SIDE -> -24f * envelope
                TutorEverydayGesture.OPEN_PALM, TutorEverydayGesture.EXPLAIN -> -17f * envelope
                TutorEverydayGesture.GLASSES_ADJUST -> -36f * envelope
                else -> 0f
            },
            rightShoulderDeg = when (gesture) {
                TutorEverydayGesture.HAIR_TUCK -> -62f * envelope
                TutorEverydayGesture.SALUTE -> -42f * envelope
                TutorEverydayGesture.THOUGHTFUL -> -30f * envelope
                TutorEverydayGesture.YOGA_SIDE -> 18f * envelope
                else -> 0f
            },
            rightElbowDeg = if (gesture == TutorEverydayGesture.HAIR_TUCK) 48f * envelope else 0f,
            rightWristDeg = if (gesture == TutorEverydayGesture.HAIR_TUCK) 13f * envelope else 0f,
            torsoLeanDeg = if (gesture == TutorEverydayGesture.YOGA_SIDE) 7f * envelope else base.torsoLeanDeg * scale,
            leftKneeDeg = if (gesture == TutorEverydayGesture.BALANCE) 9f * envelope else 0f,
            rightKneeDeg = if (gesture == TutorEverydayGesture.BALANCE) 4f * envelope else 0f,
            leftAnkleDeg = if (gesture == TutorEverydayGesture.BALANCE) -2.25f * envelope else 0f,
            rightAnkleDeg = if (gesture == TutorEverydayGesture.BALANCE) -1f * envelope else 0f,
            headRollDeg = base.headRollDeg * scale
        )
    }
}
