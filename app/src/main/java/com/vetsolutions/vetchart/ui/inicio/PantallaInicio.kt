@file:OptIn(ExperimentalMaterial3Api::class)

package com.vetsolutions.vetchart.ui.inicio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Vaccines
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.vetsolutions.vetchart.modelo.Rol
import com.vetsolutions.vetchart.ui.Formatos
import com.vetsolutions.vetchart.ui.ResumenCita
import com.vetsolutions.vetchart.ui.componentes.EstadoVacio
import com.vetsolutions.vetchart.ui.componentes.EtiquetaEstado
import com.vetsolutions.vetchart.ui.componentes.PantallaBase
import com.vetsolutions.vetchart.ui.componentes.TarjetaDato
import com.vetsolutions.vetchart.ui.componentes.TituloSeccion
import com.vetsolutions.vetchart.ui.vetViewModel
import java.time.LocalDate

/** Menú principal de la aplicación (Figura 4 del Anexo A). */
@Composable
fun PantallaInicio(
    onMascotas: () -> Unit,
    onCitas: () -> Unit,
    onNuevaCita: () -> Unit,
    onReportes: () -> Unit,
    onHistorial: () -> Unit,
    onVerMascota: (String) -> Unit
) {
    val viewModel = vetViewModel { InicioViewModel(it) }
    val estado = viewModel.estado

    PantallaBase(titulo = "VetChart Los Héroes") { relleno ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(relleno),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column {
                    Text("Hola, ${estado.nombre}", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "${estado.rol.etiqueta} · ${Formatos.fechaLarga(LocalDate.now())}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TarjetaDato(Icons.Filled.Pets, "Mascotas activas", "${estado.mascotas}", Modifier.weight(1f))
                    TarjetaDato(Icons.Filled.Event, "Citas vigentes", "${estado.citasVigentes}", Modifier.weight(1f))
                    TarjetaDato(Icons.Filled.CalendarMonth, "Citas hoy", "${estado.citasHoy}", Modifier.weight(1f))
                }
            }
            item {
                TarjetaProximaCita(
                    cita = estado.proximaCita,
                    onNuevaCita = onNuevaCita,
                    onVerMascota = onVerMascota
                )
            }
            item { TituloSeccion("Accesos rápidos") }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AccesoRapido(Icons.Filled.Pets, "Mascotas", onMascotas, Modifier.weight(1f))
                    AccesoRapido(Icons.Filled.CalendarMonth, "Citas", onCitas, Modifier.weight(1f))
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AccesoRapido(Icons.Filled.AddCircle, "Nueva cita", onNuevaCita, Modifier.weight(1f))
                    if (estado.rol != Rol.CLIENTE) {
                        AccesoRapido(Icons.Filled.BarChart, "Reportes", onReportes, Modifier.weight(1f))
                    } else {
                        AccesoRapido(Icons.Filled.History, "Historial", onHistorial, Modifier.weight(1f))
                    }
                }
            }
            if (estado.rol != Rol.CLIENTE) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        AccesoRapido(Icons.Filled.History, "Historial", onHistorial, Modifier.weight(1f))
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
            item { TituloSeccion("Recordatorios de los próximos 15 días") }
            if (estado.recordatorios.isEmpty()) {
                item {
                    EstadoVacio(
                        icono = Icons.Filled.NotificationsNone,
                        titulo = "Sin recordatorios",
                        mensaje = "No hay vacunas ni citas próximas por ahora."
                    )
                }
            } else {
                items(estado.recordatorios, key = { it.clave }) { aviso -> FilaRecordatorio(aviso) }
            }
        }
    }
}

@Composable
private fun TarjetaProximaCita(
    cita: ResumenCita?,
    onNuevaCita: () -> Unit,
    onVerMascota: (String) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        ),
        onClick = { if (cita != null) onVerMascota(cita.idMascota) else onNuevaCita() }
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Próxima cita", style = MaterialTheme.typography.labelLarge)
            if (cita == null) {
                Text("No hay citas programadas.", style = MaterialTheme.typography.titleMedium)
                FilledTonalButton(onClick = onNuevaCita) { Text("Agendar una cita") }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${cita.mascota} · ${cita.tipo.etiqueta}",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    EtiquetaEstado(cita.estado)
                }
                Text(Formatos.fechaHora(cita.fechaHora), style = MaterialTheme.typography.bodyLarge)
                Text("Con ${cita.veterinario}", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun AccesoRapido(icono: ImageVector, texto: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    ElevatedCard(onClick = onClick, modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icono, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.size(12.dp))
            Text(texto, style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
private fun FilaRecordatorio(aviso: ItemRecordatorio) {
    ListItem(
        headlineContent = { Text(aviso.mascota) },
        supportingContent = { Text(aviso.mensaje) },
        leadingContent = {
            Icon(
                if (aviso.esVacuna) Icons.Filled.Vaccines else Icons.Filled.Event,
                contentDescription = if (aviso.esVacuna) "Vacuna" else "Cita",
                tint = if (aviso.vencido) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
        },
        trailingContent = {
            Text(
                if (aviso.vencido) "Vencida" else Formatos.fecha(aviso.fecha),
                style = MaterialTheme.typography.labelMedium,
                color = if (aviso.vencido) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface)
    )
}
