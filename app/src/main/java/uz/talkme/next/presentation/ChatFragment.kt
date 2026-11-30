package uz.talkme.next.presentation

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextPaint
import android.text.method.LinkMovementMethod
import android.text.style.ClickableSpan
import android.text.style.ForegroundColorSpan
import android.text.style.ReplacementSpan
import android.text.style.StyleSpan
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.ImageView
import uz.talkme.next.data.AndroidLearnerPreferences
import uz.talkme.next.domain.TutorAvatar
import uz.talkme.next.domain.TutorCatalog
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import uz.talkme.next.R
import uz.talkme.next.databinding.FragmentChatBinding
import uz.talkme.next.domain.*
import kotlin.math.roundToInt

/**
 * Full-screen classroom stage with floating conversation overlay featuring:
 * 1. Real-time TTS active word highlighting (`spokenStart..spokenEnd`).
 * 2. Interactive Whisper-based pronunciation practice mode triggered by tapping any word in the chat history.
 * 3. Inline visual score indicators (`0-100%` rounded pill badges via [PronunciationScoreBadgeSpan])
 *    appearing directly next to practiced words in the chat history.
 */
@AndroidEntryPoint
class ChatFragment : Fragment() {
    private var _binding: FragmentChatBinding? = null
    private val binding get() = checkNotNull(_binding)
    private val model: ChatViewModel by viewModels()
    private var renderedHistorySignature = ""
    private var pendingPronunciationMic = false
    private var selectedTutor: TutorAvatar = TutorCatalog.items.first()

    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val wasPractice = pendingPronunciationMic
        pendingPronunciationMic = false
        if (granted && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            if (wasPractice) model.startPronunciationPractice() else start()
        } else if (!granted) {
            model.fail(Issue.PERMISSION)
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentChatBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val selectedName = AndroidLearnerPreferences(requireContext()).load().tutor
        selectedTutor = TutorCatalog.byName(selectedName)
        binding.character.visibility = if (selectedTutor.isOriginal) View.VISIBLE else View.GONE
        binding.tutorAvatarStage.display(selectedTutor)
        binding.assistantHeadAvatar.visibility = if (selectedTutor.isOriginal) View.VISIBLE else View.GONE
        binding.selectedTutorBadge.visibility = if (selectedTutor.isOriginal) View.GONE else View.VISIBLE
        binding.selectedTutorBadge.text = selectedTutor.symbol
        binding.selectedTutorBadge.contentDescription = selectedTutor.name
        binding.assistantText.movementMethod = LinkMovementMethod.getInstance()
        binding.assistantText.highlightColor = ContextCompat.getColor(requireContext(), R.color.transparent)
        binding.userText.movementMethod = LinkMovementMethod.getInstance()
        binding.userText.highlightColor = ContextCompat.getColor(requireContext(), R.color.transparent)

        binding.practiceListenButton.setOnClickListener {
            model.playPracticeReference()
        }
        binding.practiceRecordButton.setOnClickListener {
            startPracticeRecordingWithPermission()
        }
        binding.practiceCloseButton.setOnClickListener {
            model.dismissPronunciationPractice()
        }

        binding.micButton.setOnClickListener {
            if (model.state.value.practiceWord != null) {
                startPracticeRecordingWithPermission()
            } else if (!model.state.value.active) {
                start()
            } else {
                model.microphone()
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                binding.character.animateWhileVisible(selectedTutor.isOriginal)
                binding.tutorAvatarStage.resumeStage()
                model.introduce(getString(R.string.welcome_explanation))
                try { model.state.collect(::render) }
                finally {
                    _binding?.character?.animateWhileVisible(false)
                    _binding?.tutorAvatarStage?.pauseStage()
                }
            }
        }
    }

