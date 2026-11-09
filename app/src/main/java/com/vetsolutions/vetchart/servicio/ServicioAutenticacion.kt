package com.vetsolutions.vetchart.servicio

import com.vetsolutions.vetchart.excepciones.AutenticacionException
import com.vetsolutions.vetchart.excepciones.CredencialesInvalidasException
import com.vetsolutions.vetchart.excepciones.DatosInvalidosException
import com.vetsolutions.vetchart.excepciones.VetChartException
import com.vetsolutions.vetchart.modelo.Cliente
import com.vetsolutions.vetchart.util.Bitacora
import com.vetsolutions.vetchart.util.Validaciones
import kotlinx.coroutines.CancellationException
import java.time.Duration
import java.time.LocalDateTime

/**
 * AUTENTICACIÓN.
 *
 * Etapa 3: los usuarios vivían en memoria. Avance 2: la identidad la gestiona
 * Firebase Authentication (correo/contraseña y Google) y el perfil con el rol se
 * guarda en Firestore. Esta clase conserva las reglas del negocio y no conoce
 * Firebase: recibe un [ProveedorIdentidad] y un [RepositorioPerfiles]. Por eso
 * las pantallas no cambiaron y las pruebas unitarias usan versiones en memoria.
 */
class ServicioAutenticacion(
    private val identidad: ProveedorIdentidad,
    private val perfiles: RepositorioPerfiles,
    private val reloj: () -> LocalDateTime = LocalDateTime::now
) {

    companion object {
        const val INTENTOS_PERMITIDOS = 5
        val DURACION_BLOQUEO: Duration = Duration.ofMinutes(5)
    }

    private class RegistroIntentos(var fallidos: Int = 0, var bloqueadoHasta: LocalDateTime? = null)

    private val intentos = mutableMapOf<String, RegistroIntentos>()

    /**
     * Inicio de sesión con correo y contraseña. Firebase ya limita los intentos
     * desde el servidor; además se mantiene el bloqueo local de la Etapa 3 para
     * dar un mensaje claro al usuario.
     */
    suspend fun iniciarSesion(correo: String, contrasena: String): Sesion {
        val correoLimpio = Validaciones.correo(correo)
        if (contrasena.isBlank()) throw DatosInvalidosException("contraseña", "no puede quedar vacía")

        val registro = intentos.getOrPut(correoLimpio) { RegistroIntentos() }
        val ahora = reloj()
        registro.bloqueadoHasta?.let { hasta ->
            if (ahora.isBefore(hasta)) {
                val minutos = Duration.between(ahora, hasta).toMinutes() + 1
                throw AutenticacionException(
                    "La cuenta está bloqueada temporalmente por intentos fallidos. Intente de nuevo en $minutos minuto(s)."
                )
            }
            registro.bloqueadoHasta = null
            registro.fallidos = 0
        }

        val uid = try {
            identidad.iniciarSesion(correoLimpio, contrasena)
        } catch (e: CredencialesInvalidasException) {
            registro.fallidos++
            Bitacora.advertencia("Inicio de sesión fallido para $correoLimpio (intento ${registro.fallidos})")
            if (registro.fallidos >= INTENTOS_PERMITIDOS) {
                registro.bloqueadoHasta = ahora.plus(DURACION_BLOQUEO)
                throw AutenticacionException(
                    "Demasiados intentos fallidos. La cuenta se bloqueó por ${DURACION_BLOQUEO.toMinutes()} minutos."
                )
            }
            val restantes = INTENTOS_PERMITIDOS - registro.fallidos
            // Mensaje genérico: no se revela si el correo existe o no.
            throw AutenticacionException("Correo o contraseña incorrectos. Le quedan $restantes intento(s).")
        }

        intentos.remove(correoLimpio)
        val sesion = abrirConPerfil(uid)
            ?: run {
                identidad.cerrarSesion()
                throw AutenticacionException("La cuenta existe pero no tiene perfil en VetChart. Comuníquese con la veterinaria.")
            }
        Bitacora.info("Inicio de sesión de ${sesion.usuario.id} (${sesion.rol.etiqueta})")
        return sesion
    }

    /**
     * Registro público: crea la cuenta en Firebase Authentication y el perfil en
     * Firestore, siempre con el rol de cliente (Tabla 3 de la Etapa 1). Si el
     * perfil no se puede guardar, la cuenta se elimina para no dejarla a medias.
     */
    suspend fun registrarCliente(
        nombre: String,
        telefono: String,
        correo: String,
        contrasena: String,
        confirmacion: String,
        direccion: String,
        aceptaPrivacidad: Boolean
    ): Sesion {
        Validaciones.contrasenaSegura(contrasena)
        if (contrasena != confirmacion) {
            throw DatosInvalidosException("confirmación", "las contraseñas no coinciden")
        }
        if (!aceptaPrivacidad) {
            throw DatosInvalidosException("aviso de privacidad", "debe aceptarlo para crear la cuenta")
        }
        val correoLimpio = Validaciones.correo(correo)
        // Se valida el perfil completo ANTES de crear la cuenta en Firebase.
        Cliente("validacion", nombre, telefono, correoLimpio, "", direccion)

        val uid = identidad.crearCuenta(correoLimpio, contrasena)
        val cliente = Cliente(uid, nombre, telefono, correoLimpio, "", direccion)
        guardarPerfilORevertir(cliente)
        Bitacora.info("Registro de cliente $uid con consentimiento de privacidad")
        return Sesion(cliente)
    }

    /**
     * Inicio con Google. Si es la primera vez, el usuario todavía no tiene perfil
     * (teléfono, dirección y consentimiento): se devuelve [ResultadoAcceso.PerfilPendiente].
     */
    suspend fun iniciarSesionGoogle(idToken: String): ResultadoAcceso {
        val cuenta = identidad.iniciarSesionGoogle(idToken)
        val sesion = abrirConPerfil(cuenta.uid)
        Bitacora.info("Inicio de sesión con Google de ${cuenta.uid} (perfil ${if (sesion == null) "pendiente" else "existente"})")
        return if (sesion == null) ResultadoAcceso.PerfilPendiente(cuenta) else ResultadoAcceso.Listo(sesion)
    }

    /** Crea el perfil de cliente de una cuenta de Google que entra por primera vez. */
    suspend fun completarPerfil(
        cuenta: CuentaExterna,
        nombre: String,
        telefono: String,
        direccion: String,
        aceptaPrivacidad: Boolean
    ): Sesion {
        if (!aceptaPrivacidad) {
            throw DatosInvalidosException("aviso de privacidad", "debe aceptarlo para crear la cuenta")
        }
        val cliente = Cliente(cuenta.uid, nombre, telefono, Validaciones.correo(cuenta.correo), "", direccion)
        perfiles.crear(cliente)
        Bitacora.info("Perfil completado para la cuenta de Google ${cuenta.uid}")
        return Sesion(cliente)
    }

    /**
     * Al abrir la app: Firebase recuerda la sesión, así que si hay una cuenta
     * activa se carga su perfil y se entra directamente al menú principal.
     */
    suspend fun restaurarSesion(): ResultadoAcceso? {
        val cuenta = identidad.cuentaActual ?: return null
        return try {
            val sesion = abrirConPerfil(cuenta.uid)
            if (sesion == null) ResultadoAcceso.PerfilPendiente(cuenta) else ResultadoAcceso.Listo(sesion)
        } catch (e: VetChartException) {
            Bitacora.advertencia("No se pudo restaurar la sesión de ${cuenta.uid}: ${e.message}")
            identidad.cerrarSesion()
            null
        }
    }

    /** Responde lo mismo exista o no el correo, para no revelar qué cuentas existen. */
    suspend fun solicitarRecuperacion(correo: String): String {
        val correoLimpio = Validaciones.correo(correo)
        try {
            identidad.enviarRecuperacion(correoLimpio)
        } catch (e: CredencialesInvalidasException) {
            // Correo no registrado: se responde igual.
        }
        Bitacora.info("Solicitud de recuperación para $correoLimpio")
        return "Si $correoLimpio está registrado, recibirá un enlace para restablecer su contraseña."
    }

    fun cerrarSesion() {
        identidad.cerrarSesion()
    }

    /** Carga el perfil del UID. Devuelve null si aún no existe; falla si está desactivado. */
    private suspend fun abrirConPerfil(uid: String): Sesion? {
        val persona = perfiles.obtener(uid) ?: return null
        if (!persona.activo) {
            identidad.cerrarSesion()
            throw AutenticacionException("La cuenta está desactivada. Comuníquese con la veterinaria.")
        }
        return Sesion(persona)
    }

    private suspend fun guardarPerfilORevertir(cliente: Cliente) {
        try {
            perfiles.crear(cliente)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            identidad.eliminarCuentaActual()
            if (e is VetChartException) throw e
            Bitacora.error("No se pudo guardar el perfil de ${cliente.id}", e)
            throw AutenticacionException("No se pudo crear el perfil. Revise su conexión e intente de nuevo.")
        }
    }
}
