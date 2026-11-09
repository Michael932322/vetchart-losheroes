package com.vetsolutions.vetchart.servicio

import com.vetsolutions.vetchart.modelo.Persona

/*
 * Contratos de la autenticación (Avance 2).
 *
 * ServicioAutenticacion conserva las reglas del negocio (validaciones, bloqueo
 * por intentos, consentimiento de privacidad, rol de cliente en el registro) y
 * delega en estas interfaces el "dónde": Firebase Authentication y Firestore en
 * la app, o implementaciones en memoria en las pruebas unitarias.
 */

/** Cuenta autenticada en el proveedor de identidad (Firebase Authentication). */
data class CuentaExterna(
    val uid: String,
    val correo: String,
    val nombre: String,
    val esGoogle: Boolean = false
)

/** Operaciones de identidad: quién es el usuario y cómo demuestra que lo es. */
interface ProveedorIdentidad {
    /** Cuenta con sesión abierta en el proveedor (Firebase la conserva entre reinicios). */
    val cuentaActual: CuentaExterna?

    /** Devuelve el UID o lanza CredencialesInvalidasException. */
    suspend fun iniciarSesion(correo: String, contrasena: String): String

    /** Crea la cuenta, deja la sesión abierta y devuelve el UID. */
    suspend fun crearCuenta(correo: String, contrasena: String): String

    /** Intercambia el token de Google por una sesión de Firebase. */
    suspend fun iniciarSesionGoogle(idToken: String): CuentaExterna

    suspend fun enviarRecuperacion(correo: String)

    /** Revierte una cuenta recién creada si no se pudo guardar su perfil. */
    suspend fun eliminarCuentaActual()

    fun cerrarSesion()
}

/** Perfiles de usuario (colección `usuarios` de Firestore): nombre, teléfono y rol. */
interface RepositorioPerfiles {
    suspend fun obtener(uid: String): Persona?

    /** Guarda el perfil nuevo junto con la fecha del consentimiento de privacidad. */
    suspend fun crear(persona: Persona)
}

/** Resultado de un acceso que puede necesitar completar el perfil (Google). */
sealed interface ResultadoAcceso {
    data class Listo(val sesion: Sesion) : ResultadoAcceso
    data class PerfilPendiente(val cuenta: CuentaExterna) : ResultadoAcceso
}
