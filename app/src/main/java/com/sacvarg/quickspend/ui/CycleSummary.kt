package com.sacvarg.quickspend.ui

import java.time.YearMonth

/** Aggregated figures for one salary-cycle month, shared by Home and Insights. */
data class CycleSummary(
    val month: YearMonth,
    /** Gross purchase/expense spending; excludes repayments, transfers, income and failed transactions. */
    val spent: Double,
    /** Refunds and reversals credited back in this cycle. */
    val refunds: Double,
    val salaryIncome: Double,
    val otherIncome: Double,
    val bankSpend: Double,
    val cardSpend: Double,
    /** Credit-card repayments (excluded from spending to avoid double counting). */
    val repayments: Double,
    val expectedSalaryDate: String
) {
    val netSpent: Double get() = (spent - refunds).coerceAtLeast(0.0)
}
