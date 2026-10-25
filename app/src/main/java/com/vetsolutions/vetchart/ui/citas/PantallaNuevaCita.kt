@file:OptIn(ExperimentalMaterial3Api::class)

package com.vetsolutions.vetchart.ui.citas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.vetsolutions.vetchart.modelo.TipoConsulta
import com.vetsolutions.vetchart.servicio.DetalleCosto
import com.vetsolutions.vetchart.servicio.ServicioCitas
import com.vetsolutions.vetchart.ui.Formatos
import com.vetsolutions.vetchart.ui.autenticacion.MensajeError
import com.vetsolutions.vetchart.ui.componentes.BotonPrincipal
import com.vetsolutions.vetchart.ui.componentes.CampoFecha
import com.vetsolutions.vetchart.ui.componentes.CampoTexto
import com.vetsolutions.vetchart.ui.componentes.EstadoVacio
import com.vetsolutions.vetchart.ui.componentes.PantallaBase
import com.vetsolutions.vetchart.ui.componentes.SelectorOpciones
import com.vetsolutions.vetchart.ui.vetViewModel

/** Formulario de nueva cita (Figura 8 del Anexo A). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PantallaNuevaCita(
    idMascota: String?,
    onAtras: () -> Unit,
    onAgendada: () -> Unit
) {
    val viewModel = vetViewModel { NuevaCitaViewModel(idMascota, it) }
    val estado = viewModel.estado
    val enfoque = LocalFocusManager.current

    LaunchedEffect(estado.agendada) { if (estado.agendada) onAgendada() }

    PantallaBase(titulo = "Nueva cita", onAtras = onAtras, conBarraInferior = false) { relleno ->
        if (estado.mascotas.isEmpty()) {
            EstadoVacio(
                icono = Icons.Filled.Pets,
                titulo = "No hay mascotas activas",
                mensaje = "Registre una mascota antes de agendar una cita.",
                modifier = Modifier.padding(relleno)
            )
            return@PantallaBase
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(relleno)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SelectorOpciones(
                etiqueta = "Mascota",
                opciones = estado.mascotas,
                seleccion = estado.mascota,
                textoDe = { it.texto },
                onSeleccion = viewModel::cambiarMascota,
                error = estado.errorMascota,
                icono = Icons.Filled.Pets
            )
            SelectorOpciones(
                etiqueta = "Tipo de consulta",
                opciones = TipoConsulta.entries.toList(),
                seleccion = estado.tipo,
                textoDe = { "${it.etiqueta} · ${Formatos.dinero(it.tarifaBase)} · ${it.duracionMinutos} min" },
                onSeleccion = viewModel::cambiarTipo,
                error = estado.errorTipo,
                icono = Icons.Filled.MedicalServices
            )
            SelectorOpciones(
                etiqueta = "Médico veterinario",
                opciones = estado.veterinarios,
                seleccion = estado.veterinario,
                textoDe = { it.texto },
                onSeleccion = viewModel::cambiarVeterinario,
                error = estado.errorVeterinario,
                icono = Icons.Filled.Person
            )
            CampoFecha(
                etiqueta = "Fecha",
                fecha = estado.fecha,
                onFecha = viewModel::cambiarFecha,
                error = estado.errorFecha,
                ayuda = "Lunes a viernes de ${Formatos.hora(ServicioCitas.APERTURA)} a ${Formatos.hora(ServicioCitas.CIERRE)}; " +
                    "sábados hasta ${Formatos.hora(ServicioCitas.CIERRE_SABADO)}",
                permitirPasadas = false
            )

            Text("Horario", style = MaterialTheme.typography.titleSmall)
            when {
                !estado.listoParaHorarios -> Text(
                    "Elija el tipo de consulta, el veterinario y la fecha para ver los horarios libres.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                estado.horasDisponibles.isEmpty() -> Text(
                    "No hay horarios disponibles ese día. Pruebe con otra fecha o con otro veterinario.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
                else -> FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    estado.horasDisponibles.forEach { hora ->
                        FilterChip(
                            selected = estado.hora == hora,
                            onClick = { viewModel.cambiarHora(hora) },
                            label = { Text(Formatos.hora(hora)) }
                        )
                    }
                }
            }
            estado.errorHora?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            CampoTexto(
                valor = estado.notas,
                onCambio = viewModel::cambiarNotas,
                etiqueta = "Notas para el veterinario (opcional)",
                error = estado.errorNotas,
                ayuda = "${estado.notas.length}/200",
                icono = Icons.AutoMirrored.Filled.Notes,
                multilinea = true,
                capitalizacion = KeyboardCapitalization.Sentences
            )

            estado.costo?.let { ResumenCosto(it) }
            estado.mensajeError?.let { MensajeError(it) }

            BotonPrincipal(
                texto = "Agendar cita",
                icono = Icons.Filled.EventAvailable,
                cargando = estado.guardando,
                onClick = {
                    enfoque.clearFocus()
                    viewModel.agendar()
                },
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

/** Desglose del costo calculado por el módulo de la Etapa 2. */
@Composable
private fun ResumenCosto(costo: DetalleCosto) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Costo estimado", style = MaterialTheme.typography.titleSmall)
            FilaCosto("Tarifa base", Formatos.dinero(costo.base))
            if (costo.recargo > 0) FilaCosto("Recargo por emergencia fuera de horario", "+ ${Formatos.dinero(costo.recargo)}")
            if (costo.descuento > 0) FilaCosto("Descuento cliente frecuente (10 %)", "− ${Formatos.dinero(costo.descuento)}")
            FilaCosto("Total", Formatos.dinero(costo.total), resaltar = true)
        }
    }
}

@Composable
private fun FilaCosto(concepto: String, valor: String, resaltar: Boolean = false) {
    Row(Modifier.fillMaxWidth()) {
        Text(
            concepto,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
            fontWeight = if (resaltar) FontWeight.SemiBold else null
        )
        Text(valor, style = MaterialTheme.typography.bodyMedium, fontWeight = if (resaltar) FontWeight.SemiBold else null)
    }
}
