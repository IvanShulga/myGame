package com.example.mygame.engine

import android.graphics.RectF
import android.view.MotionEvent
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

data class ControlButtonLayout(
    val button: ControlButton,
    val bounds: RectF,
    val label: String
)

data class MenuButtonLayout(
    val action: UiAction,
    val bounds: RectF,
    val label: String
)

/**
 * Thread-safe multi-touch controller tracking each finger by pointerId.
 * - During [GamePhase.PLAYING]: handles multi-touch movement and action buttons.
 * - During non-playing phases: hides gameplay controls and handles UI buttons/cards
 *   strictly on ACTION_UP after a matching ACTION_DOWN to prevent accidental double-triggers
 *   or stuck buttons when returning to gameplay.
 */
class TouchControls {
    private val lock = Any()

    private var currentPhase: GamePhase = GamePhase.START_MENU

    private val activePointers = mutableMapOf<Int, ControlButton>()
    private var buttonLayouts: List<ControlButtonLayout> = emptyList()
    private var menuLayoutsByPhase: Map<GamePhase, List<MenuButtonLayout>> = emptyMap()
    private var hitSlopPx: Float = 16f
    private var staySlopPx: Float = 28f

    // Gameplay edge-triggered queues
    private var dropQueued = false
    private var jumpQueued = false
    private var dashQueued = false
    private var attackQueued = false
    private var pauseQueued = false

    // Menu ACTION_UP tracking
    private var activeMenuPointerId: Int = MotionEvent.INVALID_POINTER_ID
    private var pressedMenuAction: UiAction? = null
    private var queuedUiAction: UiAction? = null

    fun setPhase(phase: GamePhase) {
        synchronized(lock) {
            if (currentPhase != phase) {
                currentPhase = phase
                // Always clear held touches on phase transition so no input carries over or sticks
                activePointers.clear()
                dropQueued = false
                jumpQueued = false
                dashQueued = false
                attackQueued = false
                pauseQueued = false
                activeMenuPointerId = MotionEvent.INVALID_POINTER_ID
                pressedMenuAction = null
            }
        }
    }

