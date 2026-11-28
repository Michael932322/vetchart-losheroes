package com.vetsolutions.vetchart

import com.vetsolutions.vetchart.datos.ContenedorApp
import com.vetsolutions.vetchart.datos.local.IdentidadLocal
import com.vetsolutions.vetchart.datos.local.PerfilesLocales
import com.vetsolutions.vetchart.excepciones.AutenticacionException
import com.vetsolutions.vetchart.excepciones.DatosInvalidosException
import com.vetsolutions.vetchart.modelo.Rol
import com.vetsolutions.vetchart.servicio.ServicioAutenticacion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import kotlinx.coroutines.runBlocking
import org.junit.Test
import java.time.LocalDateTime

/**
 * Pruebas del inicio de sesión y el registro. Usan el proveedor de identidad en
 * memoria, que cumple el mismo contrato que Firebase Authentication; así las
 * reglas del negocio se prueban sin conexión ni proyecto de Firebase.
 */
class ServicioAutenticacionTest {

    private val contenedor = ContenedorApp()
    private val auth = contenedor.servicioAutenticacion

    @Test
    fun iniciaSesionConCadaRolDePrueba() = runBlocking {
        assertEquals(Rol.ADMINISTRADOR, auth.iniciarSesion("admin@vetheroes.sv", "admin123").rol)
        assertEquals(Rol.VETERINARIO, auth.iniciarSesion("rrosales@vetheroes.sv", "vet123").rol)
        assertEquals(Rol.CLIENTE, auth.iniciarSesion("ARAMIREZ@correo.com", "cliente123").rol)
        Unit
    }

    @Test
    fun rechazaContrasenaIncorrectaSinRevelarSiElCorreoExiste() = runBlocking {
        val conCorreoReal = mensajeDeError { auth.iniciarSesion("admin@vetheroes.sv", "equivocada") }
        val conCorreoFalso = mensajeDeError { auth.iniciarSesion("nadie@vetheroes.sv", "equivocada") }
        assertTrue(conCorreoReal.startsWith("Correo o contraseña incorrectos"))
        assertTrue(conCorreoFalso.startsWith("Correo o contraseña incorrectos"))
    }

    @Test
    fun bloqueaLaCuentaTrasCincoIntentosYLaLiberaDespues() = runBlocking {
        var ahora = LocalDateTime.of(2026, 10, 20, 10, 0)
        val servicio = ServicioAutenticacion(IdentidadLocal(contenedor.datos), PerfilesLocales(contenedor.datos)) { ahora }
        repeat(ServicioAutenticacion.INTENTOS_PERMITIDOS) {
            mensajeDeError { servicio.iniciarSesion("admin@vetheroes.sv", "mala") }
        }
        // Aun con la contraseña correcta, la cuenta sigue bloqueada.
        assertTrue(mensajeDeError { servicio.iniciarSesion("admin@vetheroes.sv", "admin123") }.contains("bloqueada"))

        ahora = ahora.plusMinutes(6)
        assertEquals(Rol.ADMINISTRADOR, servicio.iniciarSesion("admin@vetheroes.sv", "admin123").rol)
        Unit
    }

    @Test
    fun registraClienteYPermiteIniciarSesionConLaCuentaNueva() = runBlocking {
        val cliente = auth.registrarCliente(
            nombre = "maría josé pérez",
            telefono = "77001122",
            correo = "Maria.Perez@Correo.com",
            contrasena = "Mascota2026",
            confirmacion = "Mascota2026",
            direccion = "Colonia Médica, San Salvador",
            aceptaPrivacidad = true
        ).usuario
        assertEquals("María José Pérez", cliente.nombre)
        assertEquals("7700-1122", cliente.telefono)
        assertEquals(Rol.CLIENTE, auth.iniciarSesion("maria.perez@correo.com", "Mascota2026").rol)
        Unit
    }

    @Test
    fun noPermiteCorreoDuplicadoNiContrasenaDebilNiSinConsentimiento() = runBlocking {
        val base: suspend (String, String, String, Boolean) -> Unit = { correo, clave, confirmacion, acepta ->
            auth.registrarCliente("Ana López", "70001111", correo, clave, confirmacion, "San Salvador centro", acepta)
        }
        assertEquals("correo", campoInvalido { base("admin@vetheroes.sv", "Segura123", "Segura123", true) })
        assertEquals("contraseña", campoInvalido { base("ana@correo.com", "corta1", "corta1", true) })
        assertEquals("contraseña", campoInvalido { base("ana@correo.com", "solamenteletras", "solamenteletras", true) })
        assertEquals("confirmación", campoInvalido { base("ana@correo.com", "Segura123", "Segura124", true) })
        assertEquals("aviso de privacidad", campoInvalido { base("ana@correo.com", "Segura123", "Segura123", false) })
    }

    @Test
    fun recuperacionRespondeIgualExistaONoLaCuenta() = runBlocking {
        assertNotNull(auth.solicitarRecuperacion("admin@vetheroes.sv"))
        assertTrue(auth.solicitarRecuperacion("nadie@correo.com").startsWith("Si nadie@correo.com está registrado"))
    }

    private suspend fun mensajeDeError(bloque: suspend () -> Unit): String = try {
        bloque()
        fail("Se esperaba AutenticacionException")
        ""
    } catch (e: AutenticacionException) {
        e.message.orEmpty()
    }

    private suspend fun campoInvalido(bloque: suspend () -> Unit): String = try {
        bloque()
        fail("Se esperaba DatosInvalidosException")
        ""
    } catch (e: DatosInvalidosException) {
        e.campo
    }
}
