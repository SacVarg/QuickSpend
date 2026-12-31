package com.sacvarg.quickspend.ui

import java.time.YearMonth

/** Aggregated figures for one salary-cycle month, shared by Home and Insights. */
data class CycleSummary(
    val month: YearMonth,
    val spent: Double,
    val salaryIncome: Double,
    val otherIncome: Double,
    val bankSpend: Double,
    val cardSpend: Double,
    val expectedSalaryDate: String
)
