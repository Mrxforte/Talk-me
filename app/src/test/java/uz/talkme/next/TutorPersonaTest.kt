package uz.talkme.next

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import uz.talkme.next.data.LocalTutorClient
import uz.talkme.next.data.GeminiTutorClient
import uz.talkme.next.domain.TutorCatalog
import uz.talkme.next.domain.Turn

class TutorPersonaTest {
    @Test fun localClientUsesChosenName() = runBlocking {
        val client = LocalTutorClient { TutorCatalog.byId("doctor") }
        val reply = client.reply("local", listOf(Turn("user", "Who are you?")))
        assertTrue(reply.text.contains("Dr. Mia"))
        assertTrue(reply.text.contains("medical english", ignoreCase = true))
    }
    @Test fun geminiPromptUsesChosenProfession() {
        val payload = GeminiTutorClient.payload(listOf(Turn("user", "hello")), TutorCatalog.byId("chef"))
        val instruction = payload.getJSONObject("systemInstruction").getJSONArray("parts")
            .getJSONObject(0).getString("text")
        assertTrue(instruction.contains("Chef Marco"))
        assertTrue(instruction.contains("Cooking English", ignoreCase = true))
    }
}
