@file:OptIn(ExperimentalMaterial3Api::class)

package com.vetsolutions.vetchart.ui.perfil

import androidx.compose.foundation.clickable
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.viewModelScope
import com.vetsolutions.vetchart.excepciones.VetChartException
import com.vetsolutions.vetchart.modelo.Persona
import com.vetsolutions.vetchart.ui.componentes.CampoTexto
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import com.vetsolutions.vetchart.datos.ContenedorApp
import com.vetsolutions.vetchart.modelo.Administrador
import com.vetsolutions.vetchart.modelo.Cliente
import com.vetsolutions.vetchart.modelo.Rol
import com.vetsolutions.vetchart.modelo.Veterinario
import com.vetsolutions.vetchart.ui.Formatos
import com.vetsolutions.vetchart.ui.componentes.AvatarInicial
import com.vetsolutions.vetchart.ui.componentes.DialogoConfirmacion
import com.vetsolutions.vetchart.ui.componentes.PantallaBase
import com.vetsolutions.vetchart.ui.componentes.TituloSeccion
import com.vetsolutions.vetchart.util.ReglasFormulario
import com.vetsolutions.vetchart.ui.vetViewModel

data class DatosPerfil(
    val nombre: String,
    val rol: Rol,
    val correo: String,
    val telefono: String,
    val direccion: String?,
    val detalle: String,
    val desde: String,
    val permisos: List<String>
)

class PerfilViewModel(private val contenedor: ContenedorApp) : ViewModel() {

    var perfil: DatosPerfil? by mutableStateOf(null)
        private set

    var mensaje: String? by mutableStateOf(null)
        private set

    val enLaNube: Boolean = contenedor.sincronizacion.enLaNube

    init {
        // El perfil se vuelve a leer si cambia en Firestore (por ejemplo, desde otro dispositivo).
        viewModelScope.launch { contenedor.sesion.collect { perfil = it?.usuario?.let(::datosDe) } }
    }

    private fun datosDe(persona: Persona): DatosPerfil =
        DatosPerfil(
            nombre = persona.nombre,
            rol = persona.rol,
            correo = persona.correo,
            telefono = persona.telefono,
            direccion = (persona as? Cliente)?.direccion,
            // POLIMORFISMO: cada subclase de Persona aporta su propio dato.
            detalle = when (persona) {
                is Cliente -> "Dirección: ${persona.direccion}"
                is Veterinario -> "${persona.especialidad} · JVPA ${persona.numeroRegistro}"
                is Administrador -> "Área: ${persona.area}"
                else -> ""
            },
            desde = Formatos.fecha(persona.fechaRegistro),
            permisos = persona.permisos()
        )

    /** El cliente actualiza teléfono y dirección; se guarda en su documento de `usuarios`. */
    fun guardarContacto(telefono: String, direccion: String): String? {
        ReglasFormulario.telefono(telefono)?.let { return it }
        ReglasFormulario.direccion(direccion)?.let { return it }
        return try {
            contenedor.servicioGestion.actualizarContacto(contenedor.sesionActual(), telefono, direccion)
            contenedor.notificarCambio()
            mensaje = "Datos de contacto actualizados."
            null
        } catch (e: VetChartException) {
            e.message
        }
    }

    fun mensajeMostrado() {
        mensaje = null
    }

    fun cerrarSesion() {
        contenedor.cerrarSesion() // la navegación regresa sola a la pantalla de inicio de sesión
    }
}

