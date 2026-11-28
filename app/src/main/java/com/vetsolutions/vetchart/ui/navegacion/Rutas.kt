package com.vetsolutions.vetchart.ui.navegacion

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.ui.graphics.vector.ImageVector
import com.vetsolutions.vetchart.modelo.Rol

/** Rutas del grafo de navegación. Los argumentos van entre llaves. */
object Rutas {
    const val GRAFO_AUTENTICACION = "autenticacion"
    const val GRAFO_PRINCIPAL = "principal"

    const val LOGIN = "login"
    const val REGISTRO = "registro"
    const val COMPLETAR_PERFIL = "completar-perfil"

    const val INICIO = "inicio"
    const val MASCOTAS = "mascotas"
    const val CITAS = "citas"
    const val REPORTES = "reportes"
    const val PERFIL = "perfil"
    const val HISTORIAL = "historial"
    const val USUARIOS = "usuarios"

    const val ARG_ID_MASCOTA = "idMascota"
    const val DETALLE_MASCOTA = "mascotas/detalle/{$ARG_ID_MASCOTA}"
    const val FORMULARIO_MASCOTA = "mascotas/formulario?$ARG_ID_MASCOTA={$ARG_ID_MASCOTA}"
    const val NUEVA_CITA = "citas/nueva?$ARG_ID_MASCOTA={$ARG_ID_MASCOTA}"
    const val ARG_ID_CITA = "idCita"
    const val ATENDER_CITA = "citas/atender/{$ARG_ID_CITA}"

    // Solo se envía el identificador; la pantalla carga los datos desde el repositorio.
    fun detalleMascota(id: String) = "mascotas/detalle/$id"
    fun formularioMascota(id: String? = null) = if (id == null) "mascotas/formulario" else "mascotas/formulario?$ARG_ID_MASCOTA=$id"
    fun atenderCita(idCita: String) = "citas/atender/$idCita"
    fun nuevaCita(idMascota: String? = null) = if (idMascota == null) "citas/nueva" else "citas/nueva?$ARG_ID_MASCOTA=$idMascota"
}

/** Destinos de la barra de navegación inferior. */
enum class DestinoPrincipal(
    val ruta: String,
    val etiqueta: String,
    val iconoSeleccionado: ImageVector,
    val icono: ImageVector
) {
    INICIO(Rutas.INICIO, "Inicio", Icons.Filled.Home, Icons.Outlined.Home),
    MASCOTAS(Rutas.MASCOTAS, "Mascotas", Icons.Filled.Pets, Icons.Outlined.Pets),
    CITAS(Rutas.CITAS, "Citas", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth),
    REPORTES(Rutas.REPORTES, "Reportes", Icons.Filled.BarChart, Icons.Outlined.BarChart),
    PERFIL(Rutas.PERFIL, "Perfil", Icons.Filled.Person, Icons.Outlined.Person);

    companion object {
        /** El cliente no tiene acceso a reportes (Tabla 3), por eso no ve esa pestaña. */
        fun para(rol: Rol?): List<DestinoPrincipal> =
            entries.filter { it != REPORTES || rol == Rol.ADMINISTRADOR || rol == Rol.VETERINARIO }
    }
}
