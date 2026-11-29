package uz.talkme.next.presentation

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
 * Lightweight full-body TalkMe robot. If drawable-nodpi/talkme_robot.webp exists,
 * renders the approved image. Otherwise renders an offline procedural fallback.
 * Both alternatives require no Unity and no network rendering services.
 */
class TutorCharacterView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val robot: Bitmap? = runCatching {
        val id = resources.getIdentifier("talkme_robot", "drawable", context.packageName)
        if (id == 0) null else BitmapFactory.decodeResource(resources, id)
    }.getOrNull()
    private var phase = Phase.IDLE
    private var level = 0f
    private var time = 0f
    private var visibleAnimation = false
    private val animation = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 3300L
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener { time = it.animatedValue as Float; invalidate() }
    }

    fun update(next: Phase, microphoneLevel: Float) {
        phase = next
        level = microphoneLevel.coerceIn(0f, 1f)
        invalidate()
    }

    fun animateWhileVisible(enabled: Boolean) {
        visibleAnimation = enabled
        if (enabled && isAttachedToWindow && ValueAnimator.areAnimatorsEnabled()) {
            if (!animation.isStarted) animation.start()
        } else animation.cancel()
    }
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (visibleAnimation) animateWhileVisible(true)
    }
    override fun onDetachedFromWindow() {
        animation.cancel()
        super.onDetachedFromWindow()
    }

    private fun fill(color: Int) {
        p.color = color; p.shader = null; p.style = Paint.Style.FILL; p.alpha = 255
    }
    private fun oval(c: Canvas, l: Float, t: Float, r: Float, b: Float, color: Int) {
        fill(color); c.drawOval(l, t, r, b, p)
    }
    private fun rect(c: Canvas, l: Float, t: Float, r: Float, b: Float, rad: Float, color: Int) {
        fill(color); c.drawRoundRect(l, t, r, b, rad, rad, p)
    }
    private fun stroke(c: Canvas, l: Float, t: Float, r: Float, b: Float, rad: Float, color: Int, width: Float) {
        fill(color); p.style = Paint.Style.STROKE; p.strokeWidth = width
        c.drawRoundRect(l, t, r, b, rad, rad, p); p.style = Paint.Style.FILL
    }

    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        if (width == 0 || height == 0) return
        val mint = Color.rgb(94, 255, 208)
        val dark = Color.rgb(28, 39, 50)
        val graphite = Color.rgb(48, 61, 74)
        val silver = Color.rgb(171, 188, 201)
        val face = Color.rgb(14, 24, 31)
        val bob = sin(2.0 * Math.PI * time).toFloat() * 5f
        val speakingPulse = if (phase == Phase.SPEAKING) {
            sin(time * 23.0 * Math.PI).toFloat() * 2f
        } else 0f
        // Scale relative to available screen space and leave room for the microphone button.
        val regionHeight = height * 0.90f
        val unit = minOf(width / 410f, regionHeight / 700f)
        c.save()
        c.translate((width - 410f * unit) / 2f, (height - 700f * unit) / 2f - height * 0.025f)
        c.scale(unit, unit)
        if (robot != null) {
            val scaleW = 370f
            val aspect = robot.height.toFloat() / robot.width.toFloat()
            val heightArt = minOf(scaleW * aspect, 675f)
            val widthArt = heightArt / aspect
            val left = (410f - widthArt) / 2f
            val top = 5f + bob
            p.alpha = 255
            c.drawBitmap(robot, null, RectF(left, top, left + widthArt, top + heightArt), p)
            // A small chest glow conveys active conversation without replacing the art.
            if (phase == Phase.SPEAKING || phase == Phase.LISTENING) {
                fill(mint)
                p.alpha = if (phase == Phase.SPEAKING) 75 else (30 + level * 70).toInt()
                c.drawCircle(205f, top + heightArt * 0.43f, 20f + speakingPulse, p)
                p.alpha = 255
            }
            c.restore()
            return
        }

        // Procedural offline fallback: same dark armor / silver / mint palette.
        oval(c, 90f, 671f, 320f, 693f, Color.rgb(20, 49, 48))
        c.save(); c.translate(0f, bob)
        rect(c, 119f, 440f, 191f, 627f, 27f, dark)
        rect(c, 219f, 440f, 291f, 627f, 27f, dark)
        rect(c, 112f, 609f, 200f, 664f, 22f, graphite)
        rect(c, 210f, 609f, 299f, 664f, 22f, graphite)
        rect(c, 118f, 650f, 199f, 662f, 6f, mint)
        rect(c, 211f, 650f, 296f, 662f, 6f, mint)
        rect(c, 121f, 464f, 186f, 481f, 8f, silver)
        rect(c, 224f, 464f, 289f, 481f, 8f, silver)
        rect(c, 123f, 278f, 287f, 494f, 51f, graphite)
        stroke(c, 124f, 279f, 286f, 492f, 51f, silver, 6f)
        rect(c, 147f, 327f, 263f, 426f, 28f, dark)
        rect(c, 159f, 449f, 251f, 461f, 6f, mint)
        oval(c, 85f, 293f, 145f, 361f, silver)
        oval(c, 265f, 293f, 325f, 361f, silver)
        rect(c, 83f, 341f, 126f, 494f, 18f, graphite)
        rect(c, 284f, 341f, 327f, 494f, 18f, graphite)
        rect(c, 80f, 480f, 130f, 526f, 17f, dark)
        rect(c, 280f, 480f, 330f, 526f, 17f, dark)
        rect(c, 81f, 337f, 127f, 347f, 5f, mint)
        rect(c, 283f, 337f, 329f, 347f, 5f, mint)
        rect(c, 181f, 260f, 229f, 310f, 14f, silver)
        rect(c, 81f, 54f, 329f, 275f, 76f, silver)
        rect(c, 90f, 62f, 320f, 268f, 70f, graphite)
        rect(c, 107f, 82f, 303f, 248f, 55f, face)
        rect(c, 137f, 72f, 272f, 80f, 4f, mint)
        oval(c, 158f, 157f, 190f, 195f, mint)
        oval(c, 222f, 157f, 254f, 195f, mint)
        oval(c, 168f, 165f, 180f, 189f, face)
        oval(c, 232f, 165f, 244f, 189f, face)
        val mouthHeight = if (phase == Phase.SPEAKING) {
            7f + 14f * (0.5f + 0.5f * sin(time * 27.0 * Math.PI).toFloat())
        } else 7f
        oval(c, 191f, 209f, 219f, 209f + mouthHeight, mint)
        oval(c, 63f, 133f, 111f, 202f, silver)
        oval(c, 299f, 133f, 347f, 202f, silver)
        oval(c, 70f, 143f, 105f, 191f, dark)
        oval(c, 305f, 143f, 340f, 191f, dark)
        rect(c, 167f, 365f, 243f, 373f, 4f, mint)
        fill(mint)
        p.textAlign = Paint.Align.CENTER
        p.typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD)
        p.textSize = 22f
        c.drawText("TalkMe", 205f, 409f, p)
        c.restore(); c.restore()
    }
}
