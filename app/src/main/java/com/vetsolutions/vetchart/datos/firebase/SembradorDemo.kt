package com.vetsolutions.vetchart.datos.firebase

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.vetsolutions.vetchart.datos.DatosIniciales
import com.vetsolutions.vetchart.datos.PreparadorDemostracion
import com.vetsolutions.vetchart.datos.TipoRegistro
import com.vetsolutions.vetchart.modelo.Cita
import com.vetsolutions.vetchart.modelo.Consulta
import com.vetsolutions.vetchart.modelo.Mascota
import com.vetsolutions.vetchart.modelo.Rol
import com.vetsolutions.vetchart.modelo.Vacuna
import com.vetsolutions.vetchart.repositorio.AlmacenDatos
import com.vetsolutions.vetchart.util.Bitacora
import kotlinx.coroutines.tasks.await

/**
 * Carga en Firebase las cuentas y los datos de prueba de la Etapa 2, para la
 * defensa y el video. Es idempotente: si las cuentas ya existen, inicia sesión
 * con ellas y sobrescribe los mismos documentos (MAS-001, CIT-001, ...).
 *
 * Usa una instancia secundaria de Firebase ("sembrador"): así puede crear e
 * iniciar sesión con cada cuenta sin cerrar la sesión de la app. Cada
 * escritura la hace el usuario que corresponde según las reglas de seguridad
 * (el administrador registra mascotas y citas; cada veterinario, sus consultas
 * y vacunas), por lo que el proceso también comprueba que las reglas funcionen.
 */
class SembradorDemo(private val contexto: Context) : PreparadorDemostracion {

    companion object {
        private const val NOMBRE_APP = "sembrador"

        /** Mismas contraseñas de la Etapa 2 (Firebase exige al menos 6 caracteres). */
        val CLAVES = mapOf(
            "admin@vetheroes.sv" to "admin123",
            "rrosales@vetheroes.sv" to "vet123",
            "amartinez@vetheroes.sv" to "vet123",
            "aramirez@correo.com" to "cliente123",
            "arodriguez@correo.com" to "cliente123",
            "ahernandez@correo.com" to "cliente123"
        )
    }

    override suspend fun preparar(progreso: (String) -> Unit): String {
        val app = FirebaseApp.getApps(contexto).firstOrNull { it.name == NOMBRE_APP }
            ?: FirebaseApp.initializeApp(contexto, FirebaseApp.getInstance().options, NOMBRE_APP)
        val auth = FirebaseAuth.getInstance(app)
        val db = FirebaseFirestore.getInstance(app)

        val local = AlmacenDatos().also { DatosIniciales.cargar(it) }
        val uids = mutableMapOf<String, String>() // id de la Etapa 2 -> UID de Firebase

        try {
            // 1. Cuentas y perfiles: cada usuario crea su propio documento.
            for (persona in local.personas.listar()) {
                progreso("Cuenta ${persona.correo}…")
                val clave = CLAVES.getValue(persona.correo)
                val uid = try {
                    auth.createUserWithEmailAndPassword(persona.correo, clave).await().user!!.uid
                } catch (e: FirebaseAuthUserCollisionException) {
                    auth.signInWithEmailAndPassword(persona.correo, clave).await().user!!.uid
                }
                uids[persona.id] = uid
                val perfil = db.collection(Colecciones.USUARIOS).document(uid)
                if (!perfil.get().await().exists()) {
                    perfil.set(
                        MapeadorFirestore.persona(persona) + mapOf(
                            "consentimientoPrivacidad" to FieldValue.serverTimestamp(),
                            "creadoEn" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            val uid = { idLocal: String -> uids.getValue(idLocal) }

            // Copias de las entidades con los UID reales en lugar de USR-00x.
            val mascotas = local.mascotas.listar().map { m ->
                Mascota(m.id, m.nombre, m.especie, m.raza, m.fechaNacimiento, m.pesoKg, uid(m.idCliente)).also { copia ->
                    m.alergias.forEach { copia.agregarAlergia(it) }
                }
            }
            val duenoDe = mascotas.associate { it.id to it.idCliente }
            val citas = local.citas.listar().map { c ->
                Cita(c.id, c.idMascota, uid(c.idVeterinario), c.fechaHora, c.tipo, c.notas).also {
                    it.restaurar(c.estado, c.motivoCancelacion)
                }
            }

            // 2. El administrador registra mascotas, citas y la agenda compartida.
            val admin = local.personas.listar().first { it.rol == Rol.ADMINISTRADOR }
            iniciarComo(auth, admin.correo)
            progreso("Mascotas y citas…")
            val loteAdmin = db.batch()
            mascotas.forEach { m ->
                loteAdmin.set(db.collection(Colecciones.MASCOTAS).document(m.id), MapeadorFirestore.mascota(m))
            }
            citas.forEach { c ->
                val dueno = duenoDe.getValue(c.idMascota)
                loteAdmin.set(db.collection(Colecciones.CITAS).document(c.id), MapeadorFirestore.cita(c, dueno))
                loteAdmin.set(db.collection(Colecciones.AGENDA).document(c.id), MapeadorFirestore.bloque(c, dueno))
            }
            loteAdmin.set(
                db.collection(Colecciones.ACTIVIDAD).document(),
                mapOf(
                    "uid" to uid(admin.id),
                    "nombreUsuario" to admin.nombre,
                    "rol" to Rol.ADMINISTRADOR.name,
                    "tipo" to TipoRegistro.SISTEMA.name,
                    "accion" to "Cargó los datos de demostración (${mascotas.size} mascotas, ${citas.size} citas)",
                    "idEntidad" to "DEMO",
                    "idCliente" to null,
                    "fecha" to FieldValue.serverTimestamp()
                )
            )
            loteAdmin.commit().await()

            // 3. Cada veterinario registra sus propias consultas y vacunas.
            for (veterinario in local.personas.veterinarios()) {
                progreso("Expedientes de ${veterinario.nombre}…")
                iniciarComo(auth, veterinario.correo)
                val lote = db.batch()
                local.consultas.listar().filter { it.idVeterinario == veterinario.id }.forEach { c ->
                    val copia = Consulta(
                        c.id, c.idCita, c.idMascota, uid(c.idVeterinario), c.fecha,
                        c.motivo, c.diagnostico, c.tratamiento, c.pesoRegistrado, c.costo
                    )
                    lote.set(
                        db.collection(Colecciones.CONSULTAS).document(c.id),
                        MapeadorFirestore.consulta(copia, duenoDe.getValue(c.idMascota))
                    )
                }
                local.vacunas.listar().filter { it.idVeterinario == veterinario.id }.forEach { v ->
                    val copia = Vacuna(v.id, v.idMascota, v.tipo, v.fechaAplicacion, v.numeroDosis, uid(v.idVeterinario), v.lote)
                    lote.set(
                        db.collection(Colecciones.VACUNAS).document(v.id),
                        MapeadorFirestore.vacuna(copia, duenoDe.getValue(v.idMascota))
                    )
                }
                lote.commit().await()
            }
            Bitacora.info("Datos de demostración cargados en Firebase")
            return "Listo: ${uids.size} cuentas, ${mascotas.size} mascotas, ${citas.size} citas, " +
                "${local.consultas.contar()} consultas y ${local.vacunas.contar()} vacunas en Firebase."
        } finally {
            auth.signOut()
        }
    }

    private suspend fun iniciarComo(auth: FirebaseAuth, correo: String) {
        auth.signOut()
        auth.signInWithEmailAndPassword(correo, CLAVES.getValue(correo)).await()
    }
}
