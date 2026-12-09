package dev.ipadcontroller.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.ipadcontroller.hid.ConnectionState
import dev.ipadcontroller.hid.HidStatus

/** Status, permissions and "Tornar visível". Paired-device list and reconnect arrive in M4. */
@Composable
fun ConnectionScreen(
    status: HidStatus,
    onRequestPermissions: () -> Unit,
    onOpenSettings: () -> Unit,
    onMakeDiscoverable: () -> Unit,
) {
    Surface(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("iPad Controller", style = MaterialTheme.typography.headlineMedium)

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        statusLabel(status),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text("Estado: ${status.state.name}", style = MaterialTheme.typography.bodySmall)
                    status.detail?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                }
            }

            if (status.state == ConnectionState.NO_PERMISSION) {
                Button(onClick = onRequestPermissions, modifier = Modifier.fillMaxWidth()) {
                    Text("Conceder permissões")
                }
                OutlinedButton(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) {
                    Text("Abrir configurações do app")
                }
            }

            if (status.state != ConnectionState.UNSUPPORTED) {
                Button(
                    onClick = onMakeDiscoverable,
                    enabled = status.state == ConnectionState.READY,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                ) {
                    Text("Tornar visível")
                }
            }
        }
    }
}

fun statusLabel(status: HidStatus): String = when (status.state) {
    ConnectionState.UNSUPPORTED -> "Aparelho não suportado"
    ConnectionState.NO_PERMISSION -> "Permissão de Bluetooth necessária"
    ConnectionState.REGISTERING -> "Registrando como teclado/mouse…"
    ConnectionState.READY -> "Pronto: toque em \"Tornar visível\" e pareie no iPad"
    ConnectionState.CONNECTING -> "Conectando${status.hostName?.let { " a $it" } ?: ""}…"
    ConnectionState.CONNECTED -> "Conectado: ${status.hostName ?: "iPad"}"
}
