package com.vetsolutions.vetchart.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.vetsolutions.vetchart.datos.ContenedorApp

/** Hace disponible el contenedor de dependencias a cualquier composable. */
val LocalContenedor = staticCompositionLocalOf<ContenedorApp> {
    error("No se proporcionó ContenedorApp; envuelva el contenido con CompositionLocalProvider.")
}

/**
 * Crea (o recupera) el ViewModel de una pantalla pasándole el contenedor.
 * El ViewModel queda ligado a la entrada de navegación, por lo que sobrevive a
 * la rotación de pantalla y se destruye al salir de la pantalla.
 */
@Composable
inline fun <reified VM : ViewModel> vetViewModel(crossinline crear: (ContenedorApp) -> VM): VM {
    val contenedor = LocalContenedor.current
    return viewModel(factory = viewModelFactory { initializer { crear(contenedor) } })
}
