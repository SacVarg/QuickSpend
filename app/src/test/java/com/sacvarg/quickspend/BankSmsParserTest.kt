package com.sacvarg.quickspend

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BankSmsParserTest {

    @Test
    fun parsesFoodDebit() {
        val result = BankSmsParser.parse("Your A/c XX1234 is debited by INR 1,250.50 at SWIGGY on 04-Dec")
        assertEquals(1250.50, result?.amount ?: 0.0, 0.001)
        assertEquals("SWIGGY", result?.merchant)
        assertEquals("Food", result?.category)
        assertEquals("Savings Account", result?.account)
    }

    @Test
    fun choosesDebitAmountNotAvailableBalance() {
        val result = BankSmsParser.parse("Avl Bal Rs 9,000. Your account was debited by INR 1,250 at SWIGGY")
        assertEquals(1250.0, result?.amount ?: 0.0, 0.001)
    }

    @Test
    fun cardPurchaseIsExpenseNotIncome() {
        val body = "Your credit card purchase of Rs. 499 at AMAZON"
        val result = BankSmsParser.parse(body)
        assertEquals(499.0, result?.amount ?: 0.0, 0.001)
        assertEquals("AMAZON", result?.merchant)
        assertEquals("Shopping", result?.category)
        assertEquals("Credit Card", result?.account)
        assertNull(BankSmsParser.parseIncome(body))
    }

    @Test
    fun parsesDebitWithAmountBeforeKeyword() {
        val result = BankSmsParser.parse("INR 240.00 has been debited from your account for UPI to ZOMATO")
        assertEquals(240.0, result?.amount ?: 0.0, 0.001)
        assertEquals("Food", result?.category)
        assertEquals("ZOMATO", result?.merchant)
    }

    @Test
    fun recognisesUpiNarration() {
        val result = BankSmsParser.parse("Rs. 275 debited. UPI/P2A/123456789/Swiggy")
        assertEquals("Swiggy", result?.merchant)
        assertEquals("Food", result?.category)
    }

    @Test
    fun categorisesOtherCommonSpends() {
        assertEquals("Groceries", BankSmsParser.parse("Rs 850 debited at BIGBASKET")?.category)
        assertEquals("Fuel", BankSmsParser.parse("Rs 1500 spent at INDIAN OIL")?.category)
        // The category keyword ("KSEB electricity bill") lives in the message body,
        // not the merchant, so this also guards body text reaching the categoriser.
        assertEquals("Bills", BankSmsParser.parse("Rs 900 paid for KSEB electricity bill")?.category)
        assertEquals("Health", BankSmsParser.parse("Rs 320 paid at MEDPLUS pharmacy")?.category)
    }

    @Test
    fun recognisesCardBillPayment() {
        assertTrue(
            BankSmsParser.isCreditCardBillPayment(
                "Rs 5000 debited from A/c XX1234 towards credit card bill payment"
            )
        )
        assertFalse(BankSmsParser.isCreditCardBillPayment("Rs 499 debited at AMAZON"))
    }

    @Test
    fun salaryIsIncome() {
        val result = BankSmsParser.parseIncome("Your A/c XX1234 credited with INR 85,000.00 towards SALARY")
        assertEquals(85000.0, result?.amount ?: 0.0, 0.001)
        assertEquals(true, result?.isSalary)
        assertEquals("Salary", result?.merchant)
    }

    @Test
    fun otherCreditIsIncome() {
        val result = BankSmsParser.parseIncome("Your account credited with Rs 2,500")
        assertEquals(2500.0, result?.amount ?: 0.0, 0.001)
        assertEquals(false, result?.isSalary)
    }

    @Test
    fun debitSignalWinsOverCreditCardAndBalanceWording() {
        val body = "Your credit card is debited by Rs 499 at AMAZON. Available credit balance Rs 5,000"
        assertNull(BankSmsParser.parseIncome(body))
        assertEquals("Shopping", BankSmsParser.parse(body)?.category)
    }

    @Test
    fun ignoresRefundsAndOtp() {
        assertNull(BankSmsParser.parse("Refund of Rs. 499 for AMAZON has been credited"))
        assertNull(BankSmsParser.parseIncome("Refund of Rs. 499 for AMAZON has been credited"))
        assertNull(BankSmsParser.parse("Your OTP is 123456. Do not share it."))
    }

    @Test
    fun ignoresCreditInExpenseParser() {
        assertNull(BankSmsParser.parse("Your account is credited with INR 5,000"))
    }

    @Test
    fun rejectsZero() {
        assertNull(BankSmsParser.parse("Your account debited INR 0"))
    }
}
