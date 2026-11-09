package com.vetsolutions.vetchart.ui.mascotas

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vetsolutions.vetchart.datos.ContenedorApp
import com.vetsolutions.vetchart.excepciones.VetChartException
import com.vetsolutions.vetchart.modelo.Rol
import com.vetsolutions.vetchart.modelo.TipoVacuna
import com.vetsolutions.vetchart.ui.ResumenCita
import com.vetsolutions.vetchart.ui.ResumenMascota
import com.vetsolutions.vetchart.ui.resumenCita
import com.vetsolutions.vetchart.ui.resumenMascota
import com.vetsolutions.vetchart.util.Bitacora
import com.vetsolutions.vetchart.util.ReglasFormulario
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime

data class ItemConsulta(
    val id: String,
    val fecha: LocalDateTime,
    val motivo: String,
    val diagnostico: String,
    val tratamiento: String,
    val veterinario: String,
    val peso: Double,
    val costo: Double
)

data class ItemVacuna(
    val id: String,
    val nombre: String,
    val dosis: Int,
    val aplicada: LocalDate,
    val proxima: LocalDate,
    val esquemaCompleto: Boolean,
    val vencida: Boolean,
    val lote: String
)

data class EstadoDetalleMascota(
    val cargando: Boolean = true,
    val mascota: ResumenMascota? = null,
    val fechaNacimiento: LocalDate? = null,
    val consultas: List<ItemConsulta> = emptyList(),
    val vacunas: List<ItemVacuna> = emptyList(),
    val citas: List<ResumenCita> = emptyList(),
    val vacunasPendientes: List<String> = emptyList(),
    val puedeEditar: Boolean = false,
    val puedeVacunar: Boolean = false,
    val tiposVacuna: List<TipoVacuna> = emptyList(),
    val puedeEliminar: Boolean = false,
    val error: String? = null,
    val mensaje: String? = null,
    val eliminada: Boolean = false
)

/** Detalle de mascota (Figura 6) con historial clínico (Figura 9), vacunas y citas. */
class DetalleMascotaViewModel(
    private val idMascota: String,
    private val contenedor: ContenedorApp
) : ViewModel() {

    var estado by mutableStateOf(EstadoDetalleMascota())
        private set

    init {
        viewModelScope.launch { contenedor.cambios.collect { cargar() } }
    }

    private fun cargar() {
        val sesion = contenedor.sesion.value ?: return
        if (estado.eliminada) return
        try {
            val mascota = contenedor.servicioGestion.obtenerMascota(sesion, idMascota)
            val nombreDe = { id: String -> contenedor.datos.personas.buscar(id)?.nombre ?: id }
            estado = estado.copy(
                cargando = false,
                mascota = contenedor.resumenMascota(mascota),
                fechaNacimiento = mascota.fechaNacimiento,
                consultas = contenedor.servicioClinico.historialDe(sesion, idMascota).map {
                    ItemConsulta(
                        it.id, it.fecha, it.motivo, it.diagnostico, it.tratamiento,
                        nombreDe(it.idVeterinario), it.pesoRegistrado, it.costo
                    )
                },
                vacunas = contenedor.servicioClinico.vacunasDe(sesion, idMascota).map {
                    ItemVacuna(
                        it.id, it.tipo.etiqueta, it.numeroDosis, it.fechaAplicacion, it.proximaDosis,
                        it.esquemaCompleto, it.estaVencido(), it.lote
                    )
                },
                citas = contenedor.datos.citas.porMascota(idMascota)
                    .sortedByDescending { it.fechaHora }
                    .map { contenedor.resumenCita(it) },
                vacunasPendientes = contenedor.servicioClinico.esquemaPendiente(idMascota).map { it.etiqueta },
                puedeEditar = mascota.activa && sesion.rol != Rol.VETERINARIO, // Tabla 3
                puedeEliminar = sesion.rol != Rol.VETERINARIO && mascota.activa,
                // Solo el médico veterinario registra vacunas (Tabla 3).
                puedeVacunar = sesion.rol == Rol.VETERINARIO && mascota.activa,
                tiposVacuna = TipoVacuna.entries.filter { it.aplicaA(mascota.especie) },
                error = null
            )
        } catch (e: VetChartException) {
            estado = estado.copy(cargando = false, error = e.message)
        } catch (e: Exception) {
            Bitacora.error("No se pudo cargar la mascota $idMascota", e)
            estado = estado.copy(cargando = false, error = "No se pudo cargar la información de la mascota.")
        }
    }

    /**
     * Elimina la mascota o la da de baja si ya tiene historial clínico,
     * con la misma regla de la Etapa 2.
     */
    fun eliminar() {
        val sesion = contenedor.sesion.value ?: return
        try {
            val resultado = contenedor.servicioGestion.eliminarMascota(sesion, idMascota)
            val seBorro = contenedor.datos.mascotas.buscar(idMascota) == null
            estado = estado.copy(mensaje = resultado, eliminada = seBorro)
            contenedor.notificarCambio()
        } catch (e: VetChartException) {
            estado = estado.copy(mensaje = e.message)
        }
    }

    /**
     * Registra una dosis. El servicio de la Etapa 2 calcula el número de dosis y
     * la próxima fecha; la vacuna se guarda en Firestore y el carné del cliente
     * se actualiza en tiempo real. Devuelve el error para el diálogo o null.
     */
    fun aplicarVacuna(tipo: TipoVacuna?, fecha: LocalDate?, lote: String): String? {
        if (tipo == null) return "Seleccione la vacuna."
        if (fecha == null) return "Seleccione la fecha de aplicación."
        ReglasFormulario.lote(lote)?.let { return it }
        return try {
            val vacuna = contenedor.servicioClinico.aplicarVacuna(contenedor.sesionActual(), idMascota, tipo, fecha, lote.trim())
            contenedor.notificarCambio()
            estado = estado.copy(mensaje = "Se registró ${vacuna.tipo.etiqueta}, dosis ${vacuna.numeroDosis}.")
            null
        } catch (e: VetChartException) {
            e.message
        }
    }

    fun mensajeMostrado() {
        estado = estado.copy(mensaje = null)
    }
}
