package dev.ipadcontroller.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.ipadcontroller.hid.Key

private val GAP = 8.dp

/** Four arrow keys in a cross (SDD §6.1). [keySize] must stay >= 64 dp (RNF-05). */
@Composable
fun DPad(
    onPress: (Key) -> Unit,
    onRelease: (Key) -> Unit,
    modifier: Modifier = Modifier,
    keySize: Dp = 88.dp,
) {
    val button: @Composable (Key) -> Unit = { key ->
        HoldButton(
            glyph = key.glyph,
            description = key.label,
            onPress = { onPress(key) },
            onRelease = { onRelease(key) },
            size = keySize,
        )
    }
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(GAP),
    ) {
        button(Key.UP)
        Row(horizontalArrangement = Arrangement.spacedBy(GAP)) {
            button(Key.LEFT)
            Spacer(Modifier.size(keySize))
            button(Key.RIGHT)
        }
        button(Key.DOWN)
    }
}

private val Key.glyph: String
    get() = when (this) {
        Key.UP -> "↑"
        Key.DOWN -> "↓"
        Key.LEFT -> "←"
        Key.RIGHT -> "→"
        Key.SPACE -> "␣"
    }

private val Key.label: String
    get() = when (this) {
        Key.UP -> "Seta para cima"
        Key.DOWN -> "Seta para baixo"
        Key.LEFT -> "Seta para a esquerda"
        Key.RIGHT -> "Seta para a direita"
        Key.SPACE -> "Espaço"
    }
