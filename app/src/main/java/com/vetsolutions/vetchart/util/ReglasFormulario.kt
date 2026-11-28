package com.vetsolutions.vetchart.util

import com.vetsolutions.vetchart.excepciones.DatosInvalidosException
import java.time.LocalDate

/**
 * Validaciones de formulario para la interfaz gráfica.
 *
 * Reutiliza las reglas de [Validaciones] (Etapa 2), pero en lugar de lanzar una
 * excepción devuelve el mensaje de error listo para mostrarse debajo del campo,
 * o `null` cuando el valor es correcto. Así cada pantalla de Compose puede
 * validar mientras el usuario escribe.
 */
object ReglasFormulario {

    private inline fun revisar(bloque: () -> Unit): String? = try {
        bloque()
        null
    } catch (e: DatosInvalidosException) {
        e.detalle.replaceFirstChar { it.uppercase() } + "."
    }

    fun correo(valor: String): String? = revisar { Validaciones.correo(valor) }

    fun contrasenaLogin(valor: String): String? =
        if (valor.isBlank()) "Ingrese su contraseña." else null

    fun contrasenaNueva(valor: String): String? = revisar { Validaciones.contrasenaSegura(valor) }

    fun confirmacion(contrasena: String, confirmacion: String): String? = when {
        confirmacion.isEmpty() -> "Repita la contraseña."
        contrasena != confirmacion -> "Las contraseñas no coinciden."
        else -> null
    }

    fun nombrePersona(valor: String): String? = revisar { Validaciones.nombrePersona(valor) }

    fun telefono(valor: String): String? = revisar { Validaciones.telefono(valor) }

    fun direccion(valor: String): String? = revisar { Validaciones.texto(valor, "dirección", 5, 120) }

    fun nombreMascota(valor: String): String? = revisar { Validaciones.texto(valor, "nombre", 2, 40) }

    fun raza(valor: String): String? = revisar { Validaciones.texto(valor, "raza", 2, 40) }

    fun peso(valor: String): String? = revisar { Validaciones.decimal(valor, "peso", 0.1, 120.0) }

    fun fechaNacimiento(valor: LocalDate?): String? = when (valor) {
        null -> "Seleccione la fecha de nacimiento."
        else -> revisar { Validaciones.fechaPasada(valor, "fecha de nacimiento") }
    }

    /** Separa la lista de alergias escrita por el usuario ("Pollo, Penicilina"). */
    fun separarAlergias(valor: String): List<String> =
        valor.split(',', ';').map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }

    fun alergias(valor: String): String? =
        if (separarAlergias(valor).any { it.length !in 3..60 }) {
            "Cada alergia debe tener entre 3 y 60 caracteres (sepárelas con comas)."
        } else {
            null
        }

    /** Motivo, diagnóstico y tratamiento de una consulta (mismos límites que la clase Consulta). */
    fun textoClinico(valor: String, campo: String, maximo: Int): String? =
        revisar { Validaciones.texto(valor, campo, 4, maximo) }

    fun lote(valor: String): String? = revisar { Validaciones.texto(valor, "lote", 3, 20) }

    fun notas(valor: String): String? =
        if (valor.length > 200) "Las notas no pueden superar 200 caracteres." else null

    /** Elimina todo lo que no sea dígito y coloca el guion del formato 2222-3333. */
    fun formatearTelefono(entrada: String): String {
        val digitos = entrada.filter { it.isDigit() }.take(8)
        return if (digitos.length > 4) "${digitos.substring(0, 4)}-${digitos.substring(4)}" else digitos
    }

    /** Acepta solo dígitos y un separador decimal. */
    fun filtrarDecimal(entrada: String): String {
        val normalizado = entrada.replace(',', '.')
        val partes = normalizado.filter { it.isDigit() || it == '.' }.split('.')
        return if (partes.size <= 1) partes.first().take(3) else partes[0].take(3) + "." + partes[1].take(2)
    }
}
