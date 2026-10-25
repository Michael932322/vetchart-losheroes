@file:OptIn(ExperimentalMaterial3Api::class)

package com.vetsolutions.vetchart.ui.mascotas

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Card
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.vetsolutions.vetchart.modelo.Especie
import com.vetsolutions.vetchart.ui.Formatos
import com.vetsolutions.vetchart.ui.ResumenMascota
import com.vetsolutions.vetchart.ui.componentes.AvatarInicial
import com.vetsolutions.vetchart.ui.componentes.CampoTexto
import com.vetsolutions.vetchart.ui.componentes.CargandoPantalla
import com.vetsolutions.vetchart.ui.componentes.EstadoVacio
import com.vetsolutions.vetchart.ui.componentes.Etiqueta
import com.vetsolutions.vetchart.ui.componentes.PantallaBase
import com.vetsolutions.vetchart.ui.vetViewModel

/** Lista de mascotas con búsqueda y filtros (Figura 5 del Anexo A). */
@Composable
fun PantallaMascotas(onMascota: (String) -> Unit, onNueva: () -> Unit) {
    val viewModel = vetViewModel { MascotasViewModel(it) }
    val estado = viewModel.estado

    PantallaBase(
        titulo = "Mascotas",
        botonFlotante = {
            if (estado.puedeRegistrar) {
                ExtendedFloatingActionButton(
                    onClick = onNueva,
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text("Registrar") }
                )
            }
        }
    ) { relleno ->
        if (estado.cargando) {
            CargandoPantalla(Modifier.padding(relleno))
            return@PantallaBase
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(relleno),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                CampoTexto(
                    valor = estado.busqueda,
                    onCambio = viewModel::buscar,
                    etiqueta = "Buscar por nombre, raza o propietario",
                    icono = Icons.Filled.Search,
                    accionTeclado = ImeAction.Search,
                    iconoFinal = if (estado.busqueda.isNotEmpty()) {
                        {
                            IconButton(onClick = { viewModel.buscar("") }) {
                                Icon(Icons.Filled.Clear, contentDescription = "Limpiar búsqueda")
                            }
                        }
                    } else {
                        null
                    }
                )
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(Especie.entries.toList()) { especie ->
                        val seleccionada = estado.especie == especie
                        FilterChip(
                            selected = seleccionada,
                            onClick = { viewModel.filtrarEspecie(especie) },
                            label = { Text(especie.etiqueta) },
                            leadingIcon = if (seleccionada) {
                                { Icon(Icons.Filled.Check, null, Modifier.size(FilterChipDefaults.IconSize)) }
                            } else {
                                null
                            }
                        )
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${estado.visibles.size} mascota(s)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Text("Ver dadas de baja", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.size(8.dp))
                    Switch(checked = estado.incluirInactivas, onCheckedChange = viewModel::cambiarIncluirInactivas)
                }
            }
            if (estado.visibles.isEmpty()) {
                item {
                    EstadoVacio(
                        icono = Icons.Filled.Pets,
                        titulo = if (estado.todas.isEmpty()) "Aún no hay mascotas" else "Sin resultados",
                        mensaje = if (estado.todas.isEmpty()) {
                            "Registre su primera mascota con el botón Registrar."
                        } else {
                            "Pruebe con otro texto o quite los filtros."
                        }
                    )
                }
            } else {
                items(estado.visibles, key = { it.id }) { mascota ->
                    TarjetaMascota(mascota, estado.mostrarPropietario, onClick = { onMascota(mascota.id) })
                }
            }
        }
    }
}

@Composable
private fun TarjetaMascota(mascota: ResumenMascota, mostrarPropietario: Boolean, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvatarInicial(mascota.nombre)
            Spacer(Modifier.size(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(mascota.nombre, style = MaterialTheme.typography.titleMedium)
                    if (!mascota.activa) {
                        Spacer(Modifier.size(8.dp))
                        Etiqueta("De baja", MaterialTheme.colorScheme.outline)
                    }
                }
                Text(
                    "${mascota.especie.etiqueta} · ${mascota.raza}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    "${mascota.edad} · ${Formatos.peso(mascota.pesoKg)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (mostrarPropietario) {
                    Text(
                        "Propietario: ${mascota.propietario}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = null)
        }
    }
}