    fun updateLayout(
        screenWidth: Int,
        screenHeight: Int,
        insetLeft: Int = 0,
        insetTop: Int = 0,
        insetRight: Int = 0,
        insetBottom: Int = 0
    ) {
        if (screenWidth <= 0 || screenHeight <= 0) return

        val unit = min(screenWidth * 0.088f, screenHeight * 0.165f)
        val edgeLeft = max(insetLeft.toFloat(), screenWidth * 0.025f) + unit * 0.22f
        val edgeRight = max(insetRight.toFloat(), screenWidth * 0.025f) + unit * 0.22f
        val edgeBottom = max(insetBottom.toFloat(), screenHeight * 0.038f) + unit * 0.20f
        val edgeTop = max(insetTop.toFloat(), screenHeight * 0.028f) + unit * 0.12f

        val bottomY = screenHeight - edgeBottom

        // Bottom-left directional controls
        val moveW = unit * 1.06f
        val moveH = unit * 0.94f
        val moveGap = unit * 0.14f

        val leftRect = RectF(edgeLeft, bottomY - moveH, edgeLeft + moveW, bottomY)
        val rightRect = RectF(leftRect.right + moveGap, bottomY - moveH, leftRect.right + moveGap + moveW, bottomY)

        val dropSize = unit * 0.72f
        val dropGap = unit * 0.34f
        val dropRect = RectF(rightRect.right + dropGap, bottomY - dropSize, rightRect.right + dropGap + dropSize, bottomY)

        // Bottom-right action controls
        val actionW = unit * 1.24f
        val actionH = unit * 0.94f
        val actionGap = unit * 0.20f

        val jumpRect = RectF(screenWidth - edgeRight - actionW, bottomY - actionH, screenWidth - edgeRight, bottomY)
        val attackRect = RectF(jumpRect.left - actionGap - actionW, bottomY - actionH, jumpRect.left - actionGap, bottomY)

        val dashH = unit * 0.84f
        val dashRect = RectF(jumpRect.left, jumpRect.top - actionGap - dashH, jumpRect.right, jumpRect.top - actionGap)

        // Top-right pause button
        val pauseSize = unit * 0.66f
        val pauseRect = RectF(screenWidth - edgeRight - pauseSize, edgeTop, screenWidth - edgeRight, edgeTop + pauseSize)

        val gameplayLayouts = listOf(
            ControlButtonLayout(ControlButton.LEFT, leftRect, "<"),
            ControlButtonLayout(ControlButton.RIGHT, rightRect, ">"),
            ControlButtonLayout(ControlButton.DROP, dropRect, "v"),
            ControlButtonLayout(ControlButton.ATTACK, attackRect, "АТАКА"),
            ControlButtonLayout(ControlButton.JUMP, jumpRect, "СТРИБОК"),
            ControlButtonLayout(ControlButton.DASH, dashRect, "РИВОК"),
            ControlButtonLayout(ControlButton.PAUSE, pauseRect, "||")
        )

        // Non-playing menu layouts (shared identically with GameRenderer)
        val sw = screenWidth.toFloat()
        val sh = screenHeight.toFloat()
        val centerX = sw * 0.5f

        val primaryBtnW = min(sw * 0.34f, sh * 0.72f)
        val primaryBtnH = sh * 0.13f

        val startBtnRect = RectF(
            centerX - primaryBtnW * 0.5f,
            sh * 0.66f,
            centerX + primaryBtnW * 0.5f,
            sh * 0.66f + primaryBtnH
        )

        val pauseBtnW = min(sw * 0.32f, sh * 0.66f)
        val pauseBtnH = sh * 0.125f
        val pauseGap = sh * 0.045f
        val resumeRect = RectF(
            centerX - pauseBtnW * 0.5f,
            sh * 0.44f,
            centerX + pauseBtnW * 0.5f,
            sh * 0.44f + pauseBtnH
        )
        val restartRect = RectF(
            centerX - pauseBtnW * 0.5f,
            resumeRect.bottom + pauseGap,
            centerX + pauseBtnW * 0.5f,
            resumeRect.bottom + pauseGap + pauseBtnH
        )

        val usableW = sw - edgeLeft - edgeRight
        val cardGap = usableW * 0.028f
        val cardW = min((usableW - cardGap * 2f) / 3f, sh * 0.56f)
        val cardH = sh * 0.46f
        val rowW = cardW * 3f + cardGap * 2f
        val rowStartX = (sw - rowW) * 0.5f
        val cardTop = sh * 0.33f

        val card0 = RectF(rowStartX, cardTop, rowStartX + cardW, cardTop + cardH)
        val card1 = RectF(card0.right + cardGap, cardTop, card0.right + cardGap + cardW, cardTop + cardH)
        val card2 = RectF(card1.right + cardGap, cardTop, card1.right + cardGap + cardW, cardTop + cardH)

        val rebirthBtnRect = RectF(
            centerX - primaryBtnW * 0.5f,
            sh * 0.72f,
            centerX + primaryBtnW * 0.5f,
            sh * 0.72f + primaryBtnH
        )

        val victoryBtnRect = RectF(
            centerX - primaryBtnW * 0.5f,
            sh * 0.77f,
            centerX + primaryBtnW * 0.5f,
            sh * 0.77f + primaryBtnH
        )

        val menuLayouts = mapOf(
            GamePhase.START_MENU to listOf(
                MenuButtonLayout(UiAction.START_RUN, startBtnRect, "ПОЧАТИ ЗАБІГ")
            ),
            GamePhase.PAUSED to listOf(
                MenuButtonLayout(UiAction.RESUME_GAME, resumeRect, "ПРОДОВЖИТИ"),
                MenuButtonLayout(UiAction.RESTART_RUN, restartRect, "ПОЧАТИ ЗАНОВО")
            ),
            GamePhase.MODULE_DRAFT to listOf(
                MenuButtonLayout(UiAction.SELECT_MODULE_0, card0, ""),
                MenuButtonLayout(UiAction.SELECT_MODULE_1, card1, ""),
                MenuButtonLayout(UiAction.SELECT_MODULE_2, card2, "")
            ),
            GamePhase.CLONE_REBIRTH to listOf(
                MenuButtonLayout(UiAction.SPAWN_NEW_CLONE, rebirthBtnRect, "НОВИЙ КЛОН")
            ),
            GamePhase.VICTORY to listOf(
                MenuButtonLayout(UiAction.NEW_RUN_AFTER_VICTORY, victoryBtnRect, "НОВИЙ ЗАБІГ")
            )
        )

        synchronized(lock) {
            buttonLayouts = gameplayLayouts
            menuLayoutsByPhase = menuLayouts
            hitSlopPx = unit * 0.10f
            staySlopPx = unit * 0.22f
        }
    }

