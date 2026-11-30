package uz.talkme.next

import org.junit.Assert.*
import org.junit.Test
import uz.talkme.next.domain.TutorCatalog

class TutorCatalogTest {
    @Test fun hasTwentyOneUniqueTutors() {
        assertEquals(21, TutorCatalog.items.size)
        assertEquals(21, TutorCatalog.items.map { it.id }.distinct().size)
    }
    @Test fun preservesTheOriginalAiRobot() {
        assertEquals("talkme_robot", TutorCatalog.items.first().id)
        assertTrue(TutorCatalog.items.first().isOriginal)
        assertFalse(TutorCatalog.items[1].isOriginal)
    }
    @Test fun selectedTutorNameResolvesToUniqueId() {
        assertEquals("doctor", TutorCatalog.byName("Dr. Mia").id)
        assertEquals("talkme_robot", TutorCatalog.byName("unknown").id)
        assertEquals("fox", TutorCatalog.byId("fox").id)
    }
    @Test fun brandDoesNotContainOldPlaceholder() {
        assertTrue(TutorCatalog.items.none { it.name.contains("Menag", ignoreCase = true) })
    }
}
