package com.vetsolutions.vetchart

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import com.vetsolutions.vetchart.ui.LocalContenedor
import com.vetsolutions.vetchart.ui.navegacion.NavegacionVetChart
import com.vetsolutions.vetchart.ui.tema.TemaVetChart

/** Única actividad de la app: todas las pantallas son composables. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val contenedor = (application as VetChartAplicacion).contenedor
        setContent {
            TemaVetChart {
                CompositionLocalProvider(LocalContenedor provides contenedor) {
                    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        NavegacionVetChart(contenedor)
                    }
                }
            }
        }
    }
}
