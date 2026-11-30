package uz.talkme.next.domain

/** Non-Android catalog: visual tutors and their immutable identities.
 * These are animated SVG design previews, not rigged GLB models.
 * Only the original TalkMe robot is connected to the chat pipeline.
 */
data class TutorAvatar(val id: String, val name: String, val role: String,
    val ageGroup: String, val accent: String, val archetype: String,
    val symbol: String, val accessory: String) {
    val isOriginal get() = id == "talkme_robot"
}

object TutorCatalog {
    val items: List<TutorAvatar> = listOf(
        TutorAvatar("talkme_robot", "TalkMe Robot", "Default AI Tutor", "All ages", "#5EFFD0", "ROBOT", "🤖", "Robot"),
        TutorAvatar("emma", "Emma", "Friendly English Teacher", "Young adult", "#9A70FF", "WOMAN", "👩‍🏫", "Teacher"),
        TutorAvatar("noah", "Noah", "Conversation Partner", "Young adult", "#4BBDE0", "MAN", "🧑", "Student"),
        TutorAvatar("grandma", "Grandma Rose", "Gentle Grammar Teacher", "Senior", "#B18CFA", "SENIOR_WOMAN", "👵", "Grandma"),
        TutorAvatar("professor", "Professor Leo", "Academic English", "Middle aged", "#8B99D7", "MAN", "👨‍🏫", "Professor"),
        TutorAvatar("doctor", "Dr. Mia", "Medical English", "Adult", "#7DE0CA", "WOMAN", "👩‍⚕️", "Doctor"),
        TutorAvatar("pilot", "Captain Kai", "Travel English", "Adult", "#7998E3", "MAN", "👨‍✈️", "Pilot"),
        TutorAvatar("developer", "Nora", "Tech English", "Young adult", "#9F8AE3", "WOMAN", "👩‍💻", "Developer"),
        TutorAvatar("chef", "Chef Marco", "Cooking English", "Adult", "#F1A96A", "MAN", "👨‍🍳", "Chef"),
        TutorAvatar("traveler", "Luna", "Travel & Culture", "Young adult", "#CBA0E8", "WOMAN", "🧭", "Traveler"),
        TutorAvatar("grandpa", "Grandpa Arthur", "Stories & Wisdom", "Senior", "#A9BFC8", "SENIOR_MAN", "👴", "Mentor"),
        TutorAvatar("teen", "Ethan", "Teen Conversations", "Teen", "#7DBBD2", "MAN", "🧑‍🎓", "Teen"),
        TutorAvatar("schoolgirl", "Sofia", "School English", "Teen", "#C580F5", "WOMAN", "👧", "School"),
        TutorAvatar("businessmentor", "Victoria", "Business Speaking", "Adult", "#AD75E0", "WOMAN", "👩‍💼", "Business"),
        TutorAvatar("businessman", "Daniel", "Meetings & Negotiation", "Adult", "#567BCA", "MAN", "👨‍💼", "Business"),
        TutorAvatar("artist", "Aria", "Creative English", "Young adult", "#DE7DBA", "WOMAN", "🎨", "Artist"),
        TutorAvatar("scientist", "Dr. Alex", "Science & STEM", "Adult", "#69C8C9", "MAN", "🧪", "Scientist"),
        TutorAvatar("music", "Melody", "Music English", "Young adult", "#C48FEA", "WOMAN", "🎵", "Music"),
        TutorAvatar("coach", "Max", "Sports English", "Adult", "#E7A458", "MAN", "🏋️", "Coach"),
        TutorAvatar("astronaut", "Nova", "Space English", "Young adult", "#79A5FF", "WOMAN", "🧑‍🚀", "Astronaut"),
        TutorAvatar("fox", "Foxy", "Playful Language Buddy", "All ages", "#D49AEE", "FOX", "🦊", "Mascot")
    )
    fun byId(id: String): TutorAvatar = items.firstOrNull { it.id == id } ?: items.first()
    fun byName(name: String): TutorAvatar = items.firstOrNull { it.name == name }
        ?: items.firstOrNull { it.id == name } ?: items.first()
}
