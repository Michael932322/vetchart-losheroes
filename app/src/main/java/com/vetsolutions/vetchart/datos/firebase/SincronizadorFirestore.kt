package com.vetsolutions.vetchart.datos.firebase

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.vetsolutions.vetchart.datos.OyenteSincronizacion
import com.vetsolutions.vetchart.datos.RegistroActividad
import com.vetsolutions.vetchart.datos.Sincronizacion
import com.vetsolutions.vetchart.modelo.Identificable
import com.vetsolutions.vetchart.modelo.Persona
import com.vetsolutions.vetchart.modelo.Rol
import com.vetsolutions.vetchart.repositorio.AlmacenDatos
import com.vetsolutions.vetchart.repositorio.RepositorioMemoria
import com.vetsolutions.vetchart.servicio.Sesion
import com.vetsolutions.vetchart.util.Bitacora
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * Sincronización en tiempo real con Cloud Firestore.
 *
 * Al iniciar sesión se registran escuchas (snapshot listeners) sobre las
 * consultas que le corresponden al rol, igual que en la Tabla 3:
 * - Cliente: su perfil, la lista de veterinarios y SOLO sus mascotas, citas,
 *   consultas y vacunas (`whereEqualTo("idCliente", uid)`), más los bloques
 *   ocupados de la agenda compartida (sin datos personales).
 * - Médico veterinario y administrador: todas las colecciones.
 *
 * Cada vez que Firestore notifica un cambio (hecho en este u otro dispositivo),
 * se reemplaza el contenido del repositorio en memoria y se avisa a las
 * pantallas, que se recargan solas. Las consultas son las mismas que permiten
 * las reglas de seguridad: si se pidiera algo más, Firestore lo rechazaría.
 */
