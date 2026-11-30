package uz.talkme.next

import org.junit.Assert.*
import org.junit.Test
import uz.talkme.next.domain.LearningCatalog
import uz.talkme.next.domain.LearningSkill

class LearningCatalogTest {
    @Test fun exactlyThirteenDistinctLanguages() {
        assertEquals(13, LearningCatalog.languages.size)
        assertEquals(13, LearningCatalog.languages.map { it.code }.distinct().size)
    }
    @Test fun correctFourSkillSequence() {
        assertEquals(
            listOf(LearningSkill.READING, LearningSkill.LISTENING,
                LearningSkill.SPEAKING, LearningSkill.WRITING),
            LearningCatalog.skillOrder
        )
        assertEquals(null, LearningCatalog.nextSkill(3))
    }
    @Test fun cannotLearnSameLanguage() {
        assertFalse(LearningCatalog.validPair("en", "en"))
        assertTrue(LearningCatalog.validPair("uz", "en"))
        assertFalse(LearningCatalog.validPair("unknown", "en"))
    }
}
