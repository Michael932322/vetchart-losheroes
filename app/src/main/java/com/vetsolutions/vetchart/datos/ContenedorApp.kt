package com.vetsolutions.vetchart.datos

import com.vetsolutions.vetchart.datos.local.IdentidadLocal
import com.vetsolutions.vetchart.datos.local.PerfilesLocales
import com.vetsolutions.vetchart.excepciones.OperacionNoPermitidaException
import com.vetsolutions.vetchart.modelo.Persona
import com.vetsolutions.vetchart.modelo.Rol
import com.vetsolutions.vetchart.repositorio.AlmacenDatos
import com.vetsolutions.vetchart.servicio.CuentaExterna
import com.vetsolutions.vetchart.servicio.ProveedorIdentidad
import com.vetsolutions.vetchart.servicio.RepositorioPerfiles
import com.vetsolutions.vetchart.servicio.ResultadoAcceso
import com.vetsolutions.vetchart.servicio.ServicioAutenticacion
import com.vetsolutions.vetchart.servicio.ServicioCitas
import com.vetsolutions.vetchart.servicio.ServicioClinico
import com.vetsolutions.vetchart.servicio.ServicioGestion
import com.vetsolutions.vetchart.servicio.ServicioReportes
import com.vetsolutions.vetchart.servicio.Sesion
import com.vetsolutions.vetchart.util.Bitacora
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.Duration

/** Prepara las cuentas y datos de demostración en Firebase (solo existe en modo nube). */
fun interface PreparadorDemostracion {
    suspend fun preparar(progreso: (String) -> Unit): String
}

/**
 * Contenedor de dependencias de la aplicación (inyección manual).
 *
 * Crea una sola vez el almacén de datos y los servicios de la Etapa 2 y los
 * comparte con todos los ViewModels. Guarda la sesión activa como un
 * [StateFlow], de modo que la navegación reaccione sola cuando el usuario
 * inicia o cierra sesión.
 *
 * Avance 2: recibe por constructor la identidad (Firebase Authentication), los
 * perfiles (Firestore) y la sincronización en tiempo real. Los valores por
 * defecto son versiones en memoria, que usan las pruebas unitarias.
 */
