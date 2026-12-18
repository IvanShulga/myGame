package com.example.mygame.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.example.mygame.model.BossAction
import com.example.mygame.engine.ControlButton
import com.example.mygame.engine.ControlButtonLayout
import com.example.mygame.engine.GamePhase
import com.example.mygame.engine.GameState
import com.example.mygame.engine.InputState
import com.example.mygame.engine.MenuButtonLayout
import com.example.mygame.engine.UiAction
import com.example.mygame.model.CloneCapsule
import com.example.mygame.model.Enemy
import com.example.mygame.model.EnemyType
import com.example.mygame.model.EscapePod
import com.example.mygame.model.ExitGate
import com.example.mygame.model.FacingDirection
import com.example.mygame.model.Hazard
import com.example.mygame.model.HazardType
import com.example.mygame.model.Platform
import com.example.mygame.model.PlatformKind
import com.example.mygame.model.Player
import com.example.mygame.model.Projectile
import com.example.mygame.model.Room
import com.example.mygame.model.WorldViewport
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

data class SafeInsets(
    val left: Int = 0,
    val top: Int = 0,
    val right: Int = 0,
    val bottom: Int = 0
)

/**
 * Pure rendering layer completely decoupled from physics/simulation.
 * Draws the virtual 1280x720 world, screen-space HUD (including Boss HP bar and clone mutation),
 * touch controls (during PLAYING), and geometric UI screens for all non-playing phases.
 */
class GameRenderer {

    private val tempRect = RectF()
    private val clipRect = RectF()
    private val tempPath = Path()
    private val wrappedLines = mutableListOf<String>()

    // Background & world paints
    private val outerLetterboxPaint = Paint().apply {
        color = Color.parseColor("#05080F")
        style = Paint.Style.FILL
    }
    private val roomBgPaint = Paint().apply {
        color = Color.parseColor("#0D1422")
        style = Paint.Style.FILL
    }
    private val bgGridPaint = Paint().apply {
        color = Color.parseColor("#162136")
        style = Paint.Style.STROKE
        strokeWidth = 1.5f
    }
    private val bgPillarPaint = Paint().apply {
        color = Color.parseColor("#111B2E")
        style = Paint.Style.FILL
    }
    private val bgAccentLinePaint = Paint().apply {
        color = Color.parseColor("#1D334A")
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }

    // Platform & wall paints
    private val solidFillPaint = Paint().apply {
        color = Color.parseColor("#233248")
        style = Paint.Style.FILL
    }
    private val solidBorderPaint = Paint().apply {
        color = Color.parseColor("#476285")
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
    }
    private val solidTopHighlightPaint = Paint().apply {
        color = Color.parseColor("#7395BF")
        style = Paint.Style.FILL
    }
    private val oneWayFillPaint = Paint().apply {
        color = Color.parseColor("#173F4F")
        style = Paint.Style.FILL
    }
    private val oneWayRailPaint = Paint().apply {
        color = Color.parseColor("#4CE0D2")
        style = Paint.Style.FILL
    }
    private val oneWayUnderLinePaint = Paint().apply {
        color = Color.parseColor("#2B6E7D")
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }

