package com.vetsolutions.vetchart.ui.mascotas

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.vetsolutions.vetchart.datos.ContenedorApp
import com.vetsolutions.vetchart.excepciones.VetChartException
import com.vetsolutions.vetchart.modelo.Especie
import com.vetsolutions.vetchart.modelo.Rol
import com.vetsolutions.vetchart.util.Bitacora
import com.vetsolutions.vetchart.util.ReglasFormulario
import java.time.LocalDate

data class OpcionPropietario(val id: String, val nombre: String)

data class EstadoFormularioMascota(
    val modoEdicion: Boolean = false,
    val nombre: String = "",
    val especie: Especie? = null,
    val raza: String = "",
    val fechaNacimiento: LocalDate? = null,
    val peso: String = "",
    val alergias: String = "",
    val alergiasActuales: List<String> = emptyList(),
    val propietarios: List<OpcionPropietario> = emptyList(),
    val propietario: OpcionPropietario? = null,
    val elegirPropietario: Boolean = false,
    val mostrarErrores: Boolean = false,
    val mensajeError: String? = null,
    val idGuardado: String? = null
) {
    private fun siCorresponde(error: String?) = if (mostrarErrores) error else null

    val errorNombre get() = siCorresponde(ReglasFormulario.nombreMascota(nombre))
    val errorEspecie get() = siCorresponde(if (especie == null) "Seleccione la especie." else null)
    val errorRaza get() = siCorresponde(ReglasFormulario.raza(raza))
    val errorFecha get() = siCorresponde(ReglasFormulario.fechaNacimiento(fechaNacimiento))
    val errorPeso get() = siCorresponde(ReglasFormulario.peso(peso))
    val errorAlergias get() = siCorresponde(ReglasFormulario.alergias(alergias))
    val errorPropietario get() =
        siCorresponde(if (elegirPropietario && propietario == null) "Seleccione el propietario." else null)

    val esValido: Boolean
        get() = ReglasFormulario.nombreMascota(nombre) == null &&
            especie != null &&
            ReglasFormulario.raza(raza) == null &&
            ReglasFormulario.fechaNacimiento(fechaNacimiento) == null &&
            ReglasFormulario.peso(peso) == null &&
            ReglasFormulario.alergias(alergias) == null &&
            (!elegirPropietario || propietario != null)
}

/**
 * Registro y edición de mascotas. En modo edición, la especie, la fecha de
 * nacimiento y el propietario no se modifican (son datos del expediente).
 */
class FormularioMascotaViewModel(
    private val idMascota: String?,
    private val contenedor: ContenedorApp
) : ViewModel() {

    var estado by mutableStateOf(EstadoFormularioMascota())
        private set

    init {
        val sesion = contenedor.sesion.value
        if (sesion != null) {
            val esAdmin = sesion.rol == Rol.ADMINISTRADOR
            val propietarios = if (esAdmin) {
                contenedor.datos.personas.clientes().filter { it.activo }.map { OpcionPropietario(it.id, it.nombre) }
            } else {
                emptyList()
            }
            estado = if (idMascota == null) {
                EstadoFormularioMascota(propietarios = propietarios, elegirPropietario = esAdmin)
            } else {
                try {
                    val mascota = contenedor.servicioGestion.obtenerMascota(sesion, idMascota)
                    EstadoFormularioMascota(
                        modoEdicion = true,
                        nombre = mascota.nombre,
                        especie = mascota.especie,
                        raza = mascota.raza,
                        fechaNacimiento = mascota.fechaNacimiento,
                        peso = mascota.pesoKg.toString(),
                        alergiasActuales = mascota.alergias
                    )
                } catch (e: VetChartException) {
                    EstadoFormularioMascota(mensajeError = e.message)
                }
            }
        }
    }

    fun cambiarNombre(valor: String) = actualizar { copy(nombre = valor.take(40)) }
    fun cambiarEspecie(valor: Especie) = actualizar { copy(especie = valor) }
    fun cambiarRaza(valor: String) = actualizar { copy(raza = valor.take(40)) }
    fun cambiarFecha(valor: LocalDate) = actualizar { copy(fechaNacimiento = valor) }
    fun cambiarPeso(valor: String) = actualizar { copy(peso = ReglasFormulario.filtrarDecimal(valor)) }
    fun cambiarAlergias(valor: String) = actualizar { copy(alergias = valor.take(150)) }
    fun cambiarPropietario(valor: OpcionPropietario) = actualizar { copy(propietario = valor) }

    private inline fun actualizar(cambio: EstadoFormularioMascota.() -> EstadoFormularioMascota) {
        estado = estado.cambio().copy(mensajeError = null)
    }

    fun guardar() {
        val sesion = contenedor.sesion.value ?: return
        estado = estado.copy(mostrarErrores = true)
        if (!estado.esValido) {
            estado = estado.copy(mensajeError = "Revise los campos marcados en rojo.")
            return
        }
        val e = estado
        try {
            val peso = e.peso.toDouble()
            val mascota = if (idMascota == null) {
                val idCliente = if (e.elegirPropietario) e.propietario!!.id else sesion.usuario.id
                contenedor.servicioGestion.registrarMascota(
                    sesion, idCliente, e.nombre, e.especie!!, e.raza, e.fechaNacimiento!!, peso
                )
            } else {
                contenedor.servicioGestion.actualizarMascota(sesion, idMascota, e.nombre, e.raza, peso)
            }
            ReglasFormulario.separarAlergias(e.alergias)
                .filter { nueva -> mascota.alergias.none { it.equals(nueva, ignoreCase = true) } }
                .forEach { contenedor.servicioGestion.agregarAlergia(sesion, mascota.id, it) }

            contenedor.notificarCambio()
            estado = estado.copy(idGuardado = mascota.id)
        } catch (ex: VetChartException) {
            estado = estado.copy(mensajeError = ex.message)
        } catch (ex: Exception) {
            Bitacora.error("No se pudo guardar la mascota", ex)
            estado = estado.copy(mensajeError = "No se pudo guardar la mascota.")
        }
    }
}
