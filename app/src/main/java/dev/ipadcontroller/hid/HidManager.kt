package dev.ipadcontroller.hid

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Connection states from SDD §7.3 (DISCONNECTED is the transition back to READY). */
enum class ConnectionState { UNSUPPORTED, NO_PERMISSION, REGISTERING, READY, CONNECTING, CONNECTED }

data class HidStatus(
    val state: ConnectionState = ConnectionState.REGISTERING,
    val hostName: String? = null,
    val detail: String? = null,
)

/**
 * Obtains the HID_DEVICE proxy, registers the combined keyboard+mouse app
 * and sends keyboard reports. Becomes the foreground HidService in M4.
 *
 * Every call that needs BLUETOOTH_CONNECT is made only after MainActivity has the grant.
 */
@SuppressLint("MissingPermission")
class HidManager(context: Context) {

    private val appContext = context.applicationContext
    private val adapter: BluetoothAdapter? =
        appContext.getSystemService(BluetoothManager::class.java)?.adapter
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _status = MutableStateFlow(HidStatus())
    val status: StateFlow<HidStatus> = _status.asStateFlow()

    private var hidDevice: BluetoothHidDevice? = null
    private var host: BluetoothDevice? = null
    private var proxyRequested = false
    private var registered = false

    private val proxyTimeout = Runnable {
        if (hidDevice == null) {
            setState(ConnectionState.UNSUPPORTED, detail = "O perfil HID Device não respondeu.")
        }
    }

    val isBluetoothAvailable: Boolean get() = adapter != null
    val isBluetoothEnabled: Boolean get() = adapter?.isEnabled == true

    fun markNoPermission() = setState(ConnectionState.NO_PERMISSION)

    /** Safe to call repeatedly; does nothing once the proxy has been requested. */
    fun start() {
        val adapter = adapter ?: run {
            setState(ConnectionState.UNSUPPORTED, detail = "Este aparelho não tem Bluetooth.")
            return
        }
        if (proxyRequested) return
        if (!adapter.isEnabled) {
            setState(ConnectionState.REGISTERING, detail = "Ligue o Bluetooth para continuar.")
            return
        }
        setState(ConnectionState.REGISTERING)
        proxyRequested = adapter.getProfileProxy(appContext, profileListener, BluetoothProfile.HID_DEVICE)
        if (!proxyRequested) {
            setState(ConnectionState.UNSUPPORTED, detail = "O perfil HID Device não está disponível.")
            return
        }
        // Some vendors accept the request but never bind the HID Device service.
        mainHandler.postDelayed(proxyTimeout, PROXY_TIMEOUT_MS)
    }

    fun stop() {
        mainHandler.removeCallbacks(proxyTimeout)
        sendKeyboardReport(HidDescriptor.keyboardReport()) // RF-11
        hidDevice?.let {
            if (registered) it.unregisterApp()
            adapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, it)
        }
        hidDevice = null
        host = null
        registered = false
        proxyRequested = false
    }

    /** Sends an 8-byte keyboard report (Report ID 1) to the connected host, if any. */
    fun sendKeyboardReport(report: ByteArray): Boolean =
        send(HidDescriptor.REPORT_ID_KEYBOARD, report)

    /** Sends a 4-byte mouse report (Report ID 2) to the connected host, if any. */
    fun sendMouseReport(report: ByteArray): Boolean =
        send(HidDescriptor.REPORT_ID_MOUSE, report)

    private fun send(reportId: Int, report: ByteArray): Boolean {
        val hid = hidDevice ?: return false
        val device = host ?: return false
        val ok = hid.sendReport(device, reportId, report)
        val hex = report.joinToString(",") { "%02X".format(it) }
        when {
            !ok -> Log.w(TAG, "sendReport(id=$reportId $hex) failed")
            reportId == HidDescriptor.REPORT_ID_KEYBOARD -> Log.d(TAG, "sendReport(kbd $hex)")
            else -> Log.v(TAG, "sendReport(mouse $hex)") // ~125 Hz: verbose only
        }
        return ok
    }

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (profile != BluetoothProfile.HID_DEVICE) return
            mainHandler.removeCallbacks(proxyTimeout)
            val hid = proxy as BluetoothHidDevice
            hidDevice = hid
            val sdp = BluetoothHidDeviceAppSdpSettings(
                "iPad Controller",
                "Arrows + Touchpad",
                "bluetooth-controller",
                BluetoothHidDevice.SUBCLASS1_COMBO,
                HidDescriptor.BYTES,
            )
            val accepted = hid.registerApp(
                sdp, null, null, ContextCompat.getMainExecutor(appContext), hidCallback,
            )
            Log.d(TAG, "registerApp -> $accepted")
            if (!accepted) {
                setState(ConnectionState.UNSUPPORTED, detail = "registerApp foi recusado pelo sistema.")
            }
        }

        override fun onServiceDisconnected(profile: Int) {
            if (profile != BluetoothProfile.HID_DEVICE) return
            Log.w(TAG, "HID_DEVICE service disconnected")
            hidDevice = null
            host = null
            registered = false
            proxyRequested = false
            setState(ConnectionState.REGISTERING, detail = "Serviço HID reiniciado. Reabra o app.")
        }
    }

    private val hidCallback = object : BluetoothHidDevice.Callback() {
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
            Log.d(TAG, "onAppStatusChanged registered=$registered plugged=${pluggedDevice?.address}")
            this@HidManager.registered = registered
            if (registered) {
                if (host == null) setState(ConnectionState.READY)
            } else {
                host = null
                setState(
                    ConnectionState.REGISTERING,
                    detail = "Registro HID perdido (outro app pode estar usando o perfil HID).",
                )
            }
        }

        override fun onConnectionStateChanged(device: BluetoothDevice, state: Int) {
            Log.d(TAG, "onConnectionStateChanged ${device.address} state=$state")
            when (state) {
                BluetoothProfile.STATE_CONNECTING -> setState(ConnectionState.CONNECTING, device.name)
                BluetoothProfile.STATE_CONNECTED -> {
                    host = device
                    setState(ConnectionState.CONNECTED, device.name ?: device.address)
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    if (host == null || host == device) {
                        host = null
                        setState(if (registered) ConnectionState.READY else ConnectionState.REGISTERING)
                    }
                }
            }
        }

        override fun onGetReport(device: BluetoothDevice, type: Byte, id: Byte, bufferSize: Int) {
            val hid = hidDevice ?: return
            when (id.toInt()) {
                HidDescriptor.REPORT_ID_KEYBOARD -> hid.replyReport(device, type, id, HidDescriptor.keyboardReport())
                HidDescriptor.REPORT_ID_MOUSE -> hid.replyReport(device, type, id, ByteArray(4))
                else -> hid.reportError(device, BluetoothHidDevice.ERROR_RSP_INVALID_RPT_ID)
            }
        }
    }

    private fun setState(state: ConnectionState, hostName: String? = null, detail: String? = null) {
        _status.update { HidStatus(state, hostName, detail) }
    }

    private companion object {
        const val TAG = "HidManager"
        const val PROXY_TIMEOUT_MS = 5_000L
    }
}
