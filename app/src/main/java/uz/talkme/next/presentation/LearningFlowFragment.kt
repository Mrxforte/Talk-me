package uz.talkme.next.presentation

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebResourceRequest
import uz.talkme.next.domain.Phase
import uz.talkme.next.domain.TutorCatalog
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import uz.talkme.next.R
import uz.talkme.next.data.AndroidLearnerPreferences
import uz.talkme.next.domain.LearningCatalog
import uz.talkme.next.domain.LearnerSettings
import uz.talkme.next.domain.LearnerPreferences

/**
 * Dedicated XML screens for the learner experience.
 *
 * Keeps ChatFragment / original TalkMe robot and microphone screen untouched.
 * Google/Telegram auth and AI grading are explicitly not simulated as successful.
 */
class LearningFlowFragment : Fragment() {
    private val languageOptions get() = LearningCatalog.languages.map { it.code to it.label }
    private val stages = listOf("reading", "listening", "speaking_handoff", "writing")
    private val lessons get() = LearningCatalog.lessons.map { it.title }
    private var screen = "welcome"
    private var nativeCode = "uz"
    private var targetCode = "en"
    private var level = "A1"
    private var goal = "Speaking"
    private var tutor = "TalkMe Robot"
    private var previewTutorId = "talkme_robot"
    private var scenario = "At a café"
    private var lessonNumber = 0
    private var stageIndex = 0
    private var selectedAnswer: String? = null
    private var writingText = ""
    private var flashcardIndex = 0
    private var flashcardRevealed = false
    private var selectedGrammarTopic = 0
    private var readCompleted = false
    private var listenCompleted = false
    private var spokeCompleted = false
    private lateinit var choices: LinearLayout
    private lateinit var screenView: View

