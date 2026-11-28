@file:OptIn(ExperimentalMaterial3Api::class)

package com.vetsolutions.vetchart.ui.mascotas

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Vaccines
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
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
import com.vetsolutions.vetchart.ui.Formatos
import com.vetsolutions.vetchart.ui.ResumenCita
import com.vetsolutions.vetchart.ui.componentes.AvatarInicial
import com.vetsolutions.vetchart.modelo.TipoVacuna
import com.vetsolutions.vetchart.ui.componentes.BotonPrincipal
import com.vetsolutions.vetchart.ui.componentes.CampoFecha
import com.vetsolutions.vetchart.ui.componentes.CampoTexto
import com.vetsolutions.vetchart.ui.componentes.SelectorOpciones
import com.vetsolutions.vetchart.ui.componentes.CargandoPantalla
import com.vetsolutions.vetchart.ui.componentes.DialogoConfirmacion
import com.vetsolutions.vetchart.ui.componentes.EstadoVacio
import com.vetsolutions.vetchart.ui.componentes.Etiqueta
import com.vetsolutions.vetchart.ui.componentes.EtiquetaEstado
import com.vetsolutions.vetchart.ui.componentes.PantallaBase
import com.vetsolutions.vetchart.ui.tema.EstadoConfirmada
import com.vetsolutions.vetchart.ui.vetViewModel
import java.time.LocalDate

private val pestanas = listOf("Historial", "Vacunas", "Citas")

