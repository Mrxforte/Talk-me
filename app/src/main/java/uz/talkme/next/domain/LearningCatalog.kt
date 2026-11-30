package uz.talkme.next.domain

/**
 * Pure Kotlin learning catalog shared by XML screens.
 * All UI adapters consume these definitions; no Android dependencies.
 */
data class LearningLanguage(val code: String, val label: String)
enum class LearningSkill { READING, LISTENING, SPEAKING, WRITING }
data class LearningLesson(val title: String, val skills: List<LearningSkill> = LearningCatalog.skillOrder)

object LearningCatalog {
    val languages = listOf(
        LearningLanguage("uz", "🇺🇿 O‘zbek"), LearningLanguage("en", "🇬🇧 English"),
        LearningLanguage("es", "🇪🇸 Español"), LearningLanguage("fr", "🇫🇷 Français"),
        LearningLanguage("de", "🇩🇪 Deutsch"), LearningLanguage("it", "🇮🇹 Italiano"),
        LearningLanguage("ru", "🇷🇺 Русский"), LearningLanguage("pt", "🇵🇹 Português"),
        LearningLanguage("ja", "🇯🇵 日本語"), LearningLanguage("tr", "🇹🇷 Türkçe"),
        LearningLanguage("zh", "🇨🇳 中文"), LearningLanguage("ko", "🇰🇷 한국어"),
        LearningLanguage("ar", "🇸🇦 العربية")
    )
    val levels = listOf("A0", "A1", "A2", "B1", "B2", "C1", "C2")
    val skillOrder = listOf(
        LearningSkill.READING, LearningSkill.LISTENING,
        LearningSkill.SPEAKING, LearningSkill.WRITING
    )
    val lessons = listOf(
        "At a café", "Introductions", "Daily routines", "Shopping",
        "Travel", "At work", "At the hotel", "Making friends"
    ).map(::LearningLesson)

    fun validLanguage(code: String) = languages.any { it.code == code }
    fun validPair(native: String, target: String) =
        native != target && validLanguage(native) && validLanguage(target)
    fun nextSkill(index: Int): LearningSkill? = skillOrder.getOrNull(index + 1)
}
