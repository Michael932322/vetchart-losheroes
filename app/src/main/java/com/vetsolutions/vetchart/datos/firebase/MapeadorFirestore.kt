package com.vetsolutions.vetchart.datos.firebase

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.vetsolutions.vetchart.datos.RegistroActividad
import com.vetsolutions.vetchart.datos.TipoRegistro
import com.vetsolutions.vetchart.modelo.Administrador
import com.vetsolutions.vetchart.modelo.Cita
import com.vetsolutions.vetchart.modelo.Cliente
import com.vetsolutions.vetchart.modelo.Consulta
import com.vetsolutions.vetchart.modelo.Especie
import com.vetsolutions.vetchart.modelo.EstadoCita
import com.vetsolutions.vetchart.modelo.Mascota
import com.vetsolutions.vetchart.modelo.Persona
import com.vetsolutions.vetchart.modelo.Rol
import com.vetsolutions.vetchart.modelo.TipoConsulta
import com.vetsolutions.vetchart.modelo.TipoVacuna
import com.vetsolutions.vetchart.modelo.Vacuna
import com.vetsolutions.vetchart.modelo.Veterinario
import com.vetsolutions.vetchart.repositorio.BloqueAgenda
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Date

/** Nombres de las colecciones de Cloud Firestore. */
object Colecciones {
    const val USUARIOS = "usuarios"
    const val MASCOTAS = "mascotas"
    const val CITAS = "citas"
    const val CONSULTAS = "consultas"
    const val VACUNAS = "vacunas"
    const val AGENDA = "agenda"
    const val ACTIVIDAD = "actividad"
}

/**
 * Convierte las entidades del dominio (Etapa 2) en mapas para Firestore y los
 * documentos de Firestore en entidades.
 *
 * Decisiones del modelo de datos:
 * - El id del documento es el id de la entidad; el de `usuarios` es el UID de
 *   Firebase Authentication, lo que asocia cada perfil con su cuenta.
 * - Las citas, consultas y vacunas guardan `idCliente` (dato desnormalizado):
 *   así el cliente puede consultar solo lo suyo con `whereEqualTo` y las reglas
 *   de seguridad pueden verificar el dueño sin leer otros documentos.
 * - Las fechas con hora se guardan como Timestamp; las fechas sin hora, como
 *   texto ISO (2026-11-08), para que no cambien por la zona horaria.
 * - Los enumerados se guardan por su nombre (PERRO, PENDIENTE, ...).
 * - La contraseña nunca se guarda: la administra Firebase Authentication.
 */
object MapeadorFirestore {

    private val zona: ZoneId get() = ZoneId.systemDefault()

    fun timestamp(valor: LocalDateTime): Timestamp = Timestamp(Date.from(valor.atZone(zona).toInstant()))

    fun aFechaHora(valor: Timestamp): LocalDateTime = LocalDateTime.ofInstant(valor.toDate().toInstant(), zona)

    // ---------- Usuarios ----------

    fun persona(p: Persona): Map<String, Any?> = buildMap {
        put("nombre", p.nombre)
        put("telefono", p.telefono)
        put("correo", p.correo)
        put("rol", p.rol.name)
        put("activo", p.activo)
        put("fechaRegistro", p.fechaRegistro.toString())
        when (p) {
            is Cliente -> put("direccion", p.direccion)
            is Veterinario -> {
                put("especialidad", p.especialidad)
                put("numeroRegistro", p.numeroRegistro)
            }
            is Administrador -> put("area", p.area)
        }
    }

    fun persona(doc: DocumentSnapshot): Persona {
        val id = doc.id
        val nombre = doc.texto("nombre")
        val telefono = doc.texto("telefono")
        val correo = doc.texto("correo")
        val registro = doc.getString("fechaRegistro")?.let(LocalDate::parse) ?: LocalDate.now()
        val persona = when (Rol.valueOf(doc.texto("rol"))) {
            Rol.CLIENTE -> Cliente(id, nombre, telefono, correo, "", doc.texto("direccion"), registro)
            Rol.VETERINARIO -> Veterinario(
                id, nombre, telefono, correo, "",
                doc.getString("especialidad") ?: "Medicina general",
                doc.getString("numeroRegistro") ?: "Sin registro",
                registro
            )
            Rol.ADMINISTRADOR -> Administrador(
                id, nombre, telefono, correo, "", doc.getString("area") ?: "Administración", registro
            )
        }
        if (doc.getBoolean("activo") == false) persona.desactivar()
        return persona
    }

    // ---------- Mascotas ----------

    fun mascota(m: Mascota): Map<String, Any?> = mapOf(
        "nombre" to m.nombre,
        "especie" to m.especie.name,
        "raza" to m.raza,
        "fechaNacimiento" to m.fechaNacimiento.toString(),
        "pesoKg" to m.pesoKg,
        "idCliente" to m.idCliente,
        "activa" to m.activa,
        "alergias" to m.alergias
    )

    fun mascota(doc: DocumentSnapshot): Mascota {
        val mascota = Mascota(
            id = doc.id,
            nombre = doc.texto("nombre"),
            especie = Especie.valueOf(doc.texto("especie")),
            raza = doc.texto("raza"),
            fechaNacimiento = LocalDate.parse(doc.texto("fechaNacimiento")),
            pesoKg = doc.getDouble("pesoKg") ?: 0.1,
            idCliente = doc.texto("idCliente")
        )
        (doc.get("alergias") as? List<*>)?.filterIsInstance<String>()?.forEach { alergia ->
            runCatching { mascota.agregarAlergia(alergia) }
        }
        if (doc.getBoolean("activa") == false) mascota.darDeBaja()
        return mascota
    }

