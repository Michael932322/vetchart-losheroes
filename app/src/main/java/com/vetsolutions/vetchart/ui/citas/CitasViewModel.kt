package com.vetsolutions.vetchart.ui.citas

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vetsolutions.vetchart.datos.ContenedorApp
import com.vetsolutions.vetchart.excepciones.VetChartException
import com.vetsolutions.vetchart.modelo.Rol
import com.vetsolutions.vetchart.ui.ResumenCita
import com.vetsolutions.vetchart.ui.resumenCita
import com.vetsolutions.vetchart.util.Bitacora
import com.vetsolutions.vetchart.util.Validaciones
import kotlinx.coroutines.launch

data class EstadoCitas(
    val proximas: List<ResumenCita> = emptyList(),
    val historial: List<ResumenCita> = emptyList(),
    val rol: Rol = Rol.CLIENTE,
    val cargando: Boolean = true,
    val mensaje: String? = null
)

/** Lista de citas (Figura 7) con acciones de confirmar y cancelar. */
class CitasViewModel(private val contenedor: ContenedorApp) : ViewModel() {

    var estado by mutableStateOf(EstadoCitas())
        private set

    init {
        viewModelScope.launch { contenedor.cambios.collect { cargar() } }
    }

    private fun cargar() {
        val sesion = contenedor.sesion.value ?: return
        try {
            val citas = contenedor.servicioCitas.citasVisibles(sesion).map { contenedor.resumenCita(it) }
            val (vigentes, cerradas) = citas.partition { it.vigente }
            estado = estado.copy(
                proximas = vigentes.sortedBy { it.fechaHora },
                historial = cerradas.sortedByDescending { it.fechaHora },
                rol = sesion.rol,
                cargando = false
            )
        } catch (e: Exception) {
            Bitacora.error("No se pudo cargar la lista de citas", e)
            estado = estado.copy(cargando = false)
        }
    }

    fun confirmar(idCita: String) = ejecutar("Cita confirmada.") {
        contenedor.servicioCitas.confirmar(contenedor.sesionActual(), idCita)
    }

    /** Valida el motivo; devuelve el error para mostrarlo en el diálogo, o null si se canceló. */
    fun cancelar(idCita: String, motivo: String): String? {
        val error = try {
            Validaciones.texto(motivo, "motivo", 4, 120)
            null
        } catch (e: VetChartException) {
            "El motivo debe tener entre 4 y 120 caracteres."
        }
        if (error != null) return error
        ejecutar("Cita cancelada.") {
            contenedor.servicioCitas.cancelar(contenedor.sesionActual(), idCita, motivo)
        }
        return null
    }

    private fun ejecutar(exito: String, accion: () -> Unit) {
        try {
            accion()
            contenedor.notificarCambio()
            estado = estado.copy(mensaje = exito)
        } catch (e: VetChartException) {
            estado = estado.copy(mensaje = e.message)
        }
    }

    fun mensajeMostrado() {
        estado = estado.copy(mensaje = null)
    }
}
