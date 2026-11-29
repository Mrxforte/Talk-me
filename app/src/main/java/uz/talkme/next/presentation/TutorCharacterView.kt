package uz.talkme.next.presentation

import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import androidx.core.content.ContextCompat
import uz.talkme.next.R
import uz.talkme.next.domain.Phase
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/**
 * Full-screen 3D AI studio stage hosting the single 3D TalkMe tutor robot:
 * - **3D Robot-Styled Smart Studio Backdrop (`talkme_room`)**: Matches the robot's brushed-silver,
 *   dark-slate, and glowing mint-cyan (#2CE5B5) 3D aesthetic with a dedicated circular floor platform pad.
 * - **True Floor-Plane Grounding & Knee-Flex Squat Kinematics (`LegInverseKinematics`)**:
 *   Both boot soles stay locked flush on `floorY` while `squatCompress` compresses the legs from the
 *   floor pivot, bending the knees cleanly during athletic squats, boxing ducks, and side-bends.
 * - **Randomized Morning Workout, Playful Boxing & Sports Mix (`IdleRandomVariation`)**:
 *   When idle, instead of standing still or doing plain waves, the robot smoothly mixes 6 randomized,
 *   non-repeating combinations of morning gymnastics ("tongi badan tarbiya"), playful boxing jabs/weaves
 *   ("boks tryuklari"), squats, runner warmups, and sports stretches across head, eyes, shoulders, torso,
 *   hips, and arms.
 */
