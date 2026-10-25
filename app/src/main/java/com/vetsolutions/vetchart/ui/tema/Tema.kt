@file:OptIn(ExperimentalMaterial3Api::class)

package com.vetsolutions.vetchart.ui.tema

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val EsquemaClaro = lightColorScheme(
    primary = Verde40,
    onPrimary = Neutro99,
    primaryContainer = Verde90,
    onPrimaryContainer = Verde10,
    secondary = Pizarra40,
    onSecondary = Neutro99,
    secondaryContainer = Pizarra90,
    onSecondaryContainer = Verde10,
    tertiary = Naranja40,
    onTertiary = Neutro99,
    tertiaryContainer = Naranja90,
    onTertiaryContainer = Naranja30,
    error = Rojo40,
    errorContainer = Rojo90,
    background = Neutro99,
    onBackground = Neutro10,
    surface = Neutro99,
    onSurface = Neutro10,
    surfaceVariant = NeutroVariante90,
    onSurfaceVariant = NeutroVariante30,
    outline = NeutroVariante50
)

private val EsquemaOscuro = darkColorScheme(
    primary = Verde80,
    onPrimary = Verde10,
    primaryContainer = Verde30,
    onPrimaryContainer = Verde95,
    secondary = Pizarra80,
    onSecondary = Pizarra30,
    secondaryContainer = Pizarra30,
    onSecondaryContainer = Pizarra90,
    tertiary = Naranja80,
    onTertiary = Naranja30,
    tertiaryContainer = Naranja30,
    onTertiaryContainer = Naranja90,
    error = Rojo80,
    background = Neutro10,
    onBackground = Neutro90,
    surface = Neutro10,
    onSurface = Neutro90,
    surfaceVariant = NeutroVariante30,
    onSurfaceVariant = NeutroVariante90
)

/**
 * Tema de la aplicación. Por defecto usa la paleta de la marca; si se activa
 * [colorDinamico], en Android 12+ toma los colores del fondo de pantalla.
 */
@Composable
fun TemaVetChart(
    oscuro: Boolean = isSystemInDarkTheme(),
    colorDinamico: Boolean = false,
    contenido: @Composable () -> Unit
) {
    val esquema = when {
        colorDinamico && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val contexto = LocalContext.current
            if (oscuro) dynamicDarkColorScheme(contexto) else dynamicLightColorScheme(contexto)
        }
        oscuro -> EsquemaOscuro
        else -> EsquemaClaro
    }
    MaterialTheme(colorScheme = esquema, typography = TipografiaVetChart, content = contenido)
}
