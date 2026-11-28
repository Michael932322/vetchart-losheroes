package com.vetsolutions.vetchart

import com.vetsolutions.vetchart.datos.ContenedorApp
import com.vetsolutions.vetchart.excepciones.OperacionNoPermitidaException
import com.vetsolutions.vetchart.modelo.Especie
import com.vetsolutions.vetchart.modelo.TipoConsulta
import com.vetsolutions.vetchart.repositorio.BloqueAgenda
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import kotlinx.coroutines.runBlocking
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
    fun clienteNuevoRegistraMascotaYAgendaCita() = runBlocking {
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

        // Avance 2: cada cambio queda en el historial de actividad del cliente.
        val historial = contenedor.sincronizacion.historial(sesion).first()
        assertTrue(historial.any { it.idEntidad == mascota.id })
        assertTrue(historial.any { it.idEntidad == cita.id })
    }

    @Test(expected = OperacionNoPermitidaException::class)
    fun clienteNoPuedeVerReportes() {
        val sesion = runBlocking { contenedor.servicioAutenticacion.iniciarSesion("aramirez@correo.com", "cliente123") }
        contenedor.servicioReportes.resumenGeneral(sesion)
    }

    @Test
    fun administradorDesactivaUnaCuentaYEstaNoPuedeEntrar() = runBlocking {
        val admin = contenedor.servicioAutenticacion.iniciarSesion("admin@vetheroes.sv", "admin123")
        contenedor.abrirSesion(admin)
        val cliente = contenedor.servicioGestion.listarUsuarios(admin).first { it.correo == "arodriguez@correo.com" }
        contenedor.servicioGestion.cambiarEstadoUsuario(admin, cliente.id, activo = false)

        val error = runCatching { contenedor.servicioAutenticacion.iniciarSesion("arodriguez@correo.com", "cliente123") }
        assertTrue(error.exceptionOrNull()?.message.orEmpty().contains("desactivada"))
    }

    @Test
    fun laAgendaCompartidaBloqueaHorariosDeOtrosClientes() {
        // Un bloque publicado en la colección "agenda" (cita de otro cliente) ocupa ese horario.
        val veterinario = contenedor.servicioGestion.listarVeterinarios().first()
        var dia = LocalDate.now().plusDays(2)
        while (dia.dayOfWeek == DayOfWeek.SATURDAY || dia.dayOfWeek == DayOfWeek.SUNDAY) dia = dia.plusDays(1)
        val inicio = LocalDateTime.of(dia, java.time.LocalTime.of(8, 0))
        contenedor.datos.citas.reemplazarAgenda(
            listOf(BloqueAgenda("CIT-AJENA", veterinario.id, inicio, inicio.plusMinutes(30)))
        )
        val libres = contenedor.servicioCitas.horariosDisponibles(veterinario.id, dia, TipoConsulta.GENERAL)
        assertTrue(libres.none { it == inicio.toLocalTime() })
    }

    @Test
    fun cambiosDeDatosSeNotificanALaInterfaz() {
        val antes = contenedor.cambios.value
        contenedor.notificarCambio()
        assertEquals(antes + 1, contenedor.cambios.value)
    }
}