    private fun start() {
        if (requireContext().checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            pendingPronunciationMic = false
            permission.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        model.start()
    }

    private fun startPracticeRecordingWithPermission() {
        if (requireContext().checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            pendingPronunciationMic = true
            permission.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        model.startPronunciationPractice()
    }

    private fun render(state: ChatState) {
        val ui = _binding ?: return
        ui.character.update(state.phase, state.level)
        ui.tutorAvatarStage.update(state.phase, state.level)
        ui.tutorAvatarStage.updateDialogue(state.assistantText, state.spokenStart, state.spokenEnd)
        ui.details.visibility = if (state.issue == null) View.GONE else View.VISIBLE
        state.issue?.let { issue ->
            val label = getString(when (issue) {
                Issue.PERMISSION -> R.string.permission_error
                Issue.MODEL -> R.string.model_error
                Issue.MICROPHONE -> R.string.mic_error
                Issue.NETWORK -> R.string.network_error
                Issue.AUTH -> R.string.auth_error
                Issue.API_PERMISSION -> R.string.api_permission_error
                Issue.GEMINI_MODEL -> R.string.gemini_model_error
                Issue.BILLING -> R.string.billing_error
                Issue.REQUEST -> R.string.request_error
                Issue.SERVER -> R.string.server_error
                Issue.QUOTA -> R.string.quota_error
                Issue.RESPONSE -> R.string.response_error
                Issue.TTS -> R.string.tts_error
                Issue.FOCUS -> R.string.focus_error
                Issue.SETUP -> R.string.setup_error
            })
            ui.details.text = state.diagnostic?.let { diagnostic ->
                val code = listOf(diagnostic.status, diagnostic.reason).filter { it.isNotBlank() }.distinct().joinToString(" · ")
                getString(R.string.api_error_details, label, diagnostic.httpCode, code)
            } ?: label
        }

        // Render Interactive Whisper Pronunciation Practice Bar when a word is selected
        val practiceWord = state.practiceWord
        if (!practiceWord.isNullOrBlank()) {
            ui.pronunciationPracticeBar.visibility = View.VISIBLE
            ui.practiceTargetWord.text = practiceWord
            ui.practiceRecordButton.text = getString(
                if (state.practicingRecording) R.string.pronunciation_listening else R.string.pronunciation_practice_speak
            )
            val score = state.practiceScore
            if (score != null) {
                val clamped = score.coerceIn(0, 100)
                val (fgColor, bgColor) = resolveScoreColors(requireContext(), clamped)
                ui.practiceScoreBadge.visibility = View.VISIBLE
                ui.practiceScoreBadge.text = getString(R.string.pronunciation_score_format, clamped)
                ui.practiceScoreBadge.setTextColor(fgColor)
                ui.practiceScoreBadge.background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 12f * resources.displayMetrics.density
                    setColor(bgColor)
                    setStroke((1f * resources.displayMetrics.density).roundToInt().coerceAtLeast(1), fgColor)
                }
                if (state.practiceSpoken.isNotBlank()) {
                    ui.practiceFeedbackText.visibility = View.VISIBLE
                    ui.practiceFeedbackText.text = getString(
                        R.string.pronunciation_heard_format,
                        state.practiceSpoken,
                        clamped
                    )
                } else {
                    ui.practiceFeedbackText.visibility = View.GONE
                }
            } else {
                ui.practiceScoreBadge.visibility = View.GONE
                if (state.practicingRecording) {
                    ui.practiceFeedbackText.visibility = View.VISIBLE
                    ui.practiceFeedbackText.text = getString(R.string.pronunciation_listening)
                } else {
                    ui.practiceFeedbackText.visibility = View.GONE
                }
            }
        } else {
            ui.pronunciationPracticeBar.visibility = View.GONE
        }

        val onWordClick: (String) -> Unit = { clickedWord ->
            model.selectWordForPractice(clickedWord)
        }

        // Render active assistant text with real-time TTS word highlight AND 0-100% pronunciation score indicators!
        val rawAssistant = state.assistantText.ifBlank { getString(R.string.empty_assistant) }
        ui.assistantText.text = formatHighlightedText(
            context = requireContext(),
            text = rawAssistant,
            spokenStart = if (state.phase == Phase.SPEAKING) state.spokenStart else -1,
            spokenEnd = if (state.phase == Phase.SPEAKING) state.spokenEnd else -1,
            wordScores = state.wordScores,
            onWordClick = onWordClick
        )

        // Render latest user utterance (or live System STT partial transcript / listening indicator) with head-only avatar!
        val activeUserText = state.partial.ifBlank { state.userText }
        val showListeningPlaceholder = activeUserText.isBlank() && state.active && state.phase in setOf(Phase.PREPARING, Phase.LISTENING, Phase.TRANSCRIBING)
        if (activeUserText.isNotBlank() || showListeningPlaceholder) {
            ui.userRow.visibility = View.VISIBLE
            val displayedUserText = if (activeUserText.isNotBlank()) activeUserText else getString(R.string.empty_user)
            ui.userText.text = formatHighlightedText(
                context = requireContext(),
                text = displayedUserText,
                spokenStart = -1,
                spokenEnd = -1,
                wordScores = state.wordScores,
                onWordClick = if (activeUserText.isNotBlank()) onWordClick else null
            )
        } else {
            ui.userRow.visibility = View.GONE
        }

        // Render previous conversation history turns with head-only portraits AND inline 0-100% score indicators!
        val earlierTurns = if (state.messages.size > 2) state.messages.dropLast(2) else emptyList()
        val historySignature = "${earlierTurns.size}:${state.userText}:${state.assistantText}:${state.partial}:${state.wordScores.entries.joinToString(",") { "${it.key}=${it.value}" }}"
        if (historySignature != renderedHistorySignature) {
            renderedHistorySignature = historySignature
            ui.historyTurnsContainer.removeAllViews()
            val density = resources.displayMetrics.density
            val avatarPx = (46 * density).toInt()
            val padV = (4 * density).toInt()
            val marginStart = (12 * density).toInt()
            val primaryColor = ContextCompat.getColor(requireContext(), R.color.text_primary)
            val secondaryColor = ContextCompat.getColor(requireContext(), R.color.text_secondary)
            val clearHighlight = ContextCompat.getColor(requireContext(), R.color.transparent)

            for (turn in earlierTurns) {
                val row = LinearLayout(requireContext()).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.TOP
                    setPadding(0, padV, 0, padV)
                }
                val avatar = ImageView(requireContext()).apply {
                    layoutParams = LinearLayout.LayoutParams(avatarPx, avatarPx)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    setImageResource(
                        if (turn.role == "model") R.drawable.talkme_avatar_boy else R.drawable.talkme_avatar_girl
                    )
                    contentDescription = getString(if (turn.role == "model") R.string.assistant else R.string.you)
                }
                val label = TextView(requireContext()).apply {
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        this.marginStart = marginStart
                    }
                    movementMethod = LinkMovementMethod.getInstance()
                    highlightColor = clearHighlight
                    text = formatHighlightedText(
                        context = requireContext(),
                        text = turn.text,
                        spokenStart = -1,
                        spokenEnd = -1,
                        wordScores = state.wordScores,
                        onWordClick = onWordClick
                    )
                    textSize = if (turn.role == "model") 18f else 17f
                    setLineSpacing(4f * density, 1f)
                    setTextColor(if (turn.role == "model") primaryColor else secondaryColor)
                }
                row.addView(avatar)
                row.addView(label)
                ui.historyTurnsContainer.addView(row)
            }
            ui.transcriptScroll.post {
                val b = _binding ?: return@post
                val targetY = when {
                    b.userRow.visibility == View.VISIBLE && state.phase in setOf(Phase.PREPARING, Phase.LISTENING, Phase.TRANSCRIBING) ->
                        b.userRow.top
                    earlierTurns.isEmpty() && b.userRow.visibility != View.VISIBLE ->
                        0
                    else ->
                        b.assistantRow.top
                }
                b.transcriptScroll.smoothScrollTo(0, targetY.coerceAtLeast(0))
            }
        }

