package com.sacvarg.quickspend.ui

import java.text.NumberFormat
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Central place for INR money and date formatting. */
object Format {

    private val currency: NumberFormat = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
    private val dayMonth: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd MMM", Locale.getDefault())
    private val fullDate: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.getDefault())
    private val monthYear: DateTimeFormatter =
        DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())

    fun inr(amount: Double): String = currency.format(amount)

    fun dayMonth(epochMillis: Long): String =
        Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(dayMonth)

    fun date(epochMillis: Long): String =
        Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(fullDate)

    fun monthLabel(month: YearMonth): String = month.format(monthYear)
}
