package uz.talkme.next.presentation

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import uz.talkme.next.R

/**
 * Native learning flow. The original ChatFragment, robot, splash drawable and launcher icon
 * are deliberately untouched. This is UI-only; no fake OAuth or lesson completion API.
 */
class LearningFlowFragment : Fragment() {
    private val languages = listOf(
        "uz" to "O‘zbek", "en" to "English", "es" to "Español", "fr" to "Français",
        "de" to "Deutsch", "it" to "Italiano", "ru" to "Русский",
        "pt" to "Português", "ja" to "日本語", "tr" to "Türkçe",
        "zh" to "中文", "ko" to "한국어", "ar" to "العربية"
    )
    private val stages = listOf("Reading", "Listening", "Speaking", "Writing")
    private lateinit var root: LinearLayout
    private var screen = "welcome"
    private var stageIndex = 0
    private var native = "uz"
    private var target = "en"
    private var level = "A1"
    private var goal = "Speaking"
    private var tutor = "TalkMe Robot"
    private var scenario = "At a café"
    private var answer = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val preferences = requireContext().getSharedPreferences("talkme_learning_ui", Context.MODE_PRIVATE)
        native = preferences.getString("native", "uz") ?: "uz"
        target = preferences.getString("target", "en") ?: "en"
        level = preferences.getString("level", "A1") ?: "A1"
        screen = savedInstanceState?.getString("flow_screen")
            ?: if (preferences.getBoolean("onboarded", false)) "home" else "welcome"
        stageIndex = savedInstanceState?.getInt("stage", 0) ?: 0
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("flow_screen", screen)
        outState.putInt("stage", stageIndex)
        super.onSaveInstanceState(outState)
    }

    override fun onCreateView(inflater: android.view.LayoutInflater, container: ViewGroup?, state: Bundle?): View {
        val scroll = ScrollView(requireContext()).apply {
            isFillViewport = true
            setBackgroundColor(color(R.color.background))
        }
        root = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(38), dp(22), dp(24))
        }
        scroll.addView(root)
        render()
        return scroll
    }

    private fun color(id: Int) = ContextCompat.getColor(requireContext(), id)
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun persist() {
        requireContext().getSharedPreferences("talkme_learning_ui", Context.MODE_PRIVATE).edit()
            .putString("native", native).putString("target", target).putString("level", level).apply()
    }
    private fun go(destination: String) { screen = destination; render() }
    private fun label(value: String, size: Float = 16f, muted: Boolean = false, bold: Boolean = false): TextView =
        TextView(requireContext()).apply {
            text = value
            textSize = size
            setTextColor(color(if (muted) R.color.text_secondary else R.color.text_primary))
            if (bold) setTypeface(null, Typeface.BOLD)
            setPadding(0, dp(6), 0, dp(7))
        }
    private fun heading(title: String, subtitle: String = "") {
        root.addView(label(title, 29f, bold = true))
        if (subtitle.isNotEmpty()) root.addView(label(subtitle, 15f, muted = true))
        gap(12)
    }
    private fun gap(height: Int) {
        root.addView(View(requireContext()), LinearLayout.LayoutParams(1, dp(height)))
    }
    private fun panel(): LinearLayout = LinearLayout(requireContext()).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(13), dp(16), dp(13))
        background = GradientDrawable().apply {
            setColor(color(R.color.surface))
            cornerRadius = dp(18).toFloat()
        }
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) }
    }
    private fun option(title: String, description: String = "", selected: Boolean = false, action: () -> Unit) {
        val item = panel()
        val titleView = label((if (selected) "✓  " else "") + title, 17f, bold = selected)
        if (selected) titleView.setTextColor(color(R.color.accent))
        item.addView(titleView)
        if (description.isNotEmpty()) item.addView(label(description, 13f, muted = true))
        item.minimumHeight = dp(60)
        item.isClickable = true
        item.isFocusable = true
        item.setOnClickListener { action() }
        root.addView(item)
    }
    private fun button(title: String, action: () -> Unit) {
        val b = Button(requireContext()).apply {
            text = title
            isAllCaps = false
            textSize = 16f
            setTextColor(color(R.color.accent_text))
            background = GradientDrawable().apply {
                setColor(color(R.color.accent))
                cornerRadius = dp(18).toFloat()
            }
            minimumHeight = dp(56)
            setOnClickListener { action() }
        }
        root.addView(b, LinearLayout.LayoutParams(-1, dp(56)).apply { topMargin = dp(8); bottomMargin = dp(12) })
    }
    private fun back(destination: String = "home") { option("←  Back") { go(destination) } }
    private fun launchTutor() {
        // Reuse the exact existing full-screen robot/Whisper/Gemini conversation destination.
        findNavController().navigate(R.id.voiceChat)
    }
    private fun render() {
        if (!::root.isInitialized) return
        root.removeAllViews()
        when (screen) {
            "welcome" -> {
                gap(42)
                val logo = ImageView(requireContext()).apply {
                    setImageResource(R.drawable.ic_launcher)
                    contentDescription = getString(R.string.app_name)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                }
                root.addView(logo, LinearLayout.LayoutParams(-1, dp(118)))
                heading("TalkMe", "Learn languages through real conversations.")
                option("Reading · Listening · Speaking · Writing", "Four connected skills in every lesson.") {}
                button("Get started") { go("native") }
                option("Sign in") { go("login") }
            }
            "login" -> {
                heading("Welcome back", "Sign in to synchronize progress.")
                option("Continue with Telegram", "Secure authentication requires the TalkMe server to be configured.") {
                    Toast.makeText(requireContext(), "Telegram OAuth server integration pending", Toast.LENGTH_LONG).show()
                }
                option("Continue with Google", "Authentication provider integration pending.") {
                    Toast.makeText(requireContext(), "Google OAuth integration pending", Toast.LENGTH_LONG).show()
                }
                button("Continue without account") { go("native") }
            }
            "native", "target" -> {
                val choosingNative = screen == "native"
                heading(if (choosingNative) "Sizning tilingiz" else "O‘rganmoqchi bo‘lgan tilingiz",
                    if (choosingNative) "Choose your interface language" else "Choose your learning language")
                languages.forEach { (code, name) ->
                    option(name, code.uppercase(), (if (choosingNative) native else target) == code) {
                        if (choosingNative) native = code else target = code
                        persist()
                        render()
                    }
                }
                button("Continue") { go(if (choosingNative) "target" else "level") }
            }
            "level" -> {
                heading("Choose your level", "Your lessons will follow this starting point.")
                listOf("A0", "A1", "A2", "B1", "B2", "C1", "C2").forEach { item ->
                    option(item, when (item) {
                        "A0" -> "Absolute beginner"
                        "A1", "A2" -> "Beginner / Elementary"
                        "B1", "B2" -> "Intermediate / Upper intermediate"
                        else -> "Advanced / Proficient"
                    }, level == item) { level = item; persist(); render() }
                }
                button("Continue") { go("goal") }
            }
            "goal" -> {
                heading("What's your goal?", "You can change this at any time.")
                listOf("Speaking", "Travel", "Work", "Study", "Daily conversation", "Exams").forEach {
                    option(it, selected = goal == it) { goal = it; render() }
                }
                button("Start learning") {
                    requireContext().getSharedPreferences("talkme_learning_ui", Context.MODE_PRIVATE)
                        .edit().putBoolean("onboarded", true).apply()
                    go("home")
                }
            }
            "home" -> {
                heading("TalkMe", "Your personalized language studio · $level")
                option("🤖  AI Tutor", "Your existing full-screen robot conversation.") { launchTutor() }
                option("🎭  Role Play", "Practice real-life situations.") { go("roleplay") }
                option("👤  Choose AI Tutor", "Select your preferred teaching character.") { go("characters") }
                option("📖  Lessons", "Reading → Listening → Speaking → Writing.") { go("lessons") }
                option("📚  Vocabulary", "Build your own word list.") { go("vocabulary") }
                option("📈  Progress", "View your learning journey.") { go("progress") }
                option("⚙  Profile & Settings", "Languages, level, preferences.") { go("profile") }
            }
            "characters" -> {
                back()
                heading("Choose AI Tutor", "Your original TalkMe robot is the default.")
                listOf("TalkMe Robot", "Emma", "Noah", "Sophia").forEach {
                    option(it, if (it == "TalkMe Robot") "Available · Original voice screen" else "Character preview · Not yet integrated",
                        tutor == it) { tutor = it; render() }
                }
                button("Talk with tutor") {
                    if (tutor == "TalkMe Robot") launchTutor()
                    else Toast.makeText(requireContext(), "This character is not integrated yet", Toast.LENGTH_SHORT).show()
                }
            }
            "roleplay" -> {
                back()
                heading("Choose a Role Play", "Learn through realistic scenarios.")
                listOf("At a café", "Airport & travel", "Hotel check-in", "Shopping", "Job interview", "Meeting friends", "At the doctor").forEach {
                    option(it, selected = scenario == it) { scenario = it; render() }
                }
                button("Practice with AI Tutor") {
                    // The existing ChatFragment remains unmodified; scenario-specific prompting is future work.
                    launchTutor()
                }
            }
            "lessons" -> {
                back()
                heading("Lessons", "Four skills per lesson. One continuous learning path.")
                listOf("At a café", "Introducing yourself", "Daily routines", "Shopping", "Travel", "At work").forEachIndexed { index, item ->
                    option("Lesson ${index + 1} · $item", "Reading · Listening · Speaking · Writing") {
                        scenario = item
                        stageIndex = 0
                        go("lesson")
                    }
                }
            }
            "lesson" -> {
                back("lessons")
                heading("Lesson · $scenario", "Complete all four skills in order.")
                stages.forEachIndexed { index, stage ->
                    option("${index + 1}. $stage",
                        if (index == stageIndex) "Current step" else if (index < stageIndex) "Completed in this session" else "Next step",
                        index == stageIndex) {
                        if (index <= stageIndex) go("exercise")
                    }
                }
                button("Continue · ${stages[stageIndex]}") { go("exercise") }
            }
            "exercise" -> {
                back("lesson")
                heading("${stages[stageIndex]} · $scenario", "Step ${stageIndex + 1} of 4")
                when (stageIndex) {
                    0 -> {
                        root.addView(label("At a café, a customer asks the barista: “Could I have a cup of coffee, please?” The barista replies: “Of course!”", 18f))
                        root.addView(label("What does the customer order?", 17f, bold = true))
                        listOf("A cup of coffee", "A glass of juice", "A sandwich").forEach {
                            option(it, selected = answer == it) { answer = it; render() }
                        }
                    }
                    1 -> {
                        root.addView(label("Listening practice", 19f, bold = true))
                        root.addView(label("Audio exercises need localized lesson recordings. For now, read the dialogue and answer:", muted = true))
                        root.addView(label("Customer: Could I have a cup of coffee, please?"))
                        listOf("A cup of coffee", "A cup of tea", "A cake").forEach {
                            option(it, selected = answer == it) { answer = it; render() }
                        }
                    }
                    2 -> {
                        root.addView(label("Speak with your existing AI Tutor robot.", 18f))
                        button("Open full-screen speaking") { launchTutor() }
                        root.addView(label("After speaking, return to the lesson to proceed.", muted = true))
                    }
                    else -> {
                        root.addView(label("Write a polite request for a drink.", 18f))
                        val edit = EditText(requireContext()).apply {
                            hint = "Could I have..."
                            setText(answer)
                            setTextColor(color(R.color.text_primary))
                            setHintTextColor(color(R.color.text_secondary))
                            minLines = 3
                        }
                        root.addView(edit)
                        button("Save writing") {
                            answer = edit.text.toString()
                            if (answer.isBlank()) Toast.makeText(requireContext(), "Write an answer first", Toast.LENGTH_SHORT).show()
                            else finishStage()
                        }
                    }
                }
                if (stageIndex != 3) button("Continue to next skill") { finishStage() }
            }
            "complete" -> {
                heading("Lesson complete!", "You visited Reading, Listening, Speaking and Writing.")
                root.addView(label("This is UI progress only; graded results and server sync are not yet connected.", muted = true))
                button("Back to lessons") { stageIndex = 0; go("lessons") }
                option("Home") { go("home") }
            }
            "vocabulary" -> {
                back()
                heading("Vocabulary", "Useful words for daily conversations.")
                listOf("coffee — qahva", "please — iltimos", "order — buyurtma", "hello — salom").forEach { option(it) {} }
            }
            "progress" -> {
                back()
                heading("My progress", "Your learning overview.")
                option("Level", level) {}
                option("Current lesson", scenario) {}
                option("Skills", "Reading · Listening · Speaking · Writing") {}
                root.addView(label("Real progress and streaks will appear when lesson persistence is integrated.", muted = true))
            }
            "profile" -> {
                back()
                heading("Profile & Settings")
                option("Native language", languages.firstOrNull { it.first == native }?.second ?: native) { go("native") }
                option("Learning language", languages.firstOrNull { it.first == target }?.second ?: target) { go("target") }
                option("Level", level) { go("level") }
                option("AI Tutor", tutor) { go("characters") }
                option("Role Play", scenario) { go("roleplay") }
                option("Localization", "13 languages available for selection; full translations are in progress.") {}
                option("Sign in", "Google / Telegram") { go("login") }
            }
        }
    }

    private fun finishStage() {
        answer = ""
        if (stageIndex == stages.lastIndex) go("complete")
        else { stageIndex++; go("lesson") }
    }
}
