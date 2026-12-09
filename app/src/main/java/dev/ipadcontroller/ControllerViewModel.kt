package dev.ipadcontroller

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import dev.ipadcontroller.hid.HidManager
import dev.ipadcontroller.hid.HidStatus
import dev.ipadcontroller.hid.Key
import dev.ipadcontroller.hid.KeyboardController
import kotlinx.coroutines.flow.StateFlow

/** Exposes the connection state and forwards UI events to the keyboard (SDD §4.1). */
class ControllerViewModel(app: Application) : AndroidViewModel(app) {

    private val hid = HidManager(app)
    private val keyboard = KeyboardController(hid::sendKeyboardReport)

    val connectionState: StateFlow<HidStatus> = hid.status

    val isBluetoothAvailable: Boolean get() = hid.isBluetoothAvailable
    val isBluetoothEnabled: Boolean get() = hid.isBluetoothEnabled

    fun startHid() = hid.start()
    fun markNoPermission() = hid.markNoPermission()

    fun onKeyPressed(key: Key) = keyboard.press(key)
    fun onKeyReleased(key: Key) = keyboard.release(key)

    /** RF-11 */
    fun releaseAll() = keyboard.releaseAll()

    override fun onCleared() {
        releaseAll()
        hid.stop()
    }
}
