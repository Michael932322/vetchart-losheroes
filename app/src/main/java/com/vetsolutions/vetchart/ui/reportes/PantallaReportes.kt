@file:OptIn(ExperimentalMaterial3Api::class)

package com.vetsolutions.vetchart.ui.reportes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Vaccines
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Card
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.vetsolutions.vetchart.ui.Formatos
import com.vetsolutions.vetchart.ui.componentes.EstadoVacio
import com.vetsolutions.vetchart.ui.componentes.PantallaBase
import com.vetsolutions.vetchart.ui.componentes.TarjetaDato
import com.vetsolutions.vetchart.ui.componentes.TituloSeccion
import com.vetsolutions.vetchart.ui.vetViewModel

/** Reportes estadísticos (Figura 10 del Anexo A). */
@Composable
fun PantallaReportes() {
    val viewModel = vetViewModel { ReportesViewModel(it) }
    val estado = viewModel.estado

    PantallaBase(titulo = "Reportes") { relleno ->
        val resumen = estado.resumen
        if (resumen == null) {
            EstadoVacio(
                icono = Icons.Filled.BarChart,
                titulo = "Reportes no disponibles",
                mensaje = estado.error ?: "No tiene permiso para ver reportes.",
                modifier = Modifier.padding(relleno)
            )
            return@PantallaBase
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(relleno),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    if (estado.esAdministrador) "Resumen general de la veterinaria" else "Su actividad como médico veterinario",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TarjetaDato(Icons.Filled.Event, "Citas totales", "${resumen.citasTotales}", Modifier.weight(1f))
                    TarjetaDato(Icons.Filled.Pets, "Mascotas activas", "${resumen.mascotasActivas}", Modifier.weight(1f))
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TarjetaDato(Icons.Filled.MedicalServices, "Consultas", "${resumen.consultas}", Modifier.weight(1f))
                    TarjetaDato(
                        Icons.Filled.AttachMoney,
                        "Ingresos",
                        Formatos.dinero(resumen.ingresos),
                        Modifier.weight(1f)
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TarjetaDato(Icons.Filled.Vaccines, "Vacunas aplicadas", "${resumen.vacunasAplicadas}", Modifier.weight(1f))
                    TarjetaDato(
                        Icons.Filled.Vaccines,
                        "Vacunas vencidas",
                        "${resumen.vacunasVencidas}",
                        Modifier.weight(1f),
                        colorFondo = MaterialTheme.colorScheme.errorContainer,
                        colorTexto = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
            item { GraficoBarras("Pacientes por especie", estado.porEspecie) }
            item { GraficoBarras("Citas por estado", estado.porEstado) }
            if (estado.ingresosPorTipo.isNotEmpty()) {
                item { GraficoBarras("Ingresos por tipo de consulta", estado.ingresosPorTipo) }
            }
            if (estado.diagnosticos.isNotEmpty()) {
                item { GraficoBarras("Diagnósticos más frecuentes", estado.diagnosticos) }
            }
            if (estado.produccion.isNotEmpty()) {
                item { TituloSeccion("Producción por veterinario") }
                items(estado.produccion) { fila ->
                    Card(Modifier.fillMaxWidth()) {
                        ListItem(
                            headlineContent = { Text(fila.nombre) },
                            supportingContent = {
                                Text("${fila.especialidad}\n${fila.consultas} consulta(s) · ${fila.pacientes} paciente(s) · ${fila.citasVigentes} cita(s) vigente(s)")
                            },
                            trailingContent = { Text(Formatos.dinero(fila.ingresos), style = MaterialTheme.typography.titleSmall) }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Gráfico de barras horizontales construido solo con composables de diseño:
 * el ancho de cada barra es proporcional a su valor respecto del máximo.
 */
@Composable
private fun GraficoBarras(titulo: String, barras: List<Barra>) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(titulo, style = MaterialTheme.typography.titleMedium)
            val maximo = barras.maxOfOrNull { it.valor }?.takeIf { it > 0 } ?: 1.0
            if (barras.all { it.valor == 0.0 }) {
                Text("Sin datos todavía.", style = MaterialTheme.typography.bodySmall)
            }
            barras.forEach { barra ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.semantics(mergeDescendants = true) {
                        contentDescription = "${barra.etiqueta}: ${barra.textoValor}"
                    }
                ) {
                    Text(barra.etiqueta, style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(110.dp), maxLines = 2)
                    Box(
                        Modifier
                            .weight(1f)
                            .height(18.dp)
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth((barra.valor / maximo).toFloat().coerceIn(0.02f, 1f))
                                .height(18.dp)
                                .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(4.dp))
                        )
                    }
                    Text(
                        barra.textoValor,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }
        }
    }
}