class ContenedorApp(
    val datos: AlmacenDatos = AlmacenDatos(),
    identidad: ProveedorIdentidad = IdentidadLocal(datos),
    perfiles: RepositorioPerfiles = PerfilesLocales(datos),
    val sincronizacion: Sincronizacion = SincronizacionLocal(datos),
    cargarDatosDePrueba: Boolean = true,
    restaurandoAlIniciar: Boolean = false,
    val preparadorDemo: PreparadorDemostracion? = null
) : OyenteSincronizacion {

    init {
        if (cargarDatosDePrueba) DatosIniciales.cargar(datos)
    }

    val servicioCitas = ServicioCitas(datos)
    val servicioClinico = ServicioClinico(datos, servicioCitas)
    val servicioGestion = ServicioGestion(datos)
    val servicioReportes = ServicioReportes(datos)
    val servicioAutenticacion = ServicioAutenticacion(identidad, perfiles)

    private val _sesion = MutableStateFlow<Sesion?>(null)
    val sesion: StateFlow<Sesion?> = _sesion.asStateFlow()

    /** true mientras se recupera la sesión que Firebase recuerda al abrir la app. */
    private val _inicializando = MutableStateFlow(restaurandoAlIniciar)
    val inicializando: StateFlow<Boolean> = _inicializando.asStateFlow()

    /** Cuenta de Google que entró por primera vez y debe completar su perfil. */
    private val _perfilPendiente = MutableStateFlow<CuentaExterna?>(null)
    val perfilPendiente: StateFlow<CuentaExterna?> = _perfilPendiente.asStateFlow()

    /** Mensajes globales (errores de sincronización, cierre de sesión forzado). */
    private val _avisos = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val avisos: SharedFlow<String> = _avisos.asSharedFlow()

    /**
     * Contador que aumenta con cada cambio en los datos. Los ViewModels lo
     * observan para recargar sus listas (actualización dinámica, Etapa 2). En
     * el Avance 2 también aumenta cuando Firestore envía cambios en tiempo real.
     */
    private val _cambios = MutableStateFlow(0)
    val cambios: StateFlow<Int> = _cambios.asStateFlow()

    private var ultimaInteraccion: Long = System.currentTimeMillis()

    fun abrirSesion(sesion: Sesion) {
        _perfilPendiente.value = null
        _sesion.value = sesion
        sincronizacion.iniciar(sesion, this)
        registrarInteraccion()
        notificarCambio()
    }

    /** Cierra la sesión en Firebase, detiene la escucha y vacía la caché local. */
    fun cerrarSesion(motivo: String? = null) {
        _sesion.value?.let { Bitacora.info("Cierre de sesión de ${it.usuario.id}") }
        sincronizacion.detener()
        servicioAutenticacion.cerrarSesion()
        _perfilPendiente.value = null
        _sesion.value = null
        motivo?.let { _avisos.tryEmit(it) }
        notificarCambio()
    }

    fun marcarPerfilPendiente(cuenta: CuentaExterna) {
        _perfilPendiente.value = cuenta
    }

    /** Recupera la sesión guardada por Firebase al abrir la aplicación. */
    suspend fun restaurarSesion() {
        _inicializando.value = true
        try {
            when (val resultado = servicioAutenticacion.restaurarSesion()) {
                is ResultadoAcceso.Listo -> abrirSesion(resultado.sesion)
                is ResultadoAcceso.PerfilPendiente -> marcarPerfilPendiente(resultado.cuenta)
                null -> Unit
            }
        } catch (e: Exception) {
            Bitacora.error("No se pudo restaurar la sesión", e)
        } finally {
            _inicializando.value = false
        }
    }

    fun notificarCambio() {
        _cambios.update { it + 1 }
    }

    fun avisar(mensaje: String) {
        _avisos.tryEmit(mensaje)
    }

    fun sesionActual(): Sesion =
        _sesion.value ?: throw OperacionNoPermitidaException("continuar sin iniciar sesión", "Invitado")

    // ---------- Cierre por inactividad (protección de datos, Etapa 1) ----------

    fun registrarInteraccion() {
        ultimaInteraccion = System.currentTimeMillis()
    }

    /** Cierra la sesión del personal tras 15 minutos sin uso (Etapa 1, protección de datos clínicos). */
    fun verificarInactividad(limite: Duration = Duration.ofMinutes(15)) {
        val sesion = _sesion.value ?: return
        if (sesion.rol == Rol.CLIENTE) return
        if (System.currentTimeMillis() - ultimaInteraccion > limite.toMillis()) {
            cerrarSesion("Por seguridad, la sesión se cerró tras ${limite.toMinutes()} minutos de inactividad.")
        }
    }

    // ---------- OyenteSincronizacion ----------

    override fun datosActualizados() = notificarCambio()

    /**
     * El perfil propio cambió en Firestore: si un administrador desactivó la
     * cuenta o le cambió el rol, la sesión se cierra en ese momento; si solo
     * cambiaron datos de contacto, se actualiza la sesión.
     */
    override fun perfilActualizado(persona: Persona?) {
        val actual = _sesion.value ?: return
        when {
            persona == null || !persona.activo ->
                cerrarSesion("Su cuenta fue desactivada. Comuníquese con la veterinaria.")
            persona.rol != actual.rol ->
                cerrarSesion("Su rol cambió a ${persona.rol.etiqueta}. Inicie sesión de nuevo.")
            else -> _sesion.value = Sesion(persona)
        }
    }

    override fun error(mensaje: String) {
        _avisos.tryEmit(mensaje)
    }
}
