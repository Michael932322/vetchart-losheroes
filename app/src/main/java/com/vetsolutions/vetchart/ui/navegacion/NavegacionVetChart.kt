@file:OptIn(ExperimentalMaterial3Api::class)

package com.vetsolutions.vetchart.ui.navegacion

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.vetsolutions.vetchart.ui.autenticacion.PantallaCompletarPerfil
import com.vetsolutions.vetchart.ui.citas.PantallaAtenderCita
import com.vetsolutions.vetchart.ui.historial.PantallaHistorial
import com.vetsolutions.vetchart.ui.usuarios.PantallaUsuarios
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.vetsolutions.vetchart.datos.ContenedorApp
import com.vetsolutions.vetchart.ui.autenticacion.PantallaLogin
import com.vetsolutions.vetchart.ui.autenticacion.PantallaRegistro
import com.vetsolutions.vetchart.ui.citas.PantallaCitas
import com.vetsolutions.vetchart.ui.citas.PantallaNuevaCita
import com.vetsolutions.vetchart.ui.inicio.PantallaInicio
import com.vetsolutions.vetchart.ui.mascotas.PantallaDetalleMascota
import com.vetsolutions.vetchart.ui.mascotas.PantallaFormularioMascota
import com.vetsolutions.vetchart.ui.mascotas.PantallaMascotas
import com.vetsolutions.vetchart.ui.perfil.PantallaPerfil
import com.vetsolutions.vetchart.ui.reportes.PantallaReportes

/**
 * Navegación de la aplicación con Navigation Compose.
 *
 * El grafo tiene dos subgrafos: autenticación (login y registro) y principal
 * (pantallas con barra inferior). El cambio entre ambos lo decide la sesión:
 * al iniciar sesión se pasa al grafo principal y al cerrarla se regresa al login,
 * limpiando la pila para que el botón Atrás no permita volver.
 */
