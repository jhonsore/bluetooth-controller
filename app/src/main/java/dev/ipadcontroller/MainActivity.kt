package dev.ipadcontroller

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import dev.ipadcontroller.hid.ConnectionState
import dev.ipadcontroller.ui.ConnectionScreen
import dev.ipadcontroller.ui.ControllerScreen

class MainActivity : ComponentActivity() {

    private val vm: ControllerViewModel by viewModels()

    private var enableRequested = false

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            if (hasPermissions()) proceed() else vm.markNoPermission()
        }

    private val enableBluetoothLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { vm.startHid() }

    private val discoverableLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                val status by vm.connectionState.collectAsState()
                val sensitivity by vm.sensitivity.collectAsState()
                // §7.1 step 5: open the controller once the iPad connects.
                if (status.state == ConnectionState.CONNECTED) {
                    ControllerScreen(
                        status = status,
                        sensitivity = sensitivity,
                        onArrowPressed = vm::onArrowPressed,
                        onArrowReleased = vm::onArrowReleased,
                        onTouchpadDown = vm::onTouchpadDown,
                        onTouchpadMove = vm::onTouchpadMove,
                        onTouchpadUp = vm::onTouchpadUp,
                        onTouchpadCancel = vm::onTouchpadCancel,
                        onSensitivityChange = vm::onSensitivityChange,
                    )
                } else {
                    ConnectionScreen(
                        status = status,
                        onRequestPermissions = ::requestPermissions,
                        onOpenSettings = ::openAppSettings,
                        onMakeDiscoverable = ::makeDiscoverable,
                    )
                }
            }
        }
        if (hasPermissions()) proceed() else requestPermissions()
    }

    override fun onResume() {
        super.onResume()
        // User may have granted the permission in system settings.
        if (vm.connectionState.value.state == ConnectionState.NO_PERMISSION && hasPermissions()) proceed()
    }

    override fun onStop() {
        super.onStop()
        vm.releaseAll() // RF-11
    }

    /** §9: runtime permissions exist only on Android 12+; below that they are install-time. */
    private fun runtimePermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_ADVERTISE)
        } else {
            emptyArray()
        }

    private fun hasPermissions() = runtimePermissions().all {
        ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
    }

    private fun requestPermissions() = permissionLauncher.launch(runtimePermissions())

    private fun proceed() {
        if (vm.isBluetoothAvailable && !vm.isBluetoothEnabled && !enableRequested) {
            enableRequested = true
            enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
        } else {
            vm.startHid()
        }
    }

    private fun makeDiscoverable() {
        discoverableLauncher.launch(
            Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE)
                .putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 120),
        )
    }

    private fun openAppSettings() {
        startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)),
        )
    }
}
