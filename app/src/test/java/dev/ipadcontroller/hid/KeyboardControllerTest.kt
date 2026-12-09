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
    fun `each key produces the usage from SDD 5_3`() {
        val expected = mapOf(
            Key.RIGHT to 0x4F,
            Key.LEFT to 0x50,
            Key.DOWN to 0x51,
            Key.UP to 0x52,
            Key.SPACE to 0x2C,
        )
        assertEquals(Key.entries.toSet(), expected.keys)
        for ((key, usage) in expected) {
            sent.clear()
            keyboard.press(key)
            assertArrayEquals(byteArrayOf(0, 0, usage.toByte(), 0, 0, 0, 0, 0), sent.single())
        }
    }

    @Test
    fun `press then release sends key down and key up`() {
        keyboard.press(Key.UP)
        keyboard.release(Key.UP)

        assertEquals(2, sent.size)
        assertArrayEquals(byteArrayOf(0, 0, 0x52, 0, 0, 0, 0, 0), sent[0])
        assertArrayEquals(empty, sent[1])
        assertNull(keyboard.pressed)
    }

    @Test
    fun `play button sends space down and up`() {
        keyboard.press(Key.SPACE)
        keyboard.release(Key.SPACE)

        assertArrayEquals(byteArrayOf(0, 0, 0x2C, 0, 0, 0, 0, 0), sent[0])
        assertArrayEquals(empty, sent[1])
    }

    @Test
    fun `a new key replaces the previous one`() {
        keyboard.press(Key.LEFT)
        keyboard.press(Key.SPACE)

        assertArrayEquals(byteArrayOf(0, 0, 0x2C, 0, 0, 0, 0, 0), sent.last())
        assertEquals(Key.SPACE, keyboard.pressed)
    }

    @Test
    fun `releasing a replaced key sends nothing`() {
        keyboard.press(Key.LEFT)
        keyboard.press(Key.RIGHT)
        sent.clear()

        keyboard.release(Key.LEFT)
        assertEquals(0, sent.size)

        keyboard.release(Key.RIGHT)
        assertArrayEquals(empty, sent.single())
    }

    @Test
    fun `releaseAll sends an empty report`() {
        keyboard.press(Key.DOWN)
        keyboard.releaseAll()

        assertArrayEquals(empty, sent.last())
        assertNull(keyboard.pressed)
    }
}
