package com.vetsolutions.vetchart.ui.autenticacion

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vetsolutions.vetchart.datos.ContenedorApp
import com.vetsolutions.vetchart.excepciones.VetChartException
import com.vetsolutions.vetchart.util.Bitacora
import com.vetsolutions.vetchart.util.ReglasFormulario
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

data class EstadoRegistro(
    val nombre: String = "",
    val telefono: String = "",
    val correo: String = "",
    val direccion: String = "",
    val contrasena: String = "",
    val confirmacion: String = "",
    val aceptaPrivacidad: Boolean = false,
    val mostrarErrores: Boolean = false,
    val cargando: Boolean = false,
    val mensajeError: String? = null
) {
    private fun siCorresponde(error: String?) = if (mostrarErrores) error else null

    val errorNombre get() = siCorresponde(ReglasFormulario.nombrePersona(nombre))
    val errorTelefono get() = siCorresponde(ReglasFormulario.telefono(telefono))
    val errorCorreo get() = siCorresponde(ReglasFormulario.correo(correo))
    val errorDireccion get() = siCorresponde(ReglasFormulario.direccion(direccion))
    val errorContrasena get() = siCorresponde(ReglasFormulario.contrasenaNueva(contrasena))
    val errorConfirmacion get() = siCorresponde(ReglasFormulario.confirmacion(contrasena, confirmacion))
    val errorPrivacidad get() = if (mostrarErrores && !aceptaPrivacidad) "Debe aceptar el aviso de privacidad." else null

    /** Puntaje de 0 a 4 para el indicador de seguridad de la contraseña. */
    val fuerzaContrasena: Int
        get() = listOf(
            contrasena.length >= 8,
            contrasena.any { it.isLetter() } && contrasena.any { it.isDigit() },
            contrasena.any { it.isUpperCase() } && contrasena.any { it.isLowerCase() },
            contrasena.length >= 12 || contrasena.any { !it.isLetterOrDigit() }
        ).count { it }

    val esValido: Boolean
        get() = listOf(
            ReglasFormulario.nombrePersona(nombre),
            ReglasFormulario.telefono(telefono),
            ReglasFormulario.correo(correo),
            ReglasFormulario.direccion(direccion),
            ReglasFormulario.contrasenaNueva(contrasena),
            ReglasFormulario.confirmacion(contrasena, confirmacion)
        ).all { it == null } && aceptaPrivacidad
}

class RegistroViewModel(private val contenedor: ContenedorApp) : ViewModel() {

    var estado by mutableStateOf(EstadoRegistro())
        private set

    fun cambiarNombre(valor: String) = actualizar { copy(nombre = valor.take(60)) }
    fun cambiarTelefono(valor: String) = actualizar { copy(telefono = ReglasFormulario.formatearTelefono(valor)) }
    fun cambiarCorreo(valor: String) = actualizar { copy(correo = valor.trim().take(80)) }
    fun cambiarDireccion(valor: String) = actualizar { copy(direccion = valor.take(120)) }
    fun cambiarContrasena(valor: String) = actualizar { copy(contrasena = valor.take(64)) }
    fun cambiarConfirmacion(valor: String) = actualizar { copy(confirmacion = valor.take(64)) }
    fun cambiarPrivacidad(valor: Boolean) = actualizar { copy(aceptaPrivacidad = valor) }

    private inline fun actualizar(cambio: EstadoRegistro.() -> EstadoRegistro) {
        estado = estado.cambio().copy(mensajeError = null)
    }

    fun registrar() {
        if (estado.cargando) return
        estado = estado.copy(mostrarErrores = true)
        if (!estado.esValido) {
            estado = estado.copy(mensajeError = "Revise los campos marcados en rojo.")
            return
        }
        viewModelScope.launch {
            estado = estado.copy(cargando = true)
            try {
                val datos = estado
                // Crea la cuenta en Firebase Authentication y el perfil en Firestore.
                val sesion = contenedor.servicioAutenticacion.registrarCliente(
                    nombre = datos.nombre,
                    telefono = datos.telefono,
                    correo = datos.correo,
                    contrasena = datos.contrasena,
                    confirmacion = datos.confirmacion,
                    direccion = datos.direccion,
                    aceptaPrivacidad = datos.aceptaPrivacidad
                )
                contenedor.abrirSesion(sesion) // inicia sesión con la cuenta nueva
            } catch (e: VetChartException) {
                estado = estado.copy(cargando = false, mensajeError = e.message)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Bitacora.error("Error inesperado en el registro", e)
                estado = estado.copy(cargando = false, mensajeError = "Ocurrió un error inesperado. Intente de nuevo.")
            }
        }
    }
}
