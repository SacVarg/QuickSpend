package com.sacvarg.quickspend

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ParserClassificationTest {

    @Test
    fun upiDebitFromSavingsKeepsBankAndAccountLast4() {
        val tx = BankSmsParser.parseTransaction(
            "Your A/c XX4321 debited by Rs 450 for UPI to ZOMATO on 10-Dec. Avl Bal Rs 10,000"
        )
        assertNotNull(tx)
        tx!!
        assertEquals(KIND_EXPENSE, tx.type)
        assertEquals(450.0, tx.amount, 0.001)
        assertEquals("Savings Account", tx.account)
        assertEquals(ACCOUNT_SAVINGS, tx.accountType)
        assertEquals("4321", tx.accountLast4)
        assertEquals("UPI", tx.paymentMethod)
        assertEquals("Food", tx.category)
        assertEquals("ZOMATO", tx.merchant)
        assertEquals(10000.0, tx.balanceAfter!!, 0.001)
    }

    @Test
    fun upiWithoutAccountInfoIsUnknownNotAssumedSameBank() {
        val tx = BankSmsParser.parseTransaction("Rs 200 debited via UPI to SWIGGY")
        assertNotNull(tx)
        tx!!
        assertEquals(KIND_EXPENSE, tx.type)
        assertEquals("Unknown Account", tx.account)
        assertEquals(ACCOUNT_UNKNOWN, tx.accountType)
        assertNull(tx.bankName)
        assertEquals("UPI", tx.paymentMethod)
    }

    @Test
    fun hdfcCardPurchaseIsExpenseAndCarriesCardMetadata() {
        val tx = BankSmsParser.parseTransaction(
            "HDFC Bank Credit Card XX1234 spent Rs 1,499 at AMAZON on 05-Dec. Total amount due Rs 1,499"
        )
        assertNotNull(tx)
        tx!!
        assertEquals(KIND_EXPENSE, tx.type)
        assertEquals(1499.0, tx.amount, 0.001)
        assertEquals(ACCOUNT_CREDIT_CARD, tx.accountType)
        assertEquals("HDFC", tx.bankName)
        assertEquals("HDFC Credit Card", tx.account)
        assertEquals("1234", tx.cardLast4)
        assertEquals("HDFC Credit Card ****1234", AccountLabels.display(tx.account, tx.cardLast4))
        assertEquals("Card", tx.paymentMethod)
        assertEquals("Shopping", tx.category)
        assertEquals("AMAZON", tx.merchant)
        assertEquals(1499.0, tx.outstandingDue!!, 0.001)
    }

    @Test
    fun bankSideCardRepaymentClassifiedAsRepaymentWithTargetCard() {
        val tx = BankSmsParser.parseTransaction(
            "Rs 5,000 debited from A/c XX9999 towards HDFC Credit Card XX1234 bill payment. Ref 123456789012"
        )
        assertNotNull(tx)
        tx!!
        assertEquals(KIND_CARD_REPAYMENT, tx.type)
        assertEquals("HDFC Credit Card", tx.targetAccount)
        assertEquals("1234", tx.targetCardLast4)
        assertEquals("9999", tx.accountLast4)
        assertEquals("HDFC Savings Account", tx.account)
        assertEquals(ACCOUNT_SAVINGS, tx.accountType)
        assertEquals("123456789012", tx.reference)
        assertTrue(BankSmsParser.isCreditCardBillPayment(tx.originalSms))
        assertNull(BankSmsParser.parseIncome(tx.originalSms))
    }

    @Test
    fun cardSideRepaymentIsRepaymentOnCardNotIncome() {
        val tx = BankSmsParser.parseTransaction(
            "Payment of Rs 2,000 received on your HDFC Credit Card XX1234. Total amount due is now Rs 3,000."
        )
        assertNotNull(tx)
        tx!!
        assertEquals(KIND_CARD_REPAYMENT, tx.type)
        assertEquals(ACCOUNT_CREDIT_CARD, tx.accountType)
        assertEquals("1234", tx.targetCardLast4)
        assertEquals("HDFC Credit Card", tx.account)
        assertEquals(3000.0, tx.outstandingDue!!, 0.001)
        assertNull(BankSmsParser.parseIncome(tx.originalSms))
    }

    @Test
    fun failedRepaymentIsFailedTransactionNotRepayment() {
        val tx = BankSmsParser.parseTransaction(
            "Payment of Rs 5,000 towards HDFC Credit Card XX1234 failed. No amount debited."
        )
        assertNotNull(tx)
        tx!!
        assertEquals(KIND_FAILED_TRANSACTION, tx.type)
        assertEquals("1234", tx.targetCardLast4)
        assertNull(BankSmsParser.parseIncome(tx.originalSms))
    }

    @Test
    fun refundAfterPurchaseIsRefundAndNeverIncome() {
        val tx = BankSmsParser.parseTransaction(
            "Refund of Rs 499 for AMAZON has been credited to your HDFC Credit Card XX1234"
        )
        assertNotNull(tx)
        tx!!
        assertEquals(KIND_REFUND, tx.type)
        assertEquals(ACCOUNT_CREDIT_CARD, tx.accountType)
        assertEquals("1234", tx.cardLast4)
        assertEquals("HDFC Credit Card", tx.account)
        assertNull(BankSmsParser.parseIncome(tx.originalSms))
        assertNull(BankSmsParser.parse(tx.originalSms))
    }

    @Test
    fun creditedWordAloneDoesNotMakeSalaryOrIncome() {
        val tx = BankSmsParser.parseTransaction(
            "Rs 1,000 reversed. Amount credited back to your account."
        )
        assertNotNull(tx)
        assertEquals(KIND_REVERSAL, tx!!.type)
        assertNull(BankSmsParser.parseIncome(tx.originalSms))
        assertFalse(tx.type == KIND_INCOME || tx.type == KIND_SALARY)
    }

    @Test
    fun unmatchedCardRepaymentHasNoTargetCard() {
        val tx = BankSmsParser.parseTransaction(
            "Rs 3,000 debited from A/c XX9999 towards credit card bill payment"
        )
        assertNotNull(tx)
        tx!!
        assertEquals(KIND_CARD_REPAYMENT, tx.type)
        assertNull(tx.targetAccount)
        assertNull(tx.targetCardLast4)
        assertEquals("Savings Account", tx.account)
    }

    @Test
    fun salaryStillRecognisedAsSalary() {
        val tx = BankSmsParser.parseTransaction(
            "Your A/c XX1234 credited with INR 85,000.00 towards SALARY"
        )
        assertNotNull(tx)
        tx!!
        assertEquals(KIND_SALARY, tx.type)
        assertEquals("Salary", tx.merchant)
        assertEquals(true, BankSmsParser.parseIncome(tx.originalSms)?.isSalary)
    }

    @Test
    fun kindCardPaymentLegacyAliasNormalisesToRepayment() {
        assertEquals(KIND_CARD_REPAYMENT, normalizeKind(KIND_CARD_PAYMENT))
        assertEquals("Card repayment", kindLabel(KIND_CARD_PAYMENT))
    }
}
