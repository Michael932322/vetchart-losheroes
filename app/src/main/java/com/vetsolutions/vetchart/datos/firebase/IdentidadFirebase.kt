package com.vetsolutions.vetchart.datos.firebase

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.vetsolutions.vetchart.excepciones.AutenticacionException
import com.vetsolutions.vetchart.excepciones.CredencialesInvalidasException
import com.vetsolutions.vetchart.excepciones.DatosInvalidosException
import com.vetsolutions.vetchart.modelo.Persona
import com.vetsolutions.vetchart.servicio.CuentaExterna
import com.vetsolutions.vetchart.servicio.ProveedorIdentidad
import com.vetsolutions.vetchart.servicio.RepositorioPerfiles
import com.vetsolutions.vetchart.util.Bitacora
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Proveedor de identidad con Firebase Authentication.
 *
 * Traduce las excepciones de Firebase a las excepciones propias del sistema,
 * para que las pantallas muestren mensajes en español y no revelen si un
 * correo existe (Firebase tiene activada la protección contra enumeración).
 */
class IdentidadFirebase(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val contexto: Context? = null
) : ProveedorIdentidad {

    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override val cuentaActual: CuentaExterna?
        get() = auth.currentUser?.let { usuario ->
            CuentaExterna(
                uid = usuario.uid,
                correo = usuario.email.orEmpty(),
                nombre = usuario.displayName.orEmpty(),
                esGoogle = usuario.providerData.any { it.providerId == GoogleAuthProvider.PROVIDER_ID }
            )
        }

    override suspend fun iniciarSesion(correo: String, contrasena: String): String = traducirErrores {
        val resultado = auth.signInWithEmailAndPassword(correo, contrasena).await()
        resultado.user?.uid ?: throw CredencialesInvalidasException()
    }

    override suspend fun crearCuenta(correo: String, contrasena: String): String = traducirErrores {
        val resultado = auth.createUserWithEmailAndPassword(correo, contrasena).await()
        resultado.user?.uid ?: throw AutenticacionException("Firebase no devolvió la cuenta creada.")
    }

    override suspend fun iniciarSesionGoogle(idToken: String): CuentaExterna = traducirErrores {
        val credencial = GoogleAuthProvider.getCredential(idToken, null)
        val usuario = auth.signInWithCredential(credencial).await().user
            ?: throw AutenticacionException("Firebase no devolvió la cuenta de Google.")
        CuentaExterna(usuario.uid, usuario.email.orEmpty(), usuario.displayName.orEmpty(), esGoogle = true)
    }

    override suspend fun enviarRecuperacion(correo: String) = traducirErrores {
        auth.sendPasswordResetEmail(correo).await()
        Unit
    }

    override suspend fun eliminarCuentaActual() {
        try {
            auth.currentUser?.delete()?.await()
        } catch (e: Exception) {
            Bitacora.error("No se pudo revertir la cuenta recién creada", e)
        } finally {
            auth.signOut()
        }
    }

    /**
     * Cierra la sesión de Firebase y, como recomienda la documentación de
     * Credential Manager, limpia el estado de la credencial de Google para que
     * el siguiente inicio vuelva a mostrar todas las cuentas.
     */
    override fun cerrarSesion() {
        auth.signOut()
        val app = contexto ?: return
        alcance.launch {
            try {
                CredentialManager.create(app).clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Bitacora.advertencia("No se pudo limpiar la credencial de Google: ${e.message}")
            }
        }
    }

    private suspend fun <T> traducirErrores(bloque: suspend () -> T): T = try {
        bloque()
    } catch (e: FirebaseAuthWeakPasswordException) {
        throw DatosInvalidosException("contraseña", e.reason ?: "es demasiado débil")
    } catch (e: FirebaseAuthInvalidCredentialsException) {
        if (e.errorCode == "ERROR_INVALID_EMAIL") {
            throw DatosInvalidosException("correo", "no tiene un formato válido")
        }
        throw CredencialesInvalidasException()
    } catch (e: FirebaseAuthInvalidUserException) {
        if (e.errorCode == "ERROR_USER_DISABLED") {
            throw AutenticacionException("La cuenta está deshabilitada en Firebase. Comuníquese con la veterinaria.")
        }
        throw CredencialesInvalidasException()
    } catch (e: FirebaseAuthUserCollisionException) {
        throw DatosInvalidosException("correo", "ya está registrado; inicie sesión o recupere su contraseña")
    } catch (e: FirebaseTooManyRequestsException) {
        throw AutenticacionException("Firebase bloqueó temporalmente los intentos desde este dispositivo. Espere unos minutos.")
    } catch (e: FirebaseNetworkException) {
        throw AutenticacionException("Sin conexión a internet. Revise la red e intente de nuevo.")
    } catch (e: FirebaseAuthException) {
        Bitacora.error("Error de Firebase Authentication (${e.errorCode})", e)
        throw AutenticacionException("Firebase rechazó la solicitud (${e.errorCode}).")
    }
}

/**
 * Perfiles en la colección `usuarios`. El documento usa como id el UID de
 * Firebase Authentication y guarda la fecha del consentimiento de privacidad
 * (Ley para la Protección de Datos Personales, citada en la Etapa 1).
 */
class PerfilesFirestore(private val db: FirebaseFirestore = FirebaseFirestore.getInstance()) : RepositorioPerfiles {

    override suspend fun obtener(uid: String): Persona? = traducir {
        val documento = db.collection(Colecciones.USUARIOS).document(uid).get().await()
        if (documento.exists()) MapeadorFirestore.persona(documento) else null
    }

    override suspend fun crear(persona: Persona) = traducir {
        val datos = MapeadorFirestore.persona(persona) + mapOf(
            "consentimientoPrivacidad" to FieldValue.serverTimestamp(),
            "creadoEn" to FieldValue.serverTimestamp()
        )
        db.collection(Colecciones.USUARIOS).document(persona.id).set(datos, SetOptions.merge()).await()
        Unit
    }

    private suspend fun <T> traducir(bloque: suspend () -> T): T = try {
        bloque()
    } catch (e: FirebaseFirestoreException) {
        Bitacora.error("Error al leer o guardar el perfil", e)
        throw AutenticacionException(EscritorFirestore.traducir(e, Colecciones.USUARIOS))
    }
}
