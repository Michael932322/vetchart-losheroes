package com.vetsolutions.vetchart

import com.vetsolutions.vetchart.datos.ContenedorApp
import com.vetsolutions.vetchart.excepciones.OperacionNoPermitidaException
import com.vetsolutions.vetchart.modelo.Especie
import com.vetsolutions.vetchart.modelo.TipoConsulta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Recorre el mismo flujo que hace la app: un cliente nuevo se registra, agrega
 * su mascota y agenda una cita en un horario libre.
 */
class FlujoPrincipalTest {

    private val contenedor = ContenedorApp()

    @Test
    fun clienteNuevoRegistraMascotaYAgendaCita() {
        val auth = contenedor.servicioAutenticacion
        auth.registrarCliente("Laura Gómez", "60001234", "laura@correo.com", "Gatitos2026", "Gatitos2026", "Antiguo Cuscatlán", true)
        val sesion = auth.iniciarSesion("laura@correo.com", "Gatitos2026")
        contenedor.abrirSesion(sesion)

        val mascota = contenedor.servicioGestion.registrarMascota(
            sesion, sesion.usuario.id, "Misha", Especie.GATO, "Persa", LocalDate.now().minusYears(1), 3.4
        )
        assertEquals(listOf(mascota.id), contenedor.servicioGestion.mascotasVisibles(sesion).map { it.id })

        val veterinario = contenedor.servicioGestion.listarVeterinarios().first()
        var dia = LocalDate.now().plusDays(1)
        while (dia.dayOfWeek == DayOfWeek.SATURDAY || dia.dayOfWeek == DayOfWeek.SUNDAY) dia = dia.plusDays(1)
        val horarios = contenedor.servicioCitas.horariosDisponibles(veterinario.id, dia, TipoConsulta.GENERAL)
        assertTrue(horarios.isNotEmpty())

        val cita = contenedor.servicioCitas.agendar(
            sesion, mascota.id, veterinario.id, LocalDateTime.of(dia, horarios.first()), TipoConsulta.GENERAL, "Primera visita"
        )
        assertEquals(1, contenedor.servicioCitas.citasVisibles(sesion).size)
        assertTrue(contenedor.servicioCitas.horariosDisponibles(veterinario.id, dia, TipoConsulta.GENERAL)
            .none { it == cita.fechaHora.toLocalTime() })
    }

    @Test(expected = OperacionNoPermitidaException::class)
    fun clienteNoPuedeVerReportes() {
        val sesion = contenedor.servicioAutenticacion.iniciarSesion("aramirez@correo.com", "cliente123")
        contenedor.servicioReportes.resumenGeneral(sesion)
    }

    @Test
    fun cambiosDeDatosSeNotificanALaInterfaz() {
        val antes = contenedor.cambios.value
        contenedor.notificarCambio()
        assertEquals(antes + 1, contenedor.cambios.value)
    }
}
