package com.example.mygame.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.example.mygame.engine.ControlButton
import com.example.mygame.engine.ControlButtonLayout
import com.example.mygame.engine.GameState
import com.example.mygame.engine.InputState
import com.example.mygame.model.CloneCapsule
import com.example.mygame.model.ExitGate
import com.example.mygame.model.FacingDirection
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
 * Draws the world in virtual coordinates (1280x720) transformed via [WorldViewport],
 * followed by screen-space HUD and multi-touch controls.
 * Structured into isolated draw methods so geometric primitives can be swapped
 * for 2D sprites in later iterations without changing gameplay code.
 */
class GameRenderer {

    // Reusable drawing rects to avoid per-frame allocations
    private val tempRect = RectF()
    private val clipRect = RectF()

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

    // Decorative room objects paints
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
    private val gateBorderPaint = Paint().apply {
        color = Color.parseColor("#546782")
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }
    private val gateStatusLockedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E84855")
        style = Paint.Style.FILL
    }
    private val gateStatusOpenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#38D39F")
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
    private val projectileGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(100, 56, 246, 255)
        style = Paint.Style.FILL
    }
    private val projectileBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#38F6FF")
        style = Paint.Style.FILL
    }
    private val projectileCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    // HUD & touch control paints
    private val hudPanelBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(140, 9, 15, 28)
        style = Paint.Style.FILL
    }
    private val hudPanelBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(165, 118, 160, 204)
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    private val hpBarBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(180, 28, 36, 52)
        style = Paint.Style.FILL
    }
    private val hpBarFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E54858")
        style = Paint.Style.FILL
    }
    private val hudTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#DCEBFF")
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.LEFT
    }
    private val hudValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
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

    // Pause overlay paints
    private val pauseScrimPaint = Paint().apply {
        color = Color.argb(155, 5, 9, 18)
        style = Paint.Style.FILL
    }
    private val pauseTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val pauseHintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#9BB7D6")
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        textAlign = Paint.Align.CENTER
    }

    fun draw(
        canvas: Canvas,
        state: GameState,
        viewport: WorldViewport,
        buttonLayouts: List<ControlButtonLayout>,
        input: InputState,
        insets: SafeInsets
    ) {
        // 1. Clear full screen (letterbox bars outside 16:9 viewport)
        canvas.drawRect(
            0f,
            0f,
            viewport.screenWidth.toFloat(),
            viewport.screenHeight.toFloat(),
            outerLetterboxPaint
        )

        // 2. Render virtual 1280x720 game world with preserved aspect ratio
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
        drawExitGate(canvas, state.room.exitGate, state.elapsedTime)
        drawPlatforms(canvas, state.room.platforms)
        drawProjectiles(canvas, state.projectiles)
        drawPlayer(canvas, state.player)

        canvas.restore()

        // 3. Render pause scrim before HUD so pause button stays sharp on top
        if (state.isPaused) {
            drawPauseOverlay(canvas, viewport)
        }

        // 4. Render screen-space HUD and translucent touch controls
        drawHud(canvas, state, viewport, insets)
        drawTouchControls(canvas, buttonLayouts, input, state.player)
    }

    private fun drawRoomBackground(canvas: Canvas, room: Room) {
        canvas.drawRect(0f, 0f, room.width, room.height, roomBgPaint)

        // Subtle vertical structural ribs to give alien ship interior depth
        var pillarX = 160f
        while (pillarX < room.width - 100f) {
            canvas.drawRect(pillarX, 48f, pillarX + 36f, 640f, bgPillarPaint)
            pillarX += 240f
        }

        // Clean technical grid lines for spatial readability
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

        // Subtle horizontal sci-fi bulkhead accent strip
        canvas.drawLine(48f, 220f, room.width - 48f, 220f, bgAccentLinePaint)
        canvas.drawLine(48f, 470f, room.width - 48f, 470f, bgAccentLinePaint)
    }

    private fun drawCloneCapsule(canvas: Canvas, capsule: CloneCapsule, elapsedTime: Float) {
        // Outer industrial housing
        tempRect.set(capsule.left, capsule.top, capsule.right, capsule.bottom)
        canvas.drawRoundRect(tempRect, 8f, 8f, capsuleFramePaint)
        canvas.drawRoundRect(tempRect, 8f, 8f, solidBorderPaint)

        // Inner glowing stasis glass (damaged/open)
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

        // Diagonal crack accent indicating malfunctioning lock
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
        // Armored bulkhead housing
        tempRect.set(gate.left, gate.top, gate.right, gate.bottom)
        canvas.drawRect(tempRect, gateFramePaint)
        canvas.drawRect(tempRect, gateBorderPaint)

        // Recessed airlock door panel
        val inset = 10f
        tempRect.set(
            gate.left + inset,
            gate.top + 22f,
            gate.right - inset,
            gate.bottom
        )
        canvas.drawRect(tempRect, gateDoorPaint)
        canvas.drawRect(tempRect, gateBorderPaint)

        // Center blast-door seam when locked
        if (!gate.isOpen) {
            val midX = gate.centerX
            canvas.drawLine(midX, gate.top + 22f, midX, gate.bottom, gateBorderPaint)
        }

        // Top lock indicator beacon (red while locked, green when open in later iterations)
        val statusPaint = if (gate.isOpen) gateStatusOpenPaint else gateStatusLockedPaint
        val beaconPulse = (180 + (sin(elapsedTime * 4f) * 70f)).toInt().coerceIn(110, 255)
        statusPaint.alpha = beaconPulse
        tempRect.set(gate.left + 20f, gate.top + 7f, gate.right - 20f, gate.top + 15f)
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

        // Crisp bright top edge on walkable solid surfaces for immediate readability
        if (p.kind == PlatformKind.FLOOR || p.kind == PlatformKind.SOLID_PLATFORM) {
            canvas.drawRect(p.left + 1f, p.top, p.right - 1f, p.top + 4f, solidTopHighlightPaint)
        }
    }

    private fun drawOneWayPlatform(canvas: Canvas, p: Platform) {
        // Slim cyan-tinted metallic catwalk clearly distinct from thick solid decks
        canvas.drawRect(p.left, p.top + 4f, p.right, p.bottom, oneWayFillPaint)

        // Segmented glowing top rail indicating jump-through / drop-through platform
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

    private fun drawPlayer(canvas: Canvas, player: Player) {
        // 1. Dash afterimage trail
        val ghosts = player.dashGhosts
        for (i in ghosts.indices) {
            val g = ghosts[i]
            dashGhostPaint.alpha = (g.alpha * 185f).toInt().coerceIn(0, 185)
            tempRect.set(g.x, g.y, g.x + player.width, g.y + player.height)
            canvas.drawRoundRect(tempRect, 6f, 6f, dashGhostPaint)
        }
        dashGhostPaint.alpha = 255

        // 2. Main silhouette (semi-transparent + bright white outline while invulnerable/dashing)
        tempRect.set(player.left, player.top, player.right, player.bottom)
        val bodyPaint = if (player.isInvulnerable) playerDashBodyPaint else playerBodyPaint
        canvas.drawRoundRect(tempRect, 6f, 6f, bodyPaint)

        // Subtle torso trim band for clean silhouette proportions
        canvas.drawRect(
            player.left + 4f,
            player.top + player.height * 0.48f,
            player.right - 4f,
            player.top + player.height * 0.62f,
            playerSuitTrimPaint
        )

        // 3. Directional visor & weapon emitter so facing direction is unmistakable
        val isRight = player.facing == FacingDirection.RIGHT
        val visorWidth = 18f
        val visorHeight = 10f
        val visorLeft = if (isRight) player.right - visorWidth - 2f else player.left + 2f
        val visorTop = player.top + 11f
        tempRect.set(visorLeft, visorTop, visorLeft + visorWidth, visorTop + visorHeight)
        canvas.drawRoundRect(tempRect, 3f, 3f, playerVisorPaint)

        // Compact energy emitter barrel pointing in facing direction
        val gunW = 12f
        val gunH = 7f
        val gunY = player.top + player.height * 0.42f - gunH * 0.5f
        val gunLeft = if (isRight) player.right - 3f else player.left - gunW + 3f
        canvas.drawRect(gunLeft, gunY, gunLeft + gunW, gunY + gunH, playerWeaponPaint)

        // Brief muzzle flash upon firing
        if (player.muzzleFlashTimer > 0f) {
            val flashSize = 10f
            val flashX = if (isRight) gunLeft + gunW else gunLeft - flashSize
            val flashY = gunY + gunH * 0.5f - flashSize * 0.5f
            canvas.drawRect(flashX, flashY, flashX + flashSize, flashY + flashSize, muzzleFlashPaint)
        }

        // Bright white outline during dash invulnerability window
        if (player.isInvulnerable) {
            tempRect.set(player.left - 1.5f, player.top - 1.5f, player.right + 1.5f, player.bottom + 1.5f)
            canvas.drawRoundRect(tempRect, 7f, 7f, playerInvulnOutlinePaint)
        }
    }

    private fun drawProjectiles(canvas: Canvas, projectiles: List<Projectile>) {
        for (i in projectiles.indices) {
            val p = projectiles[i]
            if (!p.isActive) continue

            // Outer energy glow
            tempRect.set(p.left - 4f, p.top - 3f, p.right + 4f, p.bottom + 3f)
            canvas.drawRoundRect(tempRect, 5f, 5f, projectileGlowPaint)

            // Main bolt rectangle
            tempRect.set(p.left, p.top, p.right, p.bottom)
            canvas.drawRoundRect(tempRect, 3f, 3f, projectileBodyPaint)

            // White-hot inner core
            canvas.drawRect(p.left + 4f, p.top + 2f, p.right - 4f, p.bottom - 2f, projectileCorePaint)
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

        val panelW = unit * 2.55f
        val panelH = unit * 0.86f
        val radius = unit * 0.12f

        // Minimalist translucent top-left status box
        tempRect.set(marginLeft, marginTop, marginLeft + panelW, marginTop + panelH)
        canvas.drawRoundRect(tempRect, radius, radius, hudPanelBgPaint)
        canvas.drawRoundRect(tempRect, radius, radius, hudPanelBorderPaint)

        // Sector label: "ВІДСІК 1"
        val pad = unit * 0.13f
        hudTitlePaint.textSize = unit * 0.20f
        canvas.drawText(
            "ВІДСІК ${state.room.sectorNumber}",
            marginLeft + pad,
            marginTop + pad + hudTitlePaint.textSize * 0.85f,
            hudTitlePaint
        )

        // HP bar + "100 / 100"
        val barTop = marginTop + panelH * 0.50f
        val barBottom = marginTop + panelH - pad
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

        hudValuePaint.textSize = (barBottom - barTop) * 0.68f
        val textBaseline = (barTop + barBottom) * 0.5f - (hudValuePaint.descent() + hudValuePaint.ascent()) * 0.5f
        canvas.drawText(
            "${state.player.hp} / ${state.player.maxHp}",
            (barLeft + barRight) * 0.5f,
            textBaseline,
            hudValuePaint
        )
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

            // Fill
            val fill = if (isPressed) buttonPressedFillPaint else buttonFillPaint
            canvas.drawRoundRect(rect, corner, corner, fill)

            // Dash cooldown gauge strip along the lower portion of the DASH button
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

            // Border
            val stroke = when {
                isPressed -> buttonActiveStrokePaint
                isDropAvailable -> buttonActiveStrokePaint
                isDashCoolingDown -> buttonDimStrokePaint
                else -> buttonStrokePaint
            }
            canvas.drawRoundRect(rect, corner, corner, stroke)

            // Label (clean geometric text only, no emojis)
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

    private fun drawPauseOverlay(canvas: Canvas, viewport: WorldViewport) {
        val w = viewport.screenWidth.toFloat()
        val h = viewport.screenHeight.toFloat()
        canvas.drawRect(0f, 0f, w, h, pauseScrimPaint)

        val unit = min(w * 0.088f, h * 0.165f)
        pauseTitlePaint.textSize = unit * 0.52f
        pauseHintPaint.textSize = unit * 0.21f

        canvas.drawText("ПАУЗА", w * 0.5f, h * 0.48f, pauseTitlePaint)
        canvas.drawText("Натисніть || щоб продовжити", w * 0.5f, h * 0.48f + unit * 0.42f, pauseHintPaint)
    }
}