    // ---------- Citas y agenda compartida ----------

    fun cita(c: Cita, idCliente: String): Map<String, Any?> = mapOf(
        "idMascota" to c.idMascota,
        "idCliente" to idCliente,
        "idVeterinario" to c.idVeterinario,
        "fechaHora" to timestamp(c.fechaHora),
        "fin" to timestamp(c.fechaHoraFin),
        "tipo" to c.tipo.name,
        "estado" to c.estado.name,
        "notas" to c.notas,
        "motivoCancelacion" to c.motivoCancelacion
    )

    fun cita(doc: DocumentSnapshot): Cita {
        val cita = Cita(
            id = doc.id,
            idMascota = doc.texto("idMascota"),
            idVeterinario = doc.texto("idVeterinario"),
            fechaHora = aFechaHora(doc.marca("fechaHora")),
            tipo = TipoConsulta.valueOf(doc.texto("tipo")),
            notas = doc.getString("notas").orEmpty()
        )
        cita.restaurar(EstadoCita.valueOf(doc.texto("estado")), doc.getString("motivoCancelacion"))
        return cita
    }

    /** Documento de la colección `agenda`: solo el horario ocupado, sin datos de la mascota. */
    fun bloque(c: Cita, idCliente: String): Map<String, Any?> = mapOf(
        "idVeterinario" to c.idVeterinario,
        "idCliente" to idCliente,
        "inicio" to timestamp(c.fechaHora),
        "fin" to timestamp(c.fechaHoraFin),
        "vigente" to c.estaVigente()
    )

    fun bloque(doc: DocumentSnapshot): BloqueAgenda = BloqueAgenda(
        idCita = doc.id,
        idVeterinario = doc.texto("idVeterinario"),
        inicio = aFechaHora(doc.marca("inicio")),
        fin = aFechaHora(doc.marca("fin"))
    )

    // ---------- Expediente clínico ----------

    fun consulta(c: Consulta, idCliente: String): Map<String, Any?> = mapOf(
        "idCita" to c.idCita,
        "idMascota" to c.idMascota,
        "idCliente" to idCliente,
        "idVeterinario" to c.idVeterinario,
        "fecha" to timestamp(c.fecha),
        "motivo" to c.motivo,
        "diagnostico" to c.diagnostico,
        "tratamiento" to c.tratamiento,
        "pesoRegistrado" to c.pesoRegistrado,
        "costo" to c.costo
    )

    fun consulta(doc: DocumentSnapshot): Consulta = Consulta(
        id = doc.id,
        idCita = doc.texto("idCita"),
        idMascota = doc.texto("idMascota"),
        idVeterinario = doc.texto("idVeterinario"),
        fecha = aFechaHora(doc.marca("fecha")),
        motivo = doc.texto("motivo"),
        diagnostico = doc.texto("diagnostico"),
        tratamiento = doc.texto("tratamiento"),
        pesoRegistrado = doc.getDouble("pesoRegistrado") ?: 0.0,
        costo = doc.getDouble("costo") ?: 0.0
    )

    fun vacuna(v: Vacuna, idCliente: String): Map<String, Any?> = mapOf(
        "idMascota" to v.idMascota,
        "idCliente" to idCliente,
        "tipo" to v.tipo.name,
        "fechaAplicacion" to v.fechaAplicacion.toString(),
        "numeroDosis" to v.numeroDosis,
        "idVeterinario" to v.idVeterinario,
        "lote" to v.lote,
        // Dato calculado que se guarda para consultas y recordatorios futuros (FCM).
        "proximaDosis" to v.proximaDosis.toString()
    )

    fun vacuna(doc: DocumentSnapshot): Vacuna = Vacuna(
        id = doc.id,
        idMascota = doc.texto("idMascota"),
        tipo = TipoVacuna.valueOf(doc.texto("tipo")),
        fechaAplicacion = LocalDate.parse(doc.texto("fechaAplicacion")),
        numeroDosis = (doc.getLong("numeroDosis") ?: 1L).toInt(),
        idVeterinario = doc.texto("idVeterinario"),
        lote = doc.getString("lote").orEmpty()
    )

    // ---------- Historial de actividad ----------

    fun actividad(doc: DocumentSnapshot): RegistroActividad? {
        val fecha = doc.getTimestamp("fecha", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
        return RegistroActividad(
            id = doc.id,
            fecha = aFechaHora(fecha),
            uid = doc.getString("uid").orEmpty(),
            nombreUsuario = doc.getString("nombreUsuario").orEmpty(),
            rol = doc.getString("rol")?.let { runCatching { Rol.valueOf(it) }.getOrNull() },
            tipo = doc.getString("tipo")?.let { runCatching { TipoRegistro.valueOf(it) }.getOrNull() }
                ?: TipoRegistro.SISTEMA,
            accion = doc.getString("accion").orEmpty(),
            idEntidad = doc.getString("idEntidad").orEmpty(),
            idCliente = doc.getString("idCliente")
        )
    }

    private fun DocumentSnapshot.texto(campo: String): String =
        getString(campo) ?: throw IllegalStateException("Falta el campo '$campo' en ${reference.path}")

    private fun DocumentSnapshot.marca(campo: String): Timestamp =
        getTimestamp(campo) ?: throw IllegalStateException("Falta la fecha '$campo' en ${reference.path}")
}
