package com.sacvarg.quickspend

import java.util.Calendar
import java.util.Locale

/**
 * Salary-cycle rules: salary credited on a month's last weekday (Monday-Friday)
 * funds the following month's spending cycle. Public holidays are not assumed.
 */
object SalaryCycle {

    fun monthKey(year: Int, monthZeroBased: Int): String {
        val c = Calendar.getInstance().apply { set(year, monthZeroBased, 1) }
        return String.format(Locale.US, "%04d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1)
    }

    /** Last Monday-Friday date in a calendar month. */
    fun lastWorkingDay(year: Int, monthZeroBased: Int): Long {
        val c = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        while (c.get(Calendar.DAY_OF_WEEK) == Calendar.SATURDAY ||
            c.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
        ) {
            c.add(Calendar.DAY_OF_MONTH, -1)
        }
        return c.timeInMillis
    }

    /** Salary received in one month is assigned to the following month's spending cycle. */
    fun salaryCycleFor(timestamp: Long): String {
        val c = Calendar.getInstance().apply {
            timeInMillis = timestamp
            add(Calendar.MONTH, 1)
        }
        return monthKey(c.get(Calendar.YEAR), c.get(Calendar.MONTH))
    }

    /** Purchases after a month's payday roll into the next salary-funded cycle. */
    fun expenseCycleFor(timestamp: Long): String {
        val c = Calendar.getInstance().apply { timeInMillis = timestamp }
        val year = c.get(Calendar.YEAR)
        val month = c.get(Calendar.MONTH)
        val day = c.get(Calendar.DAY_OF_MONTH)
        val payday = Calendar.getInstance().apply {
            set(year, month, 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
            set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
            while (get(Calendar.DAY_OF_WEEK) == Calendar.SATURDAY ||
                get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
            ) {
                add(Calendar.DAY_OF_MONTH, -1)
            }
        }.get(Calendar.DAY_OF_MONTH)
        return if (day >= payday) monthKey(year, month + 1) else monthKey(year, month)
    }

    fun cycleStart(year: Int, monthZeroBased: Int): Long {
        val previous = Calendar.getInstance().apply {
            set(year, monthZeroBased, 1)
            add(Calendar.MONTH, -1)
        }
        val payday = Calendar.getInstance().apply {
            set(previous.get(Calendar.YEAR), previous.get(Calendar.MONTH), 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
            set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
            while (get(Calendar.DAY_OF_WEEK) == Calendar.SATURDAY ||
                get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
            ) {
                add(Calendar.DAY_OF_MONTH, -1)
            }
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return payday.timeInMillis
    }

    fun cycleEnd(year: Int, monthZeroBased: Int): Long = lastWorkingDay(year, monthZeroBased)
}
