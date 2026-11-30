package uz.talkme.next.presentation

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import uz.talkme.next.R

/**
 * Dedicated XML screens for the learner experience.
 *
 * Keeps ChatFragment / original TalkMe robot and microphone screen untouched.
 * Google/Telegram auth and AI grading are explicitly not simulated as successful.
 */
class LearningFlowFragment : Fragment() {
    private val languageOptions = listOf(
        "uz" to "🇺🇿 O‘zbek", "en" to "🇬🇧 English", "es" to "🇪🇸 Español",
        "fr" to "🇫🇷 Français", "de" to "🇩🇪 Deutsch", "it" to "🇮🇹 Italiano",
        "ru" to "🇷🇺 Русский", "pt" to "🇵🇹 Português", "ja" to "🇯🇵 日本語",
        "tr" to "🇹🇷 Türkçe", "zh" to "🇨🇳 中文", "ko" to "🇰🇷 한국어",
        "ar" to "🇸🇦 العربية"
    )
    private val stages = listOf("reading", "listening", "speaking_handoff", "writing")
    private val lessons = listOf(
        "At a café", "Introductions", "Daily routines", "Shopping",
        "Travel", "At work", "At the hotel", "Making friends"
    )
    private var screen = "welcome"
    private var nativeCode = "uz"
    private var targetCode = "en"
    private var level = "A1"
    private var goal = "Speaking"
    private var tutor = "TalkMe Robot"
    private var scenario = "At a café"
    private var lessonNumber = 0
    private var stageIndex = 0
    private var selectedAnswer: String? = null
    private var writingText = ""
    private var readCompleted = false
    private var listenCompleted = false
    private var spokeCompleted = false
    private lateinit var choices: LinearLayout
    private lateinit var screenView: View

