package dev.ipadcontroller.hid

/** Keys the controller can send, with their HID usages (SDD §5.3). */
enum class Key(val usage: Byte) {
    RIGHT(0x4F),
    LEFT(0x50),
    DOWN(0x51),
    UP(0x52),

    /** Sent by the Play/Pause button: web players listen for keydown "Space". */
    SPACE(0x2C),
}

/**
 * Translates key presses into keyboard reports (SDD §5.3, §6).
 *
 * One key at a time: pressing a new key replaces the previous one, and releasing a key
 * that was already replaced sends nothing. Key repeat is done by the iPad.
 */
class KeyboardController(private val send: (ByteArray) -> Boolean) {

    var pressed: Key? = null
        private set

    fun press(key: Key) {
        pressed = key
        send(HidDescriptor.keyboardReport(key.usage))
    }

    fun release(key: Key) {
        if (pressed == key) releaseAll()
    }

    /** RF-11: sends an empty report so no key stays held on the iPad. */
    fun releaseAll() {
        pressed = null
        send(HidDescriptor.keyboardReport())
    }
}
