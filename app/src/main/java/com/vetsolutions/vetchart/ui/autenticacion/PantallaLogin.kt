@file:OptIn(ExperimentalMaterial3Api::class)

package com.vetsolutions.vetchart.ui.autenticacion

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import com.vetsolutions.vetchart.ui.componentes.DialogoConfirmacion
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vetsolutions.vetchart.ui.componentes.BotonPrincipal
import com.vetsolutions.vetchart.ui.componentes.CampoContrasena
import com.vetsolutions.vetchart.ui.componentes.CampoTexto
import com.vetsolutions.vetchart.ui.vetViewModel

/** Cuentas de prueba de la Etapa 2, una por rol. */
private val cuentasDePrueba = listOf(
    Triple("Administrador", "admin@vetheroes.sv", "admin123"),
    Triple("Veterinario", "rrosales@vetheroes.sv", "vet123"),
    Triple("Cliente", "aramirez@correo.com", "cliente123")
)

/** Pantalla de inicio de sesión (Figura 3 del Anexo A). */
@Composable
fun PantallaLogin(onIrARegistro: () -> Unit) {
    val viewModel = vetViewModel { LoginViewModel(it) }
    val estado = viewModel.estado
    val enfoque = LocalFocusManager.current
    val mensajes = remember { SnackbarHostState() }
    var mostrarRecuperacion by rememberSaveable { mutableStateOf(false) }
    var confirmarDemo by rememberSaveable { mutableStateOf(false) }
    val contexto = LocalContext.current

    LaunchedEffect(estado.mensajeInfo) {
        estado.mensajeInfo?.let {
            mensajes.showSnackbar(it)
            viewModel.mensajeInfoMostrado()
        }
    }

    Scaffold(snackbarHost = { SnackbarHost(mensajes) }) { relleno ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(relleno)
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Encabezado()
                Spacer(Modifier.height(8.dp))

                CampoTexto(
                    valor = estado.correo,
                    onCambio = viewModel::cambiarCorreo,
                    etiqueta = "Correo electrónico",
                    error = estado.errorCorreo,
                    icono = Icons.Filled.Email,
                    tipoTeclado = KeyboardType.Email
                )
                CampoContrasena(
                    valor = estado.contrasena,
                    onCambio = viewModel::cambiarContrasena,
                    etiqueta = "Contraseña",
                    error = estado.errorContrasena,
                    accionTeclado = ImeAction.Done,
                    alTerminar = {
                        enfoque.clearFocus()
                        viewModel.iniciarSesion()
                    }
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { mostrarRecuperacion = true }) { Text("¿Olvidó su contraseña?") }
                }

                estado.mensajeError?.let { MensajeError(it) }

                BotonPrincipal(
                    texto = "Iniciar sesión",
                    cargando = estado.cargando,
                    habilitado = !estado.ocupado,
                    onClick = {
                        enfoque.clearFocus()
                        viewModel.iniciarSesion()
                    }
                )

                SeparadorTexto("o")

                BotonGoogle(
                    cargando = estado.cargandoGoogle,
                    habilitado = !estado.ocupado,
                    onClick = {
                        enfoque.clearFocus()
                        viewModel.iniciarSesionGoogle { ClienteGoogle.obtenerIdToken(contexto) }
                    }
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("¿No tiene cuenta?", style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = onIrARegistro) { Text("Regístrese") }
                }

                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                CuentasDePrueba(onElegir = { correo, clave -> viewModel.usarCuentaDePrueba(correo, clave) })
                if (viewModel.puedePrepararDemo) {
                    TextButton(onClick = { confirmarDemo = true }, enabled = !estado.ocupado) {
                        Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        Text("Preparar cuentas de prueba en Firebase")
                    }
                }
            }
        }
    }

    if (confirmarDemo) {
        DialogoConfirmacion(
            titulo = "Datos de demostración",
            mensaje = "Se crearán en Firebase las seis cuentas de prueba (administrador, veterinarios y clientes) " +
                "con sus mascotas, citas, consultas y vacunas. Si ya existen, se actualizan.",
            textoConfirmar = "Preparar",
            onConfirmar = {
                confirmarDemo = false
                viewModel.prepararDemo()
            },
            onCancelar = { confirmarDemo = false }
        )
    }

    estado.progresoDemo?.let { paso ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Preparando Firebase") },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.size(16.dp))
                    Text(paso)
                }
            },
            confirmButton = {}
        )
    }

    if (mostrarRecuperacion) {
        DialogoRecuperacion(
            correoInicial = estado.correo,
            onEnviar = { correo ->
                val error = viewModel.solicitarRecuperacion(correo)
                if (error == null) mostrarRecuperacion = false
                error
            },
            onCerrar = { mostrarRecuperacion = false }
        )
    }
}

@Composable
private fun Encabezado() {
    Box(
        modifier = Modifier
            .size(88.dp)
            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Filled.Pets,
            contentDescription = null,
            modifier = Modifier.size(44.dp),
            tint = MaterialTheme.colorScheme.onPrimaryContainer
        )
    }
    Text("VetChart Los Héroes", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
    Text(
        "Ingrese para gestionar citas, expedientes y vacunas",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )
}

@Composable
fun MensajeError(texto: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer
        )
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.ErrorOutline, contentDescription = null)
            Spacer(Modifier.size(8.dp))
            Text(texto, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun SeparadorTexto(texto: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        HorizontalDivider(Modifier.weight(1f))
        Text(
            texto,
            modifier = Modifier.padding(horizontal = 12.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        HorizontalDivider(Modifier.weight(1f))
    }
}

/** Botón de inicio con Google (Firebase Authentication + Credential Manager). */
@Composable
private fun BotonGoogle(cargando: Boolean, habilitado: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = habilitado,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
    ) {
        if (cargando) {
            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
        } else {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .background(MaterialTheme.colorScheme.surface, CircleShape)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text("G", fontWeight = FontWeight.Bold, color = Color(0xFF4285F4), style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.size(12.dp))
            Text("Continuar con Google")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CuentasDePrueba(onElegir: (String, String) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            "Cuentas de prueba",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            cuentasDePrueba.forEach { (rol, correo, clave) ->
                AssistChip(onClick = { onElegir(correo, clave) }, label = { Text(rol) })
            }
        }
    }
}

@Composable
private fun DialogoRecuperacion(
    correoInicial: String,
    onEnviar: (String) -> String?,
    onCerrar: () -> Unit
) {
    var correo by rememberSaveable { mutableStateOf(correoInicial) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("Recuperar contraseña") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Escriba el correo de su cuenta y le enviaremos un enlace para restablecer la contraseña.")
                CampoTexto(
                    valor = correo,
                    onCambio = {
                        correo = it.trim()
                        error = null
                    },
                    etiqueta = "Correo electrónico",
                    error = error,
                    icono = Icons.Filled.Email,
                    tipoTeclado = KeyboardType.Email,
                    accionTeclado = ImeAction.Done
                )
            }
        },
        confirmButton = { TextButton(onClick = { error = onEnviar(correo) }) { Text("Enviar") } },
        dismissButton = { TextButton(onClick = onCerrar) { Text("Cancelar") } }
    )
}
