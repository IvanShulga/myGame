package com.example.mygame.engine

import android.graphics.Canvas
import android.view.SurfaceHolder

/**
 * Dedicated game loop thread with delta-time calculation capped at [MAX_DT] seconds
 * so physics remain stable even during frame drops or lifecycle pauses.
 */
class GameLoop(
    private val surfaceHolder: SurfaceHolder,
    private val onUpdate: (dt: Float) -> Unit,
    private val onRender: (canvas: Canvas) -> Unit
) {
    @Volatile
    private var running = false
    private var thread: Thread? = null

    fun start() {
        if (running) return
        running = true
        thread = Thread(::loop, "CloneEscape-GameLoop").apply {
            start()
        }
    }

    fun stop() {
        running = false
        val activeThread = thread
        thread = null
        if (activeThread != null && activeThread != Thread.currentThread()) {
            var joined = false
            while (!joined) {
                try {
                    activeThread.join()
                    joined = true
                } catch (_: InterruptedException) {
                    // Retry until loop thread exits cleanly
                }
            }
        }
    }

    private fun loop() {
        var lastTimeNs = System.nanoTime()

        while (running) {
            val nowNs = System.nanoTime()
            val rawDt = (nowNs - lastTimeNs) / NANOS_PER_SECOND
            lastTimeNs = nowNs
            val dt = rawDt.coerceIn(0f, MAX_DT)

            if (!surfaceHolder.surface.isValid) {
                try {
                    Thread.sleep(IDLE_SLEEP_MS)
                } catch (_: InterruptedException) {
                    // Ignore wakeup
                }
                continue
            }

            onUpdate(dt)

            var canvas: Canvas? = null
            try {
                canvas = surfaceHolder.lockCanvas()
                if (canvas != null) {
                    onRender(canvas)
                }
            } finally {
                if (canvas != null) {
                    try {
                        surfaceHolder.unlockCanvasAndPost(canvas)
                    } catch (_: IllegalStateException) {
                        // Surface may have been destroyed mid-frame
                    }
                }
            }
        }
    }

    companion object {
        const val MAX_DT = 0.05f
        private const val NANOS_PER_SECOND = 1_000_000_000f
        private const val IDLE_SLEEP_MS = 16L
    }
}
