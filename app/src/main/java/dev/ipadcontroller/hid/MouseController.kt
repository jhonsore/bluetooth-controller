package dev.ipadcontroller.hid

import kotlin.math.hypot

/**
 * Turns touchpad gestures into relative mouse reports (SDD §6.2).
 *
 * - Pointer moves accumulate `delta × sensitivity`; nothing is sent until [flush].
 * - [flush] (called every [TICK_MS] while a finger is down) sends the integer part of the
 *   accumulator in chunks of at most ±127 per axis and keeps the fractional remainder.
 * - A tap (moved ≤ [tapSlopPx] from the start and lifted within [TAP_TIMEOUT_MS]) sends a
 *   left click.
 *
 * Coordinates are in pixels. Not thread-safe: call everything from the main thread.
 */
class MouseController(
    private val send: (ByteArray) -> Boolean,
    private val clock: () -> Long = { System.nanoTime() / 1_000_000 },
    private val tapSlopPx: Float = TAP_SLOP_PX,
) {

    var sensitivity: Float = DEFAULT_SENSITIVITY
        set(value) {
            field = value.coerceIn(MIN_SENSITIVITY, MAX_SENSITIVITY)
        }

    private var tracking = false
    private var startX = 0f
    private var startY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var downAt = 0L
    private var moved = false

    private var accX = 0f
    private var accY = 0f

    fun onPointerDown(x: Float, y: Float) {
        tracking = true
        startX = x; startY = y
        lastX = x; lastY = y
        downAt = clock()
        moved = false
    }

    fun onPointerMove(x: Float, y: Float) {
        if (!tracking) return
        accX += (x - lastX) * sensitivity
        accY += (y - lastY) * sensitivity
        if (!moved && hypot(x - startX, y - startY) > tapSlopPx) moved = true
        lastX = x; lastY = y
    }

    /** Ends the gesture: sends pending movement, then a click if it was a tap. */
    fun onPointerUp(x: Float, y: Float) {
        if (!tracking) return
        onPointerMove(x, y)
        flush()
        val isTap = !moved && clock() - downAt < TAP_TIMEOUT_MS
        tracking = false
        if (isTap) click()
    }

    /** Gesture interrupted (e.g. the screen went away): drop pending movement, no click. */
    fun onPointerCancel() {
        tracking = false
        accX = 0f
        accY = 0f
    }

    /**
     * Sends the integer part of the accumulator, split into ±127 chunks.
     * @return number of reports sent.
     */
    fun flush(): Int {
        var dx = accX.toInt() // truncates toward zero
        var dy = accY.toInt()
        accX -= dx
        accY -= dy
        var reports = 0
        while (dx != 0 || dy != 0) {
            val cx = dx.coerceIn(-MAX_DELTA, MAX_DELTA)
            val cy = dy.coerceIn(-MAX_DELTA, MAX_DELTA)
            send(HidDescriptor.mouseReport(dx = cx, dy = cy))
            dx -= cx
            dy -= cy
            reports++
        }
        return reports
    }

    /** RF-08: left button press + release. */
    fun click() {
        send(HidDescriptor.mouseReport(buttons = BUTTON_LEFT))
        send(HidDescriptor.mouseReport())
    }

    /** RF-11: release every button and drop pending movement. */
    fun releaseAll() {
        onPointerCancel()
        send(HidDescriptor.mouseReport())
    }

    companion object {
        const val TICK_MS = 8L              // RNF-02: ~125 Hz
        const val TAP_TIMEOUT_MS = 200L
        const val TAP_SLOP_PX = 10f
        const val MAX_DELTA = 127
        const val BUTTON_LEFT = 0x01
        const val DEFAULT_SENSITIVITY = 1.5f
        const val MIN_SENSITIVITY = 0.5f
        const val MAX_SENSITIVITY = 4.0f
    }
}
