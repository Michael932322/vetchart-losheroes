package com.vetsolutions.vetchart.ui.reportes

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vetsolutions.vetchart.datos.ContenedorApp
import com.vetsolutions.vetchart.excepciones.VetChartException
import com.vetsolutions.vetchart.modelo.Rol
import com.vetsolutions.vetchart.servicio.FilaVeterinario
import com.vetsolutions.vetchart.servicio.ResumenGeneral
import kotlinx.coroutines.launch

/** Un valor con su etiqueta, listo para dibujarse como barra. */
data class Barra(val etiqueta: String, val valor: Double, val textoValor: String)

data class EstadoReportes(
    val resumen: ResumenGeneral? = null,
    val esAdministrador: Boolean = false,
    val porEspecie: List<Barra> = emptyList(),
    val porEstado: List<Barra> = emptyList(),
    val ingresosPorTipo: List<Barra> = emptyList(),
    val produccion: List<FilaVeterinario> = emptyList(),
    val diagnosticos: List<Barra> = emptyList(),
    val error: String? = null
)

/** Reportes estadísticos (Figura 10) a partir de ServicioReportes de la Etapa 2. */
class ReportesViewModel(private val contenedor: ContenedorApp) : ViewModel() {

    var estado by mutableStateOf(EstadoReportes())
        private set

    init {
        viewModelScope.launch { contenedor.cambios.collect { cargar() } }
    }

    private fun cargar() {
        val sesion = contenedor.sesion.value ?: return
        val reportes = contenedor.servicioReportes
        estado = try {
            val esAdmin = sesion.rol == Rol.ADMINISTRADOR
            EstadoReportes(
                resumen = reportes.resumenGeneral(sesion), // valida el rol (Tabla 3)
                esAdministrador = esAdmin,
                porEspecie = reportes.mascotasPorEspecie().map { (especie, n) ->
                    Barra(especie.etiqueta, n.toDouble(), "$n")
                },
                porEstado = reportes.citasPorEstado().map { (estadoCita, n) ->
                    Barra(estadoCita.etiqueta, n.toDouble(), "$n")
                },
                ingresosPorTipo = if (esAdmin) {
                    reportes.ingresosPorTipoConsulta().map { (tipo, total) ->
                        Barra(tipo, total, "$" + String.format(java.util.Locale.US, "%.2f", total))
                    }
                } else {
                    emptyList()
                },
                produccion = if (esAdmin) reportes.produccionPorVeterinario() else emptyList(),
                diagnosticos = reportes.diagnosticosFrecuentes().map { (diagnostico, n) ->
                    Barra(diagnostico.replaceFirstChar { it.uppercase() }, n.toDouble(), "$n")
                }
            )
        } catch (e: VetChartException) {
            EstadoReportes(error = e.message)
        }
    }
}
