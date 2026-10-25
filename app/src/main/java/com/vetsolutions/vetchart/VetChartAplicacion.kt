package com.vetsolutions.vetchart

import android.app.Application
import android.util.Log
import com.vetsolutions.vetchart.datos.ContenedorApp
import com.vetsolutions.vetchart.util.Bitacora
import java.io.File

/**
 * Clase Application: se crea una sola vez al abrir la app. Configura la bitácora
 * en el almacenamiento privado y crea el contenedor con los datos de prueba.
 */
class VetChartAplicacion : Application() {

    lateinit var contenedor: ContenedorApp
        private set

    override fun onCreate() {
        super.onCreate()
        Bitacora.configurar(File(filesDir, "logs"))
        Bitacora.salidaExterna = { nivel, linea ->
            when (nivel) {
                "ERROR" -> Log.e(ETIQUETA, linea)
                "ADVERTENCIA" -> Log.w(ETIQUETA, linea)
                else -> Log.i(ETIQUETA, linea)
            }
        }
        contenedor = ContenedorApp()
    }

    companion object {
        private const val ETIQUETA = "VetChart"
    }
}