/** Perfil del usuario con sus permisos y la opción de cerrar sesión. */
@Composable
fun PantallaPerfil(onHistorial: () -> Unit, onUsuarios: () -> Unit) {
    val viewModel = vetViewModel { PerfilViewModel(it) }
    val perfil = viewModel.perfil ?: return
    var confirmarSalida by rememberSaveable { mutableStateOf(false) }
    var editarContacto by rememberSaveable { mutableStateOf(false) }
    val mensajes = remember { SnackbarHostState() }

    LaunchedEffect(viewModel.mensaje) {
        viewModel.mensaje?.let {
            mensajes.showSnackbar(it)
            viewModel.mensajeMostrado()
        }
    }

    PantallaBase(titulo = "Perfil", estadoMensajes = mensajes) { relleno ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(relleno),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AvatarInicial(perfil.nombre, tamano = 72)
                    Text(perfil.nombre, style = MaterialTheme.typography.titleLarge)
                    Text(perfil.rol.etiqueta, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
            item {
                Card(Modifier.fillMaxWidth()) {
                    ListItem(
                        leadingContent = { Icon(Icons.Filled.Email, null) },
                        headlineContent = { Text(perfil.correo) },
                        supportingContent = { Text("Correo") }
                    )
                    ListItem(
                        leadingContent = { Icon(Icons.Filled.Phone, null) },
                        headlineContent = { Text(perfil.telefono) },
                        supportingContent = { Text("Teléfono") }
                    )
                    ListItem(
                        leadingContent = { Icon(if (perfil.rol == Rol.CLIENTE) Icons.Filled.Home else Icons.Filled.Badge, null) },
                        headlineContent = { Text(perfil.detalle) },
                        supportingContent = { Text("Registrado desde ${perfil.desde}") }
                    )
                }
            }
            if (perfil.rol == Rol.CLIENTE) {
                item {
                    OutlinedButton(onClick = { editarContacto = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.Edit, contentDescription = null)
                        Text("  Editar teléfono y dirección")
                    }
                }
            }
            item { TituloSeccion("Registros y administración") }
            item {
                Card(Modifier.fillMaxWidth()) {
                    ListItem(
                        modifier = Modifier.clickable(onClick = onHistorial),
                        leadingContent = { Icon(Icons.Filled.History, null) },
                        headlineContent = { Text("Historial de actividad") },
                        supportingContent = {
                            Text(if (perfil.rol == Rol.CLIENTE) "Cambios en sus mascotas y citas" else "Quién modificó cada registro y cuándo")
                        },
                        trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null) }
                    )
                    if (perfil.rol == Rol.ADMINISTRADOR) {
                        ListItem(
                            modifier = Modifier.clickable(onClick = onUsuarios),
                            leadingContent = { Icon(Icons.Filled.ManageAccounts, null) },
                            headlineContent = { Text("Gestión de usuarios") },
                            supportingContent = { Text("Activar o desactivar cuentas") },
                            trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null) }
                        )
                    }
                    ListItem(
                        leadingContent = { Icon(Icons.Filled.Cloud, null) },
                        headlineContent = { Text(if (viewModel.enLaNube) "Sincronizado con Firebase" else "Modo local") },
                        supportingContent = {
                            Text(
                                if (viewModel.enLaNube) "Cloud Firestore en tiempo real, con caché sin conexión"
                                else "Datos en memoria (pruebas)"
                            )
                        }
                    )
                }
            }
            item { TituloSeccion("Lo que puede hacer con su rol") }
            items(perfil.permisos) { permiso ->
                ListItem(
                    leadingContent = { Icon(Icons.Filled.CheckCircle, null, tint = MaterialTheme.colorScheme.primary) },
                    headlineContent = { Text(permiso, style = MaterialTheme.typography.bodyMedium) }
                )
            }
            item {
                OutlinedButton(
                    onClick = { confirmarSalida = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                    Text("  Cerrar sesión")
                }
            }
        }
    }

    if (editarContacto) {
        DialogoContacto(
            telefonoInicial = perfil.telefono,
            direccionInicial = perfil.direccion.orEmpty(),
            onGuardar = { telefono, direccion ->
                val error = viewModel.guardarContacto(telefono, direccion)
                if (error == null) editarContacto = false
                error
            },
            onCerrar = { editarContacto = false }
        )
    }

    if (confirmarSalida) {
        DialogoConfirmacion(
            titulo = "Cerrar sesión",
            mensaje = "¿Desea salir de VetChart Los Héroes?",
            textoConfirmar = "Cerrar sesión",
            onConfirmar = {
                confirmarSalida = false
                viewModel.cerrarSesion()
            },
            onCancelar = { confirmarSalida = false }
        )
    }
}

@Composable
private fun DialogoContacto(
    telefonoInicial: String,
    direccionInicial: String,
    onGuardar: (String, String) -> String?,
    onCerrar: () -> Unit
) {
    var telefono by rememberSaveable { mutableStateOf(telefonoInicial) }
    var direccion by rememberSaveable { mutableStateOf(direccionInicial) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("Datos de contacto") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CampoTexto(
                    valor = telefono,
                    onCambio = {
                        telefono = ReglasFormulario.formatearTelefono(it)
                        error = null
                    },
                    etiqueta = "Teléfono",
                    icono = Icons.Filled.Phone,
                    tipoTeclado = KeyboardType.Phone
                )
                CampoTexto(
                    valor = direccion,
                    onCambio = {
                        direccion = it.take(120)
                        error = null
                    },
                    etiqueta = "Dirección",
                    icono = Icons.Filled.Home,
                    error = error
                )
            }
        },
        confirmButton = { TextButton(onClick = { error = onGuardar(telefono, direccion) }) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = onCerrar) { Text("Cancelar") } }
    )
}