/** Detalle de la mascota con pestañas de historial, vacunas y citas (Figuras 6 y 9). */
@Composable
fun PantallaDetalleMascota(
    idMascota: String,
    onAtras: () -> Unit,
    onEditar: () -> Unit,
    onAgendar: () -> Unit
) {
    val viewModel = vetViewModel { DetalleMascotaViewModel(idMascota, it) }
    val estado = viewModel.estado
    val mensajes = remember { SnackbarHostState() }
    var pestana by rememberSaveable { mutableIntStateOf(0) }
    var confirmarEliminar by rememberSaveable { mutableStateOf(false) }
    var aplicarVacuna by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(estado.mensaje) {
        estado.mensaje?.let {
            mensajes.showSnackbar(it)
            viewModel.mensajeMostrado()
        }
    }
    LaunchedEffect(estado.eliminada) { if (estado.eliminada) onAtras() }

    PantallaBase(
        titulo = estado.mascota?.nombre ?: "Mascota",
        onAtras = onAtras,
        conBarraInferior = false,
        estadoMensajes = mensajes,
        acciones = {
            if (estado.puedeEditar) {
                IconButton(onClick = onEditar) { Icon(Icons.Filled.Edit, contentDescription = "Editar mascota") }
            }
            if (estado.puedeEliminar) {
                IconButton(onClick = { confirmarEliminar = true }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Eliminar mascota")
                }
            }
        }
    ) { relleno ->
        val mascota = estado.mascota
        when {
            estado.cargando -> CargandoPantalla(Modifier.padding(relleno))
            mascota == null -> EstadoVacio(
                icono = Icons.Filled.Pets,
                titulo = "No disponible",
                mensaje = estado.error ?: "No se encontró la mascota.",
                modifier = Modifier.padding(relleno)
            )
            else -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(relleno),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { EncabezadoMascota(estado) }
                if (mascota.activa) {
                    item { BotonPrincipal("Agendar cita", onClick = onAgendar, icono = Icons.Filled.EventAvailable) }
                }
                item {
                    TabRow(selectedTabIndex = pestana) {
                        val conteos = listOf(estado.consultas.size, estado.vacunas.size, estado.citas.size)
                        pestanas.forEachIndexed { indice, titulo ->
                            Tab(
                                selected = pestana == indice,
                                onClick = { pestana = indice },
                                text = { Text("$titulo (${conteos[indice]})") }
                            )
                        }
                    }
                }
                when (pestana) {
                    0 -> if (estado.consultas.isEmpty()) {
                        item { EstadoVacio(Icons.Filled.MedicalServices, "Sin consultas", "Aún no hay atenciones registradas.") }
                    } else {
                        items(estado.consultas, key = { it.id }) { consulta ->
                            EventoHistorial(consulta, esUltimo = consulta == estado.consultas.last())
                        }
                    }
                    1 -> {
                        if (estado.puedeVacunar) {
                            item {
                                OutlinedButton(onClick = { aplicarVacuna = true }, modifier = Modifier.fillMaxWidth()) {
                                    Icon(Icons.Filled.Vaccines, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Aplicar vacuna")
                                }
                            }
                        }
                        if (estado.vacunasPendientes.isNotEmpty()) {
                            item { VacunasPendientes(estado.vacunasPendientes) }
                        }
                        if (estado.vacunas.isEmpty()) {
                            item { EstadoVacio(Icons.Filled.Vaccines, "Sin vacunas", "No hay dosis registradas.") }
                        } else {
                            items(estado.vacunas, key = { it.id }) { vacuna -> FilaVacuna(vacuna) }
                        }
                    }
                    else -> if (estado.citas.isEmpty()) {
                        item { EstadoVacio(Icons.Filled.EventAvailable, "Sin citas", "Esta mascota no tiene citas.") }
                    } else {
                        items(estado.citas, key = { it.id }) { cita -> FilaCitaMascota(cita) }
                    }
                }
            }
        }
    }

    if (aplicarVacuna) {
        DialogoAplicarVacuna(
            tipos = estado.tiposVacuna,
            onGuardar = { tipo, fecha, lote ->
                val error = viewModel.aplicarVacuna(tipo, fecha, lote)
                if (error == null) aplicarVacuna = false
                error
            },
            onCerrar = { aplicarVacuna = false }
        )
    }

    if (confirmarEliminar) {
        DialogoConfirmacion(
            titulo = "¿Eliminar a ${estado.mascota?.nombre}?",
            mensaje = "Si la mascota tiene historial clínico, se dará de baja y su expediente se conservará.",
            textoConfirmar = "Eliminar",
            onConfirmar = {
                confirmarEliminar = false
                viewModel.eliminar()
            },
            onCancelar = { confirmarEliminar = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EncabezadoMascota(estado: EstadoDetalleMascota) {
    val mascota = estado.mascota ?: return
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AvatarInicial(mascota.nombre, tamano = 56)
                Spacer(Modifier.size(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(mascota.nombre, style = MaterialTheme.typography.titleLarge)
                    Text("${mascota.especie.etiqueta} · ${mascota.raza}", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Propietario: ${mascota.propietario}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!mascota.activa) Etiqueta("De baja", MaterialTheme.colorScheme.outline)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SuggestionChip(onClick = {}, label = { Text("Edad: ${mascota.edad}") })
                SuggestionChip(onClick = {}, label = { Text("Peso: ${Formatos.peso(mascota.pesoKg)}") })
                estado.fechaNacimiento?.let {
                    SuggestionChip(onClick = {}, label = { Text("Nació: ${Formatos.fecha(it)}") })
                }
            }
            if (mascota.alergias.isEmpty()) {
                Text(
                    "Sin alergias registradas",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    mascota.alergias.forEach { alergia ->
                        AssistChip(
                            onClick = {},
                            label = { Text("Alergia: $alergia") },
                            leadingIcon = {
                                Icon(Icons.Filled.Warning, null, tint = MaterialTheme.colorScheme.error)
                            }
                        )
                    }
                }
            }
        }
    }
}

/** Elemento de la línea de tiempo del historial clínico (Figura 9). */
@Composable
private fun EventoHistorial(consulta: ItemConsulta, esUltimo: Boolean) {
    Row(Modifier.height(IntrinsicSize.Min)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(24.dp)) {
            Box(
                Modifier
                    .padding(top = 6.dp)
                    .size(12.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape)
            )
            if (!esUltimo) {
                Box(
                    Modifier
                        .width(2.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
            }
        }
        Spacer(Modifier.size(8.dp))
        OutlinedCard(Modifier.weight(1f).padding(bottom = 4.dp)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    Formatos.fechaHora(consulta.fecha),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(consulta.diagnostico, style = MaterialTheme.typography.titleSmall)
                Text("Motivo: ${consulta.motivo}", style = MaterialTheme.typography.bodySmall)
                Text("Tratamiento: ${consulta.tratamiento}", style = MaterialTheme.typography.bodySmall)
                Text(
                    "${consulta.veterinario} · ${Formatos.peso(consulta.peso)} · ${Formatos.dinero(consulta.costo)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VacunasPendientes(pendientes: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Vacunas del esquema aún no aplicadas", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            pendientes.forEach { SuggestionChip(onClick = {}, label = { Text(it) }) }
        }
    }
}

@Composable
private fun FilaVacuna(vacuna: ItemVacuna) {
    ListItem(
        leadingContent = {
            Icon(
                Icons.Filled.Vaccines,
                contentDescription = null,
                tint = if (vacuna.vencida) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
        },
        headlineContent = { Text(vacuna.nombre) },
        supportingContent = {
            Text(
                "Dosis ${vacuna.dosis} aplicada el ${Formatos.fecha(vacuna.aplicada)} · lote ${vacuna.lote}\n" +
                    (if (vacuna.esquemaCompleto) "Refuerzo: " else "Siguiente dosis: ") + Formatos.fecha(vacuna.proxima)
            )
        },
        trailingContent = {
            if (vacuna.vencida) {
                Etiqueta("Vencida", MaterialTheme.colorScheme.error)
            } else {
                Etiqueta("Al día", EstadoConfirmada)
            }
        }
    )
}

@Composable
private fun FilaCitaMascota(cita: ResumenCita) {
    ListItem(
        headlineContent = { Text(cita.tipo.etiqueta) },
        supportingContent = { Text("${Formatos.fechaHora(cita.fechaHora)}\nCon ${cita.veterinario}") },
        trailingContent = { EtiquetaEstado(cita.estado) }
    )
}

/** Diálogo del médico veterinario para registrar una dosis de vacuna. */
@Composable
private fun DialogoAplicarVacuna(
    tipos: List<TipoVacuna>,
    onGuardar: (TipoVacuna?, LocalDate?, String) -> String?,
    onCerrar: () -> Unit
) {
    var tipo by remember { mutableStateOf(tipos.firstOrNull()) }
    var fecha by remember { mutableStateOf<LocalDate?>(LocalDate.now()) }
    var lote by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("Aplicar vacuna") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SelectorOpciones(
                    etiqueta = "Vacuna",
                    opciones = tipos,
                    seleccion = tipo,
                    textoDe = { it.etiqueta },
                    onSeleccion = {
                        tipo = it
                        error = null
                    }
                )
                CampoFecha(
                    etiqueta = "Fecha de aplicación",
                    fecha = fecha,
                    onFecha = {
                        fecha = it
                        error = null
                    },
                    permitirFuturas = false
                )
                CampoTexto(
                    valor = lote,
                    onCambio = {
                        lote = it.take(20).uppercase()
                        error = null
                    },
                    etiqueta = "Lote",
                    ayuda = "Ejemplo: RB-2026-118",
                    error = error
                )
            }
        },
        confirmButton = { TextButton(onClick = { error = onGuardar(tipo, fecha, lote) }) { Text("Registrar") } },
        dismissButton = { TextButton(onClick = onCerrar) { Text("Cancelar") } }
    )
}
