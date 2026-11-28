@file:OptIn(ExperimentalMaterial3Api::class)

package com.vetsolutions.vetchart.ui.usuarios

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vetsolutions.vetchart.datos.ContenedorApp
import com.vetsolutions.vetchart.excepciones.VetChartException
import com.vetsolutions.vetchart.modelo.Rol
import com.vetsolutions.vetchart.ui.componentes.AvatarInicial
import com.vetsolutions.vetchart.ui.componentes.CampoTexto
import com.vetsolutions.vetchart.ui.componentes.DialogoConfirmacion
import com.vetsolutions.vetchart.ui.componentes.EstadoVacio
import com.vetsolutions.vetchart.ui.componentes.Etiqueta
import com.vetsolutions.vetchart.ui.componentes.PantallaBase
import com.vetsolutions.vetchart.ui.tema.EstadoCancelada
import com.vetsolutions.vetchart.ui.tema.EstadoConfirmada
import com.vetsolutions.vetchart.ui.vetViewModel
import kotlinx.coroutines.launch

data class ItemUsuario(
    val id: String,
    val nombre: String,
    val correo: String,
    val rol: Rol,
    val activo: Boolean,
    val esUsted: Boolean
)

data class EstadoUsuarios(
    val usuarios: List<ItemUsuario> = emptyList(),
    val busqueda: String = "",
    val mensaje: String? = null
) {
    val visibles: List<ItemUsuario>
        get() = usuarios.filter {
            busqueda.isBlank() || it.nombre.contains(busqueda, true) || it.correo.contains(busqueda, true)
        }
}

/**
 * Gestión de usuarios (Tabla 3: solo el administrador). Al desactivar una
 * cuenta, el cambio se guarda en Firestore; las reglas de seguridad dejan de
 * permitirle leer y escribir, y si tiene la app abierta su sesión se cierra.
 */
class UsuariosViewModel(private val contenedor: ContenedorApp) : ViewModel() {

    var estado by mutableStateOf(EstadoUsuarios())
        private set

    init {
        viewModelScope.launch { contenedor.cambios.collect { cargar() } }
    }

    private fun cargar() {
        val sesion = contenedor.sesion.value ?: return
        try {
            val lista = contenedor.servicioGestion.listarUsuarios(sesion).map {
                ItemUsuario(it.id, it.nombre, it.correo, it.rol, it.activo, it.id == sesion.usuario.id)
            }
            estado = estado.copy(usuarios = lista)
        } catch (e: VetChartException) {
            estado = estado.copy(mensaje = e.message)
        }
    }

    fun buscar(texto: String) {
        estado = estado.copy(busqueda = texto.take(40))
    }

    fun cambiarEstado(id: String, activo: Boolean) {
        try {
            val persona = contenedor.servicioGestion.cambiarEstadoUsuario(contenedor.sesionActual(), id, activo)
            contenedor.notificarCambio()
            estado = estado.copy(mensaje = "${persona.nombre}: cuenta ${if (activo) "activada" else "desactivada"}.")
        } catch (e: VetChartException) {
            estado = estado.copy(mensaje = e.message)
        }
    }

    fun mensajeMostrado() {
        estado = estado.copy(mensaje = null)
    }
}

@Composable
fun PantallaUsuarios(onAtras: () -> Unit) {
    val viewModel = vetViewModel { UsuariosViewModel(it) }
    val estado = viewModel.estado
    val mensajes = remember { SnackbarHostState() }
    var porDesactivar by remember { mutableStateOf<ItemUsuario?>(null) }

    LaunchedEffect(estado.mensaje) {
        estado.mensaje?.let {
            mensajes.showSnackbar(it)
            viewModel.mensajeMostrado()
        }
    }

    PantallaBase(titulo = "Usuarios", onAtras = onAtras, conBarraInferior = false, estadoMensajes = mensajes) { relleno ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(relleno),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                CampoTexto(
                    valor = estado.busqueda,
                    onCambio = viewModel::buscar,
                    etiqueta = "Buscar por nombre o correo",
                    icono = Icons.Filled.Search
                )
            }
            if (estado.visibles.isEmpty()) {
                item { EstadoVacio(Icons.Filled.Search, "Sin resultados", "No hay usuarios que coincidan.") }
            }
            items(estado.visibles, key = { it.id }) { usuario ->
                Card(Modifier.fillMaxWidth()) {
                    ListItem(
                        leadingContent = { AvatarInicial(usuario.nombre) },
                        headlineContent = { Text(if (usuario.esUsted) "${usuario.nombre} (usted)" else usuario.nombre) },
                        supportingContent = {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(usuario.correo, style = MaterialTheme.typography.bodySmall)
                                Etiqueta(
                                    texto = usuario.rol.etiqueta + if (usuario.activo) "" else " · inactivo",
                                    color = if (usuario.activo) EstadoConfirmada else EstadoCancelada
                                )
                            }
                        },
                        trailingContent = {
                            Switch(
                                checked = usuario.activo,
                                enabled = !usuario.esUsted,
                                onCheckedChange = { activar ->
                                    if (activar) viewModel.cambiarEstado(usuario.id, true) else porDesactivar = usuario
                                }
                            )
                        }
                    )
                }
            }
        }
    }

    porDesactivar?.let { usuario ->
        DialogoConfirmacion(
            titulo = "Desactivar cuenta",
            mensaje = "${usuario.nombre} ya no podrá entrar a VetChart ni leer datos en Firestore. " +
                "Si tiene la app abierta, su sesión se cerrará. Podrá reactivarla después.",
            textoConfirmar = "Desactivar",
            onConfirmar = {
                viewModel.cambiarEstado(usuario.id, false)
                porDesactivar = null
            },
            onCancelar = { porDesactivar = null }
        )
    }
}
