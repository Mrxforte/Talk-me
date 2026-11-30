package uz.talkme.next.data

import uz.talkme.next.domain.Reply
import uz.talkme.next.domain.Turn
import uz.talkme.next.domain.TutorClient
import uz.talkme.next.domain.TutorAvatar
import uz.talkme.next.domain.TutorCatalog
import java.util.Locale

/**
 * Immediate on-device conversational English partner used when Gemini thinking mode is disabled.
 * Generates natural, context-aware English replies to any user utterance so both user speech (via System STT)
 * and robot responses (via System TTS) appear in the chat history and play out loud immediately.
 */
class LocalTutorClient(
    private val profileProvider: () -> TutorAvatar = { TutorCatalog.items.first() }
) : TutorClient {
    override val isConfigured: Boolean = true

    override suspend fun reply(model: String, history: List<Turn>): Reply {
        val lastUserTurn = history.lastOrNull { it.role == "user" }?.text?.trim().orEmpty()
        val previousModelReplies = history.filter { it.role == "model" }.map { it.text }.toSet()
        val responseText = buildConversationalReply(lastUserTurn, history.size, previousModelReplies, profileProvider())
        return Reply(text = responseText, inputTokens = 0L, outputTokens = 0L)
    }

    override fun close() = Unit

    companion object {
        private val stopWords = setOf(
            "i", "am", "is", "are", "was", "were", "the", "a", "an", "to", "in", "on", "at", "for",
            "of", "and", "or", "but", "so", "very", "really", "just", "like", "want", "would", "can",
            "could", "will", "do", "does", "did", "have", "has", "had", "my", "your", "me", "you",
            "it", "this", "that", "with", "about", "from", "today", "now", "yes", "no", "okay", "ok",
            "hello", "hi", "hey", "please", "thank", "thanks"
        )

        internal fun buildConversationalReply(
            userText: String,
            turnCount: Int,
            previousReplies: Set<String> = emptySet(),
            avatar: TutorAvatar = TutorCatalog.items.first()
        ): String {
            if (userText.isBlank()) {
                return "I am listening! Tell me anything in English, and let us practice together."
            }
            val lower = userText.lowercase(Locale.US)
            val nameMatch = Regex("(?:my name is|i am|i'm|call me)\\s+([a-zA-Z]{2,20})", RegexOption.IGNORE_CASE)
                .find(userText)?.groupValues?.getOrNull(1)
                ?.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }

            val candidates = mutableListOf<String>()

            if (nameMatch != null && nameMatch.lowercase(Locale.US) !in setOf("good", "fine", "great", "okay", "happy", "tired", "ready", "here", "learning", "studying")) {
                candidates += "Nice to meet you, $nameMatch! That is a wonderful name. What do you enjoy doing in your free time?"
                candidates += "Hello $nameMatch! I am really glad we are practicing English together today. What topic would you like to talk about?"
            }

            if (lower.contains("how are you") || lower.contains("how is it going") || lower.contains("how do you do") || lower.contains("what's up")) {
                candidates += "I am doing great, thank you for asking! I am excited to practice English with you today. How is your day going so far?"
                candidates += "I feel fantastic and ready to chat! How are you feeling today, and what have you been working on?"
            }

            if (lower.matches(Regex("^(hello|hi|hey|good morning|good afternoon|good evening)[!.? ]*$"))) {
                candidates += "Hello there! It is great to hear your voice. How are you doing today, and what would you like to talk about?"
                candidates += "Hi! Your English pronunciation sounds clear already. Tell me, how was your day today?"
                candidates += "Hey! Welcome back to our English conversation. What is something interesting you did recently?"
            }

            if (lower.contains("what is your name") || lower.contains("who are you")) {
                candidates += if (avatar.isOriginal) {
                    "I am TalkMe, your 3D English speaking partner! My job is to chat with you every day so you feel confident speaking English. What should we talk about next?"
                } else {
                    "I am ${avatar.name}, your ${avatar.role.lowercase(Locale.US)} tutor on TalkMe! I am happy to practice real conversations with you. What would you like to learn today?"
                }
            }

            if (lower.contains("english") || lower.contains("learn") || lower.contains("practice") || lower.contains("speak")) {
                candidates += "Practicing out loud is the fastest way to master English! You are doing a great job speaking clearly. Which part of English do you want to improve most?"
                candidates += "I love helping you practice English! The more we talk, the more natural your sentences will feel. Tell me why you are learning English."
            }

            if (lower.contains("music") || lower.contains("song") || lower.contains("listen")) {
                candidates += "Music is a wonderful topic! Listening to English songs is also a fun way to learn new phrases. What kind of music or artist do you enjoy most?"
            }

            if (lower.contains("movie") || lower.contains("film") || lower.contains("watch") || lower.contains("show")) {
                candidates += "Watching movies is super entertaining! Do you prefer action movies, comedies, or science fiction stories?"
            }

            if (lower.contains("food") || lower.contains("eat") || lower.contains("cook") || lower.contains("dinner") || lower.contains("lunch") || lower.contains("breakfast")) {
                candidates += "Talking about food always makes for a great conversation! What is your favorite dish to eat or cook at home?"
            }

            if (lower.contains("work") || lower.contains("job") || lower.contains("office") || lower.contains("project") || lower.contains("code") || lower.contains("program")) {
                candidates += "That sounds like productive work! What is the most interesting part of your project or daily routine right now?"
            }

            if (lower.contains("school") || lower.contains("university") || lower.contains("student") || lower.contains("class") || lower.contains("study")) {
                candidates += "Studying takes real dedication! Which subject do you find most exciting to learn about?"
            }

            if (lower.contains("travel") || lower.contains("trip") || lower.contains("city") || lower.contains("country") || lower.contains("visit")) {
                candidates += "Traveling opens up so many amazing experiences! If you could visit any city in the world tomorrow, where would you go?"
            }

            if (lower.contains("sport") || lower.contains("football") || lower.contains("gym") || lower.contains("run") || lower.contains("game") || lower.contains("play")) {
                candidates += "Staying active and playing games is a great way to recharge! How often do you play or practice that?"
            }

            if (lower.contains("thank") || lower.contains("thanks")) {
                candidates += "You are very welcome! It is a pleasure chatting with you. What else is on your mind today?"
                candidates += "Anytime! You are speaking with great rhythm. Let us keep going—tell me about your plans for the rest of the day."
            }

            if (lower.endsWith("?") || lower.startsWith("what ") || lower.startsWith("why ") || lower.startsWith("how ") || lower.startsWith("can you") || lower.startsWith("do you")) {
                val topicWord = extractKeyTopic(userText)
                if (topicWord != null) {
                    candidates += "That is a great question about $topicWord! I think exploring $topicWord is really helpful for everyday conversation. What do you personally think about it?"
                }
                candidates += "That is a really thoughtful question! I enjoy discussing ideas like that with you. What made you curious about it today?"
                candidates += "Good question! There are many ways to look at it, and asking questions in English is great practice. How would you answer it in your own words?"
            }

            val keyTopic = extractKeyTopic(userText)
            if (keyTopic != null) {
                candidates += "I heard you mention $keyTopic—that is a great English word to use in conversation! Could you tell me one more detail about $keyTopic?"
                candidates += "That is really interesting what you said about $keyTopic! How does that fit into your daily life or interests?"
                candidates += "Great sentence! Talking about $keyTopic is awesome practice. Why is $keyTopic important or enjoyable for you?"
            }

            candidates += listOf(
                "You expressed that very clearly in English! Tell me a little more about it—what happened next?",
                "That sounds really interesting! I like how naturally you put that sentence together. Could you give me an example?",
                "Awesome job speaking out loud! Let us keep the conversation flowing—what do you enjoy most about that?",
                "I understand what you mean! Your English fluency is getting better with every sentence. What else would you like to share?",
                "That is a great point! If you had to describe it in two more sentences, what would you add?"
            )

            val fresh = candidates.firstOrNull { it !in previousReplies }
            return fresh ?: candidates[(turnCount.coerceAtLeast(0)) % candidates.size]
        }

        private fun extractKeyTopic(userText: String): String? {
            return Regex("[A-Za-z]{4,}")
                .findAll(userText)
                .map { it.value.lowercase(Locale.US) }
                .firstOrNull { it !in stopWords }
        }
    }
}