    // Room object, gate & escape pod paints
    private val capsuleFramePaint = Paint().apply {
        color = Color.parseColor("#2D3E57")
        style = Paint.Style.FILL
    }
    private val capsuleGlassPaint = Paint().apply {
        color = Color.parseColor("#14495C")
        style = Paint.Style.FILL
    }
    private val capsuleGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#3BE8D8")
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
    }
    private val gateFramePaint = Paint().apply {
        color = Color.parseColor("#2A3446")
        style = Paint.Style.FILL
    }
    private val gateDoorPaint = Paint().apply {
        color = Color.parseColor("#1B2230")
        style = Paint.Style.FILL
    }
    private val gateBorderLockedPaint = Paint().apply {
        color = Color.parseColor("#B84350")
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }
    private val gateBorderOpenPaint = Paint().apply {
        color = Color.parseColor("#38D39F")
        style = Paint.Style.STROKE
        strokeWidth = 3.5f
    }
    private val gateOpenFieldPaint = Paint().apply {
        color = Color.argb(95, 56, 211, 159)
        style = Paint.Style.FILL
    }
    private val gateOpenChevronPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#A6FFE1")
        style = Paint.Style.STROKE
        strokeWidth = 4f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val gateStatusLockedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E84855")
        style = Paint.Style.FILL
    }
    private val gateStatusOpenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#38D39F")
        style = Paint.Style.FILL
    }
    private val podLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#8CFCE0")
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
        textSize = 18f
    }

    // Hazard paints
    private val hazardBasePaint = Paint().apply {
        color = Color.parseColor("#3D1B1F")
        style = Paint.Style.FILL
    }
    private val hazardPrimaryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF4B2B")
        style = Paint.Style.FILL
    }
    private val hazardGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFAE42")
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
    }
    private val hazardEnergyStripPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF7A1A")
        style = Paint.Style.FILL
    }

    // Enemy & Boss paints
    private val meleeBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#EB8928")
        style = Paint.Style.FILL
    }
    private val meleeTrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#7A3810")
        style = Paint.Style.FILL
    }
    private val meleeBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFC069")
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    private val rangedBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#C9428B")
        style = Paint.Style.FILL
    }
    private val rangedCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#54193D")
        style = Paint.Style.FILL
    }
    private val rangedBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF87C6")
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    private val chaserBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F2384F")
        style = Paint.Style.FILL
    }
    private val chaserBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF9EAA")
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    private val bossP1BodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#8F2646")
        style = Paint.Style.FILL
    }
    private val bossP2BodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#D9234B")
        style = Paint.Style.FILL
    }
    private val bossArmorPlatePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#3B1626")
        style = Paint.Style.FILL
    }
    private val bossP1BorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF9F43")
        style = Paint.Style.STROKE
        strokeWidth = 3.5f
    }
    private val bossP2BorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFE066")
        style = Paint.Style.STROKE
        strokeWidth = 4.5f
    }
    private val bossCoreP1Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF9F43")
        style = Paint.Style.FILL
    }
    private val bossCoreP2Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFF07C")
        style = Paint.Style.FILL
    }
    private val enemyEyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFE885")
        style = Paint.Style.FILL
    }
    private val enemyHitFlashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(230, 255, 255, 255)
        style = Paint.Style.FILL
    }
    private val telegraphFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFF07C")
        style = Paint.Style.FILL
    }
    private val telegraphRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFE066")
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }
    private val enemyHpBgPaint = Paint().apply {
        color = Color.argb(190, 12, 18, 30)
        style = Paint.Style.FILL
    }
    private val enemyHpFillPaint = Paint().apply {
        color = Color.parseColor("#FF4D5A")
        style = Paint.Style.FILL
    }

    // Player & dash paints
    private val playerBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E6F2FF")
        style = Paint.Style.FILL
    }
    private val playerDashBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(145, 220, 248, 255)
        style = Paint.Style.FILL
    }
    private val playerHurtFlashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(185, 255, 92, 92)
        style = Paint.Style.FILL
    }
    private val playerInvulnOutlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 3.5f
    }
    private val playerVisorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#00E5FF")
        style = Paint.Style.FILL
    }
    private val playerSuitTrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#3B5578")
        style = Paint.Style.FILL
    }
    private val playerWeaponPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#8FB6D9")
        style = Paint.Style.FILL
    }
    private val dashGhostPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#5CEBFF")
        style = Paint.Style.FILL
    }
    private val muzzleFlashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#B8FFFF")
        style = Paint.Style.FILL
    }

    // Projectile paints
    private val playerProjGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(100, 56, 246, 255)
        style = Paint.Style.FILL
    }
    private val playerProjBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#38F6FF")
        style = Paint.Style.FILL
    }
    private val playerProjCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }
    private val enemyProjGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(115, 255, 72, 42)
        style = Paint.Style.FILL
    }
    private val enemyProjBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF4D2E")
        style = Paint.Style.FILL
    }
    private val enemyProjCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFD166")
        style = Paint.Style.FILL
    }

    // HUD & touch control paints
    private val hudPanelBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(150, 9, 15, 28)
        style = Paint.Style.FILL
    }
    private val hudPanelBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(165, 118, 160, 204)
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    private val hpBarBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(185, 28, 36, 52)
        style = Paint.Style.FILL
    }
    private val hpBarFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E54858")
        style = Paint.Style.FILL
    }
    private val bossBarFillP1Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#D94263")
        style = Paint.Style.FILL
    }
    private val bossBarFillP2Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF5E3A")
        style = Paint.Style.FILL
    }
    private val hudTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#DCEBFF")
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.LEFT
    }
    private val hudEnemyCountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFB46B")
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.RIGHT
    }
    private val hudClearedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#38D39F")
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.RIGHT
    }
    private val hudClonePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#8CD6F0")
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        textAlign = Paint.Align.LEFT
    }
    private val hudValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val bossTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFE4EA")
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }

    private val buttonFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(92, 16, 28, 46)
        style = Paint.Style.FILL
    }
    private val buttonPressedFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(165, 56, 200, 224)
        style = Paint.Style.FILL
    }
    private val buttonStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(165, 150, 198, 232)
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
    }
    private val buttonActiveStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(235, 92, 244, 255)
        style = Paint.Style.STROKE
        strokeWidth = 3.2f
    }
    private val buttonDimStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(95, 120, 145, 175)
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    private val cooldownBarBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(120, 10, 18, 32)
        style = Paint.Style.FILL
    }
    private val cooldownBarFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(210, 76, 224, 210)
        style = Paint.Style.FILL
    }
    private val buttonTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(225, 232, 244, 255)
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val buttonDimTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(135, 170, 190, 215)
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }

    // Full-screen overlay & menu UI paints
    private val darkScrimPaint = Paint().apply {
        color = Color.argb(195, 5, 9, 18)
        style = Paint.Style.FILL
    }
    private val pauseScrimPaint = Paint().apply {
        color = Color.argb(168, 5, 9, 18)
        style = Paint.Style.FILL
    }
    private val deathScrimPaint = Paint().apply {
        color = Color.argb(205, 22, 6, 12)
        style = Paint.Style.FILL
    }
    private val victoryScrimPaint = Paint().apply {
        color = Color.argb(205, 5, 22, 20)
        style = Paint.Style.FILL
    }
    private val cardFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(230, 15, 24, 42)
        style = Paint.Style.FILL
    }
    private val cardPressedFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(235, 28, 62, 86)
        style = Paint.Style.FILL
    }
    private val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#5478A4")
        style = Paint.Style.STROKE
        strokeWidth = 2.8f
    }
    private val cardHighlightBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#4CE0D2")
        style = Paint.Style.STROKE
        strokeWidth = 3.5f
    }
    private val cardDividerPaint = Paint().apply {
        color = Color.parseColor("#2A4160")
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    private val menuPrimaryBtnFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(225, 22, 64, 86)
        style = Paint.Style.FILL
    }
    private val menuPrimaryBtnPressedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(240, 48, 134, 158)
        style = Paint.Style.FILL
    }
    private val menuPrimaryBtnBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#4CE0D2")
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }
    private val screenTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val screenAccentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#4CE0D2")
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val screenSubtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#A8C2DF")
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        textAlign = Paint.Align.CENTER
    }
    private val cardTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val cardBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#C7DCF2")
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        textAlign = Paint.Align.CENTER
    }
    private val menuBtnTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }

    fun draw(
        canvas: Canvas,
        state: GameState,
        viewport: WorldViewport,
        buttonLayouts: List<ControlButtonLayout>,
        menuLayouts: List<MenuButtonLayout>,
        input: InputState,
        insets: SafeInsets
    ) {
        // 1. Clear full screen
        canvas.drawRect(
            0f,
            0f,
            viewport.screenWidth.toFloat(),
            viewport.screenHeight.toFloat(),
            outerLetterboxPaint
        )

        // 2. Render virtual 1280x720 game world
        canvas.save()
        clipRect.set(
            viewport.contentLeft,
            viewport.contentTop,
            viewport.contentRight,
            viewport.contentBottom
        )
        canvas.clipRect(clipRect)
        canvas.translate(viewport.offsetX, viewport.offsetY)
        canvas.scale(viewport.scale, viewport.scale)

        drawRoomBackground(canvas, state.room)
        drawCloneCapsule(canvas, state.room.cloneCapsule, state.elapsedTime)
        state.room.exitGate?.let { drawExitGate(canvas, it, state.elapsedTime) }
        state.room.escapePod?.let { drawEscapePod(canvas, it, state.elapsedTime) }
        drawPlatforms(canvas, state.room.platforms)
        drawHazards(canvas, state.room.hazards, state.elapsedTime)
        drawEnemies(canvas, state.enemies, state.elapsedTime)
        drawProjectiles(canvas, state.projectiles)
        drawPlayer(canvas, state.player)

        canvas.restore()

        // 3. Render HUD / Touch controls or non-playing overlay screens
        when (state.phase) {
            GamePhase.PLAYING -> {
                drawHud(canvas, state, viewport, insets)
                state.activeBoss?.let { drawBossHpBar(canvas, it, viewport, insets) }
                drawTouchControls(canvas, buttonLayouts, input, state.player)
            }

            GamePhase.START_MENU -> {
                drawStartMenu(canvas, state, viewport, menuLayouts, input.pressedUiAction)
            }

            GamePhase.PAUSED -> {
                drawHud(canvas, state, viewport, insets)
                state.activeBoss?.let { drawBossHpBar(canvas, it, viewport, insets) }
                drawPauseMenu(canvas, state, viewport, menuLayouts, input.pressedUiAction)
            }

            GamePhase.MODULE_DRAFT -> {
                drawModuleDraftScreen(canvas, state, viewport, menuLayouts, input.pressedUiAction)
            }

            GamePhase.CLONE_REBIRTH -> {
                drawCloneRebirthScreen(canvas, state, viewport, menuLayouts, input.pressedUiAction)
            }

            GamePhase.VICTORY -> {
                drawVictoryScreen(canvas, state, viewport, menuLayouts, input.pressedUiAction)
            }
        }
    }

    private fun drawRoomBackground(canvas: Canvas, room: Room) {
        canvas.drawRect(0f, 0f, room.width, room.height, roomBgPaint)

        var pillarX = 160f
        while (pillarX < room.width - 100f) {
            canvas.drawRect(pillarX, 48f, pillarX + 36f, 640f, bgPillarPaint)
            pillarX += 240f
        }

        val gridStep = 80f
        var x = gridStep
        while (x < room.width) {
            canvas.drawLine(x, 48f, x, 640f, bgGridPaint)
            x += gridStep
        }
        var y = 128f
        while (y < 640f) {
            canvas.drawLine(48f, y, room.width - 48f, y, bgGridPaint)
            y += gridStep
        }

        canvas.drawLine(48f, 220f, room.width - 48f, 220f, bgAccentLinePaint)
        canvas.drawLine(48f, 470f, room.width - 48f, 470f, bgAccentLinePaint)
    }

    private fun drawCloneCapsule(canvas: Canvas, capsule: CloneCapsule, elapsedTime: Float) {
        tempRect.set(capsule.left, capsule.top, capsule.right, capsule.bottom)
        canvas.drawRoundRect(tempRect, 8f, 8f, capsuleFramePaint)
        canvas.drawRoundRect(tempRect, 8f, 8f, solidBorderPaint)

        val padX = 10f
        val padTop = 16f
        val padBottom = 12f
        tempRect.set(
            capsule.left + padX,
            capsule.top + padTop,
            capsule.right - padX,
            capsule.bottom - padBottom
        )
        canvas.drawRoundRect(tempRect, 5f, 5f, capsuleGlassPaint)

        val pulseAlpha = (155 + (sin(elapsedTime * 3.2f) * 65f)).toInt().coerceIn(80, 235)
        capsuleGlowPaint.alpha = pulseAlpha
        canvas.drawRoundRect(tempRect, 5f, 5f, capsuleGlowPaint)

        canvas.drawLine(
            capsule.left + 16f,
            capsule.top + 34f,
            capsule.left + 38f,
            capsule.top + 56f,
            capsuleGlowPaint
        )
        canvas.drawLine(
            capsule.left + 38f,
            capsule.top + 56f,
            capsule.left + 28f,
            capsule.top + 74f,
            capsuleGlowPaint
        )
        capsuleGlowPaint.alpha = 255
    }

    private fun drawExitGate(canvas: Canvas, gate: ExitGate, elapsedTime: Float) {
        val borderPaint = if (gate.isOpen) gateBorderOpenPaint else gateBorderLockedPaint

        tempRect.set(gate.left, gate.top, gate.right, gate.bottom)
        canvas.drawRect(tempRect, gateFramePaint)
        canvas.drawRect(tempRect, borderPaint)

        val inset = 10f
        tempRect.set(gate.left + inset, gate.top + 22f, gate.right - inset, gate.bottom)

        if (gate.isOpen) {
            val fieldAlpha = (75 + (sin(elapsedTime * 5f) * 35f)).toInt().coerceIn(45, 130)
            gateOpenFieldPaint.alpha = fieldAlpha
            canvas.drawRect(tempRect, gateOpenFieldPaint)
            canvas.drawRect(tempRect, borderPaint)

            val cx = tempRect.centerX()
            val cy = tempRect.centerY()
            val half = 12f
            canvas.drawLine(cx - half * 0.5f, cy - half, cx + half * 0.6f, cy, gateOpenChevronPaint)
            canvas.drawLine(cx + half * 0.6f, cy, cx - half * 0.5f, cy + half, gateOpenChevronPaint)
        } else {
            canvas.drawRect(tempRect, gateDoorPaint)
            canvas.drawRect(tempRect, borderPaint)
            val midX = gate.centerX
            canvas.drawLine(midX, gate.top + 22f, midX, gate.bottom, borderPaint)
        }

        val statusPaint = if (gate.isOpen) gateStatusOpenPaint else gateStatusLockedPaint
        val beaconPulse = (180 + (sin(elapsedTime * 4f) * 70f)).toInt().coerceIn(110, 255)
        statusPaint.alpha = beaconPulse
        tempRect.set(gate.left + 18f, gate.top + 7f, gate.right - 18f, gate.top + 15f)
        canvas.drawRoundRect(tempRect, 3f, 3f, statusPaint)
        statusPaint.alpha = 255
    }

    private fun drawEscapePod(canvas: Canvas, pod: EscapePod, elapsedTime: Float) {
        val borderPaint = if (pod.isActive) gateBorderOpenPaint else gateBorderLockedPaint

        // Sleek chamfered escape capsule hull
        val nose = 22f
        tempPath.reset()
        tempPath.moveTo(pod.left + nose, pod.top)
        tempPath.lineTo(pod.right - nose, pod.top)
        tempPath.lineTo(pod.right, pod.top + nose)
        tempPath.lineTo(pod.right, pod.bottom)
        tempPath.lineTo(pod.left, pod.bottom)
        tempPath.lineTo(pod.left, pod.top + nose)
        tempPath.close()

        canvas.drawPath(tempPath, gateFramePaint)
        canvas.drawPath(tempPath, borderPaint)

        // Inner cockpit hatch
        tempRect.set(pod.left + 14f, pod.top + 32f, pod.right - 14f, pod.bottom - 14f)
        if (pod.isActive) {
            val glowAlpha = (95 + (sin(elapsedTime * 5.5f) * 50f)).toInt().coerceIn(55, 165)
            gateOpenFieldPaint.alpha = glowAlpha
            canvas.drawRoundRect(tempRect, 8f, 8f, gateOpenFieldPaint)
            canvas.drawRoundRect(tempRect, 8f, 8f, borderPaint)

            // Upward chevron launch icon inside active pod
            val cx = tempRect.centerX()
            val cy = tempRect.centerY()
            val half = 12f
            canvas.drawLine(cx - half, cy + half * 0.4f, cx, cy - half * 0.6f, gateOpenChevronPaint)
            canvas.drawLine(cx, cy - half * 0.6f, cx + half, cy + half * 0.4f, gateOpenChevronPaint)

            // Clear label above active pod
            canvas.drawText("КАПСУЛА", pod.centerX, pod.top - 12f, podLabelPaint)
        } else {
            canvas.drawRoundRect(tempRect, 8f, 8f, gateDoorPaint)
            canvas.drawRoundRect(tempRect, 8f, 8f, borderPaint)
        }

        // Top beacon
        val statusPaint = if (pod.isActive) gateStatusOpenPaint else gateStatusLockedPaint
        val pulse = (180 + (sin(elapsedTime * 4.5f) * 70f)).toInt().coerceIn(110, 255)
        statusPaint.alpha = pulse
        tempRect.set(pod.left + 26f, pod.top + 10f, pod.right - 26f, pod.top + 18f)
        canvas.drawRoundRect(tempRect, 3f, 3f, statusPaint)
        statusPaint.alpha = 255
    }

    private fun drawPlatforms(canvas: Canvas, platforms: List<Platform>) {
        for (i in platforms.indices) {
            val p = platforms[i]
            if (p.isOneWay) {
                drawOneWayPlatform(canvas, p)
            } else {
                drawSolidPlatform(canvas, p)
            }
        }
    }

    private fun drawSolidPlatform(canvas: Canvas, p: Platform) {
        canvas.drawRect(p.left, p.top, p.right, p.bottom, solidFillPaint)
        canvas.drawRect(p.left, p.top, p.right, p.bottom, solidBorderPaint)

        if (p.kind == PlatformKind.FLOOR || p.kind == PlatformKind.SOLID_PLATFORM) {
            canvas.drawRect(p.left + 1f, p.top, p.right - 1f, p.top + 4f, solidTopHighlightPaint)
        }
    }

    private fun drawOneWayPlatform(canvas: Canvas, p: Platform) {
        canvas.drawRect(p.left, p.top + 4f, p.right, p.bottom, oneWayFillPaint)

        val dashWidth = 22f
        val dashGap = 8f
        var x = p.left
        while (x < p.right) {
            val segRight = min(x + dashWidth, p.right)
            canvas.drawRect(x, p.top, segRight, p.top + 4f, oneWayRailPaint)
            x += dashWidth + dashGap
        }

        canvas.drawLine(p.left, p.bottom, p.right, p.bottom, oneWayUnderLinePaint)
    }

    private fun drawHazards(canvas: Canvas, hazards: List<Hazard>, elapsedTime: Float) {
        val pulse = (185 + (sin(elapsedTime * 7f) * 65f)).toInt().coerceIn(120, 255)
        for (i in hazards.indices) {
            val h = hazards[i]
            when (h.type) {
                HazardType.LASER_SPIKES -> drawLaserSpikes(canvas, h, pulse)
                HazardType.ENERGY_PLATE -> drawEnergyPlate(canvas, h, pulse)
            }
        }
    }

    private fun drawLaserSpikes(canvas: Canvas, h: Hazard, pulseAlpha: Int) {
        val baseH = 6f
        canvas.drawRect(h.left, h.bottom - baseH, h.right, h.bottom, hazardBasePaint)

        val spikeW = 18f
        var x = h.left
        hazardPrimaryPaint.alpha = pulseAlpha
        while (x < h.right - 2f) {
            val nextX = min(x + spikeW, h.right)
            val midX = (x + nextX) * 0.5f
            tempPath.reset()
            tempPath.moveTo(x, h.bottom - baseH)
            tempPath.lineTo(midX, h.top)
            tempPath.lineTo(nextX, h.bottom - baseH)
            tempPath.close()
            canvas.drawPath(tempPath, hazardPrimaryPaint)
            canvas.drawPath(tempPath, hazardGlowPaint)
            x += spikeW
        }
        hazardPrimaryPaint.alpha = 255
    }

    private fun drawEnergyPlate(canvas: Canvas, h: Hazard, pulseAlpha: Int) {
        canvas.drawRect(h.left, h.top + 6f, h.right, h.bottom, hazardBasePaint)

        hazardPrimaryPaint.alpha = pulseAlpha
        canvas.drawRect(h.left + 4f, h.top + 2f, h.right - 4f, h.top + 8f, hazardPrimaryPaint)
        hazardPrimaryPaint.alpha = 255

        val segW = 24f
        val segGap = 10f
        var x = h.left + 6f
        while (x < h.right - 6f) {
            val segRight = min(x + segW, h.right - 6f)
            canvas.drawRect(x, h.top, segRight, h.top + 4f, hazardEnergyStripPaint)
            x += segW + segGap
        }
        canvas.drawRect(h.left, h.top + 4f, h.right, h.bottom, hazardGlowPaint)
    }

    private fun drawEnemies(canvas: Canvas, enemies: List<Enemy>, elapsedTime: Float) {
        for (i in enemies.indices) {
            val enemy = enemies[i]
            if (!enemy.isAlive) continue

            when (enemy.type) {
                EnemyType.MELEE -> drawMeleeEnemy(canvas, enemy)
                EnemyType.RANGED -> drawRangedEnemy(canvas, enemy, elapsedTime)
                EnemyType.CHASER -> drawChaserEnemy(canvas, enemy)
                EnemyType.BOSS -> drawBossEnemy(canvas, enemy, elapsedTime)
            }

            if (enemy.hitFlashTimer > 0f) {
                tempRect.set(enemy.left, enemy.top, enemy.right, enemy.bottom)
                canvas.drawRoundRect(tempRect, 6f, 6f, enemyHitFlashPaint)
            }

            if (!enemy.isBoss) {
                drawEnemyHpBar(canvas, enemy)
            }
        }
    }

    private fun drawMeleeEnemy(canvas: Canvas, enemy: Enemy) {
        val isRight = enemy.facing == FacingDirection.RIGHT
        tempRect.set(enemy.left, enemy.top, enemy.right, enemy.bottom)
        canvas.drawRoundRect(tempRect, 5f, 5f, meleeBodyPaint)
        canvas.drawRoundRect(tempRect, 5f, 5f, meleeBorderPaint)

        canvas.drawRect(
            enemy.left + 3f,
            enemy.top + enemy.height * 0.56f,
            enemy.right - 3f,
            enemy.bottom - 4f,
            meleeTrimPaint
        )

        val visorW = 16f
        val visorLeft = if (isRight) enemy.right - visorW - 4f else enemy.left + 4f
        canvas.drawRect(visorLeft, enemy.top + 12f, visorLeft + visorW, enemy.top + 20f, enemyEyePaint)

        val prongX = if (isRight) enemy.right else enemy.left - 6f
        canvas.drawRect(prongX, enemy.top + 24f, prongX + 6f, enemy.top + 32f, meleeBorderPaint)
        canvas.drawRect(prongX, enemy.top + 38f, prongX + 6f, enemy.top + 46f, meleeBorderPaint)
    }

    private fun drawRangedEnemy(canvas: Canvas, enemy: Enemy, elapsedTime: Float) {
        val isRight = enemy.facing == FacingDirection.RIGHT
        val chamfer = 10f

        tempPath.reset()
        tempPath.moveTo(enemy.left + chamfer, enemy.top)
        tempPath.lineTo(enemy.right - chamfer, enemy.top)
        tempPath.lineTo(enemy.right, enemy.top + chamfer)
        tempPath.lineTo(enemy.right, enemy.bottom - chamfer)
        tempPath.lineTo(enemy.right - chamfer, enemy.bottom)
        tempPath.lineTo(enemy.left + chamfer, enemy.bottom)
        tempPath.lineTo(enemy.left, enemy.bottom - chamfer)
        tempPath.lineTo(enemy.left, enemy.top + chamfer)
        tempPath.close()

        canvas.drawPath(tempPath, rangedBodyPaint)
        canvas.drawPath(tempPath, if (enemy.isTelegraphing) telegraphRingPaint else rangedBorderPaint)

        canvas.drawCircle(enemy.centerX, enemy.centerY, 9f, rangedCorePaint)
        canvas.drawCircle(enemy.centerX, enemy.centerY, 4.5f, enemyEyePaint)

        val barrelW = 14f
        val barrelH = 8f
        val barrelLeft = if (isRight) enemy.right - 2f else enemy.left - barrelW + 2f
        val barrelTop = enemy.centerY - barrelH * 0.5f
        canvas.drawRect(barrelLeft, barrelTop, barrelLeft + barrelW, barrelTop + barrelH, rangedBorderPaint)

        if (enemy.isTelegraphing) {
            val tipX = if (isRight) barrelLeft + barrelW else barrelLeft
            val tipY = enemy.centerY
            val chargeProgress = 1f - (enemy.telegraphTimer / enemy.telegraphDuration).coerceIn(0f, 1f)
            val pulseRadius = 7f + chargeProgress * 7f + (sin(elapsedTime * 40f) * 2f)
            canvas.drawCircle(tipX, tipY, 5.5f, telegraphFillPaint)
            canvas.drawCircle(tipX, tipY, pulseRadius, telegraphRingPaint)
        }
    }

    private fun drawChaserEnemy(canvas: Canvas, enemy: Enemy) {
        val isRight = enemy.facing == FacingDirection.RIGHT

        tempPath.reset()
        if (isRight) {
            tempPath.moveTo(enemy.left, enemy.bottom)
            tempPath.lineTo(enemy.left + 4f, enemy.top + 6f)
            tempPath.lineTo(enemy.right - 8f, enemy.top)
            tempPath.lineTo(enemy.right, enemy.centerY)
            tempPath.lineTo(enemy.right - 4f, enemy.bottom)
        } else {
            tempPath.moveTo(enemy.right, enemy.bottom)
            tempPath.lineTo(enemy.right - 4f, enemy.top + 6f)
            tempPath.lineTo(enemy.left + 8f, enemy.top)
            tempPath.lineTo(enemy.left, enemy.centerY)
            tempPath.lineTo(enemy.left + 4f, enemy.bottom)
        }
        tempPath.close()

        canvas.drawPath(tempPath, chaserBodyPaint)
        canvas.drawPath(tempPath, chaserBorderPaint)

        val eyeX = if (isRight) enemy.right - 10f else enemy.left + 10f
        canvas.drawCircle(eyeX, enemy.top + 13f, 3.5f, enemyEyePaint)
    }

    private fun drawBossEnemy(canvas: Canvas, boss: Enemy, elapsedTime: Float) {
        val isRight = boss.facing == FacingDirection.RIGHT
        val isPhase2 = boss.bossPhase >= 2

        val bodyPaint = if (isPhase2) bossP2BodyPaint else bossP1BodyPaint
        val borderPaint = if (isPhase2) bossP2BorderPaint else bossP1BorderPaint
        val corePaint = if (isPhase2) bossCoreP2Paint else bossCoreP1Paint

        // Heavy chamfered guardian hull
        val chamfer = 14f
        tempPath.reset()
        tempPath.moveTo(boss.left + chamfer, boss.top)
        tempPath.lineTo(boss.right - chamfer, boss.top)
        tempPath.lineTo(boss.right, boss.top + chamfer)
        tempPath.lineTo(boss.right, boss.bottom - 8f)
        tempPath.lineTo(boss.right - 8f, boss.bottom)
        tempPath.lineTo(boss.left + 8f, boss.bottom)
        tempPath.lineTo(boss.left, boss.bottom - 8f)
        tempPath.lineTo(boss.left, boss.top + chamfer)
        tempPath.close()

        canvas.drawPath(tempPath, bodyPaint)
        canvas.drawPath(tempPath, borderPaint)

        // Armored chest plate & shoulder blocks
        canvas.drawRect(
            boss.left + 8f,
            boss.top + 48f,
            boss.right - 8f,
            boss.bottom - 10f,
            bossArmorPlatePaint
        )

        // Pulsing reactor core (brighter & faster pulse in Phase 2)
        val coreRadius = if (isPhase2) 13f + sin(elapsedTime * 14f) * 2.5f else 11f
        canvas.drawCircle(boss.centerX, boss.top + 66f, coreRadius, corePaint)

        // Heavy directional visor
        val visorW = 34f
        val visorLeft = if (isRight) boss.right - visorW - 8f else boss.left + 8f
        tempRect.set(visorLeft, boss.top + 18f, visorLeft + visorW, boss.top + 30f)
        canvas.drawRoundRect(tempRect, 3f, 3f, enemyEyePaint)

        // Heavy arm cannon
        val barrelW = 20f
        val barrelH = 14f
        val barrelLeft = if (isRight) boss.right - 4f else boss.left - barrelW + 4f
        val barrelTop = boss.centerY - barrelH * 0.5f
        canvas.drawRect(barrelLeft, barrelTop, barrelLeft + barrelW, barrelTop + barrelH, borderPaint)

        // Clear telegraph cues for burst vs dash
        if (boss.isTelegraphing) {
            if (boss.bossAction == BossAction.TELEGRAPH_DASH) {
                val warnX = if (isRight) boss.right + 14f else boss.left - 14f
                val dir = if (isRight) 1f else -1f
                val cy = boss.centerY
                canvas.drawLine(warnX - dir * 8f, cy - 18f, warnX + dir * 10f, cy, telegraphRingPaint)
                canvas.drawLine(warnX + dir * 10f, cy, warnX - dir * 8f, cy + 18f, telegraphRingPaint)
            } else {
                val tipX = if (isRight) barrelLeft + barrelW else barrelLeft
                val tipY = boss.centerY
                val pulseR = 11f + sin(elapsedTime * 38f) * 3.5f
                canvas.drawCircle(tipX, tipY, 7f, telegraphFillPaint)
                canvas.drawCircle(tipX, tipY, pulseR, telegraphRingPaint)
            }
        }
    }

    private fun drawEnemyHpBar(canvas: Canvas, enemy: Enemy) {
        val barW = max(enemy.width, 38f)
        val barH = 5f
        val barLeft = enemy.centerX - barW * 0.5f
        val barTop = enemy.top - 11f

        canvas.drawRect(barLeft - 1f, barTop - 1f, barLeft + barW + 1f, barTop + barH + 1f, enemyHpBgPaint)
        val fillW = barW * enemy.hpRatio
        if (fillW > 0f) {
            canvas.drawRect(barLeft, barTop, barLeft + fillW, barTop + barH, enemyHpFillPaint)
        }
    }

    private fun drawPlayer(canvas: Canvas, player: Player) {
        val ghosts = player.dashGhosts
        for (i in ghosts.indices) {
            val g = ghosts[i]
            dashGhostPaint.alpha = (g.alpha * 185f).toInt().coerceIn(0, 185)
            tempRect.set(g.x, g.y, g.x + player.width, g.y + player.height)
            canvas.drawRoundRect(tempRect, 6f, 6f, dashGhostPaint)
        }
        dashGhostPaint.alpha = 255

        val blinkDim = !player.isDashing &&
            player.isHurtInvulnerable &&
            ((player.hurtInvulnTimer * 18f).toInt() % 2 == 0)

        tempRect.set(player.left, player.top, player.right, player.bottom)
        val bodyPaint = if (player.isDashing) playerDashBodyPaint else playerBodyPaint
        val prevBodyAlpha = bodyPaint.alpha
        if (blinkDim) {
            bodyPaint.alpha = 85
        }
        canvas.drawRoundRect(tempRect, 6f, 6f, bodyPaint)
        bodyPaint.alpha = prevBodyAlpha

        playerSuitTrimPaint.alpha = if (blinkDim) 85 else 255
        canvas.drawRect(
            player.left + 4f,
            player.top + player.height * 0.48f,
            player.right - 4f,
            player.top + player.height * 0.62f,
            playerSuitTrimPaint
        )
        playerSuitTrimPaint.alpha = 255

        val isRight = player.facing == FacingDirection.RIGHT
        val visorWidth = 18f
        val visorHeight = 10f
        val visorLeft = if (isRight) player.right - visorWidth - 2f else player.left + 2f
        val visorTop = player.top + 11f
        tempRect.set(visorLeft, visorTop, visorLeft + visorWidth, visorTop + visorHeight)
        playerVisorPaint.alpha = if (blinkDim) 110 else 255
        canvas.drawRoundRect(tempRect, 3f, 3f, playerVisorPaint)
        playerVisorPaint.alpha = 255

        val gunW = 12f
        val gunH = 7f
        val gunY = player.top + player.height * 0.42f - gunH * 0.5f
        val gunLeft = if (isRight) player.right - 3f else player.left - gunW + 3f
        canvas.drawRect(gunLeft, gunY, gunLeft + gunW, gunY + gunH, playerWeaponPaint)

        if (player.muzzleFlashTimer > 0f) {
            val flashSize = 10f
            val flashX = if (isRight) gunLeft + gunW else gunLeft - flashSize
            val flashY = gunY + gunH * 0.5f - flashSize * 0.5f
            canvas.drawRect(flashX, flashY, flashX + flashSize, flashY + flashSize, muzzleFlashPaint)
        }

        if (player.hitFlashTimer > 0f) {
            tempRect.set(player.left, player.top, player.right, player.bottom)
            canvas.drawRoundRect(tempRect, 6f, 6f, playerHurtFlashPaint)
        }

        if (player.isDashing) {
            tempRect.set(player.left - 1.5f, player.top - 1.5f, player.right + 1.5f, player.bottom + 1.5f)
            canvas.drawRoundRect(tempRect, 7f, 7f, playerInvulnOutlinePaint)
        }
    }

    private fun drawProjectiles(canvas: Canvas, projectiles: List<Projectile>) {
        for (i in projectiles.indices) {
            val p = projectiles[i]
            if (!p.isActive) continue

            val glowPaint = if (p.fromPlayer) playerProjGlowPaint else enemyProjGlowPaint
            val bodyPaint = if (p.fromPlayer) playerProjBodyPaint else enemyProjBodyPaint
            val corePaint = if (p.fromPlayer) playerProjCorePaint else enemyProjCorePaint

            tempRect.set(p.left - 4f, p.top - 3f, p.right + 4f, p.bottom + 3f)
            canvas.drawRoundRect(tempRect, 5f, 5f, glowPaint)

            tempRect.set(p.left, p.top, p.right, p.bottom)
            canvas.drawRoundRect(tempRect, 3f, 3f, bodyPaint)

            canvas.drawRect(p.left + 4f, p.top + 2f, p.right - 4f, p.bottom - 2f, corePaint)
        }
    }

    private fun drawHud(
        canvas: Canvas,
        state: GameState,
        viewport: WorldViewport,
        insets: SafeInsets
    ) {
        val unit = min(viewport.screenWidth * 0.088f, viewport.screenHeight * 0.165f)
        val marginLeft = max(insets.left.toFloat(), viewport.screenWidth * 0.025f) + unit * 0.22f
        val marginTop = max(insets.top.toFloat(), viewport.screenHeight * 0.028f) + unit * 0.12f

        val panelW = unit * 3.30f
        val panelH = unit * 1.12f
        val radius = unit * 0.12f

        tempRect.set(marginLeft, marginTop, marginLeft + panelW, marginTop + panelH)
        canvas.drawRoundRect(tempRect, radius, radius, hudPanelBgPaint)
        canvas.drawRoundRect(tempRect, radius, radius, hudPanelBorderPaint)

        val pad = unit * 0.12f
        val topTextSize = unit * 0.185f
        hudTitlePaint.textSize = topTextSize
        val topBaseline = marginTop + pad + topTextSize * 0.85f

        canvas.drawText(
            "ВІДСІК ${state.room.sectorNumber}/${state.room.totalSectors}",
            marginLeft + pad,
            topBaseline,
            hudTitlePaint
        )

        val enemyCount = state.enemies.size
        val countPaint = if (enemyCount == 0) hudClearedPaint else hudEnemyCountPaint
        countPaint.textSize = topTextSize
        canvas.drawText(
            "ВОРОГИ: $enemyCount",
            marginLeft + panelW - pad,
            topBaseline,
            countPaint
        )

        // HP bar
        val barTop = marginTop + panelH * 0.38f
        val barBottom = marginTop + panelH * 0.67f
        val barLeft = marginLeft + pad
        val barRight = marginLeft + panelW - pad
        val barRadius = (barBottom - barTop) * 0.25f

        tempRect.set(barLeft, barTop, barRight, barBottom)
        canvas.drawRoundRect(tempRect, barRadius, barRadius, hpBarBgPaint)

        val hpRatio = if (state.player.maxHp > 0) {
            (state.player.hp.toFloat() / state.player.maxHp.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
        val fillRight = barLeft + (barRight - barLeft) * hpRatio
        if (fillRight > barLeft) {
            tempRect.set(barLeft, barTop, fillRight, barBottom)
            canvas.drawRoundRect(tempRect, barRadius, barRadius, hpBarFillPaint)
        }

        hudValuePaint.textSize = (barBottom - barTop) * 0.66f
        val textBaseline = (barTop + barBottom) * 0.5f - (hudValuePaint.descent() + hudValuePaint.ascent()) * 0.5f
        canvas.drawText(
            "${state.player.hp} / ${state.player.maxHp}",
            (barLeft + barRight) * 0.5f,
            textBaseline,
            hudValuePaint
        )

        // Compact clone & active mutation row
        hudClonePaint.textSize = unit * 0.155f
        val cloneBaseline = marginTop + panelH - pad * 0.72f
        canvas.drawText(
            "КЛОН #${state.cloneNumber} | ${state.activeMutation.title}",
            marginLeft + pad,
            cloneBaseline,
            hudClonePaint
        )
    }

    private fun drawBossHpBar(
        canvas: Canvas,
        boss: Enemy,
        viewport: WorldViewport,
        insets: SafeInsets
    ) {
        val unit = min(viewport.screenWidth * 0.088f, viewport.screenHeight * 0.165f)
        val marginTop = max(insets.top.toFloat(), viewport.screenHeight * 0.028f) + unit * 0.12f

        val barW = min(viewport.screenWidth * 0.36f, unit * 4.4f)
        val panelH = unit * 0.76f
        val left = viewport.screenWidth * 0.5f - barW * 0.5f
        val right = left + barW
        val radius = unit * 0.10f

        tempRect.set(left, marginTop, right, marginTop + panelH)
        canvas.drawRoundRect(tempRect, radius, radius, hudPanelBgPaint)
        canvas.drawRoundRect(
            tempRect,
            radius,
            radius,
            if (boss.bossPhase >= 2) bossP2BorderPaint else hudPanelBorderPaint
        )

        val pad = unit * 0.10f
        bossTitlePaint.textSize = unit * 0.18f
        val label = if (boss.bossPhase >= 2) "ВАРТОВИЙ ШЛЮЗУ  [ФАЗА 2]" else "ВАРТОВИЙ ШЛЮЗУ"
        canvas.drawText(label, viewport.screenWidth * 0.5f, marginTop + pad + bossTitlePaint.textSize * 0.85f, bossTitlePaint)

        val fillTop = marginTop + panelH * 0.54f
        val fillBottom = marginTop + panelH - pad
        val fillLeft = left + pad
        val fillRightMax = right - pad

        tempRect.set(fillLeft, fillTop, fillRightMax, fillBottom)
        canvas.drawRoundRect(tempRect, 4f, 4f, hpBarBgPaint)

        val fillRight = fillLeft + (fillRightMax - fillLeft) * boss.hpRatio
        if (fillRight > fillLeft) {
            tempRect.set(fillLeft, fillTop, fillRight, fillBottom)
            canvas.drawRoundRect(
                tempRect,
                4f,
                4f,
                if (boss.bossPhase >= 2) bossBarFillP2Paint else bossBarFillP1Paint
            )
        }
    }

    private fun drawTouchControls(
        canvas: Canvas,
        layouts: List<ControlButtonLayout>,
        input: InputState,
        player: Player
    ) {
        for (i in layouts.indices) {
            val item = layouts[i]
            val rect = item.bounds
            val isPressed = input.isPressed(item.button)
            val corner = min(rect.width(), rect.height()) * 0.18f

            val isDashCoolingDown = item.button == ControlButton.DASH && !player.canDash
            val isDropAvailable = item.button == ControlButton.DROP && player.standingOnOneWay

            val fill = if (isPressed) buttonPressedFillPaint else buttonFillPaint
            canvas.drawRoundRect(rect, corner, corner, fill)

            if (item.button == ControlButton.DASH) {
                val barPad = rect.width() * 0.10f
                val barH = max(6f, rect.height() * 0.11f)
                val barBottom = rect.bottom - rect.height() * 0.11f
                val barTop = barBottom - barH
                val barLeft = rect.left + barPad
                val barRight = rect.right - barPad

                tempRect.set(barLeft, barTop, barRight, barBottom)
                canvas.drawRoundRect(tempRect, barH * 0.5f, barH * 0.5f, cooldownBarBgPaint)

                val progressRight = barLeft + (barRight - barLeft) * player.dashReadyRatio
                if (progressRight > barLeft) {
                    tempRect.set(barLeft, barTop, progressRight, barBottom)
                    canvas.drawRoundRect(tempRect, barH * 0.5f, barH * 0.5f, cooldownBarFillPaint)
                }
            }

            val stroke = when {
                isPressed -> buttonActiveStrokePaint
                isDropAvailable -> buttonActiveStrokePaint
                isDashCoolingDown -> buttonDimStrokePaint
                else -> buttonStrokePaint
            }
            canvas.drawRoundRect(rect, corner, corner, stroke)

            val labelPaint = if (isDashCoolingDown) buttonDimTextPaint else buttonTextPaint
            labelPaint.textSize = when (item.button) {
                ControlButton.LEFT, ControlButton.RIGHT -> rect.height() * 0.44f
                ControlButton.DROP -> rect.height() * 0.40f
                ControlButton.PAUSE -> rect.height() * 0.38f
                ControlButton.JUMP, ControlButton.ATTACK -> rect.height() * 0.21f
                ControlButton.DASH -> rect.height() * 0.23f
            }

            val labelCenterY = if (item.button == ControlButton.DASH) {
                rect.centerY() - rect.height() * 0.08f
            } else {
                rect.centerY()
            }
            val baseline = labelCenterY - (labelPaint.descent() + labelPaint.ascent()) * 0.5f
            canvas.drawText(item.label, rect.centerX(), baseline, labelPaint)
        }
    }

    private fun drawStartMenu(
        canvas: Canvas,
        state: GameState,
        viewport: WorldViewport,
        menuLayouts: List<MenuButtonLayout>,
        pressedAction: UiAction?
    ) {
        val w = viewport.screenWidth.toFloat()
        val h = viewport.screenHeight.toFloat()
        val cx = w * 0.5f
        val unit = min(w * 0.088f, h * 0.165f)

        canvas.drawRect(0f, 0f, w, h, darkScrimPaint)

        screenTitlePaint.color = Color.WHITE
        screenTitlePaint.textSize = unit * 0.62f
        canvas.drawText("CLONE ESCAPE", cx, h * 0.25f, screenTitlePaint)

        screenAccentPaint.color = Color.parseColor("#4CE0D2")
        screenAccentPaint.textSize = unit * 0.20f
        canvas.drawText("2D ACTION ROGUELIKE", cx, h * 0.32f, screenAccentPaint)

        // Clone & starting mutation summary box
        val infoW = min(w * 0.56f, unit * 6.4f)
        val infoH = h * 0.22f
        val infoTop = h * 0.38f
        tempRect.set(cx - infoW * 0.5f, infoTop, cx + infoW * 0.5f, infoTop + infoH)
        canvas.drawRoundRect(tempRect, 14f, 14f, cardFillPaint)
        canvas.drawRoundRect(tempRect, 14f, 14f, cardBorderPaint)

        cardTitlePaint.textSize = unit * 0.24f
        canvas.drawText(
            "КЛОН #${state.cloneNumber}  |  ${state.activeMutation.title}",
            cx,
            infoTop + infoH * 0.42f,
            cardTitlePaint
        )

        cardBodyPaint.textSize = unit * 0.20f
        canvas.drawText(
            state.activeMutation.description,
            cx,
            infoTop + infoH * 0.74f,
            cardBodyPaint
        )

        drawMenuButtons(canvas, menuLayouts, pressedAction, unit)
    }

    private fun drawPauseMenu(
        canvas: Canvas,
        state: GameState,
        viewport: WorldViewport,
        menuLayouts: List<MenuButtonLayout>,
        pressedAction: UiAction?
    ) {
        val w = viewport.screenWidth.toFloat()
        val h = viewport.screenHeight.toFloat()
        val cx = w * 0.5f
        val unit = min(w * 0.088f, h * 0.165f)

        canvas.drawRect(0f, 0f, w, h, pauseScrimPaint)

        screenTitlePaint.color = Color.WHITE
        screenTitlePaint.textSize = unit * 0.54f
        canvas.drawText("ПАУЗА", cx, h * 0.28f, screenTitlePaint)

        screenSubtitlePaint.textSize = unit * 0.21f
        canvas.drawText(
            "ВІДСІК ${state.room.sectorNumber}/${state.room.totalSectors}  |  КЛОН #${state.cloneNumber} (${state.activeMutation.title})",
            cx,
            h * 0.36f,
            screenSubtitlePaint
        )

        drawMenuButtons(canvas, menuLayouts, pressedAction, unit)
    }

    private fun drawModuleDraftScreen(
        canvas: Canvas,
        state: GameState,
        viewport: WorldViewport,
        menuLayouts: List<MenuButtonLayout>,
        pressedAction: UiAction?
    ) {
        val w = viewport.screenWidth.toFloat()
        val h = viewport.screenHeight.toFloat()
        val cx = w * 0.5f
        val unit = min(w * 0.088f, h * 0.165f)

        canvas.drawRect(0f, 0f, w, h, darkScrimPaint)

        screenAccentPaint.color = Color.parseColor("#38D39F")
        screenAccentPaint.textSize = unit * 0.22f
        canvas.drawText("ВІДСІК ${state.room.sectorNumber} ЗАЧИЩЕНО", cx, h * 0.14f, screenAccentPaint)

        screenTitlePaint.color = Color.WHITE
        screenTitlePaint.textSize = unit * 0.38f
        canvas.drawText("ОБЕРІТЬ МОДУЛЬ ПІДСИЛЕННЯ", cx, h * 0.24f, screenTitlePaint)

        val options = state.draftOptions
        for (i in menuLayouts.indices) {
            val zone = menuLayouts[i]
            val module = options.getOrNull(i) ?: continue
            val rect = zone.bounds
            val isPressed = pressedAction == zone.action
            val corner = 16f

            canvas.drawRoundRect(
                rect,
                corner,
                corner,
                if (isPressed) cardPressedFillPaint else cardFillPaint
            )
            canvas.drawRoundRect(
                rect,
                corner,
                corner,
                if (isPressed) cardHighlightBorderPaint else cardBorderPaint
            )

            // Header badge
            screenAccentPaint.color = Color.parseColor("#4CE0D2")
            screenAccentPaint.textSize = unit * 0.17f
            canvas.drawText("МОДУЛЬ ${i + 1}", rect.centerX(), rect.top + rect.height() * 0.16f, screenAccentPaint)

            // Module title (wrapped if needed)
            cardTitlePaint.textSize = unit * 0.24f
            drawWrappedCenteredText(
                canvas = canvas,
                text = module.title,
                paint = cardTitlePaint,
                centerX = rect.centerX(),
                startY = rect.top + rect.height() * 0.33f,
                maxWidth = rect.width() * 0.84f,
                lineHeight = unit * 0.29f
            )

            // Horizontal divider
            val divY = rect.top + rect.height() * 0.50f
            canvas.drawLine(rect.left + rect.width() * 0.12f, divY, rect.right - rect.width() * 0.12f, divY, cardDividerPaint)

            // Effect description (wrapped cleanly)
            cardBodyPaint.textSize = unit * 0.20f
            drawWrappedCenteredText(
                canvas = canvas,
                text = module.description,
                paint = cardBodyPaint,
                centerX = rect.centerX(),
                startY = rect.top + rect.height() * 0.64f,
                maxWidth = rect.width() * 0.84f,
                lineHeight = unit * 0.26f
            )

            // Bottom action hint
            screenAccentPaint.color = if (isPressed) Color.WHITE else Color.parseColor("#7CE8DE")
            screenAccentPaint.textSize = unit * 0.17f
            canvas.drawText("ОБРАТИ", rect.centerX(), rect.bottom - rect.height() * 0.09f, screenAccentPaint)
        }
    }

    private fun drawCloneRebirthScreen(
        canvas: Canvas,
        state: GameState,
        viewport: WorldViewport,
        menuLayouts: List<MenuButtonLayout>,
        pressedAction: UiAction?
    ) {
        val w = viewport.screenWidth.toFloat()
        val h = viewport.screenHeight.toFloat()
        val cx = w * 0.5f
        val unit = min(w * 0.088f, h * 0.165f)

        canvas.drawRect(0f, 0f, w, h, deathScrimPaint)

        screenTitlePaint.color = Color.parseColor("#FF5A67")
        screenTitlePaint.textSize = unit * 0.48f
        canvas.drawText("КЛОН #${state.cloneNumber} ЗАГИНУВ", cx, h * 0.22f, screenTitlePaint)

        screenSubtitlePaint.textSize = unit * 0.21f
        canvas.drawText(
            "Дрони-прибиральники скинули стан відсіків. Капсула друкує нову копію.",
            cx,
            h * 0.31f,
            screenSubtitlePaint
        )

        // Next clone mutation preview card
        val boxW = min(w * 0.60f, unit * 6.8f)
        val boxH = h * 0.26f
        val boxTop = h * 0.38f
        tempRect.set(cx - boxW * 0.5f, boxTop, cx + boxW * 0.5f, boxTop + boxH)
        canvas.drawRoundRect(tempRect, 14f, 14f, cardFillPaint)
        canvas.drawRoundRect(tempRect, 14f, 14f, cardHighlightBorderPaint)

        screenAccentPaint.color = Color.parseColor("#4CE0D2")
        screenAccentPaint.textSize = unit * 0.20f
        canvas.drawText("НАСТУПНИЙ: КЛОН #${state.cloneNumber + 1}", cx, boxTop + boxH * 0.28f, screenAccentPaint)

        cardTitlePaint.textSize = unit * 0.26f
        canvas.drawText(state.nextMutationPreview.title, cx, boxTop + boxH * 0.57f, cardTitlePaint)

        cardBodyPaint.textSize = unit * 0.20f
        canvas.drawText(state.nextMutationPreview.description, cx, boxTop + boxH * 0.82f, cardBodyPaint)

        drawMenuButtons(canvas, menuLayouts, pressedAction, unit)
    }

    private fun drawVictoryScreen(
        canvas: Canvas,
        state: GameState,
        viewport: WorldViewport,
        menuLayouts: List<MenuButtonLayout>,
        pressedAction: UiAction?
    ) {
        val w = viewport.screenWidth.toFloat()
        val h = viewport.screenHeight.toFloat()
        val cx = w * 0.5f
        val unit = min(w * 0.088f, h * 0.165f)

        canvas.drawRect(0f, 0f, w, h, victoryScrimPaint)

        screenTitlePaint.color = Color.parseColor("#38D39F")
        screenTitlePaint.textSize = unit * 0.52f
        canvas.drawText("ВТЕЧА УСПІШНА", cx, h * 0.20f, screenTitlePaint)

        screenSubtitlePaint.textSize = unit * 0.21f
        canvas.drawText("Рятувальна капсула запущена. Корабель позаду.", cx, h * 0.28f, screenSubtitlePaint)

        // Run summary box
        val boxW = min(w * 0.66f, unit * 7.4f)
        val boxH = h * 0.35f
        val boxTop = h * 0.34f
        tempRect.set(cx - boxW * 0.5f, boxTop, cx + boxW * 0.5f, boxTop + boxH)
        canvas.drawRoundRect(tempRect, 14f, 14f, cardFillPaint)
        canvas.drawRoundRect(tempRect, 14f, 14f, gateBorderOpenPaint)

        cardTitlePaint.textSize = unit * 0.23f
        canvas.drawText(
            "КЛОН #${state.cloneNumber}  |  МУТАЦІЯ: ${state.activeMutation.title}",
            cx,
            boxTop + boxH * 0.25f,
            cardTitlePaint
        )

        val divY = boxTop + boxH * 0.39f
        canvas.drawLine(tempRect.left + 24f, divY, tempRect.right - 24f, divY, cardDividerPaint)

        screenAccentPaint.color = Color.parseColor("#7CE8DE")
        screenAccentPaint.textSize = unit * 0.18f
        canvas.drawText("ЗІБРАНІ МОДУЛІ:", cx, boxTop + boxH * 0.56f, screenAccentPaint)

        val modulesSummary = if (state.activeModules.isEmpty()) {
            "Без модулів"
        } else {
            state.activeModules.joinToString(", ") { it.title }
        }
        cardBodyPaint.textSize = unit * 0.20f
        drawWrappedCenteredText(
            canvas = canvas,
            text = modulesSummary,
            paint = cardBodyPaint,
            centerX = cx,
            startY = boxTop + boxH * 0.74f,
            maxWidth = boxW * 0.88f,
            lineHeight = unit * 0.26f
        )

        drawMenuButtons(canvas, menuLayouts, pressedAction, unit)
    }

    private fun drawMenuButtons(
        canvas: Canvas,
        layouts: List<MenuButtonLayout>,
        pressedAction: UiAction?,
        unit: Float
    ) {
        for (i in layouts.indices) {
            val btn = layouts[i]
            val rect = btn.bounds
            val isPressed = pressedAction == btn.action
            val corner = rect.height() * 0.20f

            canvas.drawRoundRect(
                rect,
                corner,
                corner,
                if (isPressed) menuPrimaryBtnPressedPaint else menuPrimaryBtnFillPaint
            )
            canvas.drawRoundRect(
                rect,
                corner,
                corner,
                if (isPressed) buttonActiveStrokePaint else menuPrimaryBtnBorderPaint
            )

            menuBtnTextPaint.textSize = min(rect.height() * 0.36f, unit * 0.24f)
            val baseline = rect.centerY() - (menuBtnTextPaint.descent() + menuBtnTextPaint.ascent()) * 0.5f
            canvas.drawText(btn.label, rect.centerX(), baseline, menuBtnTextPaint)
        }
    }

    private fun drawWrappedCenteredText(
        canvas: Canvas,
        text: String,
        paint: Paint,
        centerX: Float,
        startY: Float,
        maxWidth: Float,
        lineHeight: Float
    ) {
        wrappedLines.clear()
        val words = text.split(" ")
        var currentLine = ""

        for (i in words.indices) {
            val word = words[i]
            val candidate = if (currentLine.isEmpty()) word else "$currentLine $word"
            if (paint.measureText(candidate) <= maxWidth || currentLine.isEmpty()) {
                currentLine = candidate
            } else {
                wrappedLines.add(currentLine)
                currentLine = word
            }
        }
        if (currentLine.isNotEmpty()) {
            wrappedLines.add(currentLine)
        }

        var y = startY
        for (i in wrappedLines.indices) {
            canvas.drawText(wrappedLines[i], centerX, y, paint)
            y += lineHeight
        }
    }
}
