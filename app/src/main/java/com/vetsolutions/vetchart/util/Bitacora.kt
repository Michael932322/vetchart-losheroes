package com.vetsolutions.vetchart.util

import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Registro de eventos y errores (heredado de la Etapa 2 y adaptado a Android).
 *
 * En Android no existe una carpeta de trabajo como en la consola, por lo que la
 * aplicación llama a [configurar] al iniciar y le pasa la carpeta privada
 * `filesDir/logs`. Ahí se generan los mismos dos archivos de la Etapa 2:
 *  - `vetchart.log`: bitácora general (INFO, ADVERTENCIA y ERROR).
 *  - `errores.log`:  únicamente errores, con la traza de la excepción.
 *
 * Además, [salidaExterna] permite reenviar cada línea a Logcat sin que esta
 * clase dependa del SDK de Android (así se puede probar con JUnit normal).
 */
object Bitacora {

    private const val MAXIMO_EN_MEMORIA = 200
    private val formato = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
    private val recientes = ArrayDeque<String>()

    private var archivoGeneral: File? = null
    private var archivoErrores: File? = null

    /** Destino adicional de cada línea (por ejemplo, android.util.Log). */
    var salidaExterna: ((nivel: String, linea: String) -> Unit)? = null

    fun configurar(carpeta: File) {
        try {
            if (!carpeta.exists()) carpeta.mkdirs()
            archivoGeneral = File(carpeta, "vetchart.log")
            archivoErrores = File(carpeta, "errores.log")
        } catch (e: SecurityException) {
            archivoGeneral = null
            archivoErrores = null
        }
    }

    fun info(mensaje: String) = escribir("INFO", mensaje, null)

    fun advertencia(mensaje: String) = escribir("ADVERTENCIA", mensaje, null)

    fun error(mensaje: String, excepcion: Throwable? = null) = escribir("ERROR", mensaje, excepcion)

    /** Últimas líneas registradas durante la ejecución actual. */
    @Synchronized
    fun ultimasLineas(cantidad: Int): List<String> = recientes.toList().takeLast(cantidad)

    @Synchronized
    private fun escribir(nivel: String, mensaje: String, excepcion: Throwable?) {
        val linea = "[${LocalDateTime.now().format(formato)}] [$nivel] $mensaje"
        recientes.addLast(linea)
        while (recientes.size > MAXIMO_EN_MEMORIA) recientes.removeFirst()

        try {
            salidaExterna?.invoke(nivel, linea)
            archivoGeneral?.appendText(linea + System.lineSeparator())
            if (nivel == "ERROR") {
                val detalle = StringBuilder(linea).append(System.lineSeparator())
                if (excepcion != null) {
                    detalle.append("    Excepción: ${excepcion::class.simpleName}: ${excepcion.message}")
                        .append(System.lineSeparator())
                        .append(traza(excepcion))
                        .append(System.lineSeparator())
                }
                archivoErrores?.appendText(detalle.toString())
            }
        } catch (e: Exception) {
            // La bitácora nunca debe interrumpir la ejecución de la aplicación.
        }
    }

    private fun traza(excepcion: Throwable): String {
        val escritor = StringWriter()
        excepcion.printStackTrace(PrintWriter(escritor))
        return escritor.toString().trimEnd()
    }
}
