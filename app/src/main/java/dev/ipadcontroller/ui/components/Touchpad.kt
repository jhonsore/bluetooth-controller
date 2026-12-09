package dev.ipadcontroller.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.CancellationException
import androidx.compose.ui.unit.dp

/**
 * Touch surface that reports one finger's raw positions in pixels (SDD §6.2).
 * Extra fingers are ignored; two-finger scroll is out of the MVP.
 */
@Composable
fun Touchpad(
    onDown: (x: Float, y: Float) -> Unit,
    onMove: (x: Float, y: Float) -> Unit,
    onUp: (x: Float, y: Float) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val down by rememberUpdatedState(onDown)
    val move by rememberUpdatedState(onMove)
    val up by rememberUpdatedState(onUp)
    val cancel by rememberUpdatedState(onCancel)
    var touching by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(if (touching) colors.secondaryContainer else colors.surfaceVariant)
            .semantics { contentDescription = "Touchpad" }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val first = awaitFirstDown(requireUnconsumed = false)
                    touching = true
                    down(first.position.x, first.position.y)
                    try {
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == first.id }
                            if (change == null) {
                                cancel()
                                break
                            }
                            if (!change.pressed) {
                                up(change.position.x, change.position.y)
                                break
                            }
                            if (change.positionChanged()) {
                                move(change.position.x, change.position.y)
                                change.consume()
                            }
                        }
                    } catch (e: CancellationException) {
                        cancel()
                        throw e
                    } finally {
                        touching = false
                    }
                }
            },
    ) {
        Text(
            text = "Arraste para mover o ponteiro\nToque para clicar",
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
        )
    }
}
