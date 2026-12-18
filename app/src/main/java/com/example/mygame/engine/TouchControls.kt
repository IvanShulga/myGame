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

/**
 * Thread-safe multi-touch controller tracking each finger by pointerId.
 * Supports simultaneous movement (left hand) and actions (right hand) without
 * sticking or resetting other active pointers when a finger is lifted.
 */
class TouchControls {
    private val lock = Any()

    private val activePointers = mutableMapOf<Int, ControlButton>()
    private var buttonLayouts: List<ControlButtonLayout> = emptyList()
    private var hitSlopPx: Float = 16f
    private var staySlopPx: Float = 28f

    // Edge-triggered queues ensure quick taps between frames are never missed
    private var dropQueued = false
    private var jumpQueued = false
    private var dashQueued = false
    private var attackQueued = false
    private var pauseQueued = false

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

        // Bottom-left directional controls: < , > , and compact v (drop through one-way platforms)
        val moveW = unit * 1.06f
        val moveH = unit * 0.94f
        val moveGap = unit * 0.14f

        val leftRect = RectF(
            edgeLeft,
            bottomY - moveH,
            edgeLeft + moveW,
            bottomY
        )

        val rightRect = RectF(
            leftRect.right + moveGap,
            bottomY - moveH,
            leftRect.right + moveGap + moveW,
            bottomY
        )

        val dropSize = unit * 0.72f
        val dropGap = unit * 0.34f
        val dropRect = RectF(
            rightRect.right + dropGap,
            bottomY - dropSize,
            rightRect.right + dropGap + dropSize,
            bottomY
        )

        // Bottom-right action controls: ATTACK, JUMP, and DASH above JUMP
        val actionW = unit * 1.24f
        val actionH = unit * 0.94f
        val actionGap = unit * 0.20f

        val jumpRect = RectF(
            screenWidth - edgeRight - actionW,
            bottomY - actionH,
            screenWidth - edgeRight,
            bottomY
        )

        val attackRect = RectF(
            jumpRect.left - actionGap - actionW,
            bottomY - actionH,
            jumpRect.left - actionGap,
            bottomY
        )

        val dashH = unit * 0.84f
        val dashRect = RectF(
            jumpRect.left,
            jumpRect.top - actionGap - dashH,
            jumpRect.right,
            jumpRect.top - actionGap
        )

        // Top-right pause button
        val pauseSize = unit * 0.66f
        val pauseRect = RectF(
            screenWidth - edgeRight - pauseSize,
            edgeTop,
            screenWidth - edgeRight,
            edgeTop + pauseSize
        )

        val layouts = listOf(
            ControlButtonLayout(ControlButton.LEFT, leftRect, "<"),
            ControlButtonLayout(ControlButton.RIGHT, rightRect, ">"),
            ControlButtonLayout(ControlButton.DROP, dropRect, "v"),
            ControlButtonLayout(ControlButton.ATTACK, attackRect, "АТАКА"),
            ControlButtonLayout(ControlButton.JUMP, jumpRect, "СТРИБОК"),
            ControlButtonLayout(ControlButton.DASH, dashRect, "РИВОК"),
            ControlButtonLayout(ControlButton.PAUSE, pauseRect, "||")
        )

        synchronized(lock) {
            buttonLayouts = layouts
            hitSlopPx = unit * 0.10f
            staySlopPx = unit * 0.22f
        }
    }

    fun getButtonLayouts(): List<ControlButtonLayout> = synchronized(lock) { buttonLayouts }

    fun handleTouchEvent(event: MotionEvent): Boolean {
        synchronized(lock) {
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
                            // Allow smooth thumb sliding between LEFT and RIGHT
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

                            // Release pointer only if dragged well outside its active button
                            if (!isInsideButton(current, x, y, staySlopPx)) {
                                activePointers.remove(pointerId)
                            }
                        } else {
                            // Allow sliding a thumb onto LEFT/RIGHT if touch started nearby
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
        return true
    }

    fun pollInputSnapshot(): InputState = synchronized(lock) {
        var left = false
        var right = false
        var drop = false
        var jump = false
        var dash = false
        var attack = false
        var pause = false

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
            pauseJustPressed = pauseQueued
        )

        dropQueued = false
        jumpQueued = false
        dashQueued = false
        attackQueued = false
        pauseQueued = false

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
