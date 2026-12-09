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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import dev.ipadcontroller.hid.HidStatus
import dev.ipadcontroller.hid.Key
import dev.ipadcontroller.ui.components.DPad
import dev.ipadcontroller.ui.components.HoldButton

/** Controller screen (SDD §8): status, D-pad and the Play/Pause button (sends Space). */
@Composable
fun ControllerScreen(
    status: HidStatus,
    onKeyPressed: (Key) -> Unit,
    onKeyReleased: (Key) -> Unit,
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

            Column(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(48.dp, Alignment.CenterVertically),
            ) {
                DPad(onPress = onKeyPressed, onRelease = onKeyReleased)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HoldButton(
                        glyph = "⏯",
                        description = "Play/Pause (tecla Espaço)",
                        onPress = { onKeyPressed(Key.SPACE) },
                        onRelease = { onKeyReleased(Key.SPACE) },
                        size = 96.dp,
                        shape = CircleShape,
                    )
                    Text("Play/Pause · Espaço", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
