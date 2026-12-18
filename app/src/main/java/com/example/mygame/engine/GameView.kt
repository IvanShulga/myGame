package com.example.mygame.engine

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.mygame.model.WorldViewport
import com.example.mygame.render.GameRenderer
import com.example.mygame.render.SafeInsets

/**
 * Main SurfaceView hosting the game loop, multi-touch input, world simulation, and renderer.
 */
class GameView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : SurfaceView(context, attrs, defStyleAttr), SurfaceHolder.Callback {

    private val viewportLock = Any()
    private val viewport = WorldViewport()
    private val touchControls = TouchControls()
    private val gameWorld = GameWorld(initialPhase = GamePhase.START_MENU)
    private val gameRenderer = GameRenderer()

    @Volatile
    private var safeInsets = SafeInsets()

    @Volatile
    private var isSurfaceReady = false

    @Volatile
    private var isActivityResumed = false

    private var lastInput: InputState = InputState()

    private val gameLoop = GameLoop(
        surfaceHolder = holder,
        onUpdate = ::onUpdate,
        onRender = ::onRender
    )

    init {
        isFocusable = true
        isFocusableInTouchMode = true
        keepScreenOn = true
        holder.addCallback(this)
        touchControls.setPhase(gameWorld.state.phase)

        ViewCompat.setOnApplyWindowInsetsListener(this) { _, windowInsets ->
            val cutout = windowInsets.getInsets(WindowInsetsCompat.Type.displayCutout())
            safeInsets = SafeInsets(
                left = cutout.left,
                top = cutout.top,
                right = cutout.right,
                bottom = cutout.bottom
            )
            updateDimensions(width, height)
            windowInsets
        }
    }

    fun resume() {
        isActivityResumed = true
        startLoopIfReady()
    }

    fun pause() {
        isActivityResumed = false
        touchControls.clearAll()
        gameLoop.stop()
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        isSurfaceReady = true
        updateDimensions(width, height)
        startLoopIfReady()
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        updateDimensions(width, height)
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        isSurfaceReady = false
        touchControls.clearAll()
        gameLoop.stop()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        updateDimensions(w, h)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val handled = touchControls.handleTouchEvent(event)
        if (event.actionMasked == MotionEvent.ACTION_UP) {
            performClick()
        }
        return handled
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private fun updateDimensions(w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        val insets = safeInsets
        synchronized(viewportLock) {
            viewport.update(w, h)
        }
        touchControls.updateLayout(
            screenWidth = w,
            screenHeight = h,
            insetLeft = insets.left,
            insetTop = insets.top,
            insetRight = insets.right,
            insetBottom = insets.bottom
        )
    }

    private fun startLoopIfReady() {
        if (isSurfaceReady && isActivityResumed) {
            gameLoop.start()
        }
    }

    private fun onUpdate(dt: Float) {
        val input = touchControls.pollInputSnapshot()
        lastInput = input
        gameWorld.update(dt, input)
        touchControls.setPhase(gameWorld.state.phase)
    }

    private fun onRender(canvas: Canvas) {
        val phase = gameWorld.state.phase
        val buttonLayouts = touchControls.getButtonLayouts()
        val menuLayouts = touchControls.getMenuLayouts(phase)
        val insets = safeInsets
        synchronized(viewportLock) {
            gameRenderer.draw(
                canvas = canvas,
                state = gameWorld.state,
                viewport = viewport,
                buttonLayouts = buttonLayouts,
                menuLayouts = menuLayouts,
                input = lastInput,
                insets = insets
            )
        }
    }
}
