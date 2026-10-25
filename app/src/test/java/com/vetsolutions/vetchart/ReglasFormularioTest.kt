package com.vetsolutions.vetchart

import com.vetsolutions.vetchart.util.ReglasFormulario
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/** Pruebas de las validaciones que muestran los formularios de Compose. */
class ReglasFormularioTest {

    @Test
    fun validaCorreo() {
        assertNull(ReglasFormulario.correo("cliente@correo.com"))
        assertNotNull(ReglasFormulario.correo("cliente@correo"))
        assertNotNull(ReglasFormulario.correo(""))
    }

    @Test
    fun validaTelefonoSalvadorenoYLoFormatea() {
        assertNull(ReglasFormulario.telefono("7712-4455"))
        assertNotNull(ReglasFormulario.telefono("1234-5678")) // debe iniciar con 2, 6 o 7
        assertEquals("7712-4455", ReglasFormulario.formatearTelefono("77a12 44-55 99"))
        assertEquals("771", ReglasFormulario.formatearTelefono("771"))
    }

    @Test
    fun validaContrasenaNuevaYConfirmacion() {
        assertNull(ReglasFormulario.contrasenaNueva("Mascota2026"))
        assertEquals("Debe tener al menos 8 caracteres.", ReglasFormulario.contrasenaNueva("abc123"))
        assertEquals("Debe combinar letras y números.", ReglasFormulario.contrasenaNueva("abcdefghi"))
        assertEquals("Las contraseñas no coinciden.", ReglasFormulario.confirmacion("Mascota2026", "Mascota2025"))
    }

    @Test
    fun validaDatosDeMascota() {
        assertNull(ReglasFormulario.nombreMascota("Rocky"))
        assertNotNull(ReglasFormulario.nombreMascota("R"))
        assertNull(ReglasFormulario.peso("28.5"))
        assertNotNull(ReglasFormulario.peso("0"))
        assertNotNull(ReglasFormulario.peso("150"))
        assertEquals("12.34", ReglasFormulario.filtrarDecimal("12,345kg"))
        assertNotNull(ReglasFormulario.fechaNacimiento(LocalDate.now().plusDays(1)))
        assertNotNull(ReglasFormulario.fechaNacimiento(null))
        assertNull(ReglasFormulario.fechaNacimiento(LocalDate.now().minusYears(2)))
    }

    @Test
    fun separaYValidaAlergias() {
        assertEquals(listOf("Pollo", "Penicilina"), ReglasFormulario.separarAlergias("Pollo, Penicilina; pollo"))
        assertNull(ReglasFormulario.alergias(""))
        assertNotNull(ReglasFormulario.alergias("Po, Penicilina"))
    }
}
