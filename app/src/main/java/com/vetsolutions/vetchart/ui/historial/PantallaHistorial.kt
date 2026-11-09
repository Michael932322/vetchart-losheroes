@file:OptIn(ExperimentalMaterial3Api::class)

package com.vetsolutions.vetchart.ui.historial

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Vaccines
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vetsolutions.vetchart.datos.ContenedorApp
import com.vetsolutions.vetchart.datos.RegistroActividad
import com.vetsolutions.vetchart.datos.TipoRegistro
import com.vetsolutions.vetchart.modelo.Rol
import com.vetsolutions.vetchart.ui.Formatos
import com.vetsolutions.vetchart.ui.componentes.CargandoPantalla
import com.vetsolutions.vetchart.ui.componentes.EstadoVacio
import com.vetsolutions.vetchart.ui.componentes.PantallaBase
import com.vetsolutions.vetchart.ui.componentes.TituloSeccion
import com.vetsolutions.vetchart.ui.vetViewModel
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

data class EstadoHistorial(
    val cargando: Boolean = true,
    val registros: List<RegistroActividad> = emptyList(),
    val filtro: TipoRegistro? = null,
    val enLaNube: Boolean = true,
    val esCliente: Boolean = false,
    val error: String? = null
) {
    val visibles: List<RegistroActividad>
        get() = if (filtro == null) registros else registros.filter { it.tipo == filtro }
}

/**
 * Historial de actividad (requerimiento 4): lee la colección `actividad` de
 * Firestore con una escucha en tiempo real. Cada cambio hecho en cualquier
 * dispositivo aparece aquí al instante. El cliente solo ve lo relacionado con
 * sus mascotas; las reglas de seguridad impiden que lea lo de otros.
 */
class HistorialViewModel(contenedor: ContenedorApp) : ViewModel() {

    var estado by mutableStateOf(EstadoHistorial(enLaNube = contenedor.sincronizacion.enLaNube))
        private set

    init {
        val sesion = contenedor.sesion.value
        if (sesion == null) {
            estado = estado.copy(cargando = false)
        } else {
            estado = estado.copy(esCliente = sesion.rol == Rol.CLIENTE)
            viewModelScope.launch {
                contenedor.sincronizacion.historial(sesion)
                    .catch { error ->
                        estado = estado.copy(cargando = false, error = "No se pudo leer el historial: ${error.localizedMessage}")
                    }
                    .collect { lista -> estado = estado.copy(cargando = false, registros = lista, error = null) }
            }
        }
    }

    fun filtrar(tipo: TipoRegistro?) {
        estado = estado.copy(filtro = tipo)
    }
}

@Composable
fun PantallaHistorial(onAtras: () -> Unit) {
    val viewModel = vetViewModel { HistorialViewModel(it) }
    val estado = viewModel.estado

    PantallaBase(titulo = "Historial de actividad", onAtras = onAtras, conBarraInferior = false) { relleno ->
        if (estado.cargando) {
            CargandoPantalla(Modifier.padding(relleno))
            return@PantallaBase
        }
        val porDia = estado.visibles.groupBy { it.fecha.toLocalDate() }
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(relleno),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            item {
                Text(
                    if (estado.esCliente) {
                        "Cambios en las mascotas, citas y expedientes de su cuenta, guardados en Cloud Firestore."
                    } else {
                        "Quién modificó cada registro y cuándo. Los registros no se pueden editar ni borrar."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            item {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(selected = estado.filtro == null, onClick = { viewModel.filtrar(null) }, label = { Text("Todo") })
                    listOf(TipoRegistro.MASCOTA, TipoRegistro.CITA, TipoRegistro.CONSULTA, TipoRegistro.VACUNA, TipoRegistro.USUARIO)
                        .filter { !estado.esCliente || it != TipoRegistro.USUARIO }
                        .forEach { tipo ->
                            FilterChip(
                                selected = estado.filtro == tipo,
                                onClick = { viewModel.filtrar(tipo) },
                                label = { Text(tipo.etiqueta) },
                                leadingIcon = { Icon(iconoDe(tipo), contentDescription = null) }
                            )
                        }
                }
            }
            estado.error?.let { mensaje ->
                item { Text(mensaje, color = MaterialTheme.colorScheme.error) }
            }
            if (porDia.isEmpty()) {
                item {
                    EstadoVacio(
                        icono = Icons.Filled.History,
                        titulo = "Sin actividad",
                        mensaje = "Los registros aparecerán aquí en cuanto se cree o modifique algo."
                    )
                }
            }
            porDia.forEach { (dia, registros) ->
                item(key = "dia-$dia") { TituloSeccion(Formatos.fechaLarga(dia)) }
                items(registros, key = { it.id }) { registro -> FilaRegistro(registro) }
            }
        }
    }
}

@Composable
private fun FilaRegistro(registro: RegistroActividad) {
    ListItem(
        leadingContent = { Icon(iconoDe(registro.tipo), contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        headlineContent = { Text(registro.accion, style = MaterialTheme.typography.bodyMedium) },
        supportingContent = {
            Text(
                buildString {
                    append(Formatos.hora(registro.fecha.toLocalTime()))
                    append(" · ")
                    append(registro.nombreUsuario.ifBlank { "Usuario" })
                    registro.rol?.let { append(" (${it.etiqueta})") }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    )
}

private fun iconoDe(tipo: TipoRegistro): ImageVector = when (tipo) {
    TipoRegistro.MASCOTA -> Icons.Filled.Pets
    TipoRegistro.CITA -> Icons.Filled.CalendarMonth
    TipoRegistro.CONSULTA -> Icons.Filled.MedicalServices
    TipoRegistro.VACUNA -> Icons.Filled.Vaccines
    TipoRegistro.USUARIO -> Icons.Filled.ManageAccounts
    TipoRegistro.SISTEMA -> Icons.Filled.Settings
}