    fun getButtonLayouts(): List<ControlButtonLayout> = synchronized(lock) { buttonLayouts }

    fun getMenuLayouts(phase: GamePhase): List<MenuButtonLayout> = synchronized(lock) {
        menuLayoutsByPhase[phase].orEmpty()
    }

    fun handleTouchEvent(event: MotionEvent): Boolean {
        synchronized(lock) {
            if (currentPhase != GamePhase.PLAYING) {
                handleMenuTouchLocked(event)
            } else {
                handleGameplayTouchLocked(event)
            }
        }
        return true
    }

    private fun handleMenuTouchLocked(event: MotionEvent) {
        val layouts = menuLayoutsByPhase[currentPhase].orEmpty()
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val idx = event.actionIndex
                val pointerId = event.getPointerId(idx)
                val x = event.getX(idx)
                val y = event.getY(idx)
                val hit = layouts.firstOrNull { it.bounds.contains(x, y) }
                if (hit != null) {
                    activeMenuPointerId = pointerId
                    pressedMenuAction = hit.action
                } else {
                    activeMenuPointerId = MotionEvent.INVALID_POINTER_ID
                    pressedMenuAction = null
                }
            }

            MotionEvent.ACTION_MOVE -> {
                if (activeMenuPointerId == MotionEvent.INVALID_POINTER_ID) return
                val idx = event.findPointerIndex(activeMenuPointerId)
                if (idx < 0) {
                    activeMenuPointerId = MotionEvent.INVALID_POINTER_ID
                    pressedMenuAction = null
                    return
                }
                val x = event.getX(idx)
                val y = event.getY(idx)
                val current = pressedMenuAction
                if (current != null) {
                    val zone = layouts.firstOrNull { it.action == current }
                    if (zone == null || !zone.bounds.contains(x, y)) {
                        pressedMenuAction = null
                    }
                }
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_POINTER_UP -> {
                val idx = event.actionIndex
                val pointerId = event.getPointerId(idx)
                if (pointerId == activeMenuPointerId) {
                    val x = event.getX(idx)
                    val y = event.getY(idx)
                    val action = pressedMenuAction
                    if (action != null) {
                        val zone = layouts.firstOrNull { it.action == action }
                        if (zone != null && zone.bounds.contains(x, y)) {
                            queuedUiAction = action
                        }
                    }
                    activeMenuPointerId = MotionEvent.INVALID_POINTER_ID
                    pressedMenuAction = null
                }
            }

            MotionEvent.ACTION_CANCEL -> {
                activeMenuPointerId = MotionEvent.INVALID_POINTER_ID
                pressedMenuAction = null
            }
        }
    }

    private fun handleGameplayTouchLocked(event: MotionEvent) {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN,
            MotionEvent.ACTION_POINTER_DOWN -> {
                val idx = event.actionIndex
                val pointerId = event.getPointerId(idx)
                val x = event.getX(idx)
                val y = event.getY(idx)
                val hit = findButtonAt(x, y, hitSlopPx)
                if (hit != null) {
                    activePointers[pointerId] = hit
                    queuePress(hit)
                }
            }

            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until event.pointerCount) {
                    val pointerId = event.getPointerId(i)
                    val x = event.getX(i)
                    val y = event.getY(i)
                    val current = activePointers[pointerId]

                    if (current != null) {
                        if (current == ControlButton.LEFT || current == ControlButton.RIGHT) {
                            val opposite = if (current == ControlButton.LEFT) {
                                ControlButton.RIGHT
                            } else {
                                ControlButton.LEFT
                            }
                            if (isInsideButton(opposite, x, y, hitSlopPx)) {
                                activePointers[pointerId] = opposite
                                continue
                            }
                        }

                        if (!isInsideButton(current, x, y, staySlopPx)) {
                            activePointers.remove(pointerId)
                        }
                    } else {
                        val hit = findButtonAt(x, y, 0f)
                        if (hit == ControlButton.LEFT || hit == ControlButton.RIGHT) {
                            activePointers[pointerId] = hit
                        }
                    }
                }
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_POINTER_UP -> {
                val idx = event.actionIndex
                val pointerId = event.getPointerId(idx)
                activePointers.remove(pointerId)
            }

            MotionEvent.ACTION_CANCEL -> {
                activePointers.clear()
            }
        }
    }

    fun pollInputSnapshot(): InputState = synchronized(lock) {
        var left = false
        var right = false
        var drop = false
        var jump = false
        var dash = false
        var attack = false
        var pause = false

        if (currentPhase == GamePhase.PLAYING) {
            for (btn in activePointers.values) {
                when (btn) {
                    ControlButton.LEFT -> left = true
                    ControlButton.RIGHT -> right = true
                    ControlButton.DROP -> drop = true
                    ControlButton.JUMP -> jump = true
                    ControlButton.DASH -> dash = true
                    ControlButton.ATTACK -> attack = true
                    ControlButton.PAUSE -> pause = true
                }
            }
        }

        val state = InputState(
            moveLeft = left,
            moveRight = right,
            dropHeld = drop,
            dropJustPressed = dropQueued,
            jumpHeld = jump,
            jumpJustPressed = jumpQueued,
            dashHeld = dash,
            dashJustPressed = dashQueued,
            attackHeld = attack,
            attackJustPressed = attackQueued,
            pauseHeld = pause,
            pauseJustPressed = pauseQueued,
            uiAction = queuedUiAction,
            pressedUiAction = pressedMenuAction
        )

        dropQueued = false
        jumpQueued = false
        dashQueued = false
        attackQueued = false
        pauseQueued = false
        queuedUiAction = null

        state
    }

    fun clearAll() {
        synchronized(lock) {
            activePointers.clear()
            dropQueued = false
            jumpQueued = false
            dashQueued = false
            attackQueued = false
            pauseQueued = false
            activeMenuPointerId = MotionEvent.INVALID_POINTER_ID
            pressedMenuAction = null
            queuedUiAction = null
        }
    }

    private fun queuePress(button: ControlButton) {
        when (button) {
            ControlButton.DROP -> dropQueued = true
            ControlButton.JUMP -> jumpQueued = true
            ControlButton.DASH -> dashQueued = true
            ControlButton.ATTACK -> attackQueued = true
            ControlButton.PAUSE -> pauseQueued = true
            ControlButton.LEFT, ControlButton.RIGHT -> Unit
        }
    }

    private fun isInsideButton(button: ControlButton, x: Float, y: Float, slop: Float): Boolean {
        val layout = buttonLayouts.firstOrNull { it.button == button } ?: return false
        val r = layout.bounds
        return x >= r.left - slop && x <= r.right + slop &&
            y >= r.top - slop && y <= r.bottom + slop
    }

    private fun findButtonAt(x: Float, y: Float, slop: Float): ControlButton? {
        var bestButton: ControlButton? = null
        var bestDist = Float.MAX_VALUE

        for (layout in buttonLayouts) {
            val r = layout.bounds
            if (x >= r.left - slop && x <= r.right + slop &&
                y >= r.top - slop && y <= r.bottom + slop
            ) {
                val dist = hypot((x - r.centerX()).toDouble(), (y - r.centerY()).toDouble()).toFloat()
                if (dist < bestDist) {
                    bestDist = dist
                    bestButton = layout.button
                }
            }
        }
        return bestButton
    }
}
