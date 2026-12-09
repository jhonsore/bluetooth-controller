package dev.ipadcontroller.hid

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class MouseControllerTest {

    private val sent = mutableListOf<ByteArray>()
    private var now = 0L
    private lateinit var mouse: MouseController

    private val clickDown = byteArrayOf(1, 0, 0, 0)
    private val buttonsUp = byteArrayOf(0, 0, 0, 0)

    @Before
    fun setUp() {
        sent.clear()
        now = 0L
        mouse = MouseController(send = { sent += it; true }, clock = { now })
        mouse.sensitivity = 1f
    }

    // ---- Movement ----

    @Test
    fun `small move is sent as a single relative report`() {
        mouse.onPointerDown(0f, 0f)
        mouse.onPointerMove(10f, -4f)

        assertEquals(1, mouse.flush())
        assertArrayEquals(byteArrayOf(0, 10, -4, 0), sent.single())
    }

    @Test
    fun `sensitivity multiplies the delta`() {
        mouse.sensitivity = 1.5f
        mouse.onPointerDown(0f, 0f)
        mouse.onPointerMove(10f, 0f)
        mouse.flush()

        assertArrayEquals(byteArrayOf(0, 15, 0, 0), sent.single())
    }

    @Test
    fun `nothing is sent when there is no movement`() {
        mouse.onPointerDown(5f, 5f)

        assertEquals(0, mouse.flush())
        assertTrue(sent.isEmpty())
    }

    @Test
    fun `deltas above 127 are split into chunks`() {
        mouse.onPointerDown(0f, 0f)
        mouse.onPointerMove(300f, -200f)

        assertEquals(3, mouse.flush())
        assertArrayEquals(byteArrayOf(0, 127, -127, 0), sent[0])
        assertArrayEquals(byteArrayOf(0, 127, -73, 0), sent[1])
        assertArrayEquals(byteArrayOf(0, 46, 0, 0), sent[2])
        sent.forEach { report ->
            assertTrue(report[1] in -127..127 && report[2] in -127..127)
        }
    }

    @Test
    fun `fractional remainder carries over to the next tick`() {
        mouse.sensitivity = 1.5f
        mouse.onPointerDown(0f, 0f)

        mouse.onPointerMove(1f, 0f)  // acc 1.5 -> send 1, keep 0.5
        mouse.flush()
        mouse.onPointerMove(2f, 0f)  // acc 0.5 + 1.5 = 2.0 -> send 2
        mouse.flush()

        assertEquals(listOf(1, 2), sent.map { it[1].toInt() })
    }

    @Test
    fun `negative fractions truncate toward zero and carry over`() {
        mouse.sensitivity = 1.5f
        mouse.onPointerDown(10f, 0f)

        mouse.onPointerMove(9f, 0f)  // -1.5 -> send -1, keep -0.5
        mouse.flush()
        mouse.onPointerMove(8f, 0f)  // -0.5 - 1.5 = -2.0 -> send -2
        mouse.flush()

        assertEquals(listOf(-1, -2), sent.map { it[1].toInt() })
    }

    @Test
    fun `sensitivity is clamped to the 0_5 to 4_0 range`() {
        mouse.sensitivity = 10f
        assertEquals(4f, mouse.sensitivity)
        mouse.sensitivity = 0f
        assertEquals(0.5f, mouse.sensitivity)
    }

    // ---- Tap detection ----

    @Test
    fun `quick tap without movement clicks`() {
        mouse.onPointerDown(50f, 50f)
        now = 100
        mouse.onPointerUp(50f, 50f)

        assertEquals(2, sent.size)
        assertArrayEquals(clickDown, sent[0])
        assertArrayEquals(buttonsUp, sent[1])
    }

    @Test
    fun `small jitter within the slop still counts as a tap`() {
        mouse.onPointerDown(50f, 50f)
        mouse.onPointerMove(53f, 54f) // 5 px away
        now = 120
        mouse.onPointerUp(53f, 54f)

        assertArrayEquals(clickDown, sent[sent.size - 2])
        assertArrayEquals(buttonsUp, sent.last())
    }

    @Test
    fun `long press does not click`() {
        mouse.onPointerDown(50f, 50f)
        now = 250
        mouse.onPointerUp(50f, 50f)

        assertTrue(sent.none { it[0].toInt() == 1 })
    }

    @Test
    fun `drag does not click even when fast`() {
        mouse.onPointerDown(0f, 0f)
        mouse.onPointerMove(40f, 0f)
        mouse.onPointerMove(0f, 0f) // back to start, but it already moved
        now = 100
        mouse.onPointerUp(0f, 0f)

        assertTrue(sent.none { it[0].toInt() == 1 })
    }

    @Test
    fun `cancel drops pending movement and does not click`() {
        mouse.onPointerDown(0f, 0f)
        mouse.onPointerMove(20f, 0f)
        mouse.onPointerCancel()

        assertEquals(0, mouse.flush())
        assertTrue(sent.isEmpty())
    }
}
