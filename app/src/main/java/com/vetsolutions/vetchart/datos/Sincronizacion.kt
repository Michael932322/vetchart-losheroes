package com.vetsolutions.vetchart.datos

import com.vetsolutions.vetchart.modelo.Cita
import com.vetsolutions.vetchart.modelo.Cliente
import com.vetsolutions.vetchart.modelo.Consulta
import com.vetsolutions.vetchart.modelo.EstadoCita
import com.vetsolutions.vetchart.modelo.Identificable
import com.vetsolutions.vetchart.modelo.Mascota
import com.vetsolutions.vetchart.modelo.Persona
import com.vetsolutions.vetchart.modelo.Rol
import com.vetsolutions.vetchart.modelo.Vacuna
import com.vetsolutions.vetchart.repositorio.AlmacenDatos
import com.vetsolutions.vetchart.repositorio.EscuchaPersistencia
import com.vetsolutions.vetchart.repositorio.RepositorioMemoria
import com.vetsolutions.vetchart.servicio.Sesion
import com.vetsolutions.vetchart.util.Validaciones
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.time.LocalDateTime

/** Avisos que la capa de sincronización envía al contenedor de la app. */
interface OyenteSincronizacion {
    /** Llegaron datos nuevos del servidor: las pantallas deben recargarse. */
    fun datosActualizados()

    /** Cambió el perfil del usuario con sesión (o se eliminó, si es null). */
    fun perfilActualizado(persona: Persona?)

    fun error(mensaje: String)
}

/**
 * Sincronización de la caché local con la base de datos. La versión en la nube
 * es SincronizadorFirestore; [SincronizacionLocal] mantiene todo en memoria
 * (pruebas unitarias), con el mismo historial de actividad.
 */
interface Sincronizacion {
    val enLaNube: Boolean

    /** Empieza a escuchar los datos que le corresponden al rol de la sesión. */
    fun iniciar(sesion: Sesion, oyente: OyenteSincronizacion)

    /** Deja de escuchar y vacía la caché (cierre de sesión). */
    fun detener()

    /** Historial de actividad en tiempo real, filtrado según el rol. */
    fun historial(sesion: Sesion): Flow<List<RegistroActividad>>
}

enum class TipoRegistro(val etiqueta: String) {
    MASCOTA("Mascotas"),
    CITA("Citas"),
    CONSULTA("Consultas"),
    VACUNA("Vacunas"),
    USUARIO("Usuarios"),
    SISTEMA("Sistema")
}

enum class Operacion { CREAR, ACTUALIZAR, ELIMINAR }

/**
 * Una línea del historial de actividad (colección `actividad` de Firestore):
 * quién hizo qué, sobre qué registro y cuándo. Cumple la "bitácora que registre
 * quién y cuándo modifica un expediente" propuesta en la Etapa 1.
 */
data class RegistroActividad(
    val id: String,
    val fecha: LocalDateTime,
    val uid: String,
    val nombreUsuario: String,
    val rol: Rol?,
    val tipo: TipoRegistro,
    val accion: String,
    val idEntidad: String,
    val idCliente: String?
)

/** Redacta la descripción de cada cambio y determina a qué cliente pertenece. */
object DescriptorActividad {

    fun tipoDe(entidad: Identificable): TipoRegistro = when (entidad) {
        is Mascota -> TipoRegistro.MASCOTA
        is Cita -> TipoRegistro.CITA
        is Consulta -> TipoRegistro.CONSULTA
        is Vacuna -> TipoRegistro.VACUNA
        is Persona -> TipoRegistro.USUARIO
        else -> TipoRegistro.SISTEMA
    }

    /** Dueño del registro: permite que cada cliente vea solo la actividad de sus mascotas. */
    fun clienteDe(entidad: Identificable, datos: AlmacenDatos): String? = when (entidad) {
        is Mascota -> entidad.idCliente
        is Cita -> datos.mascotas.buscar(entidad.idMascota)?.idCliente
        is Consulta -> datos.mascotas.buscar(entidad.idMascota)?.idCliente
        is Vacuna -> datos.mascotas.buscar(entidad.idMascota)?.idCliente
        is Cliente -> entidad.id
        else -> null
    }

