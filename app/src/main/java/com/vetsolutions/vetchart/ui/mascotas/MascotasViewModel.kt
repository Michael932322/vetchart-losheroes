package com.vetsolutions.vetchart.ui.mascotas

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vetsolutions.vetchart.datos.ContenedorApp
import com.vetsolutions.vetchart.modelo.Especie
import com.vetsolutions.vetchart.modelo.Rol
import com.vetsolutions.vetchart.ui.ResumenMascota
import com.vetsolutions.vetchart.ui.resumenMascota
import com.vetsolutions.vetchart.util.Bitacora
import kotlinx.coroutines.launch

data class EstadoMascotas(
    val todas: List<ResumenMascota> = emptyList(),
    val busqueda: String = "",
    val especie: Especie? = null,
    val incluirInactivas: Boolean = false,
    val puedeRegistrar: Boolean = false,
    val mostrarPropietario: Boolean = false,
    val cargando: Boolean = true
) {
    /** Lista filtrada por texto, especie y estado; se recalcula al cambiar cualquier filtro. */
    val visibles: List<ResumenMascota>
        get() = todas.filter { mascota ->
            (incluirInactivas || mascota.activa) &&
                (especie == null || mascota.especie == especie) &&
                (busqueda.isBlank() ||
                    mascota.nombre.contains(busqueda.trim(), ignoreCase = true) ||
                    mascota.raza.contains(busqueda.trim(), ignoreCase = true) ||
                    mascota.propietario.contains(busqueda.trim(), ignoreCase = true))
        }
}

/** Lista de mascotas (Figura 5). El cliente solo ve las suyas (Tabla 3). */
class MascotasViewModel(private val contenedor: ContenedorApp) : ViewModel() {

    var estado by mutableStateOf(EstadoMascotas())
        private set

    init {
        viewModelScope.launch { contenedor.cambios.collect { cargar() } }
    }

    private fun cargar() {
        val sesion = contenedor.sesion.value ?: return
        try {
            estado = estado.copy(
                todas = contenedor.servicioGestion.mascotasVisibles(sesion)
                    .map { contenedor.resumenMascota(it) }
                    .sortedBy { it.nombre },
                // Según la Tabla 3, el médico veterinario no registra mascotas.
                puedeRegistrar = sesion.rol != Rol.VETERINARIO,
                mostrarPropietario = sesion.rol != Rol.CLIENTE,
                cargando = false
            )
        } catch (e: Exception) {
            Bitacora.error("No se pudo cargar la lista de mascotas", e)
            estado = estado.copy(cargando = false)
        }
    }

    fun buscar(texto: String) {
        estado = estado.copy(busqueda = texto.take(40))
    }

    fun filtrarEspecie(especie: Especie?) {
        estado = estado.copy(especie = if (estado.especie == especie) null else especie)
    }

    fun cambiarIncluirInactivas(valor: Boolean) {
        estado = estado.copy(incluirInactivas = valor)
    }
}
