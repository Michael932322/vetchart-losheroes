package com.vetsolutions.vetchart.servicio

import com.vetsolutions.vetchart.excepciones.AutenticacionException
import com.vetsolutions.vetchart.excepciones.DatosInvalidosException
import com.vetsolutions.vetchart.modelo.Cliente
import com.vetsolutions.vetchart.repositorio.AlmacenDatos
import com.vetsolutions.vetchart.util.Bitacora
import com.vetsolutions.vetchart.util.Validaciones
import java.time.Duration
import java.time.LocalDateTime

/**
 * AUTENTICACIÓN (Etapa 3): inicio de sesión, registro público de clientes y
 * solicitud de recuperación de contraseña.
 *
 * En esta primera entrega Android los usuarios viven en memoria, igual que en la
 * Etapa 2. La interfaz gráfica solo conoce los métodos de esta clase, de modo que
 * en la siguiente entrega bastará con cambiar su implementación por llamadas a
 * Firebase Authentication sin tocar las pantallas.
 */
class ServicioAutenticacion(
    private val datos: AlmacenDatos,
    private val reloj: () -> LocalDateTime = LocalDateTime::now
) {

    companion object {
        const val INTENTOS_PERMITIDOS = 5
        val DURACION_BLOQUEO: Duration = Duration.ofMinutes(5)
    }

    private class RegistroIntentos(var fallidos: Int = 0, var bloqueadoHasta: LocalDateTime? = null)

    private val intentos = mutableMapOf<String, RegistroIntentos>()

    fun iniciarSesion(correo: String, contrasena: String): Sesion {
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

        val persona = datos.personas.porCorreo(correoLimpio)
        if (persona == null || !persona.autenticar(contrasena)) {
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
        if (!persona.activo) {
            throw AutenticacionException("La cuenta está desactivada. Comuníquese con la veterinaria.")
        }

        intentos.remove(correoLimpio)
        Bitacora.info("Inicio de sesión de ${persona.id} (${persona.rol.etiqueta})")
        return Sesion(persona)
    }

    /**
     * Registro público: cualquier persona puede crear una cuenta, pero siempre con
     * el rol de cliente. Los roles de personal solo los asigna un administrador
     * (Tabla 3 de la Etapa 1).
     */
    fun registrarCliente(
        nombre: String,
        telefono: String,
        correo: String,
        contrasena: String,
        confirmacion: String,
        direccion: String,
        aceptaPrivacidad: Boolean
    ): Cliente {
        Validaciones.contrasenaSegura(contrasena)
        if (contrasena != confirmacion) {
            throw DatosInvalidosException("confirmación", "las contraseñas no coinciden")
        }
        if (!aceptaPrivacidad) {
            throw DatosInvalidosException("aviso de privacidad", "debe aceptarlo para crear la cuenta")
        }
        val correoLimpio = Validaciones.correo(correo)
        if (datos.personas.porCorreo(correoLimpio) != null) {
            throw DatosInvalidosException("correo", "ya está registrado; inicie sesión o recupere su contraseña")
        }
        val cliente = Cliente(
            id = datos.personas.siguienteId(),
            nombre = nombre,
            telefono = telefono,
            correo = correoLimpio,
            contrasena = contrasena,
            direccion = direccion
        )
        datos.personas.crear(cliente)
        Bitacora.info("Registro público de cliente ${cliente.id} con consentimiento de privacidad")
        return cliente
    }

    /**
     * Simula el envío del enlace de recuperación. Responde lo mismo exista o no
     * el correo, para no revelar qué cuentas están registradas.
     */
    fun solicitarRecuperacion(correo: String): String {
        val correoLimpio = Validaciones.correo(correo)
        val existe = datos.personas.porCorreo(correoLimpio) != null
        Bitacora.info("Solicitud de recuperación para $correoLimpio (registrado: $existe)")
        return "Si $correoLimpio está registrado, recibirá un enlace para restablecer su contraseña."
    }
}