class TutorCharacterView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    internal data class IdleBreathingPose(
        val phase01: Float,
        val chestScaleX: Float,
        val chestScaleY: Float,
        val torsoRiseYFraction: Float,
        val shoulderRiseYFraction: Float,
        val armBreathSwayDeg: Float,
        val headBobYFraction: Float,
        val headPitchDeg: Float,
        val coreGlowAlpha: Int
    )

    internal data class IdleRandomVariation(
        val behaviorId: Int,
        val slotIndex: Int,
        val breathDepthMultiplier: Float,
        val bodyYawOffsetDeg: Float,
        val torsoTiltOffsetDeg: Float,
        val pelvisShiftXFraction: Float,
        val squatCompress: Float,
        val leftShoulderExtraYFraction: Float,
        val rightShoulderExtraYFraction: Float,
        val leftArmSwingOffsetDeg: Float,
        val rightArmSwingOffsetDeg: Float,
        val idleLeftArmRaiseTarget: Float,
        val idleRightArmRaiseTarget: Float,
        val idleLeftRaisedSwingDeg: Float,
        val idleRightRaisedSwingDeg: Float,
        val headYawOffsetDeg: Float,
        val headPitchOffsetDeg: Float,
        val headRollOffsetDeg: Float,
        val eyeSquintAmount: Float,
        val eyeSmileAmount: Float,
        val extraBlinkPulse: Float
    )

    private data class RobotPalette(
        val head: Bitmap?,
        val body: Bitmap?,
        val armLeftDown: Bitmap?,
        val armLeftGesture: Bitmap?,
        val armRightDown: Bitmap?,
        val armRightGesture: Bitmap?,
        val legLeft: Bitmap?,
        val legRight: Bitmap?,
        val accentHex: Int,
        val softAccentHex: Int
    )

    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val stagePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val facePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ovalRect = RectF()
    private val roomDstRect = RectF()
    private val roomSrcRect = Rect()
    private val stageRect = RectF()

    // Reusable 3D Camera and Matrix for clean 3D perspective rakurs projection anchored at floorY.
    private val camera3D = Camera()
    private val matrix3D = Matrix()
    private val displayDensity = resources.displayMetrics.density.coerceAtLeast(1f)

    private val mintHex = ContextCompat.getColor(context, R.color.accent)
    private val softMintHex = ContextCompat.getColor(context, R.color.orb_center)
    private val deepMintHex = ContextCompat.getColor(context, R.color.orb_deep)
    private val visorDarkHex = ContextCompat.getColor(context, R.color.visor_dark)
    private val clearHex = ContextCompat.getColor(context, R.color.transparent)

    private val roomBitmap: Bitmap? = loadSharpBitmap("talkme_room")

    private val boyRobot = RobotPalette(
        head = loadSharpBitmap("talkme_robot_head"),
        body = loadSharpBitmap("talkme_robot_body"),
        armLeftDown = loadSharpBitmap("talkme_robot_arm_left"),
        armLeftGesture = loadSharpBitmap("talkme_robot_arm_left_up"),
        armRightDown = loadSharpBitmap("talkme_robot_arm_right_down"),
        armRightGesture = loadSharpBitmap("talkme_robot_arm_right"),
        legLeft = loadSharpBitmap("talkme_robot_leg_left"),
        legRight = loadSharpBitmap("talkme_robot_leg_right"),
        accentHex = mintHex,
        softAccentHex = softMintHex
    )

    private var phase = Phase.IDLE
    private var targetLevel = 0f
    private var smoothLevel = 0f
    private var phaseTime = 0f
    private var entranceTime = 0f
    private var lastTickMs = 0L
    private var visibleAnimation = false

    // Separate left and right arm raise state (0f = lowered/sport swing, 1f = boxing guard / overhead stretch).
    internal var boyLeftArmRaise: Float = 0f
        private set
    internal var boyRightArmRaise: Float = 0f
        private set

    // Exposed stage center, 3D rakurs yaw angle, breathing pose, and workout variation for tests.
    internal var lastBoyCenterX: Float = 0f
        private set
    internal var lastBoyYawDeg: Float = 0f
        private set
    internal var lastBreathingPose: IdleBreathingPose = computeIdleBreathing(0f, Phase.IDLE)
        private set
    internal var lastIdleVariation: IdleRandomVariation = computeIdleRandomVariation(0f)
        private set

    // Exposed IK floor-anchoring coordinates for unit/Robolectric verification.
    internal var lastLeftFootWorldY: Float = 0f
        private set
    internal var lastRightFootWorldY: Float = 0f
        private set
    internal var lastFloorPlaneY: Float = 0f
        private set

    // Touch-drag 3D camera orbit state (normalized -1..1).
    private var dragging = false
    private var dragStartX = 0f
    private var dragStartY = 0f
    private var dragStartYaw = 0f
    private var dragStartPitch = 0f
    private var userYaw = 0f
    private var userPitch = 0f

    private fun loadSharpBitmap(name: String): Bitmap? = runCatching {
        val id = resources.getIdentifier(name, "drawable", context.packageName)
        if (id == 0) return null
        val opts = BitmapFactory.Options().apply {
            inScaled = false
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        BitmapFactory.decodeResource(resources, id, opts)?.apply {
            setHasMipMap(true)
        }
    }.getOrNull()

    private val frameTicker = object : Runnable {
        override fun run() {
            if (!visibleAnimation || !isAttachedToWindow) return
            val now = SystemClock.uptimeMillis()
            val dt = ((now - lastTickMs).coerceIn(1L, 50L)) / 1000f
            lastTickMs = now
            phaseTime += dt
            entranceTime = (entranceTime + dt).coerceAtMost(4.5f)
            smoothLevel += (targetLevel - smoothLevel) * (dt * 14f).coerceIn(0.14f, 0.50f)

            val walking = entranceTime < WALK_DURATION
            val idleVar = computeIdleRandomVariation(phaseTime)

            // When speaking: both open-palm gesture arms raise.
            // When idle: arms dynamically switch between lowered sport swings (0f) and boxing guard/workout raises (1f)!
            val targetLeftRaise = when {
                walking -> 0f
                phase == Phase.SPEAKING -> 1f
                phase == Phase.IDLE -> idleVar.idleLeftArmRaiseTarget
                else -> 0f
            }
            val targetRightRaise = when {
                walking -> 0f
                phase == Phase.SPEAKING -> 1f
                phase == Phase.IDLE -> idleVar.idleRightArmRaiseTarget
                else -> 0f
            }

            val armLerp = (dt * 11.5f).coerceIn(0.10f, 0.55f)
            boyLeftArmRaise += (targetLeftRaise - boyLeftArmRaise) * armLerp
            boyRightArmRaise += (targetRightRaise - boyRightArmRaise) * armLerp

            if (!dragging) {
                val spring = (dt * 6.5f).coerceIn(0.04f, 0.30f)
                userYaw += (0f - userYaw) * spring
                userPitch += (0f - userPitch) * spring
            }
            invalidate()
            postOnAnimation(this)
        }
    }

    fun update(next: Phase, microphoneLevel: Float) {
        val nextLevel = microphoneLevel.coerceIn(0f, 1f)
        val changed = phase != next || targetLevel != nextLevel
        phase = next
        targetLevel = nextLevel
        if (next == Phase.SPEAKING && !visibleAnimation) {
            boyLeftArmRaise = 1f
            boyRightArmRaise = 1f
        } else if (next == Phase.IDLE && !visibleAnimation) {
            boyLeftArmRaise = 0f
            boyRightArmRaise = 0f
        }
        if (nextLevel > smoothLevel) {
            smoothLevel += (nextLevel - smoothLevel) * 0.55f
        } else if (next != Phase.LISTENING && next != Phase.SPEAKING) {
            smoothLevel = 0f
        }
        if (changed) invalidate()
    }

    fun animateWhileVisible(enabled: Boolean) {
        val restarting = enabled && !visibleAnimation
        visibleAnimation = enabled
        removeCallbacks(frameTicker)
        if (enabled && isAttachedToWindow) {
            if (restarting) {
                entranceTime = 0f
            }
            lastTickMs = SystemClock.uptimeMillis()
            postOnAnimation(frameTicker)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (visibleAnimation) animateWhileVisible(true)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(frameTicker)
        super.onDetachedFromWindow()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (width <= 0 || height <= 0) return super.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                dragging = true
                dragStartX = event.x
                dragStartY = event.y
                dragStartYaw = userYaw
                dragStartPitch = userPitch
                parent?.requestDisallowInterceptTouchEvent(true)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = (event.x - dragStartX) / (width * 0.38f)
                val dy = (event.y - dragStartY) / (height * 0.38f)
                userYaw = (dragStartYaw + dx).coerceIn(-1f, 1f)
                userPitch = (dragStartPitch + dy).coerceIn(-1f, 1f)
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                dragging = false
                parent?.requestDisallowInterceptTouchEvent(false)
                performClick()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean = super.performClick()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width == 0 || height == 0) return

        val listening = phase == Phase.LISTENING
        val speaking = phase == Phase.SPEAKING
        val energy = computeEnergy(phase, phaseTime, smoothLevel)

        drawRobotStudioBackground(canvas)

        if (boyRobot.head != null && boyRobot.body != null) {
            val walkProgress = if (visibleAnimation) (entranceTime / WALK_DURATION).coerceIn(0f, 1f) else 1f
            val walkEase = walkProgress * walkProgress * (3f - 2f * walkProgress)

            // Anchor the floor plane directly onto the 3D circular platform pad in `talkme_room`
            val padFloorY = if (roomDstRect.height() > 0f) {
                roomDstRect.top + roomDstRect.height() * 0.724f
            } else {
                height * 0.724f
            }
            val padCenterX = if (roomDstRect.width() > 0f) {
                roomDstRect.left + roomDstRect.width() * 0.498f
            } else {
                width * 0.50f
            }
            lastFloorPlaneY = padFloorY

            drawMainTutorRobot(
                canvas = canvas,
                palette = boyRobot,
                startX = -width * 0.14f,
                endX = padCenterX,
                floorY = padFloorY,
                heightFraction = 0.64f,
                leftArmRaise = boyLeftArmRaise,
                rightArmRaise = boyRightArmRaise,
                walkProgress = walkProgress,
                walkEase = walkEase,
                listening = listening,
                speaking = speaking,
                energy = energy
            )
        } else {
            drawProceduralFallback(canvas, energy)
        }
    }

    private fun drawRobotStudioBackground(canvas: Canvas) {
        val room = roomBitmap ?: return
        val w = width.toFloat()
        val h = height.toFloat()
        val viewAspect = w / h
        val imgW = room.width
        val imgH = room.height
        val imgAspect = imgW.toFloat() / imgH.toFloat()

        val pad = 0.04f
        val drawW: Float
        val drawH: Float
        if (imgAspect > viewAspect) {
            drawH = h * (1f + pad)
            drawW = drawH * imgAspect
        } else {
            drawW = w * (1f + pad)
            drawH = drawW / imgAspect
        }

        val shiftX = -userYaw * (w * 0.018f)
        val shiftY = -userPitch * (h * 0.010f)
        val left = (w - drawW) / 2f + shiftX
        val top = (h - drawH) / 2f + shiftY
        roomSrcRect.set(0, 0, imgW, imgH)
        roomDstRect.set(left, top, left + drawW, top + drawH)
        bitmapPaint.colorFilter = null
        bitmapPaint.alpha = 255
        canvas.drawBitmap(room, roomSrcRect, roomDstRect, bitmapPaint)
    }

    private fun computeRakursYawDeg(
        walkProgress: Float,
        t: Float,
        speaking: Boolean,
        listening: Boolean,
        idleYawOffsetDeg: Float
    ): Float {
        val walkTurnFactor = ((1f - walkProgress) / 0.35f).coerceIn(0f, 1f)
        val walkProfileYaw = 18f * walkTurnFactor

        val dynamicYaw = when {
            walkProgress < 0.999f -> sin(walkProgress * Math.PI * 3.0).toFloat() * 2.5f * (1f - walkProgress)
            speaking -> sin(t * 1.15).toFloat() * 7.5f + cos(t * 0.65).toFloat() * 3.0f
            listening -> sin(t * 1.3).toFloat() * 3.5f
            else -> idleYawOffsetDeg
        }
        return (walkProfileYaw + dynamicYaw + userYaw * 20f).coerceIn(-22f, 22f)
    }

    private fun computeRakursPitchDeg(
        walkProgress: Float,
        t: Float,
        speaking: Boolean,
        listening: Boolean,
        breathingPitchDeg: Float,
        idlePitchOffsetDeg: Float
    ): Float {
        val dynamicPitch = when {
            walkProgress < 0.999f -> 1.8f * (1f - walkProgress)
            speaking -> sin(t * 1.8).toFloat() * 2.6f + 1.0f
            listening -> 2.2f + breathingPitchDeg
            else -> breathingPitchDeg + idlePitchOffsetDeg
        }
        return (dynamicPitch + userPitch * 10f).coerceIn(-12f, 12f)
    }

    private fun apply3DPerspective(
        canvas: Canvas,
        pivotX: Float,
        pivotY: Float,
        yawDeg: Float,
        pitchDeg: Float,
        rollDeg: Float = 0f
    ) {
        camera3D.save()
        camera3D.setLocation(0f, 0f, -18f * displayDensity)
        camera3D.rotateX(pitchDeg)
        camera3D.rotateY(yawDeg)
        if (abs(rollDeg) > 0.05f) {
            camera3D.rotateZ(rollDeg)
        }
        camera3D.getMatrix(matrix3D)
        camera3D.restore()
        matrix3D.preTranslate(-pivotX, -pivotY)
        matrix3D.postTranslate(pivotX, pivotY)
        canvas.concat(matrix3D)
    }

    private fun drawMainTutorRobot(
        canvas: Canvas,
        palette: RobotPalette,
        startX: Float,
        endX: Float,
        floorY: Float,
        heightFraction: Float,
        leftArmRaise: Float,
        rightArmRaise: Float,
        walkProgress: Float,
        walkEase: Float,
        listening: Boolean,
        speaking: Boolean,
        energy: Float
    ) {
        val head = palette.head ?: return
        val body = palette.body ?: return
        val t = phaseTime
        val walking = walkProgress < 0.999f
        val exercisingIdle = visibleAnimation && !walking && phase == Phase.IDLE

        // Compute multi-joint variable breathing & 6-behavior randomized morning-workout / boxing / sports combos
        val idleVar = computeIdleRandomVariation(t)
        lastIdleVariation = idleVar
        val breathing = computeIdleBreathing(t, phase, if (exercisingIdle) idleVar.breathDepthMultiplier else 1.0f)
        lastBreathingPose = breathing

        val stageAspect = 1448f / 1086f
        val availH = height * heightFraction
        val availW = width * 0.92f
        var fullW = minOf(availW, availH / stageAspect)
        var fullH = fullW * stageAspect
        if (fullH > availH) {
            fullH = availH
            fullW = fullH / stageAspect
        }

        val perspectiveScale = 0.88f + 0.12f * walkEase
        val stageW = fullW * perspectiveScale
        val stageH = fullH * perspectiveScale

        val baseCenterX = startX + (endX - startX) * walkEase
        lastBoyCenterX = baseCenterX

        val strideEnv = if (walking) sin(walkProgress * Math.PI).toFloat() else 0f
        val stepAngle = walkProgress * 5f * Math.PI.toFloat()
        val sinStep = sin(stepAngle.toDouble()).toFloat()
        val cosStep = cos(stepAngle.toDouble()).toFloat()

        val yawDeg = computeRakursYawDeg(
            walkProgress,
            t,
            speaking,
            listening,
            if (exercisingIdle) idleVar.bodyYawOffsetDeg else 0f
        )
        val pitchDeg = computeRakursPitchDeg(
            walkProgress,
            t,
            speaking,
            listening,
            breathing.headPitchDeg,
            if (exercisingIdle) idleVar.headPitchOffsetDeg else 0f
        )
        lastBoyYawDeg = yawDeg

        // Exact boot sole contact line in the 1086x1448 sprite sheet:
        // Left boot bottom row is 1411/1448 = 0.97445f; right boot bottom row is 1405/1448 = 0.97030f.
        val stageLeft = baseCenterX - stageW / 2f
        val stageTop = floorY - stageH * 0.97445f
        stageRect.set(stageLeft, stageTop, stageLeft + stageW, stageTop + stageH)

        // Bind-pose hip, knee, and ankle coordinates for 2-bone Inverse Kinematics floor pinning:
        val restLeftHipX = stageLeft + stageW * 0.425f
        val restLeftHipY = stageTop + stageH * 0.55249f
        val restLeftKneeX = stageLeft + stageW * 0.345f
        val restLeftKneeY = stageTop + stageH * 0.72169f
        val restLeftAnkleX = stageLeft + stageW * 0.3310f

        val restRightHipX = stageLeft + stageW * 0.575f
        val restRightHipY = stageTop + stageH * 0.55249f
        val restRightKneeX = stageLeft + stageW * 0.600f
        val restRightKneeY = stageTop + stageH * 0.72169f
        val restRightAnkleX = stageLeft + stageW * 0.6243f

        // Knee-flex squat compression (`0f..0.068f`) pivots legs on boot soles (`floorY`) so knees visibly bend
        // during squats and boxing bob-and-weaves while keeping boot soles 100% locked onto `floorY`!
        val squatCompress = if (exercisingIdle) idleVar.squatCompress else 0f
        val squatHipDropY = squatCompress * 0.422f * stageH

        val pelvisShiftX = when {
            walking -> sinStep * stageW * 0.007f * strideEnv
            speaking -> sin(t * 2.4).toFloat() * stageW * (0.005f + energy * 0.004f)
            exercisingIdle -> idleVar.pelvisShiftXFraction * stageW
            else -> 0f
        }
        val pelvisDipY = when {
            walking -> abs(cosStep) * stageH * 0.009f * strideEnv
            speaking -> (0.0015f + abs(sin(t * 3.2)).toFloat() * 0.003f) * stageH
            exercisingIdle -> squatHipDropY + (1f - breathing.phase01) * 0.002f * stageH
            else -> 0f
        }

        val leftFootLift = if (walking) max(0f, sinStep) * stageH * 0.018f * strideEnv else 0f
        val rightFootLift = if (walking) max(0f, -sinStep) * stageH * 0.018f * strideEnv else 0f
        val leftFootTargetY = (floorY - leftFootLift).coerceAtMost(floorY)
        val rightFootTargetY = (floorY - rightFootLift).coerceAtMost(floorY)

        // Solve analytical 2-bone IK to anchor feet to the studio platform floor plane `floorY`!
        val leftIK = LegInverseKinematics.solve(
            hipX = restLeftHipX + pelvisShiftX,
            hipY = restLeftHipY + pelvisDipY,
            targetAnkleX = restLeftAnkleX,
            targetAnkleY = leftFootTargetY,
            restHipX = restLeftHipX,
            restHipY = restLeftHipY,
            restKneeX = restLeftKneeX,
            restKneeY = restLeftKneeY,
            restAnkleX = restLeftAnkleX,
            restAnkleY = floorY,
            bendDirection = 1f
        )
        val rightIK = LegInverseKinematics.solve(
            hipX = restRightHipX + pelvisShiftX,
            hipY = restRightHipY + pelvisDipY,
            targetAnkleX = restRightAnkleX,
            targetAnkleY = rightFootTargetY,
            restHipX = restRightHipX,
            restHipY = restRightHipY,
            restKneeX = restRightKneeX,
            restKneeY = restRightKneeY,
            restAnkleX = restRightAnkleX,
            restAnkleY = floorY,
            bendDirection = -1f
        )

        lastLeftFootWorldY = leftIK.ankleY
        lastRightFootWorldY = rightIK.ankleY

        val mutedAlpha = if (phase == Phase.MUTED) 195 else 255
        bitmapPaint.colorFilter = null
        bitmapPaint.alpha = mutedAlpha

        // Apply 3D perspective camera rotation PIVOTED AT `floorY` (the soles of the boots on the platform!)
        canvas.save()
        apply3DPerspective(canvas, baseCenterX, floorY, yawDeg, pitchDeg * 0.28f, 0f)

        // 1. Tight ambient-occlusion contact shadows directly underneath each boot sole on the 3D platform pad
        drawPlatformBootContactShadows(
            canvas = canvas,
            centerX = baseCenterX,
            leftBootX = restLeftAnkleX,
            rightBootX = restRightAnkleX,
            floorY = floorY,
            stageW = stageW,
            stageH = stageH,
            leftLiftFraction = leftFootLift / max(1f, stageH),
            rightLiftFraction = rightFootLift / max(1f, stageH)
        )

        // 2. Render seamless whole legs anchored at `floorY` with squat knee compression & subtle weave lean
        val leftLegHipSwingDeg = if (walking) sinStep * 4.2f * strideEnv else 0f
        val rightLegHipSwingDeg = if (walking) -sinStep * 4.2f * strideEnv else 0f
        val legScaleY = 1f - squatCompress
        val legScaleX = 1f + squatCompress * 0.35f
        val weaveLeanDeg = if (exercisingIdle) (pelvisShiftX / max(1f, stageW)) * 120f else 0f
        val rightSoleLevelOffset = stageH * 0.00415f

        palette.legRight?.let { legR ->
            canvas.save()
            canvas.translate(0f, (rightIK.ankleY - floorY) + rightSoleLevelOffset)
            if (squatCompress > 0.001f || abs(weaveLeanDeg) > 0.05f) {
                canvas.scale(legScaleX, legScaleY, restRightAnkleX, floorY)
                canvas.rotate(weaveLeanDeg, restRightAnkleX, floorY)
            }
            canvas.rotate(rightLegHipSwingDeg, restRightHipX, restRightHipY)
            canvas.drawBitmap(legR, null, stageRect, bitmapPaint)
            canvas.restore()
        }

        palette.legLeft?.let { legL ->
            canvas.save()
            canvas.translate(0f, leftIK.ankleY - floorY)
            if (squatCompress > 0.001f || abs(weaveLeanDeg) > 0.05f) {
                canvas.scale(legScaleX, legScaleY, restLeftAnkleX, floorY)
                canvas.rotate(weaveLeanDeg, restLeftAnkleX, floorY)
            }
            canvas.rotate(leftLegHipSwingDeg, restLeftHipX, restLeftHipY)
            canvas.drawBitmap(legL, null, stageRect, bitmapPaint)
            canvas.restore()
        }

        // 3. Upper Body (Torso + Both Arms + Head) attached flush to the compressed IK pelvis!
        val waistX = stageLeft + stageW * 0.493f
        val waistY = stageTop + stageH * 0.565f
        val walkForwardLeanDeg = if (walking) 2.0f * (1f - walkEase) + sinStep * 1.2f * strideEnv else 0f
        val idleTorsoSwayDeg = when {
            walking -> 0f
            speaking -> sin(t * 2.6).toFloat() * (1.5f + energy * 1.1f)
            exercisingIdle -> idleVar.torsoTiltOffsetDeg
            else -> 0f
        }
        val torsoTiltDeg = walkForwardLeanDeg + idleTorsoSwayDeg
        val torsoBreathY = breathing.chestScaleY + energy * 0.006f
        val torsoBreathX = breathing.chestScaleX + energy * 0.004f
        val torsoBreathRiseY = breathing.torsoRiseYFraction * stageH

        // Independent Left and Right shoulder vertical movement for shoulder warmups & boxing slips!
        val baseShoulderShrugY = when {
            speaking -> -abs(sin(t * 4.2)).toFloat() * stageH * (0.003f + energy * 0.004f)
            else -> breathing.shoulderRiseYFraction * stageH
        }
        val leftShoulderShrugY = baseShoulderShrugY + (if (exercisingIdle) idleVar.leftShoulderExtraYFraction * stageH else 0f)
        val rightShoulderShrugY = baseShoulderShrugY + (if (exercisingIdle) idleVar.rightShoulderExtraYFraction * stageH else 0f)

        canvas.save()
        canvas.translate(pelvisShiftX, pelvisDipY + torsoBreathRiseY)
        canvas.rotate(torsoTiltDeg, waistX, waistY)
        canvas.scale(torsoBreathX, torsoBreathY, waistX, waistY)

        // Exact pixel centers of the left (398/1086, 532/1448) and right (672/1086, 532/1448) shoulder ball joints!
        val leftShoulderX = stageLeft + stageW * 0.375f
        val leftShoulderY = stageTop + stageH * 0.3674f
        val rightShoulderX = stageLeft + stageW * 0.6188f
        val rightShoulderY = stageTop + stageH * 0.3674f

        // 4. Lowered Right Arm (athletic runner swings / uppercuts / stretches) behind right edge of torso
        if (rightArmRaise < 0.5f) {
            palette.armRightDown?.let { armRDown ->
                val downSwingDeg = when {
                    walking -> sinStep * 7.0f * strideEnv
                    exercisingIdle -> -breathing.armBreathSwayDeg + idleVar.rightArmSwingOffsetDeg
                    else -> -breathing.armBreathSwayDeg
                }
                canvas.save()
                canvas.translate(0f, rightShoulderShrugY)
                canvas.rotate(downSwingDeg, rightShoulderX, rightShoulderY)
                canvas.drawBitmap(armRDown, null, stageRect, bitmapPaint)
                canvas.restore()
            }
        }

        // 5. Torso + variable workout/breathing core glow pulse on the "TalkMe" chest emblem
        canvas.drawBitmap(body, null, stageRect, bitmapPaint)
        drawBreathingCoreGlow(canvas, stageRect, breathing.coreGlowAlpha, palette.accentHex, mutedAlpha)

        // 6. Left Arm: ONLY ONE 100% opaque bitmap drawn per frame, pivoted at the exact left shoulder ball joint!
        if (leftArmRaise >= 0.5f && palette.armLeftGesture != null) {
            val gestureDeg = when {
                speaking -> sin(t * 5.0 + 0.8).toFloat() * (3.2f + energy * 4.2f) + cos(t * 7.8).toFloat() * 1.5f
                exercisingIdle -> idleVar.idleLeftRaisedSwingDeg
                else -> -breathing.armBreathSwayDeg * 0.6f
            }
            canvas.save()
            canvas.translate(0f, leftShoulderShrugY)
            canvas.rotate(gestureDeg, leftShoulderX, leftShoulderY)
            canvas.drawBitmap(palette.armLeftGesture, null, stageRect, bitmapPaint)
            canvas.restore()
        } else {
            palette.armLeftDown?.let { armLDown ->
                val downSwingDeg = when {
                    walking -> -sinStep * 7.0f * strideEnv
                    exercisingIdle -> breathing.armBreathSwayDeg + idleVar.leftArmSwingOffsetDeg
                    else -> breathing.armBreathSwayDeg
                }
                canvas.save()
                canvas.translate(0f, leftShoulderShrugY)
                canvas.rotate(downSwingDeg, leftShoulderX, leftShoulderY)
                canvas.drawBitmap(armLDown, null, stageRect, bitmapPaint)
                canvas.restore()
            }
        }

        // 7. Right Raised Arm (speaking gesture OR boxing guard / jab / morning overhead stretch):
        if (rightArmRaise >= 0.5f && palette.armRightGesture != null) {
            val gestureDeg = when {
                speaking -> sin(t * 5.4).toFloat() * (3.2f + energy * 4.2f) + cos(t * 8.4).toFloat() * 1.5f
                exercisingIdle -> idleVar.idleRightRaisedSwingDeg
                else -> breathing.armBreathSwayDeg * 0.6f
            }
            canvas.save()
            canvas.translate(0f, rightShoulderShrugY)
            canvas.rotate(gestureDeg, rightShoulderX, rightShoulderY)
            canvas.drawBitmap(palette.armRightGesture, null, stageRect, bitmapPaint)
            canvas.restore()
        }

        // 8. Head pivoted at the Neck joint with workout head warmups / boxer focus / curious look-around
        val neckX = stageLeft + stageW * 0.4935f
        val neckY = stageTop + stageH * 0.3163f
        val headNodY = when {
            speaking -> (sin(t * 6.8).toFloat() * (0.0045f + energy * 0.007f) + cos(t * 4.1).toFloat() * 0.0025f) * stageH
            else -> breathing.headBobYFraction * stageH
        }
        val headRollDeg = (
            when {
                walking -> sinStep * 2.0f * strideEnv
                speaking -> sin(t * 3.1).toFloat() * (3.8f + energy * 2.6f) + cos(t * 5.0).toFloat() * 1.5f
                exercisingIdle -> idleVar.headRollOffsetDeg
                else -> 0f
            }
            ).coerceIn(-12f, 12f)
        val extraHeadYaw = if (exercisingIdle) idleVar.headYawOffsetDeg else 0f

        canvas.save()
        canvas.translate(0f, headNodY)
        apply3DPerspective(canvas, neckX, neckY, yawDeg * 0.32f + extraHeadYaw * 0.65f, pitchDeg * 0.35f, headRollDeg)
        canvas.drawBitmap(head, null, stageRect, bitmapPaint)

        // 9. Clean facial life: lip-sync mouth + expressive eye squints/smiles + natural blinks
        drawCleanFacialLife(
            canvas = canvas,
            sr = stageRect,
            t = t,
            speaking = speaking,
            energy = energy,
            yawDeg = yawDeg + extraHeadYaw,
            pitchDeg = pitchDeg,
            idleVar = idleVar,
            exercisingIdle = exercisingIdle,
            accentColor = palette.accentHex,
            softAccentColor = palette.softAccentHex,
            alphaScale = mutedAlpha
        )
        canvas.restore()

        canvas.restore() // end Upper Body
        canvas.restore() // end whole-character 3D perspective
    }

    /**
     * Soft breathing luminance pulse on the robot's chest core emblem ("TalkMe") synchronized with inhalation.
     */
    private fun drawBreathingCoreGlow(
        canvas: Canvas,
        sr: RectF,
        glowAlpha: Int,
        accentColor: Int,
        alphaScale: Int
    ) {
        if (glowAlpha <= 0) return
        val sw = sr.width()
        val sh = sr.height()
        val cx = sr.left + sw * 0.535f
        val cy = sr.top + sh * 0.415f
        val rx = sw * 0.095f
        val ry = sh * 0.055f
        val finalAlpha = ((glowAlpha * (alphaScale / 255f)).toInt()).coerceIn(0, 88)
        val r = Color.red(accentColor)
        val g = Color.green(accentColor)
        val b = Color.blue(accentColor)
        stagePaint.style = Paint.Style.FILL
        stagePaint.shader = RadialGradient(
            cx, cy, max(rx, ry),
            intArrayOf(Color.argb(finalAlpha, r, g, b), clearHex),
            floatArrayOf(0.15f, 1f),
            Shader.TileMode.CLAMP
        )
        ovalRect.set(cx - rx, cy - ry, cx + rx, cy + ry)
        canvas.drawOval(ovalRect, stagePaint)
        stagePaint.shader = null
    }

    /**
     * Tight, realistic 3D ambient-occlusion (AO) contact shadows tucked directly under each boot sole
     * (`floorY - 0.0075f * stageH`) so the boots press down firmly onto the 3D studio platform pad with zero air gap.
     */
    private fun drawPlatformBootContactShadows(
        canvas: Canvas,
        centerX: Float,
        leftBootX: Float,
        rightBootX: Float,
        floorY: Float,
        stageW: Float,
        stageH: Float,
        leftLiftFraction: Float,
        rightLiftFraction: Float
    ) {
        val contactY = floorY - stageH * 0.0075f

        val ambientRx = stageW * 0.33f
        val ambientRy = stageH * 0.022f
        stagePaint.style = Paint.Style.FILL
        stagePaint.shader = RadialGradient(
            centerX, contactY, ambientRx,
            intArrayOf(Color.argb(135, 8, 14, 22), clearHex),
            floatArrayOf(0.25f, 1f),
            Shader.TileMode.CLAMP
        )
        ovalRect.set(centerX - ambientRx, contactY - ambientRy, centerX + ambientRx, contactY + ambientRy)
        canvas.drawOval(ovalRect, stagePaint)

        // Left boot tight AO contact shadow directly under left sole
        val leftShrink = (1f - leftLiftFraction * 12f).coerceIn(0.72f, 1f)
        val leftAlpha = (210 * leftShrink).toInt()
        val leftRx = stageW * 0.125f * leftShrink
        val leftRy = stageH * 0.015f * leftShrink
        stagePaint.shader = RadialGradient(
            leftBootX, contactY, leftRx,
            intArrayOf(Color.argb(leftAlpha, 4, 8, 14), clearHex),
            floatArrayOf(0.38f, 1f),
            Shader.TileMode.CLAMP
        )
        ovalRect.set(leftBootX - leftRx, contactY - leftRy, leftBootX + leftRx, contactY + leftRy)
        canvas.drawOval(ovalRect, stagePaint)

        // Right boot tight AO contact shadow directly under right sole
        val rightShrink = (1f - rightLiftFraction * 12f).coerceIn(0.72f, 1f)
        val rightAlpha = (210 * rightShrink).toInt()
        val rightRx = stageW * 0.145f * rightShrink
        val rightRy = stageH * 0.015f * rightShrink
        stagePaint.shader = RadialGradient(
            rightBootX, contactY, rightRx,
            intArrayOf(Color.argb(rightAlpha, 4, 8, 14), clearHex),
            floatArrayOf(0.38f, 1f),
            Shader.TileMode.CLAMP
        )
        ovalRect.set(rightBootX - rightRx, contactY - rightRy, rightBootX + rightRx, contactY + rightRy)
        canvas.drawOval(ovalRect, stagePaint)
        stagePaint.shader = null
    }

    /**
     * Expressive facial animation without any double-eye pupil overlays:
     * - Dynamic 3D visor specular reflection tracking head gaze & yaw/pitch.
     * - Lip-sync mouth animation when speaking.
     * - Boxer focus squint (`eyeSquintAmount`), joyful workout eye-smile (`eyeSmileAmount`),
     *   and natural single/double blinks!
     */
    private fun drawCleanFacialLife(
        canvas: Canvas,
        sr: RectF,
        t: Float,
        speaking: Boolean,
        energy: Float,
        yawDeg: Float,
        pitchDeg: Float,
        idleVar: IdleRandomVariation,
        exercisingIdle: Boolean,
        accentColor: Int,
        softAccentColor: Int,
        alphaScale: Int
    ) {
        val sw = sr.width()
        val sh = sr.height()
        val alphaFactor = alphaScale / 255f

        // 1. Dynamic 3D Visor Specular Reflection shifting with 3D camera rakurs & workout head turns
        val glareCx = sr.left + sw * (0.46f - (yawDeg / 25f).coerceIn(-1.2f, 1.2f) * 0.055f)
        val glareCy = sr.top + sh * (0.145f + (pitchDeg / 12f).coerceIn(-1.2f, 1.2f) * 0.014f)
        val glareRx = sw * 0.10f
        val glareRy = sh * 0.020f
        facePaint.style = Paint.Style.FILL
        facePaint.color = Color.WHITE
        facePaint.alpha = (25 * alphaFactor).toInt()
        canvas.save()
        canvas.rotate(-14f, glareCx, glareCy)
        ovalRect.set(glareCx - glareRx, glareCy - glareRy, glareCx + glareRx, glareCy + glareRy)
        canvas.drawOval(ovalRect, facePaint)
        canvas.restore()

        // 2. Dynamic Lip-Sync Mouth Animation when speaking
        if (speaking) {
            val mx = sr.left + sw * 0.5460f
            val my = sr.top + sh * 0.2458f
            val maskRx = sw * 0.062f
            val maskRy = sh * 0.028f

            facePaint.style = Paint.Style.FILL
            facePaint.color = visorDarkHex
            facePaint.alpha = (250 * alphaFactor).toInt()
            ovalRect.set(mx - maskRx, my - maskRy, mx + maskRx, my + maskRy)
            canvas.drawOval(ovalRect, facePaint)

            val syllableA = (sin(t * 13.5) * 0.5 + 0.5).toFloat()
            val syllableB = (cos(t * 21.0) * 0.5 + 0.5).toFloat()
            val syllablePause = (sin(t * 3.7) * 0.5 + 0.5).toFloat()
            val openAmount = if (syllablePause < 0.14f) {
                0.15f
            } else {
                (0.22f + (0.55f * syllableA + 0.35f * syllableB) * (0.45f + energy * 0.75f)).coerceIn(0.15f, 1.35f)
            }
            val widthMod = 0.84f + 0.24f * (1f - openAmount * 0.45f)
            val mouthRx = sw * 0.048f * widthMod
            val mouthRy = sh * 0.022f * openAmount

            if (openAmount < 0.24f) {
                facePaint.style = Paint.Style.STROKE
                facePaint.strokeWidth = sw * 0.009f
                facePaint.strokeCap = Paint.Cap.ROUND
                facePaint.color = accentColor
                facePaint.alpha = (245 * alphaFactor).toInt()
                ovalRect.set(mx - mouthRx, my - sh * 0.008f, mx + mouthRx, my + sh * 0.010f)
                canvas.drawArc(ovalRect, 15f, 150f, false, facePaint)
                facePaint.style = Paint.Style.FILL
            } else {
                ovalRect.set(mx - mouthRx, my - mouthRy * 0.75f, mx + mouthRx, my + mouthRy * 1.15f)
                facePaint.style = Paint.Style.FILL
                facePaint.color = accentColor
                facePaint.alpha = (245 * alphaFactor).toInt()
                canvas.drawRoundRect(ovalRect, mouthRx * 0.65f, mouthRy * 0.85f, facePaint)

                val tongueRx = mouthRx * 0.62f
                ovalRect.set(mx - tongueRx, my + mouthRy * 0.10f, mx + tongueRx, my + mouthRy * 1.02f)
                facePaint.color = softAccentColor
                facePaint.alpha = (250 * alphaFactor).toInt()
                canvas.drawOval(ovalRect, facePaint)
            }
        }

        // 3. Expressive Eyelids: Natural Blinks + Boxing Squint + Workout Eye-Smile
        val leftEyeX = sr.left + sw * 0.4263f
        val leftEyeY = sr.top + sh * 0.1968f
        val rightEyeX = sr.left + sw * 0.6298f
        val rightEyeY = sr.top + sh * 0.1851f
        val leftRx = sw * 0.082f
        val leftRy = sh * 0.062f
        val rightRx = sw * 0.075f
        val rightRy = sh * 0.058f

        val blink = max(computeBlinkAmount(t), if (exercisingIdle) idleVar.extraBlinkPulse else 0f).coerceIn(0f, 1f)
        val topCover = max(blink, if (exercisingIdle) idleVar.eyeSquintAmount else 0f)
        if (topCover > 0.04f) {
            drawEyelid(canvas, leftEyeX, leftEyeY, leftRx, leftRy, topCover, accentColor, alphaFactor)
            drawEyelid(canvas, rightEyeX, rightEyeY, rightRx, rightRy, topCover, accentColor, alphaFactor)
        }

        val bottomSmile = if (exercisingIdle && blink < 0.45f) idleVar.eyeSmileAmount else 0f
        if (bottomSmile > 0.04f) {
            drawLowerSmileLid(canvas, leftEyeX, leftEyeY, leftRx, leftRy, bottomSmile, alphaFactor)
            drawLowerSmileLid(canvas, rightEyeX, rightEyeY, rightRx, rightRy, bottomSmile, alphaFactor)
        }
    }

    private fun drawEyelid(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        rx: Float,
        ry: Float,
        blink: Float,
        accentColor: Int,
        alphaFactor: Float
    ) {
        val top = cy - ry * 1.10f
        val coverHeight = ry * 2.20f * blink
        facePaint.style = Paint.Style.FILL
        facePaint.color = visorDarkHex
        facePaint.alpha = (255 * alphaFactor).toInt()
        ovalRect.set(cx - rx, top, cx + rx, top + coverHeight)
        canvas.drawRoundRect(ovalRect, rx * 0.55f, rx * 0.55f, facePaint)

        if (blink > 0.78f) {
            facePaint.style = Paint.Style.STROKE
            facePaint.strokeWidth = rx * 0.13f
            facePaint.strokeCap = Paint.Cap.ROUND
            facePaint.color = accentColor
            facePaint.alpha = (((blink - 0.78f) / 0.22f) * 235 * alphaFactor).toInt().coerceIn(0, 235)
            ovalRect.set(cx - rx * 0.70f, cy - ry * 0.08f, cx + rx * 0.70f, cy + ry * 0.38f)
            canvas.drawArc(ovalRect, 15f, 150f, false, facePaint)
            facePaint.style = Paint.Style.FILL
        }
    }

    private fun drawLowerSmileLid(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        rx: Float,
        ry: Float,
        smileAmount: Float,
        alphaFactor: Float
    ) {
        val bottom = cy + ry * 1.12f
        val coverHeight = ry * 1.15f * smileAmount.coerceIn(0f, 0.55f)
        facePaint.style = Paint.Style.FILL
        facePaint.color = visorDarkHex
        facePaint.alpha = (245 * alphaFactor).toInt()
        ovalRect.set(cx - rx, bottom - coverHeight, cx + rx, bottom)
        canvas.drawRoundRect(ovalRect, rx * 0.50f, rx * 0.50f, facePaint)
    }

    private fun drawProceduralFallback(c: Canvas, energy: Float) {
        fun fill(color: Int) {
            bitmapPaint.color = color; bitmapPaint.shader = null; bitmapPaint.style = Paint.Style.FILL; bitmapPaint.alpha = 255
        }
        fun oval(l: Float, t: Float, r: Float, b: Float, color: Int) {
            fill(color); c.drawOval(l, t, r, b, bitmapPaint)
        }
        fun rect(l: Float, t: Float, r: Float, b: Float, rad: Float, color: Int) {
            fill(color); c.drawRoundRect(l, t, r, b, rad, rad, bitmapPaint)
        }
        val mint = mintHex
        val graphite = Color.rgb(48, 61, 74)
        val silver = Color.rgb(171, 188, 201)
        val face = visorDarkHex
        val regionHeight = height * 0.90f
        val unit = minOf(width / 410f, regionHeight / 700f)
        c.save()
        c.translate((width - 410f * unit) / 2f, (height - 700f * unit) / 2f - height * 0.025f)
        c.scale(unit, unit)
        oval(90f, 671f, 320f, 693f, deepMintHex)
        rect(123f, 278f, 287f, 494f, 51f, graphite)
        rect(81f, 54f, 329f, 275f, 76f, silver)
        rect(107f, 82f, 303f, 248f, 55f, face)
        oval(158f, 157f, 190f, 195f, mint)
        oval(222f, 157f, 254f, 195f, mint)
        val mouthHeight = if (phase == Phase.SPEAKING) 7f + 14f * energy else 7f
        oval(191f, 209f, 219f, 209f + mouthHeight, mint)
        c.restore()
    }

    companion object {
        internal const val WALK_DURATION = 2.40f
        internal const val IDLE_SLOT_DURATION = 2.80f

        /**
         * Randomized non-repeating workout & sports idle engine combining 6 distinct athletic behaviors
         * ("tongi badan tarbiya", playful boxing jabs/weaves/uppercuts, squats, and sports warmups):
         * - Behavior 0: Playful Boxing Jab-Cross Combo + Bob-and-Weave Knee Dip + Focused Boxer Squint.
         * - Behavior 1: Morning Gymnastics Side-Bends + Asymmetric Overhead Reach & Shoulder Circles.
         * - Behavior 2: Athletic Morning Squats (boot soles glued to floorY, knees flex smoothly) + Arm Pumps.
         * - Behavior 3: Playful Boxing Slip-Dodge & Uppercut Cadence + Joyful Boxer Grin.
         * - Behavior 4: Sprinter Warmup Arm-Pumps & Torso Core Twists while locking eyes onto the user.
         * - Behavior 5: Power Balance Hold + Deep Athletic Breath + Neck Stretch Roll.
         */
        internal fun computeIdleRandomVariation(timeSec: Float): IdleRandomVariation {
            val safeT = timeSec.coerceAtLeast(0f)
            val slotIndex = (safeT / IDLE_SLOT_DURATION).toInt()
            val slotProgress = ((safeT % IDLE_SLOT_DURATION) / IDLE_SLOT_DURATION).coerceIn(0f, 1f)

            // Non-repeating pseudo-random selection across 6 athletic/boxing/morning-workout styles
            var behaviorId = 0
            for (s in 0..slotIndex) {
                val h = ((s * 97 + 23) xor (s * 43 + 11)) and 0x7FFFFFFF
                val candidate = h % 6
                behaviorId = if (s > 0 && candidate == behaviorId) (candidate + 1 + (h % 5)) % 6 else candidate
            }

            val seed = ((slotIndex * 131 + 59) xor (slotIndex * 53 + 17)) and 0x7FFFFFFF
            val dir = if (seed % 2 == 0) 1f else -1f
            val intensity = 0.85f + (seed % 36) / 100f // 0.85..1.20
            val comboRate = if ((seed / 7) % 2 == 0) 3.0 else 4.0

            // Smooth entry & exit bell curve inside each 2.8s workout drill
            val sinEnv = sin(slotProgress * Math.PI).toFloat().coerceIn(0f, 1f)
            val env = sinEnv.pow(0.85f) * intensity
            val repWave2 = sin(slotProgress * 2.0 * Math.PI).toFloat()
            val repWaveCombo = sin(slotProgress * comboRate * Math.PI).toFloat()
            val repCosCombo = cos(slotProgress * comboRate * Math.PI).toFloat()

            var breathBoost = 1.10f + sin(safeT * 0.45).toFloat() * 0.20f
            var bodyYaw = sin(safeT * 0.72).toFloat() * 2.2f
            var torsoTilt = 0f
            var pelvisShiftX = 0f
            var squatCompress = 0f
            var leftShoulderY = 0f
            var rightShoulderY = 0f
            var leftArmDownDeg = 0f
            var rightArmDownDeg = 0f
            var leftRaiseTarget = 0f
            var rightRaiseTarget = 0f
            var leftRaisedSwingDeg = 0f
            var rightRaisedSwingDeg = 0f
            var headYaw = sin(safeT * 0.63).toFloat() * 2.5f
            var headPitch = 0f
            var headRoll = 0f
            var eyeSquint = 0f
            var eyeSmile = 0f
            var extraBlink = 0f

            when (behaviorId) {
                0 -> {
                    // Playful Boxing Jab-Cross Combo + Bob-and-Weave Knee Dip!
                    squatCompress = (0.025f + abs(repCosCombo) * 0.032f) * sinEnv
                    pelvisShiftX = dir * repWave2 * 0.015f * env
                    torsoTilt = repWaveCombo * 4.2f * env
                    bodyYaw = repWaveCombo * 14.5f * env
                    leftRaiseTarget = 1f
                    rightRaiseTarget = 1f
                    leftRaisedSwingDeg = (-12f * repWaveCombo + 6f * repCosCombo).coerceIn(-16f, 16f)
                    rightRaisedSwingDeg = (12f * repWaveCombo - 6f * repCosCombo).coerceIn(-16f, 16f)
                    leftShoulderY = -max(0f, repWaveCombo) * 0.008f * env
                    rightShoulderY = -max(0f, -repWaveCombo) * 0.008f * env
                    headYaw = -bodyYaw * 0.45f // keep boxer eyes locked on the learner!
                    headRoll = -repWaveCombo * 3.8f * env
                    headPitch = 2.8f * sinEnv
                    eyeSquint = (0.28f * sinEnv).coerceIn(0f, 0.34f)
                    breathBoost = 1.40f
                }
                1 -> {
                    // Morning Gymnastics ("Tongi Badan Tarbiya"): Alternating Side-Bends & Overhead Stretches
                    val stretchSide = dir * repWave2
                    torsoTilt = stretchSide * 6.5f * intensity
                    bodyYaw = -stretchSide * 5.0f * intensity
                    pelvisShiftX = -stretchSide * 0.010f * intensity
                    squatCompress = abs(repWave2) * 0.022f
                    if (stretchSide > 0f) {
                        leftRaiseTarget = 1f
                        rightRaiseTarget = 0f
                        leftRaisedSwingDeg = -14f * sinEnv
                        rightArmDownDeg = -12f * sinEnv
                    } else {
                        leftRaiseTarget = 0f
                        rightRaiseTarget = 1f
                        rightRaisedSwingDeg = 14f * sinEnv
                        leftArmDownDeg = 12f * sinEnv
                    }
                    leftShoulderY = -0.007f * max(0f, stretchSide)
                    rightShoulderY = -0.007f * max(0f, -stretchSide)
                    headRoll = stretchSide * 5.5f
                    headPitch = -2.5f * sinEnv
                    eyeSmile = (0.30f * sinEnv).coerceIn(0f, 0.36f)
                    breathBoost = 1.55f
                }
                2 -> {
                    // Morning Squats ("O'tirib-turish mashqi") + Synchronized Balance Arm Swings!
                    val squatPhase = (0.5f - 0.5f * cos(slotProgress * 4.0 * Math.PI)).toFloat() // 2 deep rhythmic squats
                    squatCompress = (squatPhase * 0.066f * intensity).coerceIn(0f, 0.068f)
                    leftArmDownDeg = (-15f * squatPhase * intensity).coerceIn(-17f, 17f)
                    rightArmDownDeg = (15f * squatPhase * intensity).coerceIn(-17f, 17f)
                    leftShoulderY = -0.0055f * squatPhase
                    rightShoulderY = -0.0055f * squatPhase
                    torsoTilt = sin(slotProgress * 4.0 * Math.PI).toFloat() * 1.5f
                    headPitch = 3.2f * squatPhase
                    eyeSmile = (0.26f * sinEnv).coerceIn(0f, 0.34f)
                    breathBoost = 1.60f
                    if (slotProgress in 0.46f..0.55f) {
                        extraBlink = sin(((slotProgress - 0.46f) / 0.09f) * Math.PI).toFloat()
                    }
                }
                3 -> {
                    // Playful Boxing Slip-Dodge & Uppercut Cadence ("Boks apperkot va chap berish")
                    val slipWave = sin(slotProgress * 3.0 * Math.PI).toFloat()
                    pelvisShiftX = dir * slipWave * 0.017f * env
                    squatCompress = (abs(slipWave) * 0.048f).coerceIn(0f, 0.055f)
                    torsoTilt = -dir * slipWave * 5.5f * env
                    bodyYaw = dir * repCosCombo * 11.5f * env
                    // Alternating lowered uppercut swings & quick guard snaps!
                    leftRaiseTarget = if (repWaveCombo > 0.25f) 1f else 0f
                    rightRaiseTarget = if (repWaveCombo < -0.25f) 1f else 0f
                    leftArmDownDeg = (repWaveCombo * 15f).coerceIn(-17f, 17f)
                    rightArmDownDeg = (repWaveCombo * 15f).coerceIn(-17f, 17f)
                    leftRaisedSwingDeg = (-11f * repCosCombo).coerceIn(-15f, 15f)
                    rightRaisedSwingDeg = (11f * repCosCombo).coerceIn(-15f, 15f)
                    headYaw = -bodyYaw * 0.40f
                    headRoll = dir * slipWave * 6.0f
                    eyeSmile = (0.34f * sinEnv).coerceIn(0f, 0.40f)
                }
                4 -> {
                    // Sprinter Warmup Arm-Pumps & Core Torso Twists ("Sportcha yugurish mashqi")
                    val pump = sin(slotProgress * 5.0 * Math.PI).toFloat()
                    squatCompress = (0.018f + abs(pump) * 0.020f) * sinEnv
                    bodyYaw = pump * 12.5f * env
                    torsoTilt = pump * 2.8f * env
                    leftArmDownDeg = (pump * 15.5f * intensity).coerceIn(-17f, 17f)
                    rightArmDownDeg = (pump * 15.5f * intensity).coerceIn(-17f, 17f)
                    leftShoulderY = -max(0f, pump) * 0.0065f
                    rightShoulderY = -max(0f, -pump) * 0.0065f
                    headYaw = -pump * 7.5f * env // stabilize gaze forward while shoulders twist!
                    headRoll = -pump * 2.5f
                    eyeSquint = (0.20f * sinEnv).coerceIn(0f, 0.26f)
                    breathBoost = 1.45f
                }
                5 -> {
                    // Neck Roll Warmup + Shoulder Circles + Confident Athletic Deep Breath
                    val circleL = sin(slotProgress * 2.0 * Math.PI).toFloat()
                    val circleR = sin((slotProgress * 2.0 * Math.PI) - 1.1).toFloat()
                    leftShoulderY = -((circleL + 1f) * 0.5f) * 0.0095f * env
                    rightShoulderY = -((circleR + 1f) * 0.5f) * 0.0095f * env
                    leftArmDownDeg = (circleL * 9.5f * env).coerceIn(-14f, 14f)
                    rightArmDownDeg = (-circleR * 9.5f * env).coerceIn(-14f, 14f)
                    headRoll = dir * sin(slotProgress * 2.0 * Math.PI).toFloat() * 8.0f * intensity
                    headYaw = dir * cos(slotProgress * 2.0 * Math.PI).toFloat() * 11.0f * intensity
                    headPitch = -3.0f * sinEnv
                    squatCompress = 0.015f * sinEnv
                    breathBoost = 1.70f
                    eyeSmile = (0.25f * sinEnv).coerceIn(0f, 0.32f)
                    if (slotProgress in 0.28f..0.37f || slotProgress in 0.68f..0.77f) {
                        extraBlink = 0.9f
                    }
                }
            }

            return IdleRandomVariation(
                behaviorId = behaviorId,
                slotIndex = slotIndex,
                breathDepthMultiplier = breathBoost.coerceIn(0.85f, 1.80f),
                bodyYawOffsetDeg = bodyYaw.coerceIn(-16f, 16f),
                torsoTiltOffsetDeg = torsoTilt.coerceIn(-7.5f, 7.5f),
                pelvisShiftXFraction = pelvisShiftX.coerceIn(-0.020f, 0.020f),
                squatCompress = squatCompress.coerceIn(0f, 0.068f),
                leftShoulderExtraYFraction = leftShoulderY.coerceIn(-0.014f, 0.004f),
                rightShoulderExtraYFraction = rightShoulderY.coerceIn(-0.014f, 0.004f),
                leftArmSwingOffsetDeg = leftArmDownDeg.coerceIn(-17f, 17f),
                rightArmSwingOffsetDeg = rightArmDownDeg.coerceIn(-17f, 17f),
                idleLeftArmRaiseTarget = leftRaiseTarget,
                idleRightArmRaiseTarget = rightRaiseTarget,
                idleLeftRaisedSwingDeg = leftRaisedSwingDeg.coerceIn(-16f, 16f),
                idleRightRaisedSwingDeg = rightRaisedSwingDeg.coerceIn(-16f, 16f),
                headYawOffsetDeg = headYaw.coerceIn(-15f, 15f),
                headPitchOffsetDeg = headPitch.coerceIn(-6f, 6f),
                headRollOffsetDeg = headRoll.coerceIn(-10f, 10f),
                eyeSquintAmount = eyeSquint,
                eyeSmileAmount = eyeSmile,
                extraBlinkPulse = extraBlink.coerceIn(0f, 1f)
            )
        }

        /**
         * Computes a realistic, multi-joint subtle idle breathing pose (~3.4s primary cycle, modulated by
         * `breathDepthMultiplier` so breathing depth varies naturally across idle workouts & rests).
         */
        internal fun computeIdleBreathing(
            timeSec: Float,
            phase: Phase,
            breathDepthMultiplier: Float = 1.0f
        ): IdleBreathingPose {
            val omega = 1.85
            val wt = timeSec * omega
            val rawPrimary = (0.82 * sin(wt) + 0.18 * sin(2.0 * wt - 1.1)).toFloat()
            val primary01 = ((rawPrimary + 1.0f) * 0.5f).coerceIn(0f, 1f)

            val shoulder01 = (((sin(wt - 0.35) + 1.0) * 0.5).toFloat()).coerceIn(0f, 1f)
            val headWave = sin(wt - 0.65).toFloat()

            val baseScale = when (phase) {
                Phase.MUTED, Phase.ERROR -> 0.45f
                Phase.SPEAKING -> 0.70f
                else -> 1.0f
            }
            val amplitudeScale = baseScale * breathDepthMultiplier.coerceIn(0.75f, 1.80f)

            return IdleBreathingPose(
                phase01 = primary01,
                chestScaleX = 1.0f + primary01 * 0.011f * amplitudeScale,
                chestScaleY = 1.0f + primary01 * 0.014f * amplitudeScale,
                torsoRiseYFraction = -primary01 * 0.0065f * amplitudeScale,
                shoulderRiseYFraction = -shoulder01 * 0.0055f * amplitudeScale,
                armBreathSwayDeg = (0.4f + shoulder01 * 1.8f) * amplitudeScale,
                headBobYFraction = -headWave * 0.0038f * amplitudeScale,
                headPitchDeg = headWave * 1.6f * amplitudeScale,
                coreGlowAlpha = (14 + (primary01 * 34f * amplitudeScale).toInt()).coerceIn(0, 78)
            )
        }

        internal fun computeBlinkAmount(timeSec: Float): Float {
            val cycle = timeSec % 3.1f
            val primary = if (cycle in 2.35f..2.52f) {
                sin(((cycle - 2.35f) / 0.17f) * Math.PI).toFloat()
            } else 0f
            val doubleCycle = timeSec % 7.4f
            val secondary = if (doubleCycle in 6.50f..6.65f) {
                sin(((doubleCycle - 6.50f) / 0.15f) * Math.PI).toFloat()
            } else if (doubleCycle in 6.72f..6.86f) {
                sin(((doubleCycle - 6.72f) / 0.14f) * Math.PI).toFloat()
            } else 0f
            return max(primary, secondary).coerceIn(0f, 1f)
        }

        internal fun computeEnergy(phase: Phase, timeSec: Float, level: Float): Float = when (phase) {
            Phase.LISTENING -> {
                val breath = ((sin(timeSec * 3.0) + 1.0) * 0.14).toFloat()
                max(level.coerceIn(0f, 1f), breath)
            }
            Phase.SPEAKING -> {
                val cadence = (
                    (sin(timeSec * 7.2) * 0.5 + 0.5) * 0.42 +
                        (sin(timeSec * 12.5) * 0.5 + 0.5) * 0.28 +
                        (cos(timeSec * 19.3) * 0.5 + 0.5) * 0.18
                    ).toFloat()
                max(level.coerceIn(0f, 1f), cadence)
            }
            Phase.PREPARING, Phase.TRANSCRIBING, Phase.THINKING ->
                ((sin(timeSec * 4.0) + 1.0) * 0.18).toFloat()
            Phase.MUTED, Phase.ERROR -> 0f
            Phase.IDLE -> ((sin(timeSec * 1.8) + 1.0) * 0.05).toFloat()
        }
    }
}