        val action = when {
            state.practicingRecording -> R.string.pronunciation_listening
            state.practiceWord != null -> R.string.pronunciation_practice_speak
            !state.active -> R.string.begin
            state.phase in setOf(Phase.SPEAKING, Phase.THINKING, Phase.TRANSCRIBING) -> R.string.interrupt
            state.phase == Phase.MUTED -> R.string.unmute
            else -> R.string.speak
        }
        ui.micButton.contentDescription = getString(if (state.phase == Phase.LISTENING && state.active) R.string.mute else action)
        ui.micButton.setImageResource(R.drawable.talkme_mic_3d)
        ui.micButton.isEnabled = state.phase != Phase.PREPARING
        ui.micButton.alpha = when {
            !ui.micButton.isEnabled -> 0.5f
            state.phase == Phase.MUTED -> 0.65f
            else -> 1f
        }
        if (state.active || state.practicingRecording) {
            requireActivity().window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            requireActivity().window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    override fun onPause() {
        model.stop()
        _binding?.character?.animateWhileVisible(false)
        _binding?.tutorAvatarStage?.pauseStage()
        super.onPause()
    }

    override fun onDestroyView() {
        binding.character.animateWhileVisible(false)
        binding.tutorAvatarStage.release()
        _binding = null
        super.onDestroyView()
    }

    /**
     * Inline visual score indicator (`0-100%`) rendered as a color-coded rounded pill badge
     * immediately next to practiced words in the conversation history.
     */
    internal class PronunciationScoreBadgeSpan(
        val score: Int,
        val bgColor: Int,
        val textColor: Int,
        private val density: Float
    ) : ReplacementSpan() {
        private val pillRect = RectF()
        private val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val label: String = "${score.coerceIn(0, 100)}%"

        override fun getSize(
            paint: Paint,
            text: CharSequence,
            start: Int,
            end: Int,
            fm: Paint.FontMetricsInt?
        ): Int {
            val prevSize = paint.textSize
            val prevFakeBold = paint.isFakeBoldText
            paint.textSize = prevSize * 0.76f
            paint.isFakeBoldText = true
            val textWidth = paint.measureText(label)
            paint.textSize = prevSize
            paint.isFakeBoldText = prevFakeBold
            val padH = 6f * density
            val gapLeft = 3f * density
            return (gapLeft + textWidth + padH * 2f).roundToInt()
        }

        override fun draw(
            canvas: Canvas,
            text: CharSequence,
            start: Int,
            end: Int,
            x: Float,
            top: Int,
            y: Int,
            bottom: Int,
            paint: Paint
        ) {
            val prevSize = paint.textSize
            val prevColor = paint.color
            val prevFakeBold = paint.isFakeBoldText

            paint.textSize = prevSize * 0.76f
            paint.isFakeBoldText = true
            val textWidth = paint.measureText(label)
            val fm = paint.fontMetrics

            val padH = 5.5f * density
            val padV = 1.8f * density
            val gapLeft = 3f * density
            val pillLeft = x + gapLeft
            val pillRight = pillLeft + textWidth + padH * 2f
            val textBaseline = y - prevSize * 0.08f
            val pillTop = textBaseline + fm.ascent - padV
            val pillBottom = textBaseline + fm.descent + padV
            val radius = (pillBottom - pillTop) * 0.5f

            pillRect.set(pillLeft, pillTop, pillRight, pillBottom)

            // Draw pill background
            badgePaint.style = Paint.Style.FILL
            badgePaint.color = bgColor
            canvas.drawRoundRect(pillRect, radius, radius, badgePaint)

            // Draw pill border
            badgePaint.style = Paint.Style.STROKE
            badgePaint.strokeWidth = (1f * density).coerceAtLeast(1f)
            badgePaint.color = textColor
            canvas.drawRoundRect(pillRect, radius, radius, badgePaint)

            // Draw "0-100%" score label inside pill
            paint.color = textColor
            canvas.drawText(label, pillLeft + padH, textBaseline, paint)

            paint.textSize = prevSize
            paint.color = prevColor
            paint.isFakeBoldText = prevFakeBold
        }
    }

    companion object {
        private val wordTokenRegex = Regex("[A-Za-z'’]+")

        internal fun resolveScoreColors(context: Context, score: Int): Pair<Int, Int> {
            val clamped = score.coerceIn(0, 100)
            return when {
                clamped >= 80 -> ContextCompat.getColor(context, R.color.score_good) to
                    ContextCompat.getColor(context, R.color.score_good_bg)
                clamped >= 50 -> ContextCompat.getColor(context, R.color.score_fair) to
                    ContextCompat.getColor(context, R.color.score_fair_bg)
                else -> ContextCompat.getColor(context, R.color.score_low) to
                    ContextCompat.getColor(context, R.color.score_low_bg)
            }
        }

        internal fun formatHighlightedText(
            context: Context,
            text: String,
            spokenStart: Int,
            spokenEnd: Int,
            wordScores: Map<String, Int> = emptyMap(),
            onWordClick: ((String) -> Unit)? = null
        ): CharSequence {
            if (text.isEmpty()) return text
            val hasHighlight = spokenStart in 0 until text.length && spokenEnd > spokenStart
            val safeHighlightStart = if (hasHighlight) spokenStart.coerceIn(0, text.length - 1) else -1
            val safeHighlightEnd = if (hasHighlight) spokenEnd.coerceIn(safeHighlightStart + 1, text.length) else -1

            val accentColor = ContextCompat.getColor(context, R.color.accent)
            val density = context.resources.displayMetrics.density.coerceAtLeast(1f)

            val builder = SpannableStringBuilder()
            var cursor = 0

            for (match in wordTokenRegex.findAll(text)) {
                val origStart = match.range.first
                val origEnd = match.range.last + 1
                if (origStart > cursor) {
                    builder.append(text, cursor, origStart)
                }

                val wordStartInBuilder = builder.length
                val rawWord = match.value
                builder.append(rawWord)
                val wordEndInBuilder = builder.length

                // 1. Apply clean, crisp TTS word highlight (luminous Mint text + Bold, ZERO boxy background fill!)
                if (hasHighlight && origStart < safeHighlightEnd && origEnd > safeHighlightStart) {
                    builder.setSpan(
                        ForegroundColorSpan(accentColor),
                        wordStartInBuilder,
                        wordEndInBuilder,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                    )
                    builder.setSpan(
                        StyleSpan(Typeface.BOLD),
                        wordStartInBuilder,
                        wordEndInBuilder,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                    )
                }

                // 2. Make word tappable to open Whisper interactive pronunciation practice mode
                if (onWordClick != null) {
                    val capturedWord = rawWord
                    builder.setSpan(
                        object : ClickableSpan() {
                            override fun onClick(widget: View) {
                                onWordClick(capturedWord)
                            }

                            override fun updateDrawState(ds: TextPaint) {
                                ds.isUnderlineText = false
                            }
                        },
                        wordStartInBuilder,
                        wordEndInBuilder,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                    )
                }

                // 3. Append visual 0-100% score indicator badge next to the word if practiced!
                val cleanKey = PronunciationScorer.cleanWord(rawWord)
                val wordScore = if (cleanKey.isNotEmpty()) wordScores[cleanKey] else null
                if (wordScore != null) {
                    val clampedScore = wordScore.coerceIn(0, 100)
                    val (fgColor, bgColor) = resolveScoreColors(context, clampedScore)
                    val badgeText = " ${clampedScore}%"
                    val badgeStart = builder.length
                    builder.append(badgeText)
                    val badgeEnd = builder.length
                    builder.setSpan(
                        PronunciationScoreBadgeSpan(
                            score = clampedScore,
                            bgColor = bgColor,
                            textColor = fgColor,
                            density = density
                        ),
                        badgeStart,
                        badgeEnd,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                    )
                    builder.setSpan(
                        ForegroundColorSpan(fgColor),
                        badgeStart,
                        badgeEnd,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                    )
                    builder.setSpan(
                        StyleSpan(Typeface.BOLD),
                        badgeStart,
                        badgeEnd,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                    )
                }

                cursor = origEnd
            }

            if (cursor < text.length) {
                builder.append(text, cursor, text.length)
            }

            // Fallback if spokenStart..spokenEnd pointed to non-word characters
            if (hasHighlight && builder.getSpans(0, builder.length, ForegroundColorSpan::class.java).isEmpty()) {
                val endClamped = safeHighlightEnd.coerceAtMost(builder.length)
                val startClamped = safeHighlightStart.coerceAtMost((endClamped - 1).coerceAtLeast(0))
                if (endClamped > startClamped) {
                    builder.setSpan(ForegroundColorSpan(accentColor), startClamped, endClamped, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    builder.setSpan(StyleSpan(Typeface.BOLD), startClamped, endClamped, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }

            return builder
        }
    }
}
