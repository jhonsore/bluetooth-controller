package dev.ipadcontroller.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.ipadcontroller.hid.Arrow
import dev.ipadcontroller.hid.HidStatus
import dev.ipadcontroller.hid.MouseController
import dev.ipadcontroller.ui.components.DPad
import dev.ipadcontroller.ui.components.Touchpad
import java.util.Locale

/** Controller screen (SDD §8): status, touchpad, D-pad and sensitivity slider. */
@Composable
fun ControllerScreen(
    status: HidStatus,
    sensitivity: Float,
    onArrowPressed: (Arrow) -> Unit,
    onArrowReleased: (Arrow) -> Unit,
    onTouchpadDown: (Float, Float) -> Unit,
    onTouchpadMove: (Float, Float) -> Unit,
    onTouchpadUp: (Float, Float) -> Unit,
    onTouchpadCancel: () -> Unit,
    onSensitivityChange: (Float) -> Unit,
) {
    // RNF-06: keep the screen on while the controller is open.
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.size(10.dp).background(Color(0xFF2E7D32), CircleShape))
                Text(statusLabel(status), style = MaterialTheme.typography.titleMedium)
            }

            // Touchpad takes the space left by the fixed-height D-pad and slider
            // (~55% of the height on a typical phone, §8) and never pushes them off screen.
            Touchpad(
                onDown = onTouchpadDown,
                onMove = onTouchpadMove,
                onUp = onTouchpadUp,
                onCancel = onTouchpadCancel,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(16.dp),
            )

            DPad(
                onPress = onArrowPressed,
                onRelease = onArrowReleased,
                keySize = 72.dp,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Sensibilidade", style = MaterialTheme.typography.bodyMedium)
                Slider(
                    value = sensitivity,
                    onValueChange = onSensitivityChange,
                    valueRange = MouseController.MIN_SENSITIVITY..MouseController.MAX_SENSITIVITY,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    String.format(Locale.getDefault(), "%.1f×", sensitivity),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(40.dp),
                )
            }
        }
    }
}
