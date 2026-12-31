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

    fun inr(amount: Double): String = currency.format(amount)

    fun dayMonth(epochMillis: Long): String =
        Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(dayMonth)

    /** Current month key in "yyyy-MM" form — matches stored budget rows. */
    fun currentMonthKey(): String = YearMonth.now().toString()

    /** First instant of the current month in the device time zone. */
    fun monthStart(): Long =
        YearMonth.now().atDay(1)
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
}
