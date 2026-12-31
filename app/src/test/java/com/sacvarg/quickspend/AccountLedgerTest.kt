package com.sacvarg.quickspend

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class AccountLedgerTest {

    private var nextId = 1L

    private fun time(day: Int, hour: Int, minute: Int): Long =
        Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun smsRow(sms: String, at: Long): Expense {
        val parsed = BankSmsParser.parseTransaction(sms)
            ?: error("SMS not parsed: $sms")
        return SmsIngest.buildExpense(parsed, at).copy(id = nextId++)
    }

    private fun purchase(amount: Int, day: Int = 5): Expense = smsRow(
        "HDFC Bank Credit Card XX1234 spent Rs $amount at AMAZON on 05-Dec",
        time(day, 10, 0)
    )

    private fun bankRepayment(
        amount: Int,
        day: Int = 10,
        ref: String? = null
    ): Expense = smsRow(
        "Rs $amount debited from A/c XX9999 towards HDFC Credit Card XX1234 bill payment" +
            (ref?.let { ". Ref $it" } ?: ""),
        time(day, 11, 0)
    )

    private fun cardSideRepayment(amount: Int, day: Int = 10, ref: String? = null): Expense = smsRow(
        "Payment of Rs $amount received on your HDFC Credit Card XX1234" +
            (ref?.let { ". Ref $it" } ?: ""),
        time(day, 11, 1)
    )

    private fun cardLedger(rows: List<Expense>): CardLedger {
        val cards = AccountLedger.cardIdentities(rows)
        assertEquals(1, cards.size)
        assertEquals("HDFC Credit Card ****1234", cards.first().display)
        return AccountLedger.cardLedgers(rows, cards).first()
    }

    @Test
    fun fullCardRepaymentClearsRecordedOutstandingAndKeepsReportedDueSeparate() {
        val purchase = smsRow(
            "HDFC Bank Credit Card XX1234 spent Rs 5,000 at AMAZON on 05-Dec. Total amount due Rs 5,000",
            time(5, 10, 0)
        )
        assertEquals(5000.0, purchase.outstandingDue!!, 0.001)
        val rows = listOf(purchase, bankRepayment(5000))
        val ledger = cardLedger(rows)
        assertEquals(5000.0, ledger.purchases, 0.001)
        assertEquals(5000.0, ledger.repayments, 0.001)
        assertEquals(0.0, ledger.outstanding, 0.001)
        assertEquals(5000.0, ledger.reportedDue!!, 0.001)
        assertTrue(ledger.fullyPaid)
    }

    @Test
    fun partialCardRepaymentLeavesRemainderOutstanding() {
        val rows = listOf(purchase(5000), bankRepayment(2000))
        val ledger = cardLedger(rows)
        assertEquals(5000.0, ledger.purchases, 0.001)
        assertEquals(2000.0, ledger.repayments, 0.001)
        assertEquals(3000.0, ledger.outstanding, 0.001)
        assertFalse(ledger.fullyPaid)
    }

    @Test
    fun multipleCardRepaymentsAccumulateAndClearBalance() {
        val rows = listOf(
            purchase(5000),
            bankRepayment(2000, day = 10, ref = "111111111111"),
            bankRepayment(3000, day = 12, ref = "222222222222")
        )
        val ledger = cardLedger(rows)
        assertEquals(5000.0, ledger.repayments, 0.001)
        assertEquals(0.0, ledger.outstanding, 0.001)
        assertTrue(ledger.fullyPaid)
    }

    @Test
    fun failedRepaymentDoesNotReduceOutstanding() {
        val failed = smsRow(
            "Payment of Rs 5,000 towards HDFC Credit Card XX1234 failed. No amount debited.",
            time(10, 11, 0)
        )
        assertEquals(KIND_FAILED_TRANSACTION, failed.type)
        val rows = listOf(purchase(5000), failed)
        val ledger = cardLedger(rows)
        assertEquals(0.0, ledger.repayments, 0.001)
        assertEquals(5000.0, ledger.outstanding, 0.001)
        assertFalse(ledger.fullyPaid)
    }

    @Test
    fun refundAfterPurchaseReducesOutstandingWithoutCountingAsSpending() {
        val rows = listOf(
            purchase(1000),
            smsRow(
                "Refund of Rs 400 for AMAZON has been credited to your HDFC Credit Card XX1234",
                time(6, 9, 0)
            )
        )
        val ledger = cardLedger(rows)
        assertEquals(1000.0, ledger.purchases, 0.001)
        assertEquals(400.0, ledger.refunds, 0.001)
        assertEquals(0.0, ledger.repayments, 0.001)
        assertEquals(600.0, ledger.outstanding, 0.001)
        assertFalse(ledger.fullyPaid)
    }

    @Test
    fun bankAndCardSideRepaymentAlertsCollapseIntoOneEvent() {
        val rows = listOf(
            purchase(5000),
            bankRepayment(5000, day = 10, ref = "555555555555"),
            cardSideRepayment(5000, day = 10, ref = "555555555555")
        )
        val events = AccountLedger.repaymentEvents(rows, AccountLedger.cardIdentities(rows))
        assertEquals(1, events.size)
        assertNotNull(events.first().card)
        assertEquals("HDFC Credit Card ****1234", events.first().card?.display)
        val ledger = cardLedger(rows)
        assertEquals(5000.0, ledger.repayments, 0.001)
        assertEquals(0.0, ledger.outstanding, 0.001)
        assertTrue(ledger.fullyPaid)
    }

    @Test
    fun unmatchedCardRepaymentIsShownSeparatelyAndAssignableByCorrection() {
        val repayment = smsRow(
            "Rs 3,000 debited from A/c XX9999 towards credit card bill payment",
            time(10, 12, 0)
        )
        assertNull(repayment.targetAccount)
        val all = listOf(purchase(5000), repayment)
        val cards = AccountLedger.cardIdentities(all)
        val allSummary = AccountLedger.summary(null, all, cards)
        assertEquals(3000.0, allSummary.unmatchedRepayments, 0.001)
        assertEquals(3000.0, allSummary.repaymentTotal, 0.001)
        assertEquals(5000.0, allSummary.spending, 0.001)
        assertNull(cards.firstOrNull { it.display == "Credit Card" })

        val ledgerBefore = AccountLedger.cardLedgers(all, cards).first()
        assertEquals(0.0, ledgerBefore.repayments, 0.001)
        assertEquals(5000.0, ledgerBefore.outstanding, 0.001)

        // User assigns the unmatched repayment to the HDFC card in the edit dialog.
        val assigned = repayment.copy(
            targetAccount = "HDFC Credit Card",
            targetCardLast4 = "1234",
            manuallyEdited = true
        )
        val fixed = listOf(purchase(5000), assigned)
        val fixedSummary = AccountLedger.summary(null, fixed, cards)
        assertEquals(0.0, fixedSummary.unmatchedRepayments, 0.001)
        val ledgerAfter = AccountLedger.cardLedgers(fixed, cards).first()
        assertEquals(3000.0, ledgerAfter.repayments, 0.001)
        assertEquals(2000.0, ledgerAfter.outstanding, 0.001)
    }

    @Test
    fun categoryTotalsExcludeRepaymentsIncomeFailedAndNetOutRefunds() {
        val rows = listOf(
            smsRow("Rs 500 debited at SWIGGY on 06-Dec", time(6, 9, 0)),
            smsRow("Rs 300 debited at BIGBASKET on 06-Dec", time(6, 10, 0)),
            smsRow("Rs 5,000 debited from A/c XX9999 towards credit card bill payment", time(10, 11, 0)),
            smsRow("Refund of Rs 100 for SWIGGY has been credited to your A/c XX9999", time(7, 9, 0)),
            smsRow("Payment of Rs 999 towards HDFC Credit Card XX1234 failed", time(10, 12, 0)),
            smsRow("Your A/c XX9999 credited with INR 10,000 towards SALARY", time(7, 10, 0))
        )
        val summary = AccountLedger.summary(null, rows, AccountLedger.cardIdentities(rows))
        assertEquals(800.0, summary.spending, 0.001)
        assertEquals(100.0, summary.refunds, 0.001)
        assertEquals(700.0, summary.netSpending, 0.001)
        assertEquals(5000.0, summary.repaymentTotal, 0.001)
        assertEquals(2, summary.categories.size)
        assertEquals("Food", summary.categories[0].category)
        assertEquals(500.0, summary.categories[0].total, 0.001)
        assertEquals(1, summary.categories[0].count)
        assertEquals(0.625, summary.categories[0].share, 0.0001)
        assertEquals("Groceries", summary.categories[1].category)
        assertEquals(300.0, summary.categories[1].total, 0.001)
        assertTrue(summary.categories.none { it.category == "Credit Card Repayment" })
        assertFalse(summary.isCardView)
    }
}
