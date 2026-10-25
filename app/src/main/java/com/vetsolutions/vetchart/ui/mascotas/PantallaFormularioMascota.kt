@file:OptIn(ExperimentalMaterial3Api::class)

package com.vetsolutions.vetchart.ui.mascotas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.vetsolutions.vetchart.modelo.Especie
import com.vetsolutions.vetchart.ui.Formatos
import com.vetsolutions.vetchart.ui.autenticacion.MensajeError
import com.vetsolutions.vetchart.ui.componentes.BotonPrincipal
import com.vetsolutions.vetchart.ui.componentes.CampoFecha
import com.vetsolutions.vetchart.ui.componentes.CampoTexto
import com.vetsolutions.vetchart.ui.componentes.PantallaBase
import com.vetsolutions.vetchart.ui.componentes.SelectorOpciones
import com.vetsolutions.vetchart.ui.vetViewModel

/** Formulario para registrar o editar una mascota, con validación de cada campo. */
@Composable
fun PantallaFormularioMascota(
    idMascota: String?,
    onAtras: () -> Unit,
    onGuardada: (String) -> Unit
) {
    val viewModel = vetViewModel { FormularioMascotaViewModel(idMascota, it) }
    val estado = viewModel.estado
    val enfoque = LocalFocusManager.current

    LaunchedEffect(estado.idGuardado) { estado.idGuardado?.let(onGuardada) }

    PantallaBase(
        titulo = if (estado.modoEdicion) "Editar mascota" else "Registrar mascota",
        onAtras = onAtras,
        conBarraInferior = false
    ) { relleno ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(relleno)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (estado.elegirPropietario) {
                SelectorOpciones(
                    etiqueta = "Propietario",
                    opciones = estado.propietarios,
                    seleccion = estado.propietario,
                    textoDe = { it.nombre },
                    onSeleccion = viewModel::cambiarPropietario,
                    error = estado.errorPropietario,
                    icono = Icons.Filled.Person
                )
            }
            CampoTexto(
                valor = estado.nombre,
                onCambio = viewModel::cambiarNombre,
                etiqueta = "Nombre de la mascota",
                error = estado.errorNombre,
                icono = Icons.Filled.Pets,
                capitalizacion = KeyboardCapitalization.Words
            )
            SelectorOpciones(
                etiqueta = "Especie",
                opciones = Especie.entries.toList(),
                seleccion = estado.especie,
                textoDe = { it.etiqueta },
                onSeleccion = viewModel::cambiarEspecie,
                error = estado.errorEspecie,
                icono = Icons.Filled.Category,
                habilitado = !estado.modoEdicion
            )
            CampoTexto(
                valor = estado.raza,
                onCambio = viewModel::cambiarRaza,
                etiqueta = "Raza",
                error = estado.errorRaza,
                ayuda = "Escriba «Criollo» si no tiene raza definida",
                capitalizacion = KeyboardCapitalization.Sentences
            )
            if (estado.modoEdicion) {
                // La fecha de nacimiento forma parte del expediente y no se edita.
                estado.fechaNacimiento?.let {
                    Text(
                        "Fecha de nacimiento: ${Formatos.fecha(it)}",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            } else {
                CampoFecha(
                    etiqueta = "Fecha de nacimiento",
                    fecha = estado.fechaNacimiento,
                    onFecha = viewModel::cambiarFecha,
                    error = estado.errorFecha,
                    ayuda = "Si no la conoce con exactitud, elija una aproximada",
                    permitirFuturas = false
                )
            }
            CampoTexto(
                valor = estado.peso,
                onCambio = viewModel::cambiarPeso,
                etiqueta = "Peso (kg)",
                error = estado.errorPeso,
                ayuda = "Entre 0.1 y 120 kg",
                icono = Icons.Filled.MonitorWeight,
                tipoTeclado = KeyboardType.Decimal
            )
            if (estado.alergiasActuales.isNotEmpty()) {
                Text(
                    "Alergias registradas: ${estado.alergiasActuales.joinToString()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            CampoTexto(
                valor = estado.alergias,
                onCambio = viewModel::cambiarAlergias,
                etiqueta = if (estado.modoEdicion) "Agregar alergias (opcional)" else "Alergias (opcional)",
                error = estado.errorAlergias,
                ayuda = "Sepárelas con comas, por ejemplo: Pollo, Penicilina",
                icono = Icons.Filled.Warning,
                accionTeclado = ImeAction.Done,
                alTerminar = { enfoque.clearFocus() },
                capitalizacion = KeyboardCapitalization.Sentences
            )

            estado.mensajeError?.let { MensajeError(it) }

            BotonPrincipal(
                texto = if (estado.modoEdicion) "Guardar cambios" else "Registrar mascota",
                icono = Icons.Filled.Save,
                onClick = {
                    enfoque.clearFocus()
                    viewModel.guardar()
                },
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}
