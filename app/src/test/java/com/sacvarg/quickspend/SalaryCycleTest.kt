package com.sacvarg.quickspend

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class SalaryCycleTest {

    @Test
    fun monthEndWeekendMovesSalaryDateBackToFriday() {
        // May 2026 ends on Sunday; the last Monday-Friday date is May 29.
        val expected = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 29, 23, 59, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
        assertEquals(expected, SalaryCycle.lastWorkingDay(2026, Calendar.MAY))
    }

    @Test
    fun weekdayMonthEndRemainsTheSalaryDate() {
        // December 31, 2026 is a Thursday.
        val expected = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 31, 23, 59, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
        assertEquals(expected, SalaryCycle.lastWorkingDay(2026, Calendar.DECEMBER))
    }

    @Test
    fun salaryReceivedAtYearEndFundsFollowingMonth() {
        val salaryDate = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 31, 12, 0, 0) }.timeInMillis
        assertEquals("2027-01", SalaryCycle.salaryCycleFor(salaryDate))
    }

    @Test
    fun purchasesOnPaydayBelongToNewCycle() {
        val purchaseDate = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 31, 12, 0, 0) }.timeInMillis
        assertEquals("2027-01", SalaryCycle.expenseCycleFor(purchaseDate))
    }
}
