@file:OptIn(ExperimentalMaterial3Api::class)

package com.vetsolutions.vetchart.ui.autenticacion

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.vetsolutions.vetchart.ui.componentes.BotonPrincipal
import com.vetsolutions.vetchart.ui.componentes.CampoContrasena
import com.vetsolutions.vetchart.ui.componentes.CampoTexto
import com.vetsolutions.vetchart.ui.componentes.PantallaBase
import com.vetsolutions.vetchart.ui.tema.EstadoCancelada
import com.vetsolutions.vetchart.ui.tema.EstadoConfirmada
import com.vetsolutions.vetchart.ui.tema.EstadoPendiente
import com.vetsolutions.vetchart.ui.vetViewModel

/** Registro de clientes nuevos. Al completarse, la sesión se abre sola. */
@Composable
fun PantallaRegistro(onAtras: () -> Unit) {
    val viewModel = vetViewModel { RegistroViewModel(it) }
    val estado = viewModel.estado
    val enfoque = LocalFocusManager.current
    var verAviso by rememberSaveable { mutableStateOf(false) }

    PantallaBase(titulo = "Crear cuenta", onAtras = onAtras, conBarraInferior = false) { relleno ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(relleno)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                "Registre sus datos como propietario. El personal de la veterinaria recibe su cuenta de un administrador.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            CampoTexto(
                valor = estado.nombre,
                onCambio = viewModel::cambiarNombre,
                etiqueta = "Nombre completo",
                error = estado.errorNombre,
                icono = Icons.Filled.Person,
                capitalizacion = KeyboardCapitalization.Words
            )
            CampoTexto(
                valor = estado.telefono,
                onCambio = viewModel::cambiarTelefono,
                etiqueta = "Teléfono",
                error = estado.errorTelefono,
                ayuda = "8 dígitos, por ejemplo 7712-4455",
                icono = Icons.Filled.Phone,
                tipoTeclado = KeyboardType.Phone
            )
            CampoTexto(
                valor = estado.correo,
                onCambio = viewModel::cambiarCorreo,
                etiqueta = "Correo electrónico",
                error = estado.errorCorreo,
                icono = Icons.Filled.Email,
                tipoTeclado = KeyboardType.Email
            )
            CampoTexto(
                valor = estado.direccion,
                onCambio = viewModel::cambiarDireccion,
                etiqueta = "Dirección",
                error = estado.errorDireccion,
                icono = Icons.Filled.Home,
                capitalizacion = KeyboardCapitalization.Sentences
            )
            CampoContrasena(
                valor = estado.contrasena,
                onCambio = viewModel::cambiarContrasena,
                etiqueta = "Contraseña",
                error = estado.errorContrasena,
                ayuda = "Mínimo 8 caracteres, con letras y números"
            )
            if (estado.contrasena.isNotEmpty()) IndicadorFuerza(estado.fuerzaContrasena)
            CampoContrasena(
                valor = estado.confirmacion,
                onCambio = viewModel::cambiarConfirmacion,
                etiqueta = "Confirmar contraseña",
                error = estado.errorConfirmacion,
                accionTeclado = ImeAction.Done,
                alTerminar = { enfoque.clearFocus() }
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = estado.aceptaPrivacidad,
                        role = Role.Checkbox,
                        onValueChange = viewModel::cambiarPrivacidad
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = estado.aceptaPrivacidad, onCheckedChange = null)
                Text(
                    "Acepto el tratamiento de mis datos según el aviso de privacidad",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
            }
            TextButton(onClick = { verAviso = true }) { Text("Leer aviso de privacidad") }
            estado.errorPrivacidad?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            estado.mensajeError?.let { MensajeError(it) }

            BotonPrincipal(
                texto = "Crear cuenta",
                cargando = estado.cargando,
                onClick = {
                    enfoque.clearFocus()
                    viewModel.registrar()
                },
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }

    if (verAviso) {
        AlertDialog(
            onDismissRequest = { verAviso = false },
            title = { Text("Aviso de privacidad") },
            text = {
                Text(
                    "Veterinaria Los Héroes usará su nombre, teléfono, correo y dirección únicamente para " +
                        "gestionar las citas y el expediente clínico de sus mascotas y enviarle recordatorios. " +
                        "Solo el personal autorizado puede consultar el expediente. Puede solicitar la corrección " +
                        "o eliminación de sus datos en cualquier momento, conforme a la Ley para la Protección de " +
                        "Datos Personales de El Salvador."
                )
            },
            confirmButton = { TextButton(onClick = { verAviso = false }) { Text("Entendido") } }
        )
    }
}

@Composable
private fun IndicadorFuerza(puntaje: Int) {
    val (texto, color) = when {
        puntaje <= 1 -> "Seguridad baja" to EstadoCancelada
        puntaje <= 2 -> "Seguridad media" to EstadoPendiente
        else -> "Seguridad alta" to EstadoConfirmada
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        LinearProgressIndicator(
            progress = { puntaje / 4f },
            modifier = Modifier.fillMaxWidth(),
            color = color
        )
        Text(texto, style = MaterialTheme.typography.labelSmall, color = color)
    }
}
