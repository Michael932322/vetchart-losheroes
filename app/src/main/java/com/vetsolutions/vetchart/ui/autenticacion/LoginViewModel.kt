package com.vetsolutions.vetchart.ui.autenticacion

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vetsolutions.vetchart.datos.ContenedorApp
import com.vetsolutions.vetchart.excepciones.InicioCanceladoException
import com.vetsolutions.vetchart.excepciones.VetChartException
import com.vetsolutions.vetchart.servicio.ResultadoAcceso
import com.vetsolutions.vetchart.util.Bitacora
import com.vetsolutions.vetchart.util.ReglasFormulario
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Estado inmutable de la pantalla de inicio de sesión. */
data class EstadoLogin(
    val correo: String = "",
    val contrasena: String = "",
    val mostrarErrores: Boolean = false,
    val cargando: Boolean = false,
    val cargandoGoogle: Boolean = false,
    val mensajeError: String? = null,
    val mensajeInfo: String? = null,
    val progresoDemo: String? = null
) {
    val errorCorreo: String? get() = if (mostrarErrores) ReglasFormulario.correo(correo) else null
    val errorContrasena: String? get() = if (mostrarErrores) ReglasFormulario.contrasenaLogin(contrasena) else null
    val esValido: Boolean
        get() = ReglasFormulario.correo(correo) == null && ReglasFormulario.contrasenaLogin(contrasena) == null
    val ocupado: Boolean get() = cargando || cargandoGoogle || progresoDemo != null
}

/**
 * Controlador de la pantalla de inicio de sesión. Recibe los eventos de la
 * interfaz (escritura, botones), valida y actualiza [estado]; la pantalla solo
 * dibuja ese estado (flujo unidireccional de datos).
 *
 * Avance 2: las llamadas van a Firebase Authentication. Son funciones suspend
 * que no bloquean el hilo principal, por eso ya no se simula la latencia.
 */
class LoginViewModel(private val contenedor: ContenedorApp) : ViewModel() {

    var estado by mutableStateOf(EstadoLogin())
        private set

    /** El botón para preparar los datos de demostración solo existe con Firebase. */
    val puedePrepararDemo: Boolean get() = contenedor.preparadorDemo != null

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
        if (estado.ocupado) return
        estado = estado.copy(mostrarErrores = true, mensajeError = null)
        if (!estado.esValido) return

        viewModelScope.launch {
            estado = estado.copy(cargando = true)
            try {
                val sesion = contenedor.servicioAutenticacion.iniciarSesion(estado.correo, estado.contrasena)
                estado = EstadoLogin()
                contenedor.abrirSesion(sesion) // la navegación reacciona a este cambio
            } catch (e: VetChartException) {
                estado = estado.copy(cargando = false, mensajeError = e.message)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Bitacora.error("Error inesperado al iniciar sesión", e)
                estado = estado.copy(cargando = false, mensajeError = "Ocurrió un error inesperado. Intente de nuevo.")
            }
        }
    }

    /**
     * Inicio con Google: la pantalla obtiene el token con Credential Manager
     * ([obtenerToken]) y Firebase lo cambia por una sesión. Si es la primera vez,
     * la navegación lleva a completar el perfil.
     */
    fun iniciarSesionGoogle(obtenerToken: suspend () -> String) {
        if (estado.ocupado) return
        viewModelScope.launch {
            estado = estado.copy(cargandoGoogle = true, mensajeError = null)
            try {
                val token = obtenerToken()
                when (val resultado = contenedor.servicioAutenticacion.iniciarSesionGoogle(token)) {
                    is ResultadoAcceso.Listo -> {
                        estado = EstadoLogin()
                        contenedor.abrirSesion(resultado.sesion)
                    }
                    is ResultadoAcceso.PerfilPendiente -> {
                        estado = estado.copy(cargandoGoogle = false)
                        contenedor.marcarPerfilPendiente(resultado.cuenta)
                    }
                }
            } catch (e: InicioCanceladoException) {
                estado = estado.copy(cargandoGoogle = false)
            } catch (e: VetChartException) {
                estado = estado.copy(cargandoGoogle = false, mensajeError = e.message)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Bitacora.error("Error inesperado con Google", e)
                estado = estado.copy(cargandoGoogle = false, mensajeError = "No se pudo iniciar sesión con Google.")
            }
        }
    }

    /** Devuelve el mensaje de error del correo, o null si se envió la solicitud. */
    fun solicitarRecuperacion(correo: String): String? {
        val error = ReglasFormulario.correo(correo)
        if (error != null) return error
        viewModelScope.launch {
            val mensaje = try {
                contenedor.servicioAutenticacion.solicitarRecuperacion(correo)
            } catch (e: VetChartException) {
                e.message
            }
            estado = estado.copy(mensajeInfo = mensaje)
        }
        return null
    }

    /** Crea en Firebase las cuentas y los datos de prueba (defensa y video). */
    fun prepararDemo() {
        val preparador = contenedor.preparadorDemo ?: return
        if (estado.ocupado) return
        viewModelScope.launch {
            estado = estado.copy(progresoDemo = "Conectando con Firebase…", mensajeError = null)
            try {
                val resumen = preparador.preparar { paso -> estado = estado.copy(progresoDemo = paso) }
                estado = estado.copy(progresoDemo = null, mensajeInfo = resumen)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Bitacora.error("No se pudieron preparar los datos de demostración", e)
                estado = estado.copy(
                    progresoDemo = null,
                    mensajeError = "No se pudieron preparar los datos: ${e.localizedMessage ?: "error desconocido"}. " +
                        "Revise que publicó las reglas de firestore.rules y que hay conexión."
                )
            }
        }
    }

    fun mensajeInfoMostrado() {
        estado = estado.copy(mensajeInfo = null)
    }
}
