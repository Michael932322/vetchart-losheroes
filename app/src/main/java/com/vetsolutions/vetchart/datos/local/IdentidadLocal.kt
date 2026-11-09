package com.vetsolutions.vetchart.datos.local

import com.vetsolutions.vetchart.excepciones.AutenticacionException
import com.vetsolutions.vetchart.excepciones.CredencialesInvalidasException
import com.vetsolutions.vetchart.excepciones.DatosInvalidosException
import com.vetsolutions.vetchart.modelo.Persona
import com.vetsolutions.vetchart.repositorio.AlmacenDatos
import com.vetsolutions.vetchart.servicio.CuentaExterna
import com.vetsolutions.vetchart.servicio.ProveedorIdentidad
import com.vetsolutions.vetchart.servicio.RepositorioPerfiles
import java.security.MessageDigest

/**
 * Proveedor de identidad en memoria, equivalente al de la Etapa 3. Se usa en las
 * pruebas unitarias, que deben ejecutarse sin conexión y sin un proyecto de
 * Firebase. Las cuentas de [com.vetsolutions.vetchart.datos.DatosIniciales]
 * conservan su contraseña cifrada en la clase Persona.
 */
class IdentidadLocal(private val datos: AlmacenDatos) : ProveedorIdentidad {

    private val clavesNuevas = mutableMapOf<String, String>()
    private var uid: String? = null

    override val cuentaActual: CuentaExterna?
        get() = uid?.let { id ->
            val persona = datos.personas.buscar(id)
            CuentaExterna(id, persona?.correo.orEmpty(), persona?.nombre.orEmpty())
        }

    override suspend fun iniciarSesion(correo: String, contrasena: String): String {
        val persona = datos.personas.porCorreo(correo) ?: throw CredencialesInvalidasException()
        val valida = clavesNuevas[persona.id]?.let { it == cifrar(contrasena) } ?: persona.autenticar(contrasena)
        if (!valida) throw CredencialesInvalidasException()
        uid = persona.id
        return persona.id
    }

    override suspend fun crearCuenta(correo: String, contrasena: String): String {
        if (datos.personas.porCorreo(correo) != null) {
            throw DatosInvalidosException("correo", "ya está registrado; inicie sesión o recupere su contraseña")
        }
        val id = datos.personas.siguienteId()
        clavesNuevas[id] = cifrar(contrasena)
        uid = id
        return id
    }

    override suspend fun iniciarSesionGoogle(idToken: String): CuentaExterna =
        throw AutenticacionException("El inicio con Google requiere Firebase.")

    override suspend fun enviarRecuperacion(correo: String) = Unit

    override suspend fun eliminarCuentaActual() {
        uid?.let { clavesNuevas.remove(it) }
        uid = null
    }

    override fun cerrarSesion() {
        uid = null
    }

    private fun cifrar(valor: String): String =
        MessageDigest.getInstance("SHA-256").digest(valor.toByteArray()).joinToString("") { "%02x".format(it) }
}

/** Perfiles guardados en el mismo almacén en memoria. */
class PerfilesLocales(private val datos: AlmacenDatos) : RepositorioPerfiles {
    override suspend fun obtener(uid: String): Persona? = datos.personas.buscar(uid)

    override suspend fun crear(persona: Persona) {
        datos.personas.crear(persona)
    }
}
