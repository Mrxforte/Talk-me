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
import uz.talkme.next.domain.Phase
import uz.talkme.next.domain.TutorAvatar
import java.util.Locale
import kotlin.math.abs

/**
 * Offline full-body 2.5D tutor. The original robot remains a TutorCharacterView.
 * This renders trusted, bundled SVG assets and translates actual voice states to motion.
 */
class TutorAvatarStage @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {
    private var renderer: WebView? = null
    private var currentId: String? = null
    private var currentAvatar: TutorAvatar? = null
    private var ready = false
    private var phase = Phase.IDLE
    private var voiceLevel = 0f
    private var sentPhase: Phase? = null
    private var sentLevel = -1f
    private var sentAt = 0L

    fun display(avatar: TutorAvatar) {
        if (avatar.isOriginal) {
            visibility = View.GONE
            release()
            return
        }
        visibility = View.VISIBLE
        if (currentId == avatar.id && renderer != null) return
        currentId = avatar.id
        currentAvatar = avatar
        ready = false
        sentPhase = null
        val web = renderer ?: buildRenderer().also {
            renderer = it
            addView(it, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        }
        web.loadUrl("file:///android_asset/tutors/${avatar.id}.svg")
    }

    fun update(nextPhase: Phase, level: Float) {
        phase = nextPhase
        voiceLevel = level.coerceIn(0f, 1f)
        sendState(false)
    }

    fun resumeStage() {
        renderer?.onResume()
        sendState(true)
    }

    fun pauseStage() {
        renderer?.onPause()
    }

    fun release() {
        ready = false
        currentId = null
        currentAvatar = null
        sentPhase = null
        renderer?.let { web ->
            web.stopLoading()
            removeView(web)
            web.loadUrl("about:blank")
            web.destroy()
        }
        renderer = null
    }

    private fun buildRenderer(): WebView = WebView(context).apply {
        setBackgroundColor(Color.TRANSPARENT)
        isVerticalScrollBarEnabled = false
        isHorizontalScrollBarEnabled = false
        overScrollMode = View.OVER_SCROLL_NEVER
        isFocusable = false
        isFocusableInTouchMode = false
        settings.apply {
            javaScriptEnabled = true // Only to update locally bundled SVG motions.
            domStorageEnabled = false
            allowFileAccess = true
            allowContentAccess = false
            allowFileAccessFromFileURLs = false
            allowUniversalAccessFromFileURLs = false
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
            blockNetworkLoads = true
        }
        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?) = true
            override fun onPageFinished(view: WebView?, url: String?) {
                if (url?.startsWith("file:///android_asset/tutors/") != true) return
                val avatar = currentAvatar ?: return
                view?.evaluateJavascript(TutorRoomBuilder.decorate(avatar)) {
                    if (renderer === view) {
                        ready = true
                        sentPhase = null
                        sendState(true)
                    }
                }
            }
        }
    }

    private fun sendState(force: Boolean) {
        if (!ready || visibility != View.VISIBLE) return
        val now = SystemClock.uptimeMillis()
        if (!force && phase == sentPhase &&
            (abs(voiceLevel - sentLevel) < 0.12f || now - sentAt < 120L)
        ) return
        sentAt = now
        sentPhase = phase
        sentLevel = voiceLevel
        val name = phase.name.lowercase(Locale.ROOT)
        val amplitude = String.format(Locale.US, "%.2f", voiceLevel)
        val mouth = if (phase == Phase.SPEAKING) "1" else "0"
        val open = if (phase == Phase.SPEAKING) "8" else "1"
        // The bridge uses only a controlled enum and numeric values, never user speech.
        renderer?.evaluateJavascript(
            "(function(){var s=document.documentElement;if(!s||s.localName!=='svg')return;" +
            "s.setAttribute('data-phase','$name');" +
            "s.style.setProperty('--voice-level','$amplitude');" +
            "var m=document.getElementById('mouthSpeech');" +
            "if(m){m.setAttribute('ry','$open');m.style.opacity='$mouth';}})()", null
        )
    }

    override fun onDetachedFromWindow() {
        release()
        super.onDetachedFromWindow()
    }
}
