package uz.talkme.next.presentation

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import uz.talkme.next.domain.TutorAvatar
import kotlin.math.min

/**
 * LAYER 1 — static native Android room. No ValueAnimator, no moving camera.
 * LAYER 2 — the separate transparent SVG tutor lives above this view.
 * LAYER 3 — the existing mic/transcript overlay is outside TutorAvatarStage.
 */
class TutorStudioSceneView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var accent = Color.rgb(154, 112, 255)
    private var room = "STUDY ROOM"
    fun setAvatar(avatar: TutorAvatar) {
        accent = runCatching { Color.parseColor(avatar.accent) }.getOrDefault(Color.rgb(154,112,255))
        room = TutorRoomBuilder.category(avatar.id).uppercase()
        invalidate()
    }
    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        if (width <= 0 || height <= 0) return
        c.save()
        c.scale(width / 360f, height / 780f)

        paint.shader = LinearGradient(0f,0f,0f,780f,
            intArrayOf(Color.rgb(41,28,80), Color.rgb(54,51,105),
                Color.rgb(61,67,117), Color.rgb(30,29,65)),
            null,Shader.TileMode.CLAMP)
        paint.style = Paint.Style.FILL
        c.drawRect(0f,0f,360f,780f,paint);paint.shader=null

        // Immobile ceiling, LED halo, and diffused purple/blue environmental lighting.
        paint.shader = RadialGradient(180f,100f,330f,
            intArrayOf(withAlpha(accent,118),withAlpha(accent,0)),null,Shader.TileMode.CLAMP)
        c.drawRect(0f,0f,360f,720f,paint);paint.shader=null
        rounded(c,70f,8f,290f,63f,27f,Color.rgb(69,52,119))
        strokeRounded(c,80f,17f,280f,54f,23f,Color.rgb(226,181,255),6f)
        for (i in 0..5) circle(c,35f+i*59,17f,2.4f,Color.rgb(255,217,253))

        // Large static windows overlooking a dusky city.
        rounded(c,51f,85f,204f,436f,60f,Color.rgb(23,28,80))
        paint.shader = LinearGradient(0f,93f,0f,446f,
            intArrayOf(Color.rgb(71,78,163),Color.rgb(135,103,176),
                Color.rgb(246,159,158),Color.rgb(48,49,112)),null,Shader.TileMode.CLAMP)
        c.drawRoundRect(59f,94f,196f,429f,52f,52f,paint);paint.shader=null
        val skylinePaint=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=Color.rgb(57,57,107)}
        val blocks = intArrayOf(70,94,112,129,149,169,185)
        val heights = intArrayOf(263,294,242,225,281,259,298)
        for(i in blocks.indices) c.drawRect(blocks[i].toFloat(),heights[i].toFloat(),
            blocks[i]+9f,426f,skylinePaint)
        for(i in 0..22){
            val x=72f+(i%7)*17f; val y=310f+(i/7)*28f
            circle(c,x,y,1.2f,Color.rgb(237,195,176))
        }
        line(c,127f,95f,127f,434f,Color.rgb(158,149,204),4f)
        line(c,57f,265f,201f,265f,Color.rgb(163,142,200),4f)
        strokeRounded(c,51f,85f,204f,436f,59f,Color.rgb(139,108,209),6f)

        // Floating bookcase with purple illuminated shelves.
        rounded(c,-18f,108f,66f,484f,12f,Color.rgb(86,75,128))
        for (j in 0..4) {
            val shelf=145f+j*68
            rounded(c,5f,shelf,62f,shelf+8f,3f,withAlpha(accent,230))
            for(i in 0..5){
                val x=7f+i*9f
                rounded(c,x,shelf-35f-(i%3)*3f,x+6f,shelf-1f,1.2f,
                    intArrayOf(Color.rgb(173,125,217),Color.rgb(98,127,178),
                        Color.rgb(226,171,173))[i%3])
            }
        }

        // TalkMe sign is a completely static part of the room.
        rounded(c,228f,105f,352f,250f,22f,Color.rgb(46,30,101))
        strokeRounded(c,230f,107f,350f,248f,20f,withAlpha(accent,245),4f)
        strokeRounded(c,256f,128f,323f,171f,20f,Color.rgb(219,194,255),3f)
        for(i in 0..2) circle(c,274f+i*15,149f,3f,Color.WHITE)
        text(c,"TalkMe",243f,203f,28f,Color.WHITE,true)
        text(c,"AI Tutor",253f,226f,18f,Color.rgb(221,203,255),true)

        // Table, globe and plants stay fixed at any avatar frame.
        rounded(c,266f,353f,367f,435f,8f,Color.rgb(109,96,157))
        rounded(c,262f,354f,362f,363f,3f,Color.rgb(216,188,251))
        line(c,288f,366f,288f,443f,Color.rgb(199,158,234),5f)
        circle(c,313f,331f,22f,Color.rgb(66,160,212))
        circle(c,307f,329f,7f,Color.rgb(127,214,158))
        line(c,313f,355f,313f,363f,Color.rgb(218,163,81),3f)
        rounded(c,303f,364f,323f,369f,3f,Color.rgb(216,167,96))
        rounded(c,26f,450f,81f,505f,20f,Color.rgb(148,125,196))
        rounded(c,32f,442f,73f,465f,12f,Color.rgb(174,141,212))
        line(c,42f,503f,38f,530f,Color.rgb(83,62,126),5f)
        line(c,71f,503f,76f,529f,Color.rgb(83,62,126),5f)
        rounded(c,288f,445f,332f,472f,10f,Color.rgb(226,191,250))
        for(i in 0..4) {
            line(c,310f,449f,280f+i*13f,392f+(i%2)*12f,Color.rgb(84,174,126),7f)
        }

        // Stage floor and portal are static: only the middle avatar is animated.
        paint.shader=LinearGradient(0f,495f,0f,780f,
            intArrayOf(Color.rgb(111,77,164),Color.rgb(71,52,124),Color.rgb(39,31,78)),
            null,Shader.TileMode.CLAMP)
        c.drawRect(0f,523f,360f,780f,paint);paint.shader=null
        for(i in 0..3)line(c,0f,560f+i*51f,360f,560f+i*51f,withAlpha(accent,34),1.7f)
        paint.style=Paint.Style.STROKE
        paint.color=withAlpha(accent,55);paint.strokeWidth=15f
        c.drawOval(21f,635f,339f,736f,paint)
        paint.color=Color.rgb(221,174,255);paint.strokeWidth=4.5f
        c.drawOval(21f,635f,339f,736f,paint)
        paint.style=Paint.Style.FILL
        text(c,room,12f,39f,10f,Color.rgb(223,198,251),true)
        c.restore()
    }

    private fun withAlpha(color:Int,alpha:Int)=Color.argb(alpha,Color.red(color),Color.green(color),Color.blue(color))
    private fun rounded(c:Canvas,l:Float,t:Float,r:Float,b:Float,rad:Float,color:Int) {
        paint.style=Paint.Style.FILL;paint.shader=null;paint.color=color
        c.drawRoundRect(l,t,r,b,rad,rad,paint)
    }
    private fun strokeRounded(c:Canvas,l:Float,t:Float,r:Float,b:Float,rad:Float,color:Int,w:Float){
        paint.style=Paint.Style.STROKE;paint.strokeWidth=w;paint.color=color;paint.shader=null
        c.drawRoundRect(l,t,r,b,rad,rad,paint)
        paint.style=Paint.Style.FILL
    }
    private fun circle(c:Canvas,x:Float,y:Float,r:Float,color:Int){
        paint.style=Paint.Style.FILL;paint.shader=null;paint.color=color
        c.drawCircle(x,y,r,paint)
    }
    private fun line(c:Canvas,x1:Float,y1:Float,x2:Float,y2:Float,color:Int,w:Float){
        paint.style=Paint.Style.STROKE;paint.strokeWidth=w;paint.color=color;paint.shader=null
        c.drawLine(x1,y1,x2,y2,paint);paint.style=Paint.Style.FILL
    }
    private fun text(c:Canvas,s:String,x:Float,y:Float,size:Float,color:Int,bold:Boolean){
        paint.style=Paint.Style.FILL;paint.shader=null;paint.color=color
        paint.textSize=size;paint.typeface=if(bold) android.graphics.Typeface.create("sans-serif",android.graphics.Typeface.BOLD)
            else android.graphics.Typeface.DEFAULT
        c.drawText(s,x,y,paint)
    }
}
