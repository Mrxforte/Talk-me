package uz.talkme.next.presentation

import android.content.Context
import android.graphics.Color
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import org.json.JSONObject
import uz.talkme.next.domain.Phase
import uz.talkme.next.domain.TutorAvatar
import uz.talkme.next.domain.TutorEmotionEngine
import uz.talkme.next.domain.Viseme
import kotlin.math.abs
import java.util.Locale

/**
 * Three independent layers:
 * 1. TutorStudioSceneView — static environment.
 * 2. Transparent full-body SVG — animated actor, expression and viseme rig.
 * 3. ChatFragment's existing native microphone and transcript — static foreground.
 *
 * Original TalkMe Robot keeps using its existing native TutorCharacterView.
 */
class TutorAvatarStage @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {
    private val room = TutorStudioSceneView(context)
    private var renderer: WebView? = null
    private var avatar: TutorAvatar? = null
    private var ready = false
    private var phase = Phase.IDLE
    private var level = 0f
    private var emotionIndex = 2
    private var manualEmotion: Int? = null
    private var viseme = Viseme.REST
    private var lastPhase: Phase? = null
    private var lastEmotion = -1
    private var lastViseme: Viseme? = null
    private var lastLevel = -1f
    private var lastSent = 0L
    private var animating = false
    private var motionStart = SystemClock.uptimeMillis()
    private val robotMotionTicker = object : Runnable {
        override fun run() {
            if (!animating) return
            if (ready && phase == Phase.IDLE && avatar != null) {
                // Identical idle workout and breathing timing from the ORIGINAL robot.
                val seconds = ((SystemClock.uptimeMillis() - motionStart) / 1000f)
                    .coerceAtLeast(0f)
                val motion = TutorCharacterView.computeIdleRandomVariation(seconds)
                val sample = JSONObject().apply {
                    put("behaviorId", motion.behaviorId)
                    put("torsoTilt", motion.torsoTiltOffsetDeg.toDouble())
                    put("pelvisShift", motion.pelvisShiftXFraction.toDouble())
                    put("squatCompress", motion.squatCompress.toDouble())
                    put("leftSwing", motion.leftArmSwingOffsetDeg.toDouble())
                    put("rightSwing", motion.rightArmSwingOffsetDeg.toDouble())
                    put("leftRaise", motion.idleLeftArmRaiseTarget.toDouble())
                    put("rightRaise", motion.idleRightArmRaiseTarget.toDouble())
                    put("headRoll", motion.headRollOffsetDeg.toDouble())
                    put("headYaw", motion.headYawOffsetDeg.toDouble())
                    put("leftShoulder", motion.leftShoulderExtraYFraction.toDouble())
                    put("rightShoulder", motion.rightShoulderExtraYFraction.toDouble())
                    put("eyeSquint", motion.eyeSquintAmount.toDouble())
                }
                renderer?.evaluateJavascript(
                    "window.talkmeRig&&window.talkmeRig.setRobotMotion($sample)", null
                )
            }
            postDelayed(this, 120L)
        }
    }
    private val script by lazy {
        context.assets.open("tutors/tutor_rig.js").bufferedReader().use { it.readText() }
    }
    init { addView(room, LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.MATCH_PARENT)) }

    fun display(selected: TutorAvatar) {
        if (selected.isOriginal) {
            visibility = View.GONE
            release()
            return
        }
        visibility = View.VISIBLE
        if (avatar?.id == selected.id && renderer != null) return
        avatar = selected
        room.setAvatar(selected)
        ready = false
        manualEmotion = null
        lastPhase = null
        motionStart = SystemClock.uptimeMillis()
        val web = renderer ?: newWebView().also {
            renderer = it
            addView(it, LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.MATCH_PARENT))
        }
        web.alpha = 0f
        web.loadUrl("file:///android_asset/tutors/${selected.id}.svg")
    }

    fun update(next: Phase, soundLevel: Float) {
        phase = next
        level = soundLevel.coerceIn(0f,1f)
        send(false)
    }

    fun updateDialogue(message: String, spokenStart: Int, spokenEnd: Int) {
        emotionIndex = TutorEmotionEngine.emotionForUtterance(message,phase==Phase.SPEAKING)
        val spokenWord = if (phase==Phase.SPEAKING && spokenStart>=0 &&
            spokenEnd>spokenStart && spokenEnd<=message.length)
            message.substring(spokenStart,spokenEnd) else ""
        viseme = if (phase==Phase.SPEAKING) TutorEmotionEngine.visemeFor(spokenWord)
            else Viseme.REST
        send(false)
    }

    fun previewEmotion(index: Int) {
        manualEmotion = index.coerceIn(0,99)
        send(true)
    }
    fun resumeStage() {
        animating = true
        removeCallbacks(robotMotionTicker)
        post(robotMotionTicker)
        renderer?.onResume()
        renderer?.evaluateJavascript("window.talkmeRig&&window.talkmeRig.pause(false)",null)
        send(true)
    }
    fun pauseStage() {
        animating = false
        removeCallbacks(robotMotionTicker)
        renderer?.evaluateJavascript("window.talkmeRig&&window.talkmeRig.pause(true)",null)
        renderer?.onPause()
    }
    fun release() {
        animating = false
        removeCallbacks(robotMotionTicker)
        ready = false
        avatar = null
        manualEmotion = null
        lastPhase = null
        renderer?.let { web ->
            web.stopLoading()
            removeView(web)
            web.loadUrl("about:blank")
            web.destroy()
        }
        renderer = null
    }
    private fun newWebView() = WebView(context).apply {
        setBackgroundColor(Color.TRANSPARENT)
        isVerticalScrollBarEnabled = false
        isHorizontalScrollBarEnabled = false
        overScrollMode = View.OVER_SCROLL_NEVER
        isFocusable = false
        isFocusableInTouchMode = false
        settings.apply {
            javaScriptEnabled = true // Only trusted bundled SVG animation.
            domStorageEnabled = false
            allowFileAccess = true
            allowContentAccess = false
            allowFileAccessFromFileURLs = false
            allowUniversalAccessFromFileURLs = false
            blockNetworkLoads = true
            setSupportMultipleWindows(false)
            javaScriptCanOpenWindowsAutomatically = false
        }
        webViewClient = object: WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?,request: WebResourceRequest?)=true
            override fun onPageFinished(view: WebView?, url: String?) {
                if (url?.startsWith("file:///android_asset/tutors/") != true ||
                    renderer !== view || avatar==null) return
                val page = view ?: return
                page.evaluateJavascript(script) {
                    if (renderer !== page) return@evaluateJavascript
                    val selected = avatar ?: return@evaluateJavascript
                    val avatarId = JSONObject.quote(selected.id)
                    val age = JSONObject.quote(selected.ageGroup)
                    page.evaluateJavascript(
                        "window.talkmeRig&&window.talkmeRig.setProfile($avatarId,$age)"
                    ) {
                        if (renderer === page) {
                            ready = true
                            lastPhase = null
                            lastEmotion = -1
                            lastViseme = null
                            page.alpha = 1f
                            send(true)
                        }
                    }
                }
            }
        }
    }
    private fun send(force: Boolean) {
        if (!ready || visibility!=View.VISIBLE) return
        val emotion = manualEmotion ?: emotionIndex
        val now = SystemClock.uptimeMillis()
        if (!force && phase==lastPhase && emotion==lastEmotion &&
            viseme==lastViseme &&
            (abs(lastLevel-level)<0.12f || now-lastSent<150L)) return
        lastPhase=phase; lastEmotion=emotion;lastViseme=viseme
        lastLevel=level;lastSent=now
        val pose=TutorEmotionEngine.preset(emotion)
        val data=JSONObject().apply {
            put("phase",phase.name.lowercase(Locale.ROOT))
            put("emotion",pose.emotionIndex)
            put("intensity",pose.intensity.toDouble())
            put("smile",pose.smile.toDouble())
            put("browLift",pose.browLift.toDouble())
            put("browTilt",pose.browTilt.toDouble())
            put("eyeOpen",pose.eyeOpen.toDouble())
            put("headTilt",pose.headTilt.toDouble())
            put("headYaw",pose.headYaw.toDouble())
            put("leftArm",pose.leftArm.toDouble())
            put("rightArm",pose.rightArm.toDouble())
            put("kneeBend",pose.kneeBend.toDouble())
            put("fingerCurl",pose.fingerCurl.toDouble())
            put("hairSway",pose.hairSway.toDouble())
            put("viseme",viseme.name)
            put("voice",level.toDouble())
        }
        // Never pass the user's speech or credentials into the SVG environment.
        renderer?.evaluateJavascript("window.talkmeRig&&window.talkmeRig.setState(${data})",null)
    }
    override fun onDetachedFromWindow() {
        release()
        super.onDetachedFromWindow()
    }
}
