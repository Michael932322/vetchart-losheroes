@file:OptIn(ExperimentalMaterial3Api::class)

package com.vetsolutions.vetchart.ui.componentes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import com.vetsolutions.vetchart.ui.Formatos
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Campo de texto reutilizable. Es un composable sin estado (stateless): recibe
 * el valor y avisa los cambios con [onCambio]; el estado vive en el ViewModel.
 * Si [error] no es nulo, el campo se marca en rojo y muestra el mensaje.
 */
@Composable
fun CampoTexto(
    valor: String,
    onCambio: (String) -> Unit,
    etiqueta: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    ayuda: String? = null,
    icono: ImageVector? = null,
    tipoTeclado: KeyboardType = KeyboardType.Text,
    accionTeclado: ImeAction = ImeAction.Next,
    alTerminar: (() -> Unit)? = null,
    capitalizacion: KeyboardCapitalization = KeyboardCapitalization.None,
    multilinea: Boolean = false,
    transformacion: VisualTransformation = VisualTransformation.None,
    iconoFinal: @Composable (() -> Unit)? = null,
    soloLectura: Boolean = false,
    habilitado: Boolean = true
) {
    OutlinedTextField(
        value = valor,
        onValueChange = onCambio,
        modifier = modifier.fillMaxWidth(),
        label = { Text(etiqueta) },
        leadingIcon = icono?.let { { Icon(it, contentDescription = null) } },
        trailingIcon = iconoFinal,
        isError = error != null,
        supportingText = (error ?: ayuda)?.let { texto -> { Text(texto) } },
        singleLine = !multilinea,
        minLines = if (multilinea) 3 else 1,
        readOnly = soloLectura,
        enabled = habilitado,
        visualTransformation = transformacion,
        keyboardOptions = KeyboardOptions(
            capitalization = capitalizacion,
            keyboardType = tipoTeclado,
            imeAction = accionTeclado
        ),
        keyboardActions = if (alTerminar != null) {
            KeyboardActions(onDone = { alTerminar() })
        } else {
            KeyboardActions.Default
        }
    )
}

/** Campo de contraseña con botón para mostrar u ocultar el texto. */
@Composable
fun CampoContrasena(
    valor: String,
    onCambio: (String) -> Unit,
    etiqueta: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    ayuda: String? = null,
    accionTeclado: ImeAction = ImeAction.Next,
    alTerminar: (() -> Unit)? = null
) {
    var visible by rememberSaveable { mutableStateOf(false) }
    CampoTexto(
        valor = valor,
        onCambio = onCambio,
        etiqueta = etiqueta,
        modifier = modifier,
        error = error,
        ayuda = ayuda,
        icono = Icons.Filled.Lock,
        tipoTeclado = KeyboardType.Password,
        accionTeclado = accionTeclado,
        alTerminar = alTerminar,
        transformacion = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        iconoFinal = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    imageVector = if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription = if (visible) "Ocultar contraseña" else "Mostrar contraseña"
                )
            }
        }
    )
}

/** Lista desplegable de Material 3 para elegir una opción de [opciones]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> SelectorOpciones(
    etiqueta: String,
    opciones: List<T>,
    seleccion: T?,
    textoDe: (T) -> String,
    onSeleccion: (T) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    icono: ImageVector? = null,
    habilitado: Boolean = true
) {
    var abierto by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = abierto && habilitado,
        onExpandedChange = { if (habilitado) abierto = it },
        modifier = modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = seleccion?.let(textoDe).orEmpty(),
            onValueChange = {},
            readOnly = true,
            enabled = habilitado,
            singleLine = true,
            label = { Text(etiqueta) },
            leadingIcon = icono?.let { { Icon(it, contentDescription = null) } },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = abierto) },
            isError = error != null,
            supportingText = error?.let { texto -> { Text(texto) } },
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable, habilitado)
                .fillMaxWidth()
        )
        ExposedDropdownMenu(expanded = abierto, onDismissRequest = { abierto = false }) {
            opciones.forEach { opcion ->
                DropdownMenuItem(
                    text = { Text(textoDe(opcion)) },
                    onClick = {
                        onSeleccion(opcion)
                        abierto = false
                    },
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                )
            }
        }
    }
}

/**
 * Campo de fecha que abre el DatePicker de Material 3. Con [permitirFuturas] y
 * [permitirPasadas] se bloquean en el calendario las fechas que no aplican
 * (por ejemplo, una fecha de nacimiento no puede ser futura).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CampoFecha(
    etiqueta: String,
    fecha: LocalDate?,
    onFecha: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    ayuda: String? = null,
    permitirPasadas: Boolean = true,
    permitirFuturas: Boolean = true
) {
    var mostrarCalendario by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxWidth()) {
        CampoTexto(
            valor = fecha?.let { Formatos.fecha(it) }.orEmpty(),
            onCambio = {},
            etiqueta = etiqueta,
            error = error,
            ayuda = ayuda,
            icono = Icons.Filled.CalendarMonth,
            soloLectura = true
        )
        // Capa transparente: un campo de solo lectura no recibe clics por sí solo.
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable(onClickLabel = "Elegir fecha") { mostrarCalendario = true }
        )
    }

    if (mostrarCalendario) {
        val hoy = LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val estado = rememberDatePickerState(
            initialSelectedDateMillis = fecha?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    (permitirFuturas || utcTimeMillis <= hoy) && (permitirPasadas || utcTimeMillis >= hoy)
            }
        )
        DatePickerDialog(
            onDismissRequest = { mostrarCalendario = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        estado.selectedDateMillis?.let { millis ->
                            onFecha(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
                        }
                        mostrarCalendario = false
                    },
                    enabled = estado.selectedDateMillis != null
                ) { Text("Aceptar") }
            },
            dismissButton = {
                TextButton(onClick = { mostrarCalendario = false }) { Text("Cancelar") }
            }
        ) {
            DatePicker(state = estado)
        }
    }
}
