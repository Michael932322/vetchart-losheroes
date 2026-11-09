package com.vetsolutions.vetchart.ui.autenticacion

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.vetsolutions.vetchart.excepciones.AutenticacionException
import com.vetsolutions.vetchart.excepciones.InicioCanceladoException

/**
 * Obtiene el token de identidad de Google con Credential Manager, la API que
 * Android recomienda actualmente (reemplaza a GoogleSignInClient). Firebase
 * Authentication valida ese token y crea o abre la cuenta del usuario.
 */
object ClienteGoogle {

    /**
     * El plugin de Google Services genera `default_web_client_id` a partir de
     * google-services.json cuando el proveedor Google está activado en Firebase.
     * Se busca por nombre para que la app compile aunque aún no esté configurado.
     */
    private fun idClienteWeb(contexto: Context): String? {
        @Suppress("DiscouragedApi")
        val recurso = contexto.resources.getIdentifier("default_web_client_id", "string", contexto.packageName)
        return if (recurso == 0) null else contexto.getString(recurso)
    }

    /** [contexto] debe ser la actividad, porque Credential Manager muestra su propia hoja inferior. */
    suspend fun obtenerIdToken(contexto: Context): String {
        val idCliente = idClienteWeb(contexto) ?: throw AutenticacionException(
            "El inicio con Google aún no está configurado: active el proveedor Google en Firebase, " +
                "registre la huella SHA-1 y descargue de nuevo google-services.json."
        )
        val opcion = GetSignInWithGoogleOption.Builder(idCliente).build()
        val solicitud = GetCredentialRequest.Builder().addCredentialOption(opcion).build()

        val respuesta = try {
            CredentialManager.create(contexto).getCredential(contexto, solicitud)
        } catch (e: GetCredentialCancellationException) {
            throw InicioCanceladoException()
        } catch (e: NoCredentialException) {
            throw AutenticacionException("No hay cuentas de Google en el dispositivo. Agregue una en Ajustes.")
        } catch (e: GetCredentialException) {
            throw AutenticacionException("No se pudo abrir el selector de Google: ${e.message ?: e.type}")
        }

        val credencial = respuesta.credential
        if (credencial is CustomCredential && credencial.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            return try {
                GoogleIdTokenCredential.createFrom(credencial.data).idToken
            } catch (e: GoogleIdTokenParsingException) {
                throw AutenticacionException("Google devolvió un token no válido.")
            }
        }
        throw AutenticacionException("Tipo de credencial no reconocido.")
    }
}
