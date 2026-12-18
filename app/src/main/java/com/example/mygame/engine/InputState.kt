package com.example.mygame.engine

enum class ControlButton {
    LEFT,
    RIGHT,
    DROP,
    JUMP,
    DASH,
    ATTACK,
    PAUSE
}

enum class UiAction {
    START_RUN,
    RESUME_GAME,
    RESTART_RUN,
    SELECT_MODULE_0,
    SELECT_MODULE_1,
    SELECT_MODULE_2,
    SPAWN_NEW_CLONE,
    NEW_RUN_AFTER_VICTORY
}

/**
 * Immutable per-frame snapshot of gameplay controls and menu UI actions polled by the game loop.
 */
data class InputState(
    val moveLeft: Boolean = false,
    val moveRight: Boolean = false,
    val dropHeld: Boolean = false,
    val dropJustPressed: Boolean = false,
    val jumpHeld: Boolean = false,
    val jumpJustPressed: Boolean = false,
    val dashHeld: Boolean = false,
    val dashJustPressed: Boolean = false,
    val attackHeld: Boolean = false,
    val attackJustPressed: Boolean = false,
    val pauseHeld: Boolean = false,
    val pauseJustPressed: Boolean = false,
    val uiAction: UiAction? = null,
    val pressedUiAction: UiAction? = null
) {
    val moveAxis: Float
        get() = (if (moveRight) 1f else 0f) - (if (moveLeft) 1f else 0f)

    fun isPressed(button: ControlButton): Boolean = when (button) {
        ControlButton.LEFT -> moveLeft
        ControlButton.RIGHT -> moveRight
        ControlButton.DROP -> dropHeld
        ControlButton.JUMP -> jumpHeld
        ControlButton.DASH -> dashHeld
        ControlButton.ATTACK -> attackHeld
        ControlButton.PAUSE -> pauseHeld
    }
}
