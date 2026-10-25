@file:OptIn(ExperimentalMaterial3Api::class)

package com.vetsolutions.vetchart.ui.perfil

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
import androidx.compose.ui.text.font.FontFamily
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
import com.vetsolutions.vetchart.util.Bitacora
import com.vetsolutions.vetchart.ui.vetViewModel

data class DatosPerfil(
    val nombre: String,
    val rol: Rol,
    val correo: String,
    val telefono: String,
    val detalle: String,
    val desde: String,
    val permisos: List<String>
)

class PerfilViewModel(private val contenedor: ContenedorApp) : ViewModel() {

    val perfil: DatosPerfil? = contenedor.sesion.value?.usuario?.let { persona ->
        DatosPerfil(
            nombre = persona.nombre,
            rol = persona.rol,
            correo = persona.correo,
            telefono = persona.telefono,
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
    }

    /** El administrador puede revisar la bitácora reciente (protección de datos). */
    val bitacora: List<String> =
        if (perfil?.rol == Rol.ADMINISTRADOR) Bitacora.ultimasLineas(8).reversed() else emptyList()

    fun cerrarSesion() {
        contenedor.sesion.value?.let { Bitacora.info("Cierre de sesión de ${it.usuario.id}") }
        contenedor.cerrarSesion() // la navegación regresa sola a la pantalla de inicio de sesión
    }
}

/** Perfil del usuario con sus permisos y la opción de cerrar sesión. */
@Composable
fun PantallaPerfil() {
    val viewModel = vetViewModel { PerfilViewModel(it) }
    val perfil = viewModel.perfil ?: return
    var confirmarSalida by rememberSaveable { mutableStateOf(false) }

    PantallaBase(titulo = "Perfil") { relleno ->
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
            item { TituloSeccion("Lo que puede hacer con su rol") }
            items(perfil.permisos) { permiso ->
                ListItem(
                    leadingContent = { Icon(Icons.Filled.CheckCircle, null, tint = MaterialTheme.colorScheme.primary) },
                    headlineContent = { Text(permiso, style = MaterialTheme.typography.bodyMedium) }
                )
            }
            if (viewModel.bitacora.isNotEmpty()) {
                item { TituloSeccion("Bitácora reciente") }
                items(viewModel.bitacora) { linea ->
                    Text(
                        linea,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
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
