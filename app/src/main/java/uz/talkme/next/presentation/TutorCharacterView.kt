package uz.talkme.next.presentation

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import uz.talkme.next.domain.Phase
import kotlin.math.sin

/**
 * Lightweight, fully procedural 2D tutor character.
 * No Unity, downloaded image, sprite sheet, or animation SDK is required.
 * Mouth movement follows playback state (an approximation, not phoneme lip-sync).
 */
class TutorCharacterView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {
    private val brush = Paint(Paint.ANTI_ALIAS_FLAG)
    private var phase = Phase.IDLE
    private var volume = 0f
    private var tick = 0f
    private var running = false
    private val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 4400L
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener { tick = it.animatedValue as Float; invalidate() }
    }

    fun update(next: Phase, microphoneLevel: Float) {
        phase = next
        volume = microphoneLevel.coerceIn(0f, 1f)
        invalidate()
    }
    fun animateWhileVisible(show: Boolean) {
        running = show
        if (show && isAttachedToWindow && ValueAnimator.areAnimatorsEnabled()) {
            if (!animator.isStarted) animator.start()
        } else animator.cancel()
    }
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (running) animateWhileVisible(true)
    }
    override fun onDetachedFromWindow() {
        animator.cancel()
        super.onDetachedFromWindow()
    }
    private fun fill(color: Int) { brush.color = color; brush.style = Paint.Style.FILL; brush.alpha = 255 }
    private fun oval(c: Canvas, l: Float, t: Float, r: Float, b: Float, color: Int) {
        fill(color); c.drawOval(l, t, r, b, brush)
    }
    private fun round(c: Canvas, l: Float, t: Float, r: Float, b: Float, radius: Float, color: Int) {
        fill(color); c.drawRoundRect(l, t, r, b, radius, radius, brush)
    }
    private fun poly(c: Canvas, color: Int, vararg xy: Float) {
        val path = Path().apply {
            moveTo(xy[0], xy[1])
            var i = 2
            while (i < xy.size) { lineTo(xy[i], xy[i + 1]); i += 2 }
            close()
        }
        fill(color); c.drawPath(path, brush)
    }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val scale = minOf(w / 420f, h / 770f)
        canvas.save()
        canvas.translate((w - 420f * scale) / 2f, (h - 770f * scale) / 2f)
        canvas.scale(scale, scale)
        val breathing = sin(tick * Math.PI * 2).toFloat() * 2.5f
        val skin = Color.rgb(238, 183, 151)
        val hair = Color.rgb(49, 35, 51)
        val cream = Color.rgb(247, 241, 231)
        val jacket = Color.rgb(118, 176, 153)
        val shadow = Color.rgb(60, 91, 83)
        val shoes = Color.rgb(37, 48, 58)

        // Soft floor shadow and stationary background detail.
        oval(canvas, 76f, 725f, 344f, 750f, Color.rgb(30, 48, 48))
        canvas.save()
        canvas.translate(0f, breathing)
        // Legs, boots, and casual trousers.
        round(canvas, 137f, 491f, 198f, 685f, 24f, Color.rgb(45, 62, 77))
        round(canvas, 220f, 491f, 282f, 685f, 24f, Color.rgb(45, 62, 77))
        round(canvas, 122f, 673f, 204f, 718f, 18f, shoes)
        round(canvas, 216f, 673f, 301f, 718f, 18f, shoes)
        round(canvas, 122f, 712f, 204f, 721f, 4f, cream)
        round(canvas, 216f, 712f, 301f, 721f, 4f, cream)
        // Jacket and arms.
        poly(canvas, shadow, 143f, 295f, 113f, 320f, 86f, 500f, 128f, 519f, 164f, 391f)
        poly(canvas, shadow, 275f, 295f, 305f, 320f, 334f, 500f, 292f, 519f, 257f, 391f)
        oval(canvas, 84f, 489f, 133f, 548f, skin)
        oval(canvas, 288f, 489f, 336f, 548f, skin)
        round(canvas, 133f, 289f, 287f, 526f, 50f, jacket)
        poly(canvas, cream, 180f, 298f, 239f, 298f, 210f, 377f)
        round(canvas, 205f, 379f, 216f, 523f, 4f, shadow)
        // Neck, long hair behind the face, ears.
        round(canvas, 188f, 252f, 232f, 326f, 19f, skin)
        oval(canvas, 115f, 87f, 306f, 340f, hair)
        oval(canvas, 128f, 107f, 293f, 297f, skin)
        oval(canvas, 117f, 194f, 145f, 234f, skin)
        oval(canvas, 277f, 194f, 303f, 234f, skin)
        // Hairstyle layers frame the face.
        poly(canvas, hair, 119f, 177f, 133f, 105f, 191f, 75f, 271f, 94f, 296f, 155f,
            259f, 145f, 221f, 121f, 175f, 153f, 127f, 193f)
        poly(canvas, hair, 118f, 169f, 137f, 142f, 146f, 262f, 126f, 334f, 107f, 315f)
        poly(canvas, hair, 291f, 161f, 276f, 146f, 269f, 269f, 291f, 337f, 312f, 317f)
        // Simple expressive eyes with a natural periodic blink.
        val blink = tick > 0.76f && tick < 0.79f
        if (blink) {
            round(canvas, 158f, 208f, 191f, 212f, 2f, hair)
            round(canvas, 229f, 208f, 262f, 212f, 2f, hair)
        } else {
            oval(canvas, 156f, 196f, 193f, 221f, Color.WHITE)
            oval(canvas, 227f, 196f, 264f, 221f, Color.WHITE)
            oval(canvas, 172f, 198f, 185f, 220f, hair)
            oval(canvas, 242f, 198f, 255f, 220f, hair)
            oval(canvas, 175f, 200f, 179f, 205f, Color.WHITE)
            oval(canvas, 245f, 200f, 249f, 205f, Color.WHITE)
        }
        round(canvas, 155f, 183f, 191f, 190f, 4f, hair)
        round(canvas, 230f, 183f, 266f, 190f, 4f, hair)
        oval(canvas, 197f, 229f, 223f, 239f, Color.rgb(218, 143, 127))
        // Speaking animation is time-driven because Android TTS does not give phoneme timing.
        val mouthOpen = if (phase == Phase.SPEAKING) {
            8f + 15f * (0.5f + 0.5f * sin(tick * 19f * Math.PI).toFloat())
        } else if (phase == Phase.LISTENING) 4f + volume * 5f else 4f
        oval(canvas, 188f, 259f, 232f, 259f + mouthOpen, Color.rgb(143, 70, 79))
        if (phase == Phase.SPEAKING) {
            round(canvas, 198f, 262f, 222f, 267f, 3f, cream)
        }
        canvas.restore()
        canvas.restore()
    }
}