    fun describir(entidad: Identificable, operacion: Operacion, datos: AlmacenDatos): String {
        val mascota = { id: String -> datos.mascotas.buscar(id)?.nombre ?: id }
        return when (entidad) {
            is Mascota -> when {
                operacion == Operacion.CREAR -> "Registró a la mascota ${entidad.nombre}"
                operacion == Operacion.ELIMINAR -> "Eliminó a la mascota ${entidad.nombre}"
                !entidad.activa -> "Dio de baja a ${entidad.nombre} (se conserva su expediente)"
                else -> "Actualizó los datos de ${entidad.nombre} (${entidad.pesoKg} kg)"
            }
            is Cita -> {
                val cuando = entidad.fechaHora.format(Validaciones.FORMATO_FECHA_HORA)
                val que = "${entidad.tipo.etiqueta.lowercase()} de ${mascota(entidad.idMascota)} ($cuando)"
                when {
                    operacion == Operacion.CREAR -> "Agendó cita de $que"
                    entidad.estado == EstadoCita.CONFIRMADA -> "Confirmó la cita de $que"
                    entidad.estado == EstadoCita.CANCELADA ->
                        "Canceló la cita de $que: ${entidad.motivoCancelacion.orEmpty()}"
                    entidad.estado == EstadoCita.ATENDIDA -> "Atendió la cita de $que"
                    else -> "Reprogramó la cita de $que"
                }
            }
            is Consulta -> "Registró consulta de ${mascota(entidad.idMascota)}: ${entidad.diagnostico}"
            is Vacuna -> "Aplicó ${entidad.tipo.etiqueta} (dosis ${entidad.numeroDosis}) a ${mascota(entidad.idMascota)}"
            is Persona -> when {
                operacion == Operacion.CREAR -> "Creó el perfil de ${entidad.nombre} (${entidad.rol.etiqueta})"
                !entidad.activo -> "Desactivó la cuenta de ${entidad.nombre}"
                else -> "Actualizó el perfil de ${entidad.nombre}"
            }
            else -> "Modificó el registro ${entidad.id}"
        }
    }
}

/**
 * Sincronización en memoria: no hay servidor, pero conserva el historial de
 * actividad para que la app y las pruebas se comporten igual que con Firestore.
 */
class SincronizacionLocal(private val datos: AlmacenDatos) : Sincronizacion {

    override val enLaNube: Boolean = false

    private val registros = MutableStateFlow<List<RegistroActividad>>(emptyList())
    private var sesion: Sesion? = null
    private var conectada = false

    override fun iniciar(sesion: Sesion, oyente: OyenteSincronizacion) {
        this.sesion = sesion
        if (!conectada) {
            // Se conecta después de cargar los datos de prueba, para no registrarlos como actividad.
            conectar(datos.personas)
            conectar(datos.mascotas)
            conectar(datos.citas)
            conectar(datos.consultas)
            conectar(datos.vacunas)
            conectada = true
        }
    }

    override fun detener() {
        sesion = null
    }

    override fun historial(sesion: Sesion): Flow<List<RegistroActividad>> = registros.map { lista ->
        if (sesion.rol == Rol.CLIENTE) lista.filter { it.idCliente == sesion.usuario.id } else lista
    }

    private fun <T : Identificable> conectar(repositorio: RepositorioMemoria<T>) {
        repositorio.persistencia = object : EscuchaPersistencia<T> {
            override fun alGuardar(entidad: T, esNueva: Boolean) =
                registrar(entidad, if (esNueva) Operacion.CREAR else Operacion.ACTUALIZAR)

            override fun alEliminar(entidad: T) = registrar(entidad, Operacion.ELIMINAR)
        }
    }

    private fun registrar(entidad: Identificable, operacion: Operacion) {
        val actual = sesion ?: return
        val registro = RegistroActividad(
            id = "ACT-${registros.value.size + 1}",
            fecha = LocalDateTime.now(),
            uid = actual.usuario.id,
            nombreUsuario = actual.usuario.nombre,
            rol = actual.rol,
            tipo = DescriptorActividad.tipoDe(entidad),
            accion = DescriptorActividad.describir(entidad, operacion, datos),
            idEntidad = entidad.id,
            idCliente = DescriptorActividad.clienteDe(entidad, datos)
        )
        registros.update { listOf(registro) + it }
    }
}
