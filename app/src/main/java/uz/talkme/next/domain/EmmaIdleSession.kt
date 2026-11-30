package uz.talkme.next.domain

/**
 * Session clock for Kotlin-native Emma animation. This class doesn't render
 * images: it provides stable elapsed-idle time to the existing pose engine.
 *
 * A real interaction cancels an idle gesture immediately; pause/resume does not
 * accumulate time spent in the background. Call from the UI animation loop.
 */
class EmmaIdleSession {
    private var elapsedIdleMs = 0L
    private var previousTickMs: Long? = null
    private var activePhase = NativeEmmaPhase.IDLE
    private var running = false

    val idleSeconds: Float get() = elapsedIdleMs / 1000f

    fun start(nowMs: Long) {
        running = true
        previousTickMs = nowMs
    }

    fun stop() {
        running = false
        previousTickMs = null
    }

    fun update(nowMs: Long, phase: NativeEmmaPhase): Float {
        val oldTick = previousTickMs
        if (phase != activePhase) {
            activePhase = phase
            elapsedIdleMs = 0L
            previousTickMs = if (running) nowMs else null
            return idleSeconds
        }
        if (!running) return idleSeconds
        if (oldTick != null && nowMs >= oldTick && phase == NativeEmmaPhase.IDLE) {
            // Cap unusually large frame jumps so suspend/background never
            // triggers yoga when the learner returns.
            elapsedIdleMs += (nowMs - oldTick).coerceAtMost(1000L)
        }
        previousTickMs = nowMs
        return idleSeconds
    }

    fun reset(nowMs: Long) {
        elapsedIdleMs = 0L
        previousTickMs = if (running) nowMs else null
    }

    fun pose(nowMs: Long, phase: NativeEmmaPhase, audioLevel: Float = 0f,
             personaSeed: Int = 0): NativeEmmaPose {
        val idle = update(nowMs, phase)
        return NativeEmmaMotion.frame(
            seconds = nowMs / 1000f,
            phase = phase,
            soundLevel = audioLevel,
            personaSeed = personaSeed,
            idleSeconds = idle
        )
    }
}
