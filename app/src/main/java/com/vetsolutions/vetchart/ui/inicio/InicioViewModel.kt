package com.vetsolutions.vetchart.ui.inicio

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vetsolutions.vetchart.datos.ContenedorApp
import com.vetsolutions.vetchart.modelo.Cita
import com.vetsolutions.vetchart.modelo.Rol
import com.vetsolutions.vetchart.modelo.Vacuna
import com.vetsolutions.vetchart.ui.ResumenCita
import com.vetsolutions.vetchart.ui.resumenCita
import com.vetsolutions.vetchart.util.Bitacora
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime

data class ItemRecordatorio(
    val clave: String,
    val mascota: String,
    val mensaje: String,
    val fecha: LocalDate,
    val vencido: Boolean,
    val esVacuna: Boolean
)

data class EstadoInicio(
    val nombre: String = "",
    val rol: Rol = Rol.CLIENTE,
    val proximaCita: ResumenCita? = null,
    val recordatorios: List<ItemRecordatorio> = emptyList(),
    val mascotas: Int = 0,
    val citasVigentes: Int = 0,
    val citasHoy: Int = 0
)

/** Menú principal (Figura 4): saludo, próxima cita, accesos rápidos y recordatorios. */
class InicioViewModel(private val contenedor: ContenedorApp) : ViewModel() {

    var estado by mutableStateOf(EstadoInicio())
        private set

    init {
        // Cada vez que cambian los datos (nueva cita, mascota, etc.) se recalcula el resumen.
        viewModelScope.launch { contenedor.cambios.collect { cargar() } }
    }

    private fun cargar() {
        val sesion = contenedor.sesion.value ?: return
        try {
            val citas = contenedor.servicioCitas.citasVisibles(sesion).filter { it.estaVigente() }
            val ahora = LocalDateTime.now()
            val recordatorios = contenedor.servicioClinico.recordatorios(sesion).map { aviso ->
                val idMascota = when (aviso) {
                    is Vacuna -> aviso.idMascota
                    is Cita -> aviso.idMascota
                    else -> ""
                }
                ItemRecordatorio(
                    clave = (aviso as? Vacuna)?.id ?: (aviso as? Cita)?.id ?: aviso.hashCode().toString(),
                    mascota = contenedor.servicioClinico.nombreMascota(idMascota),
                    mensaje = aviso.mensajeRecordatorio(),
                    fecha = aviso.fechaRecordatorio(),
                    vencido = aviso.estaVencido(),
                    esVacuna = aviso is Vacuna
                )
            }
            estado = EstadoInicio(
                nombre = sesion.usuario.nombre.substringBefore(" "),
                rol = sesion.rol,
                proximaCita = citas.filter { it.fechaHora.isAfter(ahora) }
                    .minByOrNull { it.fechaHora }
                    ?.let { contenedor.resumenCita(it) },
                recordatorios = recordatorios,
                mascotas = contenedor.servicioGestion.mascotasVisibles(sesion).count { it.activa },
                citasVigentes = citas.size,
                citasHoy = citas.count { it.fechaHora.toLocalDate() == LocalDate.now() }
            )
        } catch (e: Exception) {
            Bitacora.error("No se pudo cargar el menú principal", e)
        }
    }
}
