package uz.talkme.next.presentation

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.SystemClock
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.TextView
import android.graphics.Typeface
import androidx.core.content.ContextCompat
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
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

@AndroidEntryPoint
class ChatFragment : Fragment() {
    private var _binding: FragmentChatBinding? = null
    private val binding get() = checkNotNull(_binding)
    private val model: ChatViewModel by viewModels()
    private var transcriptVisible = true
    private var wasActive = false
    private var renderedMessages: List<Turn> = emptyList()
    private var renderedPartial: String = ""
    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) start()
        else if (!granted) model.fail(Issue.PERMISSION)
    }
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentChatBinding.inflate(inflater, container, false)
        return binding.root
    }
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val pad = resources.getDimensionPixelSize(R.dimen.space_large)
        ViewCompat.setOnApplyWindowInsetsListener(view) { root, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            root.setPadding(pad + bars.left, pad + bars.top, pad + bars.right, pad + bars.bottom)
            insets
        }
        binding.micButton.setOnClickListener { if (model.state.value.active) model.microphone() else start() }
        binding.endButton.setOnClickListener { model.stop() }
        binding.transcriptButton.setOnClickListener {
            transcriptVisible = !transcriptVisible
            binding.transcriptScroll.visibility = if (transcriptVisible) View.VISIBLE else View.GONE
            binding.transcriptButton.contentDescription = getString(
                if (transcriptVisible) R.string.hide_transcript else R.string.show_transcript)
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                binding.orb.animateWhileVisible(true)
                try { model.state.collect(::render) }
                finally { _binding?.orb?.animateWhileVisible(false) }
            }
        }
    }
    private fun start() {
        if (requireContext().checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            permission.launch(Manifest.permission.RECORD_AUDIO); return
        }
        model.start()
    }
    private fun render(state: ChatState) {
        val ui = _binding ?: return
        ui.status.setText(when (state.phase) {
            Phase.IDLE -> R.string.idle
            Phase.PREPARING -> R.string.preparing
            Phase.LISTENING -> R.string.listening
            Phase.TRANSCRIBING -> R.string.transcribing
            Phase.THINKING -> R.string.thinking
            Phase.SPEAKING -> R.string.speaking
            Phase.MUTED -> R.string.muted
            Phase.ERROR -> R.string.error
        })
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
        if (renderedMessages != state.messages || renderedPartial != state.partial) {
            renderedMessages = state.messages
            renderedPartial = state.partial
            val parent = ui.conversationHistory
            parent.removeAllViews()
            val entries = state.messages + if (state.partial.isNotBlank()) listOf(Turn("user", state.partial)) else emptyList()
            if (entries.isEmpty()) {
                parent.addView(TextView(requireContext()).apply {
                    text = getString(R.string.empty_user)
                    setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary))
                    textSize = 16f
                })
            }
            entries.forEach { entry ->
                parent.addView(TextView(requireContext()).apply {
                    text = getString(if (entry.role == "user") R.string.you else R.string.assistant)
                    setTextColor(ContextCompat.getColor(requireContext(),
                        if (entry.role == "user") R.color.text_secondary else R.color.accent))
                    textSize = 11f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setPadding(0, resources.getDimensionPixelSize(R.dimen.space_medium), 0, 0)
                })
                parent.addView(TextView(requireContext()).apply {
                    text = entry.text
                    setTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary))
                    textSize = 17f
                    setTextIsSelectable(true)
                    setPadding(0, resources.getDimensionPixelSize(R.dimen.space_small), 0, 0)
                })
            }
            ui.transcriptScroll.post { _binding?.transcriptScroll?.fullScroll(View.FOCUS_DOWN) }
        }
        val action = when {
            !state.active -> R.string.begin
            state.phase in setOf(Phase.SPEAKING, Phase.THINKING, Phase.TRANSCRIBING) -> R.string.interrupt
            state.phase == Phase.MUTED -> R.string.unmute
            else -> R.string.speak
        }
        ui.actionLabel.setText(action)
        ui.micButton.contentDescription = getString(
            if (state.phase == Phase.LISTENING) R.string.mute else action)
        ui.micButton.setImageResource(if (state.phase == Phase.MUTED) R.drawable.ic_mic_off else R.drawable.ic_mic)
        ui.micButton.isEnabled = state.phase != Phase.PREPARING
        ui.micButton.alpha = if (ui.micButton.isEnabled) 1f else 0.5f
        ui.endButton.isEnabled = state.active
        ui.endButton.alpha = if (state.active) 1f else 0.4f
        ui.orb.update(state.phase, state.level)
        if (state.active && !wasActive) { ui.timer.base = SystemClock.elapsedRealtime(); ui.timer.start() }
        if (!state.active) ui.timer.stop()
        wasActive = state.active
        if (state.active) requireActivity().window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else requireActivity().window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
    override fun onPause() {
        model.stop(); _binding?.orb?.animateWhileVisible(false)
        super.onPause()
    }
    override fun onDestroyView() {
        binding.orb.animateWhileVisible(false)
        _binding = null
        renderedMessages = emptyList()
        renderedPartial = ""
        super.onDestroyView()
    }
}
