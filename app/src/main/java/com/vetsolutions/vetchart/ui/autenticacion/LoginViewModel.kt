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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Estado inmutable de la pantalla de inicio de sesión. */
data class EstadoLogin(
    val correo: String = "",
    val contrasena: String = "",
    val mostrarErrores: Boolean = false,
    val cargando: Boolean = false,
    val mensajeError: String? = null,
    val mensajeInfo: String? = null
) {
    val errorCorreo: String? get() = if (mostrarErrores) ReglasFormulario.correo(correo) else null
    val errorContrasena: String? get() = if (mostrarErrores) ReglasFormulario.contrasenaLogin(contrasena) else null
    val esValido: Boolean
        get() = ReglasFormulario.correo(correo) == null && ReglasFormulario.contrasenaLogin(contrasena) == null
}

/**
 * Controlador de la pantalla de inicio de sesión. Recibe los eventos de la
 * interfaz (escritura, botones), valida y actualiza [estado]; la pantalla solo
 * dibuja ese estado (flujo unidireccional de datos).
 */
class LoginViewModel(private val contenedor: ContenedorApp) : ViewModel() {

    var estado by mutableStateOf(EstadoLogin())
        private set

    fun cambiarCorreo(valor: String) {
        estado = estado.copy(correo = valor.trim(), mensajeError = null)
    }

    fun cambiarContrasena(valor: String) {
        estado = estado.copy(contrasena = valor, mensajeError = null)
    }

    /** Rellena el formulario con una cuenta de prueba (útil para la demostración). */
    fun usarCuentaDePrueba(correo: String, contrasena: String) {
        estado = EstadoLogin(correo = correo, contrasena = contrasena)
    }

    fun iniciarSesion() {
        if (estado.cargando) return
        estado = estado.copy(mostrarErrores = true, mensajeError = null)
        if (!estado.esValido) return

        viewModelScope.launch {
            estado = estado.copy(cargando = true)
            try {
                // Simula la latencia de red que tendrá Firebase Authentication.
                delay(500)
                val sesion = withContext(Dispatchers.Default) {
                    contenedor.servicioAutenticacion.iniciarSesion(estado.correo, estado.contrasena)
                }
                estado = EstadoLogin()
                contenedor.abrirSesion(sesion) // la navegación reacciona a este cambio
            } catch (e: VetChartException) {
                estado = estado.copy(cargando = false, mensajeError = e.message)
            } catch (e: Exception) {
                Bitacora.error("Error inesperado al iniciar sesión", e)
                estado = estado.copy(cargando = false, mensajeError = "Ocurrió un error inesperado. Intente de nuevo.")
            }
        }
    }

    /** Devuelve el mensaje de error del correo, o null si se envió la solicitud. */
    fun solicitarRecuperacion(correo: String): String? {
        val error = ReglasFormulario.correo(correo)
        if (error != null) return error
        estado = estado.copy(mensajeInfo = contenedor.servicioAutenticacion.solicitarRecuperacion(correo))
        return null
    }

    fun mensajeInfoMostrado() {
        estado = estado.copy(mensajeInfo = null)
    }
}
