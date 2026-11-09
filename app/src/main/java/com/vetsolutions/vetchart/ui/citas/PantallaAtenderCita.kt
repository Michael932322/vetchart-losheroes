package com.vetsolutions.vetchart.ui.citas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import com.vetsolutions.vetchart.datos.ContenedorApp
import com.vetsolutions.vetchart.excepciones.VetChartException
import com.vetsolutions.vetchart.ui.Formatos
import com.vetsolutions.vetchart.ui.autenticacion.MensajeError
import com.vetsolutions.vetchart.ui.componentes.BotonPrincipal
import com.vetsolutions.vetchart.ui.componentes.CampoTexto
import com.vetsolutions.vetchart.ui.componentes.CargandoPantalla
import com.vetsolutions.vetchart.ui.componentes.PantallaBase
import com.vetsolutions.vetchart.ui.vetViewModel
import com.vetsolutions.vetchart.util.ReglasFormulario
import java.time.LocalDateTime

data class EstadoAtenderCita(
    val cargando: Boolean = true,
    val mascota: String = "",
    val tipo: String = "",
    val fechaHora: LocalDateTime? = null,
    val alergias: List<String> = emptyList(),
    val motivo: String = "",
    val diagnostico: String = "",
    val tratamiento: String = "",
    val peso: String = "",
    val mostrarErrores: Boolean = false,
    val guardando: Boolean = false,
    val mensajeError: String? = null,
    val guardada: Boolean = false
) {
    private fun siCorresponde(error: String?) = if (mostrarErrores) error else null
    val errorMotivo get() = siCorresponde(ReglasFormulario.textoClinico(motivo, "motivo", 120))
    val errorDiagnostico get() = siCorresponde(ReglasFormulario.textoClinico(diagnostico, "diagnóstico", 200))
    val errorTratamiento get() = siCorresponde(ReglasFormulario.textoClinico(tratamiento, "tratamiento", 200))
    val errorPeso get() = siCorresponde(ReglasFormulario.peso(peso))
    val esValido: Boolean
        get() = listOf(
            ReglasFormulario.textoClinico(motivo, "motivo", 120),
            ReglasFormulario.textoClinico(diagnostico, "diagnóstico", 200),
            ReglasFormulario.textoClinico(tratamiento, "tratamiento", 200),
            ReglasFormulario.peso(peso)
        ).all { it == null }
}

/**
 * Atención de una cita (historial clínico, Figura 9): el médico veterinario
 * registra motivo, diagnóstico, tratamiento y peso. Al guardar, la consulta se
 * crea en Firestore, la cita pasa a "Atendida" y el peso de la mascota se
 * actualiza; el cliente lo ve en su teléfono en tiempo real.
 */
class AtenderCitaViewModel(private val idCita: String, private val contenedor: ContenedorApp) : ViewModel() {

    var estado by mutableStateOf(EstadoAtenderCita())
        private set

    init {
        val cita = contenedor.datos.citas.buscar(idCita)
        val mascota = cita?.let { contenedor.datos.mascotas.buscar(it.idMascota) }
        estado = if (cita == null || mascota == null) {
            EstadoAtenderCita(cargando = false, mensajeError = "No se encontró la cita.")
        } else {
            EstadoAtenderCita(
                cargando = false,
                mascota = mascota.nombre,
                tipo = cita.tipo.etiqueta,
                fechaHora = cita.fechaHora,
                alergias = mascota.alergias,
                motivo = cita.notas.ifBlank { cita.tipo.etiqueta }.take(120),
                peso = mascota.pesoKg.toString()
            )
        }
    }

    fun cambiarMotivo(valor: String) = actualizar { copy(motivo = valor.take(120)) }
    fun cambiarDiagnostico(valor: String) = actualizar { copy(diagnostico = valor.take(200)) }
    fun cambiarTratamiento(valor: String) = actualizar { copy(tratamiento = valor.take(200)) }
    fun cambiarPeso(valor: String) = actualizar { copy(peso = ReglasFormulario.filtrarDecimal(valor)) }

    private inline fun actualizar(cambio: EstadoAtenderCita.() -> EstadoAtenderCita) {
        estado = estado.cambio().copy(mensajeError = null)
    }

    fun guardar() {
        if (estado.guardando) return
        estado = estado.copy(mostrarErrores = true)
        if (!estado.esValido) return
        try {
            contenedor.servicioClinico.registrarConsulta(
                contenedor.sesionActual(),
                idCita,
                estado.motivo,
                estado.diagnostico,
                estado.tratamiento,
                estado.peso.toDouble()
            )
            contenedor.notificarCambio()
            estado = estado.copy(guardada = true)
        } catch (e: VetChartException) {
            estado = estado.copy(mensajeError = e.message)
        }
    }
}

@Composable
fun PantallaAtenderCita(idCita: String, onAtras: () -> Unit, onGuardada: () -> Unit) {
    val viewModel = vetViewModel { AtenderCitaViewModel(idCita, it) }
    val estado = viewModel.estado

    LaunchedEffect(estado.guardada) {
        if (estado.guardada) onGuardada()
    }

    PantallaBase(titulo = "Atender cita", onAtras = onAtras, conBarraInferior = false) { relleno ->
        if (estado.cargando) {
            CargandoPantalla(Modifier.padding(relleno))
            return@PantallaBase
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(relleno)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(estado.mascota, style = MaterialTheme.typography.titleMedium)
                    Text(estado.tipo, style = MaterialTheme.typography.bodyMedium)
                    estado.fechaHora?.let { Text(Formatos.fechaHora(it), style = MaterialTheme.typography.bodySmall) }
                    if (estado.alergias.isNotEmpty()) {
                        Text(
                            "Alergias: ${estado.alergias.joinToString()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
            CampoTexto(
                valor = estado.motivo,
                onCambio = viewModel::cambiarMotivo,
                etiqueta = "Motivo de la consulta",
                error = estado.errorMotivo,
                capitalizacion = KeyboardCapitalization.Sentences
            )
            CampoTexto(
                valor = estado.diagnostico,
                onCambio = viewModel::cambiarDiagnostico,
                etiqueta = "Diagnóstico",
                error = estado.errorDiagnostico,
                icono = Icons.Filled.MedicalServices,
                capitalizacion = KeyboardCapitalization.Sentences,
                multilinea = true
            )
            CampoTexto(
                valor = estado.tratamiento,
                onCambio = viewModel::cambiarTratamiento,
                etiqueta = "Tratamiento e indicaciones",
                error = estado.errorTratamiento,
                capitalizacion = KeyboardCapitalization.Sentences,
                multilinea = true
            )
            CampoTexto(
                valor = estado.peso,
                onCambio = viewModel::cambiarPeso,
                etiqueta = "Peso registrado (kg)",
                error = estado.errorPeso,
                icono = Icons.Filled.MonitorWeight,
                tipoTeclado = KeyboardType.Decimal
            )
            estado.mensajeError?.let { MensajeError(it) }
            BotonPrincipal(
                texto = "Guardar consulta",
                onClick = viewModel::guardar,
                cargando = estado.guardando,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}
