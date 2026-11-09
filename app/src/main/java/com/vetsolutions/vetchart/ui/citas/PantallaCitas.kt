@file:OptIn(ExperimentalMaterial3Api::class)

package com.vetsolutions.vetchart.ui.citas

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vetsolutions.vetchart.modelo.EstadoCita
import com.vetsolutions.vetchart.modelo.Rol
import com.vetsolutions.vetchart.ui.Formatos
import com.vetsolutions.vetchart.ui.ResumenCita
import com.vetsolutions.vetchart.ui.componentes.CampoTexto
import com.vetsolutions.vetchart.ui.componentes.CargandoPantalla
import com.vetsolutions.vetchart.ui.componentes.EstadoVacio
import com.vetsolutions.vetchart.ui.componentes.EtiquetaEstado
import com.vetsolutions.vetchart.ui.componentes.PantallaBase
import com.vetsolutions.vetchart.ui.vetViewModel

/** Citas próximas e historial (Figura 7 del Anexo A). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaCitas(onNueva: () -> Unit, onAtender: (String) -> Unit) {
    val viewModel = vetViewModel { CitasViewModel(it) }
    val estado = viewModel.estado
    val mensajes = remember { SnackbarHostState() }
    var vista by rememberSaveable { mutableIntStateOf(0) }
    var citaACancelar by remember { mutableStateOf<ResumenCita?>(null) }

    LaunchedEffect(estado.mensaje) {
        estado.mensaje?.let {
            mensajes.showSnackbar(it)
            viewModel.mensajeMostrado()
        }
    }

    PantallaBase(
        titulo = "Citas",
        estadoMensajes = mensajes,
        botonFlotante = {
            ExtendedFloatingActionButton(
                onClick = onNueva,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Nueva cita") }
            )
        }
    ) { relleno ->
        if (estado.cargando) {
            CargandoPantalla(Modifier.padding(relleno))
            return@PantallaBase
        }
        val lista = if (vista == 0) estado.proximas else estado.historial
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(relleno),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf("Próximas (${estado.proximas.size})", "Historial (${estado.historial.size})")
                        .forEachIndexed { indice, texto ->
                            SegmentedButton(
                                selected = vista == indice,
                                onClick = { vista = indice },
                                shape = SegmentedButtonDefaults.itemShape(index = indice, count = 2)
                            ) { Text(texto) }
                        }
                }
            }
            if (lista.isEmpty()) {
                item {
                    EstadoVacio(
                        icono = Icons.Filled.CalendarMonth,
                        titulo = if (vista == 0) "No hay citas próximas" else "Sin historial",
                        mensaje = if (vista == 0) "Use «Nueva cita» para agendar una." else "Las citas atendidas o canceladas aparecerán aquí."
                    )
                }
            } else {
                items(lista, key = { it.id }) { cita ->
                    TarjetaCita(
                        cita = cita,
                        // Solo el médico veterinario registra información clínica (Tabla 3).
                        puedeAtender = estado.rol == Rol.VETERINARIO,
                        onConfirmar = { viewModel.confirmar(cita.id) },
                        onCancelar = { citaACancelar = cita },
                        onAtender = { onAtender(cita.id) }
                    )
                }
            }
        }
    }

    citaACancelar?.let { cita ->
        DialogoCancelar(
            cita = cita,
            onConfirmar = { motivo ->
                val error = viewModel.cancelar(cita.id, motivo)
                if (error == null) citaACancelar = null
                error
            },
            onCerrar = { citaACancelar = null }
        )
    }
}

@Composable
private fun TarjetaCita(
    cita: ResumenCita,
    puedeAtender: Boolean,
    onConfirmar: () -> Unit,
    onCancelar: () -> Unit,
    onAtender: () -> Unit
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(cita.mascota, style = MaterialTheme.typography.titleMedium)
                    Text(cita.tipo.etiqueta, style = MaterialTheme.typography.bodyMedium)
                }
                EtiquetaEstado(cita.estado)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text(Formatos.fechaHora(cita.fechaHora), style = MaterialTheme.typography.bodyMedium)
            }
            Text(
                buildString {
                    append("Con ${cita.veterinario}")
                    cita.costoEstimado?.let { append(" · Costo estimado ${Formatos.dinero(it)}") }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (cita.notas.isNotBlank()) {
                Text("Notas: ${cita.notas}", style = MaterialTheme.typography.bodySmall)
            }
            if (cita.vigente) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                ) {
                    OutlinedButton(onClick = onCancelar) { Text(if (puedeAtender) "Cancelar" else "Cancelar cita") }
                    if (cita.estado == EstadoCita.PENDIENTE) {
                        FilledTonalButton(onClick = onConfirmar) { Text("Confirmar") }
                    }
                    if (puedeAtender) {
                        Button(onClick = onAtender) { Text("Atender") }
                    }
                }
            }
        }
    }
}

@Composable
private fun DialogoCancelar(
    cita: ResumenCita,
    onConfirmar: (String) -> String?,
    onCerrar: () -> Unit
) {
    var motivo by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("Cancelar cita") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${cita.mascota} · ${Formatos.fechaHora(cita.fechaHora)}")
                CampoTexto(
                    valor = motivo,
                    onCambio = {
                        motivo = it.take(120)
                        error = null
                    },
                    etiqueta = "Motivo de la cancelación",
                    error = error
                )
            }
        },
        confirmButton = { TextButton(onClick = { error = onConfirmar(motivo) }) { Text("Cancelar cita") } },
        dismissButton = { TextButton(onClick = onCerrar) { Text("Volver") } }
    )
}