class SincronizadorFirestore(
    private val db: FirebaseFirestore,
    private val datos: AlmacenDatos
) : Sincronizacion {

    override val enLaNube: Boolean = true

    private val escuchas = mutableListOf<ListenerRegistration>()
    private var sesion: Sesion? = null
    private var oyente: OyenteSincronizacion? = null

    /** Las personas llegan de varias consultas (perfil propio + veterinarios, o todas). */
    private val personasPorFuente = mutableMapOf<String, List<Persona>>()

    private val escritor = EscritorFirestore(db, datos, { sesion }, { mensaje -> oyente?.error(mensaje) })

    init {
        escritor.conectar()
        datos.usarIdsAleatorios()
    }

    override fun iniciar(sesion: Sesion, oyente: OyenteSincronizacion) {
        detener()
        this.sesion = sesion
        this.oyente = oyente
        val uid = sesion.usuario.id
        // El perfil propio queda disponible de inmediato, antes del primer snapshot.
        personasPorFuente["propio"] = listOf(sesion.usuario)
        datos.personas.reemplazarTodo(listOf(sesion.usuario))

        escucharPerfilPropio(uid)

        if (sesion.rol == Rol.CLIENTE) {
            escucharPersonas("veterinarios", db.collection(Colecciones.USUARIOS).whereEqualTo("rol", Rol.VETERINARIO.name))
            escuchar(db.collection(Colecciones.MASCOTAS).whereEqualTo("idCliente", uid), datos.mascotas) { MapeadorFirestore.mascota(it) }
            escuchar(db.collection(Colecciones.CITAS).whereEqualTo("idCliente", uid), datos.citas) { MapeadorFirestore.cita(it) }
            escuchar(db.collection(Colecciones.CONSULTAS).whereEqualTo("idCliente", uid), datos.consultas) { MapeadorFirestore.consulta(it) }
            escuchar(db.collection(Colecciones.VACUNAS).whereEqualTo("idCliente", uid), datos.vacunas) { MapeadorFirestore.vacuna(it) }
        } else {
            escucharPersonas("todas", db.collection(Colecciones.USUARIOS))
            escuchar(db.collection(Colecciones.MASCOTAS), datos.mascotas) { MapeadorFirestore.mascota(it) }
            escuchar(db.collection(Colecciones.CITAS), datos.citas) { MapeadorFirestore.cita(it) }
            escuchar(db.collection(Colecciones.CONSULTAS), datos.consultas) { MapeadorFirestore.consulta(it) }
            escuchar(db.collection(Colecciones.VACUNAS), datos.vacunas) { MapeadorFirestore.vacuna(it) }
        }
        escucharAgenda()
        Bitacora.info("Sincronización con Firestore iniciada para $uid (${sesion.rol.etiqueta})")
    }

    override fun detener() {
        escuchas.forEach { it.remove() }
        escuchas.clear()
        personasPorFuente.clear()
        sesion = null
        oyente = null
        ultimoError = null
        datos.limpiar()
    }

    /** Historial en tiempo real: el cliente solo recibe la actividad de sus registros. */
    override fun historial(sesion: Sesion): Flow<List<RegistroActividad>> = callbackFlow {
        val actividad = db.collection(Colecciones.ACTIVIDAD)
        val consulta = if (sesion.rol == Rol.CLIENTE) {
            // Sin orderBy para no requerir un índice compuesto; se ordena en el dispositivo.
            actividad.whereEqualTo("idCliente", sesion.usuario.id).limit(300)
        } else {
            actividad.orderBy("fecha", Query.Direction.DESCENDING).limit(300)
        }
        val registro = consulta.addSnapshotListener { instantanea, error ->
            if (error != null) {
                Bitacora.error("No se pudo leer el historial", error)
                close(error)
                return@addSnapshotListener
            }
            val lista = instantanea?.documents.orEmpty()
                .mapNotNull { documento -> runCatching { MapeadorFirestore.actividad(documento) }.getOrNull() }
                .sortedByDescending { it.fecha }
            trySend(lista)
        }
        awaitClose { registro.remove() }
    }

    // ---------- Escuchas ----------

    private fun <T : Identificable> escuchar(
        consulta: Query,
        repositorio: RepositorioMemoria<T>,
        convertir: (DocumentSnapshot) -> T
    ) {
        escuchas += consulta.addSnapshotListener { instantanea, error ->
            if (error != null) {
                informar(error)
                return@addSnapshotListener
            }
            val documentos = instantanea?.documents ?: return@addSnapshotListener
            repositorio.reemplazarTodo(documentos.mapNotNull { convertirSeguro(it, convertir) })
            despuesDeCambio()
        }
    }

    private fun escucharPersonas(fuente: String, consulta: Query) {
        escuchas += consulta.addSnapshotListener { instantanea, error ->
            if (error != null) {
                informar(error)
                return@addSnapshotListener
            }
            val documentos = instantanea?.documents ?: return@addSnapshotListener
            personasPorFuente[fuente] = documentos.mapNotNull { convertirSeguro(it) { d -> MapeadorFirestore.persona(d) } }
            combinarPersonas()
            despuesDeCambio()
        }
    }

    /**
     * Escucha el perfil propio: si un administrador desactiva la cuenta o cambia
     * el rol, la sesión se cierra en ese mismo momento en el dispositivo.
     */
    private fun escucharPerfilPropio(uid: String) {
        escuchas += db.collection(Colecciones.USUARIOS).document(uid).addSnapshotListener { documento, error ->
            if (error != null) {
                informar(error)
                return@addSnapshotListener
            }
            if (documento == null) return@addSnapshotListener
            val persona = if (documento.exists()) convertirSeguro(documento) { d -> MapeadorFirestore.persona(d) } else null
            if (persona != null) {
                personasPorFuente["propio"] = listOf(persona)
                combinarPersonas()
            }
            oyente?.perfilActualizado(persona)
            despuesDeCambio()
        }
    }

    private fun escucharAgenda() {
        escuchas += db.collection(Colecciones.AGENDA).whereEqualTo("vigente", true)
            .addSnapshotListener { instantanea, error ->
                if (error != null) {
                    informar(error)
                    return@addSnapshotListener
                }
                val documentos = instantanea?.documents ?: return@addSnapshotListener
                datos.citas.reemplazarAgenda(documentos.mapNotNull { convertirSeguro(it) { d -> MapeadorFirestore.bloque(d) } })
                despuesDeCambio()
            }
    }

    private fun combinarPersonas() {
        val todas = LinkedHashMap<String, Persona>()
        personasPorFuente.values.flatten().forEach { todas[it.id] = it }
        datos.personas.reemplazarTodo(todas.values)
    }

    /** Los pacientes asignados de cada veterinario se calculan a partir de sus citas. */
    private fun despuesDeCambio() {
        val veterinarios = datos.personas.veterinarios().associateBy { it.id }
        datos.citas.listar().forEach { cita -> veterinarios[cita.idVeterinario]?.asignarPaciente(cita.idMascota) }
        oyente?.datosActualizados()
    }

    private fun <T> convertirSeguro(documento: DocumentSnapshot, convertir: (DocumentSnapshot) -> T): T? =
        try {
            convertir(documento)
        } catch (e: Exception) {
            Bitacora.error("Documento con datos inválidos: ${documento.reference.path}", e)
            null
        }

    private var ultimoError: String? = null

    /** Informa el error una sola vez (varias escuchas suelen fallar por la misma causa). */
    private fun informar(error: FirebaseFirestoreException) {
        Bitacora.error("Error en la escucha de Firestore", error)
        val mensaje = EscritorFirestore.traducir(error)
        if (mensaje != ultimoError) {
            ultimoError = mensaje
            oyente?.error(mensaje)
        }
    }
}
