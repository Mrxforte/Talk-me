package uz.talkme.next.presentation

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.result.contract.ActivityResultContracts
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

/** Full-screen character and one microphone; the existing voice pipeline is preserved. */
@AndroidEntryPoint
class ChatFragment : Fragment() {
    private var _binding: FragmentChatBinding? = null
    private val binding get() = checkNotNull(_binding)
    private val model: ChatViewModel by viewModels()
    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) start()
        else if (!granted) model.fail(Issue.PERMISSION)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentChatBinding.inflate(inflater, container, false)
        return binding.root
    }
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.micButton.setOnClickListener {
            if (!model.state.value.active) start() else model.microphone()
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                binding.character.animateWhileVisible(true)
                try { model.state.collect(::render) }
                finally { _binding?.character?.animateWhileVisible(false) }
            }
        }
    }
    private fun start() {
        if (requireContext().checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            permission.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        model.start()
    }
    private fun render(state: ChatState) {
        val ui = _binding ?: return
        ui.character.update(state.phase, state.level)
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
        val action = when {
            !state.active -> R.string.begin
            state.phase in setOf(Phase.SPEAKING, Phase.THINKING, Phase.TRANSCRIBING) -> R.string.interrupt
            state.phase == Phase.MUTED -> R.string.unmute
            else -> R.string.speak
        }
        ui.micButton.contentDescription = getString(if (state.phase == Phase.LISTENING) R.string.mute else action)
        ui.micButton.setImageResource(if (state.phase == Phase.MUTED) R.drawable.ic_mic_off else R.drawable.ic_mic)
        ui.micButton.isEnabled = state.phase != Phase.PREPARING
        ui.micButton.alpha = if (ui.micButton.isEnabled) 1f else 0.5f
        if (state.active) requireActivity().window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else requireActivity().window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
    override fun onPause() {
        model.stop()
        _binding?.character?.animateWhileVisible(false)
        super.onPause()
    }
    override fun onDestroyView() {
        binding.character.animateWhileVisible(false)
        _binding = null
        super.onDestroyView()
    }
}
