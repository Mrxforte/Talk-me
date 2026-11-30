package uz.talkme.next

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, qualifiers = "w393dp-h852dp-port-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VoiceScreenLayoutTest {
    private fun countById(view: View, id: Int): Int {
        val own = if (view.id == id) 1 else 0
        return own + if (view is ViewGroup) (0 until view.childCount)
            .sumOf { countById(view.getChildAt(it), id) } else 0
    }
    @Test fun `character screen renders cleanly without input fields and keeps accessible mic control`() {
        val context = ContextThemeWrapper(RuntimeEnvironment.getApplication(), R.style.AppTheme)
        val root = LayoutInflater.from(context).inflate(R.layout.fragment_chat, null)
        assertNotNull(root.findViewById<View>(R.id.character))
        assertNotNull(root.findViewById<View>(R.id.tutorAvatarStage))
        assertEquals(1, countById(root, R.id.micButton))
        assertNotNull(root.findViewById<TextView>(R.id.details))
        fun hasEntryField(view: View): Boolean = view is android.widget.EditText ||
            (view is ViewGroup && (0 until view.childCount).any { hasEntryField(view.getChildAt(it)) })
        assertFalse(hasEntryField(root))
        root.setBackgroundColor(context.getColor(R.color.background))
        val density = context.resources.displayMetrics.density
        val width = (393 * density).toInt()
        val height = (852 * density).toInt()
        root.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)
        )
        root.layout(0, 0, width, height)
        val mic = root.findViewById<View>(R.id.micButton)
        assertTrue(mic.width >= 48 * density)
        assertTrue(mic.height >= 48 * density)
        assertFalse(mic.contentDescription.isNullOrBlank())
        assertTrue(mic.bottom <= height)

        val requiredAssets = listOf(
            "talkme_room",
            "talkme_mic_3d",
            "talkme_avatar_boy",
            "talkme_avatar_girl",
            "talkme_robot_head",
            "talkme_robot_body",
            "talkme_robot_arm_left",
            "talkme_robot_arm_left_up",
            "talkme_robot_arm_right",
            "talkme_robot_arm_right_down",
            "talkme_robot_leg_left",
            "talkme_robot_leg_right"
        )
        for (asset in requiredAssets) {
            val id = context.resources.getIdentifier(asset, "drawable", context.packageName)
            assertTrue("Expected $asset drawable asset", id != 0)
        }
        val character = root.findViewById<uz.talkme.next.presentation.TutorCharacterView>(R.id.character)
        val assistantHead = root.findViewById<View>(R.id.assistantHeadAvatar)
        val partnerHead = root.findViewById<View>(R.id.partnerHeadAvatar)
        val assistantText = root.findViewById<TextView>(R.id.assistantText)
        assertNotNull(assistantHead)
        assertNotNull(partnerHead)
        assertNotNull(assistantText)
        assertEquals("Character stage should be full screen", height, character.height)

        // Verify TTS word highlight span formatting AND inline 0-100% visual pronunciation score indicator badges
        val highlighted = uz.talkme.next.presentation.ChatFragment.formatHighlightedText(
            context = context,
            text = "Hello world from TalkMe",
            spokenStart = 6,
            spokenEnd = 11,
            wordScores = mapOf("world" to 94, "talkme" to 68)
        )
        assertTrue(highlighted is android.text.Spanned)
        assertTrue("Expected inline 94% indicator next to 'world'", highlighted.toString().contains("world 94%"))
        assertTrue("Expected inline 68% indicator next to 'TalkMe'", highlighted.toString().contains("TalkMe 68%"))
        val badgeSpans = (highlighted as android.text.Spanned).getSpans(
            0,
            highlighted.length,
            uz.talkme.next.presentation.ChatFragment.PronunciationScoreBadgeSpan::class.java
        )
        assertEquals("Expected two PronunciationScoreBadgeSpan indicators", 2, badgeSpans.size)
        assertEquals(94, badgeSpans[0].score)
        assertEquals(68, badgeSpans[1].score)
        val bgSpans = highlighted.getSpans(
            0,
            highlighted.length,
            android.text.style.BackgroundColorSpan::class.java
        )
        assertEquals("Text highlighting must not use boxy BackgroundColorSpan fill", 0, bgSpans.size)
        val fgSpans = highlighted.getSpans(
            0,
            highlighted.length,
            android.text.style.ForegroundColorSpan::class.java
        )
        assertTrue("Expected crisp ForegroundColorSpan on active spoken word", fgSpans.isNotEmpty())
        assertEquals("Transcript text must not have blurry shadow halo", 0f, assistantText.shadowRadius, 0.01f)
        assistantText.text = highlighted

        character.update(uz.talkme.next.domain.Phase.IDLE, 0f)
        val testBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(testBitmap))
        assertEquals(character.lastFloorPlaneY, character.lastLeftFootWorldY, 0.5f)
        assertEquals(character.lastFloorPlaneY, character.lastRightFootWorldY, 0.5f)
        assertEquals(0f, character.boyLeftArmRaise, 0.01f)
        assertEquals(0f, character.boyRightArmRaise, 0.01f)
        assertEquals(character.width * 0.5f, character.lastBoyCenterX, character.width * 0.05f)

        // Verify subtle multi-joint idle breathing animation across respiratory cycle
        val inhalePose = uz.talkme.next.presentation.TutorCharacterView.computeIdleBreathing(
            0.85f,
            uz.talkme.next.domain.Phase.IDLE
        )
        val exhalePose = uz.talkme.next.presentation.TutorCharacterView.computeIdleBreathing(
            2.55f,
            uz.talkme.next.domain.Phase.IDLE
        )
        assertTrue("Chest should expand more during inhalation than exhalation", inhalePose.chestScaleY > exhalePose.chestScaleY)
        assertTrue("Chest should expand horizontally during inhalation", inhalePose.chestScaleX > exhalePose.chestScaleX)
        assertTrue("Torso should rise higher (more negative Y) during inhalation", inhalePose.torsoRiseYFraction < exhalePose.torsoRiseYFraction)
        assertTrue("Core emblem glow should pulse brighter on inhalation", inhalePose.coreGlowAlpha > exhalePose.coreGlowAlpha)
        assertNotEquals("Arms should subtly sway with breathing", inhalePose.armBreathSwayDeg, exhalePose.armBreathSwayDeg, 0.01f)

        assertTrue("Expected readable enlarged assistant text size (>=18sp)", assistantText.textSize >= 18f * density)

        // Verify 6-behavior randomized morning workout, playful boxing & sports idle combinations
        val idleSlots = (0..5).map { slot ->
            uz.talkme.next.presentation.TutorCharacterView.computeIdleRandomVariation(slot * 2.80f + 1.40f)
        }
        for (i in 0 until idleSlots.size - 1) {
            assertNotEquals(
                "Consecutive idle workout slots must not repeat the same behaviorId",
                idleSlots[i].behaviorId,
                idleSlots[i + 1].behaviorId
            )
        }
        assertTrue(
            "Expected boxing or squat knee compression during randomized athletic idle combos",
            idleSlots.any { it.squatCompress > 0.02f }
        )
        assertTrue(
            "Expected varied torso/head yaw across boxing & sports idle combos",
            idleSlots.map { it.bodyYawOffsetDeg }.maxOrNull()!! - idleSlots.map { it.bodyYawOffsetDeg }.minOrNull()!! > 8.0f
        )
        assertTrue(
            "Expected varied arm swings across morning workout & sports combos",
            idleSlots.any { kotlin.math.abs(it.leftArmSwingOffsetDeg - it.rightArmSwingOffsetDeg) > 1.0f || kotlin.math.abs(it.leftArmSwingOffsetDeg) > 5.0f }
        )
        assertTrue(
            "Expected varied eye squint or smile expressions during athletic idle behaviors",
            idleSlots.any { it.eyeSquintAmount > 0.05f || it.eyeSmileAmount > 0.05f }
        )

        // Verify LocalTutorClient provides immediate context-aware English replies without Gemini thinking mode
        val localTutor = uz.talkme.next.data.LocalTutorClient()
        assertTrue(localTutor.isConfigured)
        val greetingReply = kotlinx.coroutines.runBlocking {
            localTutor.reply("local", listOf(uz.talkme.next.domain.Turn("user", "Hello, my name is Azamat")))
        }
        assertTrue("Expected reply to acknowledge user's name", greetingReply.text.contains("Azamat"))

        character.update(uz.talkme.next.domain.Phase.SPEAKING, 0.7f)
        root.draw(Canvas(testBitmap))
        assertEquals(character.lastFloorPlaneY, character.lastLeftFootWorldY, 0.5f)
        assertEquals(character.lastFloorPlaneY, character.lastRightFootWorldY, 0.5f)
        assertEquals(1f, character.boyLeftArmRaise, 0.01f)
        assertEquals(1f, character.boyRightArmRaise, 0.01f)
        testBitmap.recycle()

        val ik = uz.talkme.next.presentation.LegInverseKinematics.solve(
            hipX = 400f,
            hipY = 815f,
            targetAnkleX = 340f,
            targetAnkleY = 1426f,
            restHipX = 395f,
            restHipY = 800f,
            restKneeX = 368f,
            restKneeY = 1045f,
            restAnkleX = 340f,
            restAnkleY = 1426f,
            bendDirection = 1f
        )
        assertEquals(340f, ik.ankleX, 0.01f)
        assertEquals(1426f, ik.ankleY, 0.01f)
        assertTrue("Knee should bend when pelvis dips toward anchored foot", ik.thighRotationDeg != 0f)

        System.getenv("TALKME_PREVIEW_DIR")?.let {
            val output = File(it, "TalkMe-character.png")
            output.parentFile?.mkdirs()
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            root.draw(Canvas(bitmap))
            output.outputStream().use { stream -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream) }
            bitmap.recycle()
        }
    }
}
