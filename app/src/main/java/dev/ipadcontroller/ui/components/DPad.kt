package dev.ipadcontroller.ui.components

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ipadcontroller.hid.Arrow

private val GAP = 8.dp

/**
 * Four arrow keys in a cross. Press = key down + short vibration, release/cancel = key up (SDD §6.1).
 * [keySize] must stay >= 64 dp (RNF-05).
 */
@Composable
fun DPad(
    onPress: (Arrow) -> Unit,
    onRelease: (Arrow) -> Unit,
    modifier: Modifier = Modifier,
    keySize: Dp = 88.dp,
) {
    val vibrate = rememberClickVibration()
    val key: @Composable (Arrow) -> Unit = { arrow ->
        ArrowKey(arrow, keySize, onPress = { vibrate(); onPress(it) }, onRelease = onRelease)
    }
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(GAP),
    ) {
        key(Arrow.UP)
        Row(horizontalArrangement = Arrangement.spacedBy(GAP)) {
            key(Arrow.LEFT)
            Spacer(Modifier.size(keySize))
            key(Arrow.RIGHT)
        }
        key(Arrow.DOWN)
    }
}

@Composable
private fun ArrowKey(arrow: Arrow, size: Dp, onPress: (Arrow) -> Unit, onRelease: (Arrow) -> Unit) {
    val currentOnPress by rememberUpdatedState(onPress)
    val currentOnRelease by rememberUpdatedState(onRelease)
    var pressed by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(20.dp))
            .background(if (pressed) colors.primary else colors.primaryContainer)
            .semantics { contentDescription = arrow.label }
            .pointerInput(arrow) {
                detectTapGestures(onPress = {
                    pressed = true
                    currentOnPress(arrow)
                    try {
                        tryAwaitRelease()
                    } finally {
                        pressed = false
                        currentOnRelease(arrow)
                    }
                })
            },
    ) {
        Text(
            text = arrow.glyph,
            fontSize = (size.value / 2).sp,
            color = if (pressed) colors.onPrimary else colors.onPrimaryContainer,
        )
    }
}

private val Arrow.glyph: String
    get() = when (this) {
        Arrow.UP -> "↑"
        Arrow.DOWN -> "↓"
        Arrow.LEFT -> "←"
        Arrow.RIGHT -> "→"
    }

private val Arrow.label: String
    get() = when (this) {
        Arrow.UP -> "Seta para cima"
        Arrow.DOWN -> "Seta para baixo"
        Arrow.LEFT -> "Seta para a esquerda"
        Arrow.RIGHT -> "Seta para a direita"
    }

/** Short click vibration via Vibrator (VIBRATE permission, SDD §9). */
@Composable
private fun rememberClickVibration(): () -> Unit {
    val context = LocalContext.current
    return remember(context) {
        val vibrator = context.vibrator()
        val effect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)
        } else {
            VibrationEffect.createOneShot(20, VibrationEffect.DEFAULT_AMPLITUDE)
        }
        val vibrate: () -> Unit = { if (vibrator?.hasVibrator() == true) vibrator.vibrate(effect) }
        vibrate
    }
}

private fun Context.vibrator(): Vibrator? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        getSystemService(Vibrator::class.java)
    }
