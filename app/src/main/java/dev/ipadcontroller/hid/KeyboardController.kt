package dev.ipadcontroller.hid

/** Arrow keys and their HID usages (SDD §5.3). */
enum class Arrow(val usage: Byte) {
    RIGHT(0x4F),
    LEFT(0x50),
    DOWN(0x51),
    UP(0x52),
}

/**
 * Translates arrow presses into keyboard reports (SDD §5.3, §6.1).
 *
 * One arrow at a time: pressing a new arrow replaces the previous one, and releasing an
 * arrow that was already replaced sends nothing. Key repeat is done by the iPad.
 */
class KeyboardController(private val send: (ByteArray) -> Boolean) {

    var pressed: Arrow? = null
        private set

    fun press(arrow: Arrow) {
        pressed = arrow
        send(HidDescriptor.keyboardReport(arrow.usage))
    }

    fun release(arrow: Arrow) {
        if (pressed == arrow) releaseAll()
    }

    /** RF-11: sends an empty report so no key stays held on the iPad. */
    fun releaseAll() {
        pressed = null
        send(HidDescriptor.keyboardReport())
    }
}
