package com.vetsolutions.vetchart.ui

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Formatos de fecha, hora y moneda en español de El Salvador para la interfaz. */
object Formatos {
    private val espanol: Locale = Locale.forLanguageTag("es-SV")

    private val formatoFecha = DateTimeFormatter.ofPattern("d MMM yyyy", espanol)
    private val formatoFechaConDia = DateTimeFormatter.ofPattern("EEE d MMM", espanol)
    private val formatoFechaLarga = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", espanol)
    private val formatoHora = DateTimeFormatter.ofPattern("h:mm a", espanol)

    fun fecha(valor: LocalDate): String = valor.format(formatoFecha)

    fun fechaConDia(valor: LocalDate): String = valor.format(formatoFechaConDia).replaceFirstChar { it.uppercase() }

    fun fechaLarga(valor: LocalDate): String = valor.format(formatoFechaLarga).replaceFirstChar { it.uppercase() }

    fun hora(valor: LocalTime): String = valor.format(formatoHora)

    fun fechaHora(valor: LocalDateTime): String = "${fechaConDia(valor.toLocalDate())}, ${hora(valor.toLocalTime())}"

    fun dinero(valor: Double): String = "$" + String.format(Locale.US, "%,.2f", valor)

    fun peso(valor: Double): String =
        if (valor < 1) String.format(Locale.US, "%.2f kg", valor) else String.format(Locale.US, "%.1f kg", valor)
}
