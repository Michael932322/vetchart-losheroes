package com.vetsolutions.vetchart.repositorio

import com.vetsolutions.vetchart.excepciones.EntidadDuplicadaException
import com.vetsolutions.vetchart.excepciones.EntidadNoEncontradaException
import com.vetsolutions.vetchart.modelo.Cita
import com.vetsolutions.vetchart.modelo.Cliente
import com.vetsolutions.vetchart.modelo.Consulta
import com.vetsolutions.vetchart.modelo.EstadoCita
import com.vetsolutions.vetchart.modelo.Identificable
import com.vetsolutions.vetchart.modelo.Mascota
import com.vetsolutions.vetchart.modelo.Persona
import com.vetsolutions.vetchart.modelo.Rol
import com.vetsolutions.vetchart.modelo.Vacuna
import com.vetsolutions.vetchart.modelo.Veterinario
import com.vetsolutions.vetchart.util.Bitacora
import java.security.SecureRandom
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * INTERFAZ 4. Contrato genérico de persistencia (CRUD) para cualquier entidad
 * que implemente [Identificable]. El uso de genéricos evita repetir el mismo
 * código para mascotas, citas, consultas y vacunas. 
 */
interface Repositorio<T : Identificable> {
    fun crear(entidad: T): T
    fun obtener(id: String): T
    fun buscar(id: String): T?
    fun listar(): List<T>
    fun actualizar(entidad: T): T
    fun eliminar(id: String): Boolean
    fun existe(id: String): Boolean
    fun filtrar(criterio: (T) -> Boolean): List<T>
    fun contar(): Int
}

/**
 * Avance 2: recibe cada cambio que hacen los servicios sobre un repositorio para
 * guardarlo fuera de la memoria (en Cloud Firestore). Gracias a este punto de
 * extensión los servicios de la Etapa 2 no cambiaron: siguen llamando a
 * crear, actualizar y eliminar, y la capa de datos decide dónde se persiste.
 */
interface EscuchaPersistencia<T> {
    fun alGuardar(entidad: T, esNueva: Boolean)
    fun alEliminar(entidad: T)
}

/** Generador de identificadores aleatorios cortos y legibles (sin 0/O ni 1/I). */
object GeneradorIds {
    private const val ALFABETO = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"
    private val aleatorio = SecureRandom()

    fun aleatorio(longitud: Int = 6): String =
        (1..longitud).map { ALFABETO[aleatorio.nextInt(ALFABETO.length)] }.joinToString("")
}

/**
 * Implementación en memoria basada en un [LinkedHashMap], que conserva el orden
 * de inserción. Las clases específicas heredan de esta para añadir búsquedas
 * propias de cada entidad (HERENCIA aplicada a la capa de datos).
 *
 * Desde el Avance 2 funciona como caché local de Firestore: los cambios hechos
 * por los servicios se envían a [persistencia] y los datos que llegan del
 * servidor se cargan con [reemplazarTodo].
 */
open class RepositorioMemoria<T : Identificable>(
    private val nombreEntidad: String,
    private val prefijo: String
) : Repositorio<T> {

    private val datos = LinkedHashMap<String, T>()
    private var secuencia = 0

    /** Destino de los cambios (Firestore). Es nulo en las pruebas y en el modo local. */
    var persistencia: EscuchaPersistencia<T>? = null

    /**
     * Con varios dispositivos escribiendo en la misma base de datos, un contador
     * local repetiría identificadores; por eso en la nube se usan ids aleatorios.
     */
    var idsAleatorios: Boolean = false

    /** Genera identificadores del tipo MAS-001 (local) o MAS-K7P2QX (en la nube). */
    fun siguienteId(): String {
        if (idsAleatorios) {
            var id: String
            do {
                id = "%s-%s".format(prefijo, GeneradorIds.aleatorio())
            } while (datos.containsKey(id))
            return id
        }
        secuencia++
        return "%s-%03d".format(prefijo, secuencia)
    }

    override fun crear(entidad: T): T {
        if (datos.containsKey(entidad.id)) throw EntidadDuplicadaException(nombreEntidad, entidad.id)
        datos[entidad.id] = entidad
        Bitacora.info("Se creó $nombreEntidad ${entidad.id}")
        persistencia?.alGuardar(entidad, esNueva = true)
        return entidad
    }

    /**
     * Sustituye el contenido completo con los datos recibidos del servidor. No
     * avisa a [persistencia], porque esos datos ya están guardados en la nube.
     */
    fun reemplazarTodo(entidades: Collection<T>) {
        datos.clear()
        entidades.forEach { datos[it.id] = it }
    }

    fun limpiar() {
        datos.clear()
    }

    override fun obtener(id: String): T =
        datos[id.trim().uppercase()] ?: datos[id.trim()] ?: throw EntidadNoEncontradaException(nombreEntidad, id)

    override fun buscar(id: String): T? = datos[id.trim().uppercase()] ?: datos[id.trim()]

    override fun listar(): List<T> = datos.values.toList()

    override fun actualizar(entidad: T): T {
        if (!datos.containsKey(entidad.id)) throw EntidadNoEncontradaException(nombreEntidad, entidad.id)
        datos[entidad.id] = entidad
        Bitacora.info("Se actualizó $nombreEntidad ${entidad.id}")
        persistencia?.alGuardar(entidad, esNueva = false)
        return entidad
    }

    override fun eliminar(id: String): Boolean {
        val clave = id.trim().uppercase()
        val eliminado = datos.remove(clave) ?: datos.remove(id.trim())
        if (eliminado == null) throw EntidadNoEncontradaException(nombreEntidad, id)
        Bitacora.advertencia("Se eliminó $nombreEntidad $id")
        persistencia?.alEliminar(eliminado)
        return true
    }

    override fun existe(id: String): Boolean = buscar(id) != null

    override fun filtrar(criterio: (T) -> Boolean): List<T> = datos.values.filter(criterio)

    override fun contar(): Int = datos.size
}