    private lateinit var settingsRepository: LearnerPreferences
    private lateinit var currentSettings: LearnerSettings
    private lateinit var optionRenderer: LearningOptionRenderer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settingsRepository = AndroidLearnerPreferences(requireContext())
        currentSettings = settingsRepository.load()
        nativeCode = currentSettings.nativeLanguage
        targetCode = currentSettings.targetLanguage
        level = currentSettings.level
        goal = currentSettings.goal
        tutor = currentSettings.tutor
        screen = savedInstanceState?.getString("screen")
            ?: if (currentSettings.onboarded) "home" else "welcome"
        stageIndex = savedInstanceState?.getInt("stage") ?: 0
        scenario = savedInstanceState?.getString("scenario") ?: "At a café"
        previewTutorId = savedInstanceState?.getString("previewTutorId") ?: "talkme_robot"
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("screen", screen)
        outState.putInt("stage", stageIndex)
        outState.putString("scenario", scenario)
        outState.putString("previewTutorId", previewTutorId)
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
        "tutor_preview" -> R.layout.screen_tutor_preview
        "roleplay" -> R.layout.screen_roleplay
        "lessons" -> R.layout.screen_lessons
        "lesson" -> R.layout.screen_lesson
        "reading" -> R.layout.screen_reading
        "listening" -> R.layout.screen_listening
        "speaking_handoff" -> R.layout.screen_speaking_handoff
        "writing" -> R.layout.screen_writing
        "complete" -> R.layout.screen_complete
        "vocabulary" -> R.layout.screen_vocabulary
        "flashcards" -> R.layout.screen_flashcards
        "grammar" -> R.layout.screen_grammar
        "courses" -> R.layout.screen_courses
        "progress" -> R.layout.screen_progress
        "profile" -> R.layout.screen_profile
        "settings" -> R.layout.screen_settings
        "achievements" -> R.layout.screen_achievements
        "history" -> R.layout.screen_history
        else -> R.layout.screen_home
    }

    private fun show(name: String) {
        val parent = view as? ViewGroup ?: return
        val replacement = layoutInflater.inflate(layoutFor(name), parent, false)
        val index = parent.indexOfChild(screenView)
        if (index < 0) return
        // WebView and animator resources must be released when changing XML screens.
        screenView.findViewById<WebView>(R.id.tutorGallery)?.apply {
            stopLoading()
            destroy()
        }
        screenView.findViewById<TutorAvatarStage>(R.id.tutorAvatarPreview)?.release()
        screenView.findViewById<TutorCharacterView>(R.id.tutorOriginalRobotPreview)
            ?.animateWhileVisible(false)
        parent.removeViewAt(index)
        parent.addView(replacement, index)
        screen = name
        screenView = replacement
        populate()
    }

    private fun backDestination(): String = when (screen) {
        "welcome" -> "welcome"
        "intro_practice" -> "welcome"
        "intro_robot" -> "intro_practice"
        "intro_progress" -> "intro_robot"
        "login", "signup" -> "welcome"
        "native" -> if (currentSettings.onboarded) "settings" else "intro_progress"
        "target" -> "native"
        "level" -> "target"
        "goal" -> "level"
        "home" -> "home"
        "characters", "roleplay", "courses", "lessons", "vocabulary", "flashcards", "grammar", "progress", "profile" -> "home"
        "tutor_preview" -> "characters"
        "settings", "achievements", "history" -> "profile"
        "lesson" -> "lessons"
        "reading", "listening", "speaking_handoff", "writing" -> "lesson"
        "complete" -> "lessons"
        else -> "home"
    }

    private fun option(title: String, description: String = "", selected: Boolean = false, click: () -> Unit) {
        optionRenderer.add(title, description, selected, click)
    }
    private fun lockedOption(title: String, description: String) =
        optionRenderer.addLocked(title, description) { status("🔒 This course is locked. Choose your starting level in Profile.") }
    private fun status(message: String) =
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
    private fun persist() {
        currentSettings = currentSettings.copy(
            nativeLanguage = nativeCode, targetLanguage = targetCode,
            level = level, goal = goal, tutor = tutor
        )
        settingsRepository.save(currentSettings)
    }
    private fun launchSelectedTutor() {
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
            currentSettings = currentSettings.copy(
                completedLessons = settingsRepository.recordCompletedLesson()
            )
            show("complete")
        } else {
            stageIndex++
            show(stages[stageIndex])
        }
    }
    private fun populate() {
        choices = screenView.findViewById(R.id.flowChoices)
        optionRenderer = LearningOptionRenderer(layoutInflater, choices)
        optionRenderer.clear()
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
                    if (!isNative && !LearningCatalog.validPair(nativeCode, targetCode)) {
                        status("Choose a different language to learn")
                    } else {
                        show(if (isNative) "target" else "level")
                    }
                }
            }
            "level" -> {
                LearningCatalog.levels.forEach {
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
                    currentSettings = currentSettings.copy(onboarded = true)
                    settingsRepository.save(currentSettings)
                    show("home")
                }
            }
            "home" -> {
                title.text = "Hello! Welcome back"
                subtitle.text = "Learn \u00b7 $level   |   ${languageOptions.find { it.first == targetCode }?.second ?: targetCode}"
                screenView.findViewById<TextView>(R.id.flowLevelBadge)?.text = "$level  ·  LEVEL"
                option("🤖  AI Tutor", "Full-screen speaking · $tutor") { launchSelectedTutor() }
                option("🎭  Role Play", "Airport, café, hotel, shopping and work") { show("roleplay") }
                option("✨  Choose Character", "Selected tutor: $tutor") { show("characters") }
                option("🗺  Courses · A0–C2", "Your level and locked courses") { show("courses") }
                option("📚  Lessons", "Reading → Listening → Speaking → Writing") { show("lessons") }
                option("📘  Grammar", "Explanations and examples") { show("grammar") }
                option("🃏  Flashcards", "Tap to reveal and practice vocabulary") { show("flashcards") }
                option("🔤  Vocabulary", "Words and useful phrases") { show("vocabulary") }
                option("📈  Progress", "Your learning milestones") { show("progress") }
                option("👤  Profile", "Account and learning settings") { show("profile") }
                primary.setOnClickListener { show("lessons") }
            }
            "characters" -> {
                screenView.findViewById<WebView>(R.id.tutorGallery)?.apply {
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    settings.javaScriptEnabled = false
                    settings.domStorageEnabled = false
                    settings.allowFileAccess = true
                    settings.allowFileAccessFromFileURLs = false
                    settings.allowUniversalAccessFromFileURLs = false
                    settings.blockNetworkLoads = true
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?, request: WebResourceRequest?
                        ): Boolean {
                            val uri = request?.url ?: return true
                            if (uri.scheme == "talkme" && uri.host == "tutor") {
                                val id = uri.pathSegments.firstOrNull()
                                if (id != null && TutorCatalog.items.any { it.id == id }) {
                                    view?.post {
                                        previewTutorId = id
                                        show("tutor_preview")
                                    }
                                }
                            }
                            return true
                        }
                    }
                    loadDataWithBaseURL("file:///android_asset/tutors/",
                        TutorGalleryHtml.build(tutor), "text/html", "UTF-8", null)
                }
                primary.text = "Tanlangan ustoz bilan suhbat"
                primary.setOnClickListener { launchSelectedTutor() }
            }
            "tutor_preview" -> {
                val avatar = TutorCatalog.byId(previewTutorId)
                title.text = avatar.name
                subtitle.text = avatar.role + " · " + avatar.ageGroup
                screenView.findViewById<TextView>(R.id.tutorPreviewStatus)?.text =
                    if (avatar.isOriginal) "Original TalkMe Robot · AI conversation"
                    else "Full-body animated tutor · ${avatar.name} · Voice chat available"
                screenView.findViewById<TutorCharacterView>(R.id.tutorOriginalRobotPreview)?.apply {
                    visibility = if (avatar.isOriginal) View.VISIBLE else View.GONE
                    animateWhileVisible(avatar.isOriginal)
                }
                screenView.findViewById<TutorAvatarStage>(R.id.tutorAvatarPreview)?.apply {
                    display(avatar)
                    update(Phase.IDLE, 0f)
                    resumeStage()
                }
                primary.text = "Tanlash va suhbatni boshlash"
                primary.setOnClickListener {
                    tutor = avatar.name
                    persist()
                    launchSelectedTutor()
                }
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
                primary.setOnClickListener { launchSelectedTutor() }
            }
            "courses" -> {
                title.text = "Courses · A0–C2"
                subtitle.text = "Your selected learning level: $level. Other courses stay locked until their curriculum is available."
                LearningCatalog.levels.forEach { course ->
                    val name = when (course) {
                        "A0" -> "Starter"; "A1" -> "Beginner"; "A2" -> "Elementary"
                        "B1" -> "Intermediate"; "B2" -> "Upper intermediate"
                        "C1" -> "Advanced"; else -> "Proficiency"
                    }
                    if (course == level) {
                        option("🔓  $course · $name", "Your current course · open sample lessons") { show("lessons") }
                    } else {
                        lockedOption("$course · $name", "Locked · select this as your level to explore when content is ready")
                    }
                }
                primary.text = "Open my lessons"
                primary.setOnClickListener { show("lessons") }
            }
            "lessons" -> {
                title.text = "$level · Lessons"
                subtitle.text = "Sample lessons. Complete each lesson's four skills to unlock the next."
                val completeCount = settingsRepository.load().completedLessons
                lessons.forEachIndexed { i, name ->
                    if (i <= completeCount) {
                        option("${i + 1}  ·  $name",
                            if (i < completeCount) "Completed · review anytime" else "Available · Reading → Listening → Speaking → Writing") {
                            startLesson(i)
                        }
                    } else lockedOption("${i + 1}  ·  $name", "Finish the previous lesson first")
                }
                primary.setOnClickListener { startLesson(completeCount.coerceIn(0, lessons.lastIndex)) }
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
                option("Full-screen AI Tutor", "$tutor · transcript and one microphone") {
                    launchSelectedTutor()
                }
                option("I've finished speaking", "Continue to writing after your conversation") {
                    spokeCompleted = true
                    advance()
                }
                primary.text = "Open selected tutor"
                primary.setOnClickListener { launchSelectedTutor() }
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
            "flashcards" -> {
                val cards = listOf(
                    "coffee" to "a drink made from roasted beans",
                    "please" to "a word used to make requests polite",
                    "receipt" to "written proof of payment",
                    "barista" to "a person who prepares coffee",
                    "could" to "a modal verb for polite requests",
                    "order" to "to request food, drink, or goods"
                )
                flashcardIndex = flashcardIndex.coerceIn(0, cards.lastIndex)
                val (front, back) = cards[flashcardIndex]
                title.text = "Flashcards · ${flashcardIndex + 1}/${cards.size}"
                subtitle.text = "Tap the card to reveal its meaning. Practice offline."
                screenView.findViewById<TextView>(R.id.flowHeroText)?.text =
                    if (flashcardRevealed) "$front — $back" else front
                option(if (flashcardRevealed) "Hide answer" else "Reveal answer", "Flip this card") {
                    flashcardRevealed = !flashcardRevealed
                    populate()
                }
                option("Previous card", "Go back one card") {
                    flashcardIndex = (flashcardIndex - 1 + cards.size) % cards.size
                    flashcardRevealed = false
                    populate()
                }
                primary.text = "Next card"
                primary.setOnClickListener {
                    flashcardIndex = (flashcardIndex + 1) % cards.size
                    flashcardRevealed = false
                    populate()
                }
            }
            "grammar" -> {
                val topics = listOf(
                    "Present Simple" to "Use Present Simple for routines and facts: I study English every day.",
                    "Past Simple" to "Use Past Simple for completed actions: I visited my friend yesterday.",
                    "Present Continuous" to "Use am/is/are + verb-ing for actions happening now: She is reading.",
                    "Present Perfect" to "Use have/has + past participle for relevant past experiences: I have finished."
                )
                selectedGrammarTopic = selectedGrammarTopic.coerceIn(0, topics.lastIndex)
                title.text = "Grammar"
                subtitle.text = "Short English explanations · starter reference"
                screenView.findViewById<TextView>(R.id.flowHeroText)?.text = topics[selectedGrammarTopic].second
                topics.forEachIndexed { index, topic ->
                    option(topic.first, selected = index == selectedGrammarTopic) {
                        selectedGrammarTopic = index
                        populate()
                    }
                }
                primary.text = "Practice with AI Tutor"
                primary.setOnClickListener { launchSelectedTutor() }
            }
            "progress" -> {
                val count = settingsRepository.load().completedLessons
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
                option("Courses · A0–C2", "View course locks") { show("courses") }
                option("Grammar", "Study grammar rules") { show("grammar") }
                option("Flashcards", "Review useful English words") { show("flashcards") }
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
                option("Completed lessons", settingsRepository.load().completedLessons.toString()) {}
                option("Lesson history sync", "Account sync integration pending") {}
                primary.setOnClickListener { show("profile") }
            }
        }
    }
}