    private val prefs by lazy {
        requireContext().getSharedPreferences("talkme_learning_ui", Context.MODE_PRIVATE)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        nativeCode = prefs.getString("native", "uz") ?: "uz"
        targetCode = prefs.getString("target", "en") ?: "en"
        level = prefs.getString("level", "A1") ?: "A1"
        goal = prefs.getString("goal", "Speaking") ?: "Speaking"
        tutor = prefs.getString("tutor", "TalkMe Robot") ?: "TalkMe Robot"
        screen = savedInstanceState?.getString("screen")
            ?: if (prefs.getBoolean("onboarded", false)) "home" else "welcome"
        stageIndex = savedInstanceState?.getInt("stage") ?: 0
        scenario = savedInstanceState?.getString("scenario") ?: "At a café"
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("screen", screen)
        outState.putInt("stage", stageIndex)
        outState.putString("scenario", scenario)
        super.onSaveInstanceState(outState)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View {
        val host = android.widget.FrameLayout(requireContext())
        screenView = inflater.inflate(layoutFor(screen), host, false)
        host.addView(screenView)
        populate()
        return host
    }

    private fun layoutFor(name: String): Int = when (name) {
        "welcome" -> R.layout.screen_welcome
        "intro_practice" -> R.layout.screen_intro_practice
        "intro_robot" -> R.layout.screen_intro_robot
        "intro_progress" -> R.layout.screen_intro_progress
        "login" -> R.layout.screen_login
        "signup" -> R.layout.screen_signup
        "native" -> R.layout.screen_native
        "target" -> R.layout.screen_target
        "level" -> R.layout.screen_level
        "goal" -> R.layout.screen_goal
        "home" -> R.layout.screen_home
        "characters" -> R.layout.screen_characters
        "roleplay" -> R.layout.screen_roleplay
        "lessons" -> R.layout.screen_lessons
        "lesson" -> R.layout.screen_lesson
        "reading" -> R.layout.screen_reading
        "listening" -> R.layout.screen_listening
        "speaking_handoff" -> R.layout.screen_speaking_handoff
        "writing" -> R.layout.screen_writing
        "complete" -> R.layout.screen_complete
        "vocabulary" -> R.layout.screen_vocabulary
        "progress" -> R.layout.screen_progress
        "profile" -> R.layout.screen_profile
        "settings" -> R.layout.screen_settings
        "achievements" -> R.layout.screen_achievements
        "history" -> R.layout.screen_history
        else -> R.layout.screen_home
    }

    private fun show(name: String) {
        screen = name
        val parent = view as? ViewGroup ?: return
        val replacement = layoutInflater.inflate(layoutFor(screen), parent, false)
        val index = parent.indexOfChild(screenView)
        if (index < 0) return
        parent.removeViewAt(index)
        parent.addView(replacement, index)
        screenView = replacement
        populate()
    }

    private fun backDestination(): String = when (screen) {
        "welcome" -> "welcome"
        "intro_practice" -> "welcome"
        "intro_robot" -> "intro_practice"
        "intro_progress" -> "intro_robot"
        "login", "signup" -> "welcome"
        "native" -> if (prefs.getBoolean("onboarded", false)) "settings" else "intro_progress"
        "target" -> "native"
        "level" -> "target"
        "goal" -> "level"
        "home" -> "home"
        "characters", "roleplay", "lessons", "vocabulary", "progress", "profile" -> "home"
        "settings", "achievements", "history" -> "profile"
        "lesson" -> "lessons"
        "reading", "listening", "speaking_handoff", "writing" -> "lesson"
        "complete" -> "lessons"
        else -> "home"
    }

    private fun color(id: Int) = ContextCompat.getColor(requireContext(), id)
    private fun option(title: String, description: String = "", selected: Boolean = false, click: () -> Unit) {
        val item = layoutInflater.inflate(R.layout.item_learning_option, choices, false)
        val heading = item.findViewById<TextView>(R.id.optionTitle)
        heading.text = (if (selected) "✓  " else "") + title
        heading.setTextColor(color(if (selected) R.color.accent else R.color.text_primary))
        item.findViewById<TextView>(R.id.optionDescription).apply {
            text = description
            visibility = if (description.isBlank()) View.GONE else View.VISIBLE
        }
        item.setOnClickListener { click() }
        choices.addView(item)
    }
    private fun status(message: String) =
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
    private fun persist() {
        prefs.edit().putString("native", nativeCode).putString("target", targetCode)
            .putString("level", level).putString("goal", goal).putString("tutor", tutor).apply()
    }
    private fun launchOriginalRobot() {
        // The existing voiceChat destination remains the only full-screen speaking UI.
        findNavController().navigate(R.id.voiceChat)
    }
    private fun startLesson(index: Int) {
        lessonNumber = index
        scenario = lessons[index]
        stageIndex = 0
        selectedAnswer = null
        readCompleted = false
        listenCompleted = false
        spokeCompleted = false
        writingText = ""
        show("lesson")
    }
    private fun advance() {
        selectedAnswer = null
        if (stageIndex == stages.lastIndex) {
            prefs.edit().putInt("completed_lessons", prefs.getInt("completed_lessons", 0) + 1).apply()
            show("complete")
        } else {
            stageIndex++
            show(stages[stageIndex])
        }
    }
    private fun populate() {
        choices = screenView.findViewById(R.id.flowChoices)
        choices.removeAllViews()
        val back = screenView.findViewById<TextView>(R.id.flowBack)
        back.visibility = if (screen == "welcome" || screen == "home") View.INVISIBLE else View.VISIBLE
        back.setOnClickListener { show(backDestination()) }
        val title = screenView.findViewById<TextView>(R.id.flowTitle)
        val subtitle = screenView.findViewById<TextView>(R.id.flowSubtitle)
        val primary = screenView.findViewById<Button>(R.id.flowPrimary)
        when (screen) {
            "welcome" -> {
                option("Already have an account?", "Google and Telegram sign-in options") { show("login") }
                primary.setOnClickListener { show("intro_practice") }
            }
            "intro_practice" -> {
                option("📖  Reading", "Understand a real-world conversation")
                { show("intro_robot") }
                option("🎧  Listening", "Build natural listening comprehension")
                { show("intro_robot") }
                primary.setOnClickListener { show("intro_robot") }
            }
            "intro_robot" -> {
                option("🤖  Original TalkMe robot", "Full-screen AI conversation with one microphone")
                { show("intro_progress") }
                primary.setOnClickListener { show("intro_progress") }
            }
            "intro_progress" -> {
                option("✦  Personalized lessons", "Daily learning and progress")
                { show("native") }
                primary.setOnClickListener { show("native") }
            }
            "login", "signup" -> {
                option("✈  Continue with Telegram", "Requires secure Telegram login backend") {
                    status("Telegram OAuth backend is not connected yet")
                }
                option("G  Continue with Google", "Requires Google authentication integration") {
                    status("Google OAuth is not connected yet")
                }
                option(if (screen == "login") "Create an account" else "Sign in instead") {
                    show(if (screen == "login") "signup" else "login")
                }
                primary.setOnClickListener { show("native") }
            }
            "native", "target" -> {
                val isNative = screen == "native"
                languageOptions.forEach { (code, name) ->
                    option(name, code.uppercase(), code == if (isNative) nativeCode else targetCode) {
                        if (isNative) nativeCode = code else targetCode = code
                        persist()
                        populate()
                    }
                }
                primary.setOnClickListener {
                    if (!isNative && nativeCode == targetCode) {
                        status("Choose a different language to learn")
                    } else {
                        show(if (isNative) "target" else "level")
                    }
                }
            }
            "level" -> {
                listOf("A0", "A1", "A2", "B1", "B2", "C1", "C2").forEach {
                    val description = when (it) {
                        "A0" -> "Starting from zero"
                        "A1" -> "Beginner"
                        "A2" -> "Elementary"
                        "B1" -> "Intermediate"
                        "B2" -> "Upper intermediate"
                        "C1" -> "Advanced"
                        else -> "Proficiency"
                    }
                    option(it, description, it == level) { level = it; persist(); populate() }
                }
                primary.setOnClickListener { show("goal") }
            }
            "goal" -> {
                listOf("Speaking", "Travel", "Work", "Study", "Daily conversations", "Exams").forEach {
                    option(it, selected = goal == it) { goal = it; persist(); populate() }
                }
                primary.setOnClickListener {
                    prefs.edit().putBoolean("onboarded", true).apply()
                    show("home")
                }
            }
            "home" -> {
                title.text = "Hello! Welcome back"
                subtitle.text = "Learn \u00b7 $level   |   ${languageOptions.find { it.first == targetCode }?.second ?: targetCode}"
                screenView.findViewById<TextView>(R.id.flowLevelBadge)?.text = "$level  ·  LEVEL"
                option("🤖  AI Tutor", "Talk with your existing full-screen robot") { launchOriginalRobot() }
                option("🎭  Role Play", "Airport, café, hotel, shopping and work") { show("roleplay") }
                option("✨  Choose Character", "Default: original TalkMe Robot") { show("characters") }
                option("📚  Lessons", "Reading → Listening → Speaking → Writing") { show("lessons") }
                option("🔤  Vocabulary", "Words and useful phrases") { show("vocabulary") }
                option("📈  Progress", "Your learning milestones") { show("progress") }
                option("👤  Profile", "Account and learning settings") { show("profile") }
                primary.setOnClickListener { show("lessons") }
            }
            "characters" -> {
                listOf("TalkMe Robot", "Emma", "Noah", "Sophia").forEach {
                    option(it, if (it == "TalkMe Robot") "Available · Original full-screen AI Tutor"
                        else "Preview only · Character not yet implemented", it == tutor) {
                        if (it != "TalkMe Robot") status("Character preview only; original robot is available")
                        else { tutor = it; persist(); populate() }
                    }
                }
                primary.setOnClickListener { launchOriginalRobot() }
            }
            "roleplay" -> {
                listOf("At a café", "Airport & travel", "Hotel check-in", "Shopping",
                    "Job interview", "Meeting friends", "At the doctor").forEach {
                    option(it, "Real-life AI conversation", scenario == it) {
                        scenario = it
                        populate()
                    }
                }
                option("Scenario setup", "AI Tutor currently uses its existing prompt; scenario prompts are not yet connected.")
                { status("Scenario-specific AI prompts are not connected") }
                primary.setOnClickListener { launchOriginalRobot() }
            }
            "lessons" -> {
                lessons.forEachIndexed { i, name ->
                    option("0${i + 1}  ·  $name", "Reading · Listening · Speaking · Writing") {
                        startLesson(i)
                    }
                }
                primary.setOnClickListener { startLesson(0) }
            }
            "lesson" -> {
                title.text = scenario
                subtitle.text = "Lesson ${lessonNumber + 1} · Four connected skills"
                stages.forEachIndexed { index, name ->
                    val completed = index < stageIndex
                    option("${index + 1}. ${if (index == 2) "Speaking" else name.replaceFirstChar { it.uppercase() }}",
                        if (completed) "Completed this session" else if (index == stageIndex) "Current step" else "Locked until previous step",
                        completed || index == stageIndex) {
                        if (index <= stageIndex) show(stages[index]) else status("Finish the previous skill first")
                    }
                }
                primary.text = "Continue · ${listOf("Reading", "Listening", "Speaking", "Writing")[stageIndex]}"
                primary.setOnClickListener { show(stages[stageIndex]) }
            }
            "reading", "listening" -> {
                title.text = if (screen == "reading") "Reading · $scenario" else "Listening · $scenario"
                val options = if (screen == "reading") listOf("A cup of coffee", "A glass of juice", "A sandwich")
                    else listOf("A coffee", "A tea", "A cake")
                if (screen == "listening") {
                    // No audio is fabricated; this is explicitly a UI preview.
                    screenView.findViewById<TextView>(R.id.flowAudioStatus)?.text =
                        "♫   AUDIO NOT YET CONNECTED"
                }
                options.forEach {
                    option(it, selected = selectedAnswer == it) { selectedAnswer = it; populate() }
                }
                primary.text = if (screen == "reading") "Check answer" else "Continue preview"
                primary.setOnClickListener {
                    if (selectedAnswer == null) status("Choose an answer")
                    else if (selectedAnswer != options.first()) status("Try again. Read the conversation carefully.")
                    else {
                        if (screen == "reading") readCompleted = true else listenCompleted = true
                        advance()
                    }
                }
            }
            "speaking_handoff" -> {
                title.text = "Speaking · $scenario"
                option("Full-screen TalkMe Robot", "Original 3D robot, transcript and one microphone") {
                    launchOriginalRobot()
                }
                option("I've finished speaking", "Continue to writing after your conversation") {
                    spokeCompleted = true
                    advance()
                }
                primary.text = "Open the robot"
                primary.setOnClickListener { launchOriginalRobot() }
            }
            "writing" -> {
                title.text = "Writing · $scenario"
                val edit = screenView.findViewById<EditText>(R.id.flowWritingInput)
                edit.setText(writingText)
                option("Example", "Could I have a cup of coffee, please?")
                { status("Write your own polite request above") }
                primary.setOnClickListener {
                    writingText = edit.text.toString().trim()
                    if (writingText.length < 8) status("Please write a complete sentence")
                    else advance()
                }
            }
            "complete" -> {
                title.text = "Lesson complete!"
                option("✓  Reading", "Finished") {}
                option("✓  Listening", "Preview activity finished") {}
                option("✓  Speaking", "Marked as finished by learner") {}
                option("✓  Writing", "Answer saved in this session") {}
                option("Progress", "This is local UI progress, not an AI assessment") {}
                primary.setOnClickListener { show("lessons") }
            }
            "vocabulary" -> {
                listOf("coffee" to "a popular drink", "please" to "polite request",
                    "order" to "ask for food or drink", "barista" to "coffee shop worker",
                    "could" to "a polite way to ask", "receipt" to "proof of payment").forEach {
                    option(it.first, it.second) {}
                }
                primary.setOnClickListener { show("lessons") }
            }
            "progress" -> {
                val count = prefs.getInt("completed_lessons", 0)
                option("Lessons completed", "$count") {}
                option("Current level", level) {}
                option("Reading", if (readCompleted) "Practiced this session" else "Ready to practice") {}
                option("Listening", if (listenCompleted) "Practiced this session" else "Ready to practice") {}
                option("Speaking", if (spokeCompleted) "Marked as practiced" else "Ready to practice") {}
                option("Writing", "Practice with your lessons") {}
                screenView.findViewById<android.widget.ProgressBar>(R.id.flowProgressBar)?.progress =
                    (count * 10).coerceAtMost(100)
                primary.setOnClickListener { show("lessons") }
            }
            "profile" -> {
                option("Learning language", languageOptions.find { it.first == targetCode }?.second ?: targetCode) { show("target") }
                option("Native language", languageOptions.find { it.first == nativeCode }?.second ?: nativeCode) { show("native") }
                option("My level", level) { show("level") }
                option("Achievements", "Your milestones") { show("achievements") }
                option("Learning history", "Recent activity") { show("history") }
                option("Settings", "Preferences and account") { show("settings") }
                primary.setOnClickListener { show("settings") }
            }
            "settings" -> {
                option("App language", languageOptions.find { it.first == nativeCode }?.second ?: nativeCode) { show("native") }
                option("Learning language", languageOptions.find { it.first == targetCode }?.second ?: targetCode) { show("target") }
                option("Level", level) { show("level") }
                option("AI Tutor", tutor) { show("characters") }
                option("Account", "Google · Telegram") { show("login") }
                option("Localization", "13 selectable languages; full interface translations are not complete") {}
                option("Notifications", "Not yet connected") {}
                primary.setOnClickListener { show("home") }
            }
            "achievements" -> {
                option("🏆  First steps", "Start your learning path") {}
                option("✦  Daily practice", "Keep learning day by day") {}
                option("🎯  Four skills", "Complete a lesson") {}
                primary.setOnClickListener { show("profile") }
            }
            "history" -> {
                option("Completed lessons", prefs.getInt("completed_lessons", 0).toString()) {}
                option("Lesson history sync", "Account sync integration pending") {}
                primary.setOnClickListener { show("profile") }
            }
        }
    }
}
