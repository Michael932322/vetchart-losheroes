package com.vetsolutions.vetchart

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.Rule
import org.junit.Test

/**
 * Prueba de interfaz con las APIs de prueba de Compose: inicia sesión como
 * administrador y verifica que la navegación llega al menú principal.
 * Se ejecuta en un emulador con: ./gradlew connectedAndroidTest
 *
 * Avance 2: el inicio de sesión va a Firebase, así que el emulador necesita
 * internet y las cuentas de prueba creadas con el botón «Preparar cuentas de
 * prueba en Firebase» de la pantalla de inicio de sesión.
 */
@OptIn(ExperimentalTestApi::class)
class NavegacionLoginTest {

    @get:Rule
    val reglaCompose = createAndroidComposeRule<MainActivity>()

    @Test
    fun loginCorrectoAbreElMenuPrincipal() {
        reglaCompose.onNodeWithText("Correo electrónico").performTextInput("admin@vetheroes.sv")
        reglaCompose.onNodeWithText("Contraseña").performTextInput("admin123")
        reglaCompose.onNodeWithText("Iniciar sesión").performClick()

        reglaCompose.waitUntilAtLeastOneExists(hasText("Hola, Michael"), timeoutMillis = 15_000)
        reglaCompose.onNodeWithText("Accesos rápidos").assertIsDisplayed()
    }

    @Test
    fun loginConCamposVaciosMuestraValidaciones() {
        reglaCompose.onNodeWithText("Iniciar sesión").performClick()
        reglaCompose.onNodeWithText("No puede quedar vacío.").assertIsDisplayed()
        reglaCompose.onNodeWithText("Ingrese su contraseña.").assertIsDisplayed()
    }
}
