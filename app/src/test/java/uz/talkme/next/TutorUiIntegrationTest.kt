package uz.talkme.next

import org.junit.Assert.*
import org.junit.Test
import uz.talkme.next.domain.TutorCatalog
import uz.talkme.next.presentation.TutorGalleryHtml
import uz.talkme.next.presentation.TutorRoomBuilder

class TutorUiIntegrationTest {
    @Test fun galleryHasAllTwentyOneCharacterLinks() {
        val gallery = TutorGalleryHtml.build("Dr. Mia")
        for (tutor in TutorCatalog.items) {
            assertTrue("Missing card for " + tutor.id, gallery.contains("talkme://tutor/" + tutor.id))
            assertTrue("Missing image for " + tutor.id, gallery.contains(tutor.id + ".svg"))
        }
        assertTrue(gallery.contains("class=\"card selected\""))
        assertFalse(gallery.contains("Menag", true))
    }
    @Test fun roomMatchesProfessionAndColor() {
        val doctor = TutorCatalog.byId("doctor")
        val art = TutorCatalog.byId("artist")
        assertEquals("Medical Studio", TutorRoomBuilder.category(doctor.id))
        assertEquals("Art Room", TutorRoomBuilder.category(art.id))
        assertTrue(TutorRoomBuilder.roomMarkup(doctor).contains(doctor.accent))
        assertTrue(TutorRoomBuilder.roomMarkup(art).contains(art.accent))
    }
    @Test fun originalRobotRemainsFirstAndOtherTutorsAreSelectable() {
        assertTrue(TutorCatalog.items.first().isOriginal)
        assertEquals(20, TutorCatalog.items.count { !it.isOriginal })
    }
}
