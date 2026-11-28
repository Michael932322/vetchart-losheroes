package com.vetsolutions.vetchart

import android.app.Application
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.vetsolutions.vetchart.datos.ContenedorApp
import com.vetsolutions.vetchart.datos.firebase.IdentidadFirebase
import com.vetsolutions.vetchart.datos.firebase.PerfilesFirestore
import com.vetsolutions.vetchart.datos.firebase.SembradorDemo
import com.vetsolutions.vetchart.datos.firebase.SincronizadorFirestore
import com.vetsolutions.vetchart.repositorio.AlmacenDatos
import com.vetsolutions.vetchart.util.Bitacora
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import java.io.File

/**
 * Clase Application: se crea una sola vez al abrir la app. Configura la bitácora,
 * Cloud Firestore y el contenedor de dependencias conectado a Firebase.
 */
class VetChartAplicacion : Application() {

    lateinit var contenedor: ContenedorApp
        private set

    private val alcance = MainScope()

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

        // Caché persistente de Firestore: la app muestra los últimos datos y acepta
        // cambios sin conexión; se sincronizan al volver la red (Etapa 1).
        val firestore = FirebaseFirestore.getInstance()
        firestore.firestoreSettings = FirebaseFirestoreSettings.Builder()
            .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
            .build()

        val datos = AlmacenDatos()
        contenedor = ContenedorApp(
            datos = datos,
            identidad = IdentidadFirebase(FirebaseAuth.getInstance(), applicationContext),
            perfiles = PerfilesFirestore(firestore),
            sincronizacion = SincronizadorFirestore(firestore, datos),
            cargarDatosDePrueba = false,
            restaurandoAlIniciar = true,
            preparadorDemo = SembradorDemo(this)
        )
        // Firebase recuerda la sesión: si el usuario no la cerró, entra directo al menú.
        alcance.launch(Dispatchers.Main.immediate) { contenedor.restaurarSesion() }
    }

    companion object {
        private const val ETIQUETA = "VetChart"
    }
}
