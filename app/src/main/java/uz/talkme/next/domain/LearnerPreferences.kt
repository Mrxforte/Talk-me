package uz.talkme.next.domain

/** Persistence contract belongs to the domain, not an Android Fragment. */
data class LearnerSettings(
    val nativeLanguage: String = "uz",
    val targetLanguage: String = "en",
    val level: String = "A1",
    val goal: String = "Speaking",
    val tutor: String = "TalkMe Robot",
    val onboarded: Boolean = false,
    val completedLessons: Int = 0
)

interface LearnerPreferences {
    fun load(): LearnerSettings
    fun save(settings: LearnerSettings)
    fun recordCompletedLesson(): Int
}