class RepositorioPersonas : RepositorioMemoria<Persona>("usuario", "USR") {
    fun porCorreo(correo: String): Persona? =
        filtrar { it.correo.equals(correo.trim(), ignoreCase = true) }.firstOrNull()

    fun porRol(rol: Rol): List<Persona> = filtrar { it.rol == rol }

    fun clientes(): List<Cliente> = listar().filterIsInstance<Cliente>()

    fun veterinarios(): List<Veterinario> = listar().filterIsInstance<Veterinario>()
}

class RepositorioMascotas : RepositorioMemoria<Mascota>("mascota", "MAS") {
    fun porCliente(idCliente: String): List<Mascota> = filtrar { it.idCliente == idCliente }

    fun activas(): List<Mascota> = filtrar { it.activa }

    fun porNombre(texto: String): List<Mascota> =
        filtrar { it.nombre.contains(texto.trim(), ignoreCase = true) }
}

/**
 * Bloque ocupado en la agenda de un veterinario. Se publica en la colección
 * `agenda` de Firestore sin datos personales, para que un cliente pueda ver qué
 * horarios están libres sin tener acceso a las citas de otros clientes.
 */
data class BloqueAgenda(
    val idCita: String,
    val idVeterinario: String,
    val inicio: LocalDateTime,
    val fin: LocalDateTime
)

class RepositorioCitas : RepositorioMemoria<Cita>("cita", "CIT") {

    private var bloquesExternos: List<BloqueAgenda> = emptyList()

    /** Carga los bloques ocupados que llegan de la colección `agenda`. */
    fun reemplazarAgenda(bloques: List<BloqueAgenda>) {
        bloquesExternos = bloques
    }

    /**
     * Ocupación completa de un veterinario: sus citas vigentes que este usuario
     * puede ver, más los bloques de citas ajenas. Si una cita se conoce
     * localmente, su estado local tiene prioridad sobre el bloque publicado.
     */
    fun ocupacion(idVeterinario: String): List<BloqueAgenda> {
        val conocidas = listar().map { it.id }.toSet()
        val propias = filtrar { it.idVeterinario == idVeterinario && it.estaVigente() }
            .map { BloqueAgenda(it.id, it.idVeterinario, it.fechaHora, it.fechaHoraFin) }
        val ajenas = bloquesExternos.filter { it.idVeterinario == idVeterinario && it.idCita !in conocidas }
        return propias + ajenas
    }

    fun porMascota(idMascota: String): List<Cita> =
        filtrar { it.idMascota == idMascota }.sortedBy { it.fechaHora }

    fun porVeterinario(idVeterinario: String): List<Cita> =
        filtrar { it.idVeterinario == idVeterinario }.sortedBy { it.fechaHora }

    fun porEstado(estado: EstadoCita): List<Cita> = filtrar { it.estado == estado }

    fun vigentes(): List<Cita> = filtrar { it.estaVigente() }.sortedBy { it.fechaHora }

    fun delDia(dia: LocalDate): List<Cita> =
        filtrar { it.fechaHora.toLocalDate() == dia }.sortedBy { it.fechaHora }

    fun enRango(desde: LocalDateTime, hasta: LocalDateTime): List<Cita> =
        filtrar { !it.fechaHora.isBefore(desde) && !it.fechaHora.isAfter(hasta) }.sortedBy { it.fechaHora }
}

class RepositorioConsultas : RepositorioMemoria<Consulta>("consulta", "CON") {
    fun porMascota(idMascota: String): List<Consulta> =
        filtrar { it.idMascota == idMascota }.sortedByDescending { it.fecha }

    fun porVeterinario(idVeterinario: String): List<Consulta> =
        filtrar { it.idVeterinario == idVeterinario }.sortedByDescending { it.fecha }
}

class RepositorioVacunas : RepositorioMemoria<Vacuna>("vacuna", "VAC") {
    fun porMascota(idMascota: String): List<Vacuna> =
        filtrar { it.idMascota == idMascota }.sortedByDescending { it.fechaAplicacion }

    fun vencidas(referencia: LocalDate = LocalDate.now()): List<Vacuna> =
        filtrar { it.estaVencido(referencia) }.sortedBy { it.proximaDosis }

    fun proximas(dias: Long, referencia: LocalDate = LocalDate.now()): List<Vacuna> =
        filtrar { !it.estaVencido(referencia) && it.diasRestantes(referencia) <= dias }
            .sortedBy { it.proximaDosis }
}

/**
 * Agrupa todos los repositorios de la aplicación en un solo objeto, de modo que
 * los servicios y menús reciban una única dependencia.
 */
class AlmacenDatos {
    val personas = RepositorioPersonas()
    val mascotas = RepositorioMascotas()
    val citas = RepositorioCitas()
    val consultas = RepositorioConsultas()
    val vacunas = RepositorioVacunas()

    private val todos: List<RepositorioMemoria<*>>
        get() = listOf(personas, mascotas, citas, consultas, vacunas)

    /** Activa los identificadores aleatorios en todos los repositorios (modo nube). */
    fun usarIdsAleatorios() {
        todos.forEach { it.idsAleatorios = true }
    }

    /** Vacía la caché al cerrar sesión, para que el siguiente usuario no vea datos ajenos. */
    fun limpiar() {
        todos.forEach { it.limpiar() }
        citas.reemplazarAgenda(emptyList())
    }
}
