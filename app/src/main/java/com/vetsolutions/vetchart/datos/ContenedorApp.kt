package com.vetsolutions.vetchart.datos

import com.vetsolutions.vetchart.excepciones.OperacionNoPermitidaException
import com.vetsolutions.vetchart.repositorio.AlmacenDatos
import com.vetsolutions.vetchart.servicio.ServicioAutenticacion
import com.vetsolutions.vetchart.servicio.ServicioCitas
import com.vetsolutions.vetchart.servicio.ServicioClinico
import com.vetsolutions.vetchart.servicio.ServicioGestion
import com.vetsolutions.vetchart.servicio.ServicioReportes
import com.vetsolutions.vetchart.servicio.Sesion
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Contenedor de dependencias de la aplicación (inyección manual).
 *
 * Crea una sola vez el almacén de datos y los servicios de la Etapa 2 y los
 * comparte con todos los ViewModels. También guarda la sesión activa como un
 * [StateFlow], de modo que la navegación reaccione sola cuando el usuario
 * inicia o cierra sesión.
 */
class ContenedorApp(cargarDatosDePrueba: Boolean = true) {

    val datos = AlmacenDatos().also { if (cargarDatosDePrueba) DatosIniciales.cargar(it) }

    val servicioCitas = ServicioCitas(datos)
    val servicioClinico = ServicioClinico(datos, servicioCitas)
    val servicioGestion = ServicioGestion(datos)
    val servicioReportes = ServicioReportes(datos)
    val servicioAutenticacion = ServicioAutenticacion(datos)

    private val _sesion = MutableStateFlow<Sesion?>(null)
    val sesion: StateFlow<Sesion?> = _sesion.asStateFlow()

    /**
     * Contador que aumenta con cada cambio en los datos. Los ViewModels lo
     * observan para recargar sus listas (actualización dinámica, Etapa 2).
     */
    private val _cambios = MutableStateFlow(0)
    val cambios: StateFlow<Int> = _cambios.asStateFlow()

    fun abrirSesion(sesion: Sesion) {
        _sesion.value = sesion
    }

    fun cerrarSesion() {
        _sesion.value = null
    }

    fun notificarCambio() {
        _cambios.update { it + 1 }
    }

    fun sesionActual(): Sesion =
        _sesion.value ?: throw OperacionNoPermitidaException("continuar sin iniciar sesión", "Invitado")
}