@Composable
fun NavegacionVetChart(contenedor: ContenedorApp) {
    val inicializando by contenedor.inicializando.collectAsStateWithLifecycle()
    if (inicializando) {
        // Mientras se recupera la sesión que Firebase recuerda, no se muestra el login.
        PantallaArranque()
        return
    }

    val navController = rememberNavController()
    val sesion by contenedor.sesion.collectAsStateWithLifecycle()
    val perfilPendiente by contenedor.perfilPendiente.collectAsStateWithLifecycle()
    val avisos = remember { SnackbarHostState() }
    val entradaActual by navController.currentBackStackEntryAsState()
    val destinoActual = entradaActual?.destination
    val destinos = DestinoPrincipal.para(sesion?.rol)
    val mostrarBarra = destinos.any { destino -> destinoActual?.hierarchy?.any { it.route == destino.ruta } == true }

    LaunchedEffect(sesion) {
        val enAutenticacion =
            navController.currentDestination?.hierarchy?.any { it.route == Rutas.GRAFO_AUTENTICACION } == true
        if (sesion != null && enAutenticacion) {
            navController.navigate(Rutas.GRAFO_PRINCIPAL) {
                popUpTo(navController.graph.id) { inclusive = true }
            }
        } else if (sesion == null && !enAutenticacion) {
            navController.navigate(Rutas.GRAFO_AUTENTICACION) {
                popUpTo(navController.graph.id) { inclusive = true }
            }
        }
    }

    // Primera vez con Google: se completa el perfil antes de entrar.
    LaunchedEffect(perfilPendiente) {
        if (perfilPendiente != null && navController.currentDestination?.route != Rutas.COMPLETAR_PERFIL) {
            navController.navigate(Rutas.COMPLETAR_PERFIL)
        }
    }

    // Avisos globales: errores de Firestore o cierre de sesión forzado.
    LaunchedEffect(Unit) {
        contenedor.avisos.collect { avisos.showSnackbar(it) }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(avisos) },
        bottomBar = {
            if (mostrarBarra) {
                NavigationBar {
                    destinos.forEach { destino ->
                        val seleccionado = destinoActual?.hierarchy?.any { it.route == destino.ruta } == true
                        NavigationBarItem(
                            selected = seleccionado,
                            onClick = { navController.irADestinoPrincipal(destino.ruta) },
                            icon = {
                                Icon(
                                    if (seleccionado) destino.iconoSeleccionado else destino.icono,
                                    contentDescription = null
                                )
                            },
                            label = { Text(destino.etiqueta) }
                        )
                    }
                }
            }
        }
    ) { relleno ->
        NavHost(
            navController = navController,
            startDestination = if (sesion != null) Rutas.GRAFO_PRINCIPAL else Rutas.GRAFO_AUTENTICACION,
            modifier = Modifier.padding(relleno)
        ) {
            navigation(startDestination = Rutas.LOGIN, route = Rutas.GRAFO_AUTENTICACION) {
                composable(Rutas.LOGIN) {
                    PantallaLogin(onIrARegistro = { navController.navigate(Rutas.REGISTRO) })
                }
                composable(Rutas.REGISTRO) {
                    PantallaRegistro(onAtras = { navController.popBackStack() })
                }
                composable(Rutas.COMPLETAR_PERFIL) {
                    PantallaCompletarPerfil(onCancelar = { navController.popBackStack(Rutas.LOGIN, inclusive = false) })
                }
            }

            navigation(startDestination = Rutas.INICIO, route = Rutas.GRAFO_PRINCIPAL) {
                composable(Rutas.INICIO) {
                    PantallaInicio(
                        onMascotas = { navController.irADestinoPrincipal(Rutas.MASCOTAS) },
                        onCitas = { navController.irADestinoPrincipal(Rutas.CITAS) },
                        onNuevaCita = { navController.navigate(Rutas.nuevaCita()) },
                        onReportes = { navController.irADestinoPrincipal(Rutas.REPORTES) },
                        onHistorial = { navController.navigate(Rutas.HISTORIAL) },
                        onVerMascota = { id -> navController.navigate(Rutas.detalleMascota(id)) }
                    )
                }
                composable(Rutas.MASCOTAS) {
                    PantallaMascotas(
                        onMascota = { id -> navController.navigate(Rutas.detalleMascota(id)) },
                        onNueva = { navController.navigate(Rutas.formularioMascota()) }
                    )
                }
                composable(
                    route = Rutas.DETALLE_MASCOTA,
                    arguments = listOf(navArgument(Rutas.ARG_ID_MASCOTA) { type = NavType.StringType })
                ) { entrada ->
                    val idMascota = entrada.arguments?.getString(Rutas.ARG_ID_MASCOTA).orEmpty()
                    PantallaDetalleMascota(
                        idMascota = idMascota,
                        onAtras = { navController.popBackStack() },
                        onEditar = { navController.navigate(Rutas.formularioMascota(idMascota)) },
                        onAgendar = { navController.navigate(Rutas.nuevaCita(idMascota)) }
                    )
                }
                composable(
                    route = Rutas.FORMULARIO_MASCOTA,
                    arguments = listOf(argumentoOpcional(Rutas.ARG_ID_MASCOTA))
                ) { entrada ->
                    val idMascota = entrada.arguments?.getString(Rutas.ARG_ID_MASCOTA)
                    PantallaFormularioMascota(
                        idMascota = idMascota,
                        onAtras = { navController.popBackStack() },
                        onGuardada = { id ->
                            navController.popBackStack()
                            // Al registrar se abre el detalle; al editar basta con volver.
                            if (idMascota == null) navController.navigate(Rutas.detalleMascota(id))
                        }
                    )
                }
                composable(Rutas.CITAS) {
                    PantallaCitas(
                        onNueva = { navController.navigate(Rutas.nuevaCita()) },
                        onAtender = { id -> navController.navigate(Rutas.atenderCita(id)) }
                    )
                }
                composable(
                    route = Rutas.ATENDER_CITA,
                    arguments = listOf(navArgument(Rutas.ARG_ID_CITA) { type = NavType.StringType })
                ) { entrada ->
                    PantallaAtenderCita(
                        idCita = entrada.arguments?.getString(Rutas.ARG_ID_CITA).orEmpty(),
                        onAtras = { navController.popBackStack() },
                        onGuardada = { navController.popBackStack() }
                    )
                }
                composable(
                    route = Rutas.NUEVA_CITA,
                    arguments = listOf(argumentoOpcional(Rutas.ARG_ID_MASCOTA))
                ) { entrada ->
                    PantallaNuevaCita(
                        idMascota = entrada.arguments?.getString(Rutas.ARG_ID_MASCOTA),
                        onAtras = { navController.popBackStack() },
                        onAgendada = {
                            navController.popBackStack()
                            navController.irADestinoPrincipal(Rutas.CITAS)
                        }
                    )
                }
                composable(Rutas.REPORTES) { PantallaReportes() }
                composable(Rutas.PERFIL) {
                    PantallaPerfil(
                        onHistorial = { navController.navigate(Rutas.HISTORIAL) },
                        onUsuarios = { navController.navigate(Rutas.USUARIOS) }
                    )
                }
                composable(Rutas.HISTORIAL) { PantallaHistorial(onAtras = { navController.popBackStack() }) }
                composable(Rutas.USUARIOS) { PantallaUsuarios(onAtras = { navController.popBackStack() }) }
            }
        }
    }
}

private fun argumentoOpcional(nombre: String) = navArgument(nombre) {
    type = NavType.StringType
    nullable = true
    defaultValue = null
}

/**
 * Navega a una pestaña de la barra inferior conservando el estado de cada una
 * y sin apilar copias del mismo destino.
 */
private fun NavHostController.irADestinoPrincipal(ruta: String) {
    navigate(ruta) {
        popUpTo(Rutas.INICIO) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** Pantalla breve mientras se verifica la sesión guardada por Firebase. */
@Composable
private fun PantallaArranque() {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            Icons.Filled.Pets,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(16.dp))
        Text("VetChart Los Héroes", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(24.dp))
        CircularProgressIndicator()
    }
}
