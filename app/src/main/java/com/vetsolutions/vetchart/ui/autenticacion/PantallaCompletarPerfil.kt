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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vetsolutions.vetchart.datos.ContenedorApp
import com.vetsolutions.vetchart.excepciones.VetChartException
import com.vetsolutions.vetchart.ui.componentes.BotonPrincipal
import com.vetsolutions.vetchart.ui.componentes.CampoTexto
import com.vetsolutions.vetchart.ui.componentes.PantallaBase
import com.vetsolutions.vetchart.ui.vetViewModel
import com.vetsolutions.vetchart.util.Bitacora
import com.vetsolutions.vetchart.util.ReglasFormulario
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

data class EstadoCompletarPerfil(
    val correo: String = "",
    val nombre: String = "",
    val telefono: String = "",
    val direccion: String = "",
    val aceptaPrivacidad: Boolean = false,
    val mostrarErrores: Boolean = false,
    val cargando: Boolean = false,
    val mensajeError: String? = null
) {
    private fun siCorresponde(error: String?) = if (mostrarErrores) error else null
    val errorNombre get() = siCorresponde(ReglasFormulario.nombrePersona(nombre))
    val errorTelefono get() = siCorresponde(ReglasFormulario.telefono(telefono))
    val errorDireccion get() = siCorresponde(ReglasFormulario.direccion(direccion))
    val errorPrivacidad get() = if (mostrarErrores && !aceptaPrivacidad) "Debe aceptar el aviso de privacidad." else null
    val esValido: Boolean
        get() = listOf(
            ReglasFormulario.nombrePersona(nombre),
            ReglasFormulario.telefono(telefono),
            ReglasFormulario.direccion(direccion)
        ).all { it == null } && aceptaPrivacidad
}

/**
 * La primera vez que alguien entra con Google, Firebase solo conoce su nombre y
 * correo. Para crear el perfil de cliente faltan teléfono, dirección y el
 * consentimiento de privacidad, que se piden aquí antes de entrar a la app.
 */
class CompletarPerfilViewModel(private val contenedor: ContenedorApp) : ViewModel() {

    private val cuenta = contenedor.perfilPendiente.value

    var estado by mutableStateOf(
        EstadoCompletarPerfil(correo = cuenta?.correo.orEmpty(), nombre = cuenta?.nombre.orEmpty().take(60))
    )
        private set

    fun cambiarNombre(valor: String) = actualizar { copy(nombre = valor.take(60)) }
    fun cambiarTelefono(valor: String) = actualizar { copy(telefono = ReglasFormulario.formatearTelefono(valor)) }
    fun cambiarDireccion(valor: String) = actualizar { copy(direccion = valor.take(120)) }
    fun cambiarPrivacidad(valor: Boolean) = actualizar { copy(aceptaPrivacidad = valor) }

    private inline fun actualizar(cambio: EstadoCompletarPerfil.() -> EstadoCompletarPerfil) {
        estado = estado.cambio().copy(mensajeError = null)
    }

    fun guardar() {
        val pendiente = cuenta ?: return
        if (estado.cargando) return
        estado = estado.copy(mostrarErrores = true)
        if (!estado.esValido) return
        viewModelScope.launch {
            estado = estado.copy(cargando = true)
            try {
                val sesion = contenedor.servicioAutenticacion.completarPerfil(
                    pendiente, estado.nombre, estado.telefono, estado.direccion, estado.aceptaPrivacidad
                )
                contenedor.abrirSesion(sesion)
            } catch (e: VetChartException) {
                estado = estado.copy(cargando = false, mensajeError = e.message)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Bitacora.error("No se pudo completar el perfil", e)
                estado = estado.copy(cargando = false, mensajeError = "No se pudo guardar el perfil. Intente de nuevo.")
            }
        }
    }

    /** Si el usuario no quiere completar el perfil, se cierra la sesión de Google. */
    fun cancelar() {
        contenedor.cerrarSesion()
    }
}

@Composable
fun PantallaCompletarPerfil(onCancelar: () -> Unit) {
    val viewModel = vetViewModel { CompletarPerfilViewModel(it) }
    val estado = viewModel.estado
    val enfoque = LocalFocusManager.current

    PantallaBase(
        titulo = "Completar perfil",
        onAtras = {
            viewModel.cancelar()
            onCancelar()
        },
        conBarraInferior = false
    ) { relleno ->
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
                "Su cuenta de Google se verificó con Firebase. Para terminar, indique cómo podemos contactarle.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            CampoTexto(
                valor = estado.correo,
                onCambio = {},
                etiqueta = "Correo de Google",
                icono = Icons.Filled.Email,
                soloLectura = true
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
                valor = estado.direccion,
                onCambio = viewModel::cambiarDireccion,
                etiqueta = "Dirección",
                error = estado.errorDireccion,
                icono = Icons.Filled.Home,
                capitalizacion = KeyboardCapitalization.Sentences,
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
            estado.errorPrivacidad?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            estado.mensajeError?.let { MensajeError(it) }
            BotonPrincipal(
                texto = "Guardar y continuar",
                cargando = estado.cargando,
                onClick = {
                    enfoque.clearFocus()
                    viewModel.guardar()
                },
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}
