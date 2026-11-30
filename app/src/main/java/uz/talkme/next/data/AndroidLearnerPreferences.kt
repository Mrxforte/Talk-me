package uz.talkme.next.data

import android.content.Context
import uz.talkme.next.domain.LearnerPreferences
import uz.talkme.next.domain.LearnerSettings

/** Android-specific persistence adapter. No references to screens or View classes. */
class AndroidLearnerPreferences(context: Context) : LearnerPreferences {
    private val prefs = context.applicationContext.getSharedPreferences(
        "talkme_learning_ui", Context.MODE_PRIVATE
    )
    override fun load(): LearnerSettings = LearnerSettings(
        nativeLanguage = prefs.getString("native", "uz") ?: "uz",
        targetLanguage = prefs.getString("target", "en") ?: "en",
        level = prefs.getString("level", "A1") ?: "A1",
        goal = prefs.getString("goal", "Speaking") ?: "Speaking",
        tutor = prefs.getString("tutor", "TalkMe Robot") ?: "TalkMe Robot",
        onboarded = prefs.getBoolean("onboarded", false),
        completedLessons = prefs.getInt("completed_lessons", 0)
    )
    override fun save(settings: LearnerSettings) {
        prefs.edit()
            .putString("native", settings.nativeLanguage)
            .putString("target", settings.targetLanguage)
            .putString("level", settings.level)
            .putString("goal", settings.goal)
            .putString("tutor", settings.tutor)
            .putBoolean("onboarded", settings.onboarded)
            .putInt("completed_lessons", settings.completedLessons)
            .apply()
    }
    override fun recordCompletedLesson(): Int {
        val newCount = load().completedLessons + 1
        prefs.edit().putInt("completed_lessons", newCount).apply()
        return newCount
    }
}
