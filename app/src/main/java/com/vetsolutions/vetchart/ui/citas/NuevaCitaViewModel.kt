package com.vetsolutions.vetchart.ui.citas

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vetsolutions.vetchart.datos.ContenedorApp
import com.vetsolutions.vetchart.excepciones.VetChartException
import com.vetsolutions.vetchart.modelo.Cita
import com.vetsolutions.vetchart.modelo.TipoConsulta
import com.vetsolutions.vetchart.servicio.DetalleCosto
import com.vetsolutions.vetchart.util.Bitacora
import com.vetsolutions.vetchart.util.ReglasFormulario
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

data class Opcion(val id: String, val texto: String)

data class EstadoNuevaCita(
    val mascotas: List<Opcion> = emptyList(),
    val veterinarios: List<Opcion> = emptyList(),
    val mascota: Opcion? = null,
    val veterinario: Opcion? = null,
    val tipo: TipoConsulta? = null,
    val fecha: LocalDate? = null,
    val hora: LocalTime? = null,
    val horasDisponibles: List<LocalTime> = emptyList(),
    val notas: String = "",
    val costo: DetalleCosto? = null,
    val mostrarErrores: Boolean = false,
    val guardando: Boolean = false,
    val mensajeError: String? = null,
    val agendada: Boolean = false
) {
    private fun siCorresponde(error: String?) = if (mostrarErrores) error else null

    val errorMascota get() = siCorresponde(if (mascota == null) "Seleccione la mascota." else null)
    val errorVeterinario get() = siCorresponde(if (veterinario == null) "Seleccione el médico veterinario." else null)
    val errorTipo get() = siCorresponde(if (tipo == null) "Seleccione el tipo de consulta." else null)
    val errorFecha get() = siCorresponde(if (fecha == null) "Seleccione la fecha." else null)
    val errorHora get() = siCorresponde(if (fecha != null && hora == null) "Seleccione un horario disponible." else null)
    val errorNotas get() = ReglasFormulario.notas(notas)

    /** Los horarios solo se calculan cuando ya se eligió veterinario, tipo y fecha. */
    val listoParaHorarios: Boolean get() = veterinario != null && tipo != null && fecha != null

    val esValido: Boolean
        get() = mascota != null && veterinario != null && tipo != null && fecha != null && hora != null &&
            ReglasFormulario.notas(notas) == null
}

/**
 * Registro de nueva cita (Figura 8). Usa las reglas de agenda de la Etapa 2:
 * horario de atención, choques entre citas y máximo de tres citas vigentes.
 */
class NuevaCitaViewModel(
    idMascotaInicial: String?,
    private val contenedor: ContenedorApp
) : ViewModel() {

    var estado by mutableStateOf(EstadoNuevaCita())
        private set

    init {
        val sesion = contenedor.sesion.value
        if (sesion != null) {
            val mascotas = contenedor.servicioGestion.mascotasVisibles(sesion)
                .filter { it.activa }
                .sortedBy { it.nombre }
                .map { Opcion(it.id, "${it.nombre} (${it.especie.etiqueta})") }
            val veterinarios = contenedor.servicioGestion.listarVeterinarios()
                .filter { it.activo }
                .map { Opcion(it.id, "${it.nombre} · ${it.especialidad}") }
            estado = EstadoNuevaCita(
                mascotas = mascotas,
                veterinarios = veterinarios,
                mascota = mascotas.firstOrNull { it.id == idMascotaInicial } ?: mascotas.singleOrNull(),
                veterinario = veterinarios.singleOrNull()
            )
        }
    }

    fun cambiarMascota(valor: Opcion) = actualizar { copy(mascota = valor) }
    fun cambiarVeterinario(valor: Opcion) = actualizar(recalcular = true) { copy(veterinario = valor, hora = null) }
    fun cambiarTipo(valor: TipoConsulta) = actualizar(recalcular = true) { copy(tipo = valor, hora = null) }
    fun cambiarFecha(valor: LocalDate) = actualizar(recalcular = true) { copy(fecha = valor, hora = null) }
    fun cambiarHora(valor: LocalTime) = actualizar { copy(hora = valor) }
    fun cambiarNotas(valor: String) = actualizar { copy(notas = valor.take(220)) }

    private fun actualizar(recalcular: Boolean = false, cambio: EstadoNuevaCita.() -> EstadoNuevaCita) {
        var nuevo = estado.cambio().copy(mensajeError = null)
        if (recalcular) {
            nuevo = nuevo.copy(
                horasDisponibles = if (nuevo.listoParaHorarios) {
                    contenedor.servicioCitas.horariosDisponibles(nuevo.veterinario!!.id, nuevo.fecha!!, nuevo.tipo!!)
                } else {
                    emptyList()
                }
            )
        }
        estado = nuevo.copy(costo = estimarCosto(nuevo))
    }

    /** Calcula el costo con una cita temporal que no se guarda en el repositorio. */
    private fun estimarCosto(e: EstadoNuevaCita): DetalleCosto? {
        val mascota = e.mascota ?: return null
        val tipo = e.tipo ?: return null
        val fechaHora = if (e.fecha != null && e.hora != null) {
            LocalDateTime.of(e.fecha, e.hora)
        } else {
            LocalDateTime.now().plusDays(1).withHour(9).withMinute(0)
        }
        return runCatching {
            contenedor.servicioCitas.calcularCosto(
                Cita("TEMPORAL", mascota.id, e.veterinario?.id ?: "", fechaHora, tipo)
            )
        }.getOrNull()
    }

    fun agendar() {
        if (estado.guardando) return
        val sesion = contenedor.sesion.value ?: return
        estado = estado.copy(mostrarErrores = true)
        if (!estado.esValido) {
            estado = estado.copy(mensajeError = "Complete los campos marcados en rojo.")
            return
        }
        viewModelScope.launch {
            estado = estado.copy(guardando = true)
            val e = estado
            try {
                delay(300)
                contenedor.servicioCitas.agendar(
                    sesion = sesion,
                    idMascota = e.mascota!!.id,
                    idVeterinario = e.veterinario!!.id,
                    fechaHora = LocalDateTime.of(e.fecha!!, e.hora!!),
                    tipo = e.tipo!!,
                    notas = e.notas
                )
                contenedor.notificarCambio()
                estado = estado.copy(guardando = false, agendada = true)
            } catch (ex: VetChartException) {
                // Si otra persona tomó el horario, se recalculan los disponibles.
                estado = estado.copy(guardando = false, mensajeError = ex.message, hora = null)
                actualizar(recalcular = true) { this }
                estado = estado.copy(mensajeError = ex.message)
            } catch (ex: Exception) {
                Bitacora.error("No se pudo agendar la cita", ex)
                estado = estado.copy(guardando = false, mensajeError = "No se pudo agendar la cita.")
            }
        }
    }
}
