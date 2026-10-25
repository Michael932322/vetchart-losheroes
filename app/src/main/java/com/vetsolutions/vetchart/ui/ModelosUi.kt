package com.vetsolutions.vetchart.ui

import com.vetsolutions.vetchart.datos.ContenedorApp
import com.vetsolutions.vetchart.modelo.Cita
import com.vetsolutions.vetchart.modelo.Especie
import com.vetsolutions.vetchart.modelo.EstadoCita
import com.vetsolutions.vetchart.modelo.Mascota
import com.vetsolutions.vetchart.modelo.TipoConsulta
import java.time.LocalDateTime

/*
 * Modelos de presentación. Las entidades del dominio (Etapa 2) son clases con
 * estado mutable encapsulado; para la interfaz se convierten a data classes
 * inmutables, que Compose puede comparar para decidir qué recomponer.
 */

data class ResumenMascota(
    val id: String,
    val nombre: String,
    val especie: Especie,
    val raza: String,
    val edad: String,
    val pesoKg: Double,
    val propietario: String,
    val activa: Boolean,
    val alergias: List<String>
)

data class ResumenCita(
    val id: String,
    val idMascota: String,
    val mascota: String,
    val tipo: TipoConsulta,
    val fechaHora: LocalDateTime,
    val estado: EstadoCita,
    val veterinario: String,
    val notas: String,
    val costoEstimado: Double?
) {
    val vigente: Boolean get() = estado == EstadoCita.PENDIENTE || estado == EstadoCita.CONFIRMADA
}

fun ContenedorApp.resumenMascota(mascota: Mascota): ResumenMascota = ResumenMascota(
    id = mascota.id,
    nombre = mascota.nombre,
    especie = mascota.especie,
    raza = mascota.raza,
    edad = mascota.edadTexto,
    pesoKg = mascota.pesoKg,
    propietario = datos.personas.buscar(mascota.idCliente)?.nombre ?: mascota.idCliente,
    activa = mascota.activa,
    alergias = mascota.alergias
)

fun ContenedorApp.resumenCita(cita: Cita): ResumenCita = ResumenCita(
    id = cita.id,
    idMascota = cita.idMascota,
    mascota = datos.mascotas.buscar(cita.idMascota)?.nombre ?: cita.idMascota,
    tipo = cita.tipo,
    fechaHora = cita.fechaHora,
    estado = cita.estado,
    veterinario = datos.personas.buscar(cita.idVeterinario)?.nombre ?: cita.idVeterinario,
    notas = cita.notas,
    costoEstimado = runCatching { servicioCitas.calcularCosto(cita).total }.getOrNull()
)
