package dev.ipadcontroller

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.ipadcontroller.hid.Arrow
import dev.ipadcontroller.hid.HidManager
import dev.ipadcontroller.hid.HidStatus
import dev.ipadcontroller.hid.KeyboardController
import dev.ipadcontroller.hid.MouseController
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Exposes the connection state and forwards UI events to the controllers (SDD §4.1). */
class ControllerViewModel(app: Application) : AndroidViewModel(app) {

    private val hid = HidManager(app)
    private val keyboard = KeyboardController(hid::sendKeyboardReport)
    private val mouse = MouseController(hid::sendMouseReport)

    val connectionState: StateFlow<HidStatus> = hid.status

    // Not persisted yet: DataStore arrives in M4 (RF-10).
    private val _sensitivity = MutableStateFlow(mouse.sensitivity)
    val sensitivity: StateFlow<Float> = _sensitivity.asStateFlow()

    /** Sends accumulated movement every 8 ms while a finger is on the touchpad. */
    private var tickJob: Job? = null

    val isBluetoothAvailable: Boolean get() = hid.isBluetoothAvailable
    val isBluetoothEnabled: Boolean get() = hid.isBluetoothEnabled

    fun startHid() = hid.start()
    fun markNoPermission() = hid.markNoPermission()

    fun onArrowPressed(arrow: Arrow) = keyboard.press(arrow)
    fun onArrowReleased(arrow: Arrow) = keyboard.release(arrow)

    fun onTouchpadDown(x: Float, y: Float) {
        mouse.onPointerDown(x, y)
        tickJob?.cancel()
        tickJob = viewModelScope.launch {
            while (isActive) {
                delay(MouseController.TICK_MS)
                mouse.flush()
            }
        }
    }

    fun onTouchpadMove(x: Float, y: Float) = mouse.onPointerMove(x, y)

    fun onTouchpadUp(x: Float, y: Float) {
        stopTicking()
        mouse.onPointerUp(x, y)
    }

    fun onTouchpadCancel() {
        stopTicking()
        mouse.onPointerCancel()
    }

    fun onSensitivityChange(value: Float) {
        mouse.sensitivity = value
        _sensitivity.value = mouse.sensitivity
    }

    /** RF-11 */
    fun releaseAll() {
        stopTicking()
        keyboard.releaseAll()
        mouse.releaseAll()
    }

    private fun stopTicking() {
        tickJob?.cancel()
        tickJob = null
    }

    override fun onCleared() {
        releaseAll()
        hid.stop()
    }
}
