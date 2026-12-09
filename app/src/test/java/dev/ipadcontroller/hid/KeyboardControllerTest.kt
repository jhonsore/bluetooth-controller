package dev.ipadcontroller.hid

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class KeyboardControllerTest {

    private val sent = mutableListOf<ByteArray>()
    private lateinit var keyboard: KeyboardController

    private val empty = byteArrayOf(0, 0, 0, 0, 0, 0, 0, 0)

    @Before
    fun setUp() {
        sent.clear()
        keyboard = KeyboardController { sent += it; true }
    }

    @Test
    fun `each arrow produces the usage from SDD 5_3`() {
        val expected = mapOf(
            Arrow.RIGHT to 0x4F,
            Arrow.LEFT to 0x50,
            Arrow.DOWN to 0x51,
            Arrow.UP to 0x52,
        )
        for ((arrow, usage) in expected) {
            sent.clear()
            keyboard.press(arrow)
            assertArrayEquals(byteArrayOf(0, 0, usage.toByte(), 0, 0, 0, 0, 0), sent.single())
        }
    }

    @Test
    fun `press then release sends key down and key up`() {
        keyboard.press(Arrow.UP)
        keyboard.release(Arrow.UP)

        assertEquals(2, sent.size)
        assertArrayEquals(byteArrayOf(0, 0, 0x52, 0, 0, 0, 0, 0), sent[0])
        assertArrayEquals(empty, sent[1])
        assertNull(keyboard.pressed)
    }

    @Test
    fun `a new arrow replaces the previous one`() {
        keyboard.press(Arrow.LEFT)
        keyboard.press(Arrow.RIGHT)

        assertArrayEquals(byteArrayOf(0, 0, 0x4F, 0, 0, 0, 0, 0), sent.last())
        assertEquals(Arrow.RIGHT, keyboard.pressed)
    }

    @Test
    fun `releasing a replaced arrow sends nothing`() {
        keyboard.press(Arrow.LEFT)
        keyboard.press(Arrow.RIGHT)
        sent.clear()

        keyboard.release(Arrow.LEFT)
        assertEquals(0, sent.size)

        keyboard.release(Arrow.RIGHT)
        assertArrayEquals(empty, sent.single())
    }

    @Test
    fun `releaseAll sends an empty report`() {
        keyboard.press(Arrow.DOWN)
        keyboard.releaseAll()

        assertArrayEquals(empty, sent.last())
        assertNull(keyboard.pressed)
    }
}
