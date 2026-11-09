package com.vetsolutions.vetchart.datos.firebase

import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.WriteBatch
import com.vetsolutions.vetchart.datos.DescriptorActividad
import com.vetsolutions.vetchart.datos.Operacion
import com.vetsolutions.vetchart.modelo.Cita
import com.vetsolutions.vetchart.modelo.Consulta
import com.vetsolutions.vetchart.modelo.Identificable
import com.vetsolutions.vetchart.modelo.Mascota
import com.vetsolutions.vetchart.modelo.Persona
import com.vetsolutions.vetchart.modelo.Vacuna
import com.vetsolutions.vetchart.repositorio.AlmacenDatos
import com.vetsolutions.vetchart.repositorio.EscuchaPersistencia
import com.vetsolutions.vetchart.repositorio.RepositorioMemoria
import com.vetsolutions.vetchart.servicio.Sesion
import com.vetsolutions.vetchart.util.Bitacora

/**
 * Escritura en Cloud Firestore.
 *
 * Se conecta a cada repositorio como [EscuchaPersistencia]: cuando un servicio
 * crea, actualiza o elimina una entidad, se arma un lote (WriteBatch) con:
 * 1. el documento de la entidad (con quién y cuándo lo modificó),
 * 2. el bloque de agenda, si es una cita, y
 * 3. una línea en la colección `actividad` (historial).
 * El lote se aplica de forma atómica: o se guardan las tres cosas o ninguna.
 *
 * Firestore aplica la escritura primero en su caché local (la pantalla se
 * actualiza al instante, incluso sin conexión) y luego la envía al servidor.
 * Si las reglas de seguridad la rechazan, el cambio se revierte solo y aquí se
 * informa el error al usuario.
 */
class EscritorFirestore(
    private val db: FirebaseFirestore,
    private val datos: AlmacenDatos,
    private val sesionActual: () -> Sesion?,
    private val alError: (String) -> Unit
) {

    fun conectar() {
        conectar(datos.personas, Colecciones.USUARIOS) { persona: Persona -> MapeadorFirestore.persona(persona) }
        conectar(datos.mascotas, Colecciones.MASCOTAS) { mascota: Mascota -> MapeadorFirestore.mascota(mascota) }
        conectar(datos.citas, Colecciones.CITAS, extra = ::agregarBloqueAgenda) { cita: Cita ->
            MapeadorFirestore.cita(cita, clienteDe(cita))
        }
        conectar(datos.consultas, Colecciones.CONSULTAS) { consulta: Consulta ->
            MapeadorFirestore.consulta(consulta, clienteDe(consulta))
        }
        conectar(datos.vacunas, Colecciones.VACUNAS) { vacuna: Vacuna ->
            MapeadorFirestore.vacuna(vacuna, clienteDe(vacuna))
        }
    }

    private fun <T : Identificable> conectar(
        repositorio: RepositorioMemoria<T>,
        coleccion: String,
        extra: ((WriteBatch, T) -> Unit)? = null,
        aMapa: (T) -> Map<String, Any?>
    ) {
        repositorio.persistencia = object : EscuchaPersistencia<T> {
            override fun alGuardar(entidad: T, esNueva: Boolean) {
                val operacion = if (esNueva) Operacion.CREAR else Operacion.ACTUALIZAR
                escribir(coleccion, entidad, operacion) { lote, referencia, sesion ->
                    // merge: conserva campos que la app no maneja (p. ej. consentimiento de privacidad).
                    lote.set(referencia, aMapa(entidad) + auditoria(sesion), SetOptions.merge())
                    extra?.invoke(lote, entidad)
                }
            }

            override fun alEliminar(entidad: T) {
                escribir(coleccion, entidad, Operacion.ELIMINAR) { lote, referencia, _ -> lote.delete(referencia) }
            }
        }
    }

    private fun escribir(
        coleccion: String,
        entidad: Identificable,
        operacion: Operacion,
        cuerpo: (WriteBatch, DocumentReference, Sesion) -> Unit
    ) {
        val sesion = sesionActual() ?: return // sin sesión no se escribe en la nube
        val lote = db.batch()
        cuerpo(lote, db.collection(coleccion).document(entidad.id), sesion)
        lote.set(db.collection(Colecciones.ACTIVIDAD).document(), registroActividad(sesion, entidad, operacion))
        lote.commit().addOnFailureListener { error ->
            Bitacora.error("Firestore rechazó $operacion en $coleccion/${entidad.id}", error)
            alError(traducir(error, coleccion))
        }
    }

    private fun agregarBloqueAgenda(lote: WriteBatch, cita: Cita) {
        lote.set(
            db.collection(Colecciones.AGENDA).document(cita.id),
            MapeadorFirestore.bloque(cita, clienteDe(cita))
        )
    }

    private fun registroActividad(sesion: Sesion, entidad: Identificable, operacion: Operacion): Map<String, Any?> =
        mapOf(
            "uid" to sesion.usuario.id,
            "nombreUsuario" to sesion.usuario.nombre,
            "rol" to sesion.rol.name,
            "tipo" to DescriptorActividad.tipoDe(entidad).name,
            "accion" to DescriptorActividad.describir(entidad, operacion, datos).take(300),
            "idEntidad" to entidad.id,
            "idCliente" to DescriptorActividad.clienteDe(entidad, datos),
            "fecha" to FieldValue.serverTimestamp()
        )

    private fun auditoria(sesion: Sesion): Map<String, Any?> = mapOf(
        "actualizadoPor" to sesion.usuario.id,
        "actualizadoEn" to FieldValue.serverTimestamp()
    )

    private fun clienteDe(entidad: Identificable): String =
        DescriptorActividad.clienteDe(entidad, datos).orEmpty()

    companion object {
        fun traducir(error: Exception, coleccion: String = ""): String {
            val codigo = (error as? FirebaseFirestoreException)?.code
            return when (codigo) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    "Las reglas de seguridad de Firestore no permiten este cambio${if (coleccion.isNotEmpty()) " en $coleccion" else ""}; se revirtió."
                FirebaseFirestoreException.Code.UNAVAILABLE ->
                    "Sin conexión con Firestore. Los cambios se enviarán al recuperar la red."
                FirebaseFirestoreException.Code.UNAUTHENTICATED -> "La sesión expiró. Inicie sesión de nuevo."
                else -> "No se pudo guardar en Firestore: ${error.localizedMessage ?: codigo?.name ?: "error desconocido"}"
            }
        }
    }
}
