package com.sacvarg.quickspend

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BankSmsParserTest {
    @Test fun parsesIndianSavingsDebitAndFoodMerchant() {
        val result = BankSmsParser.parse("Your A/c XX1234 is debited by INR 1,250.50 at SWIGGY on 04-Dec")
        assertEquals(1250.50, result?.amount ?: 0.0, 0.001)
        assertEquals("SWIGGY", result?.merchant)
        assertEquals("Food", result?.category)
        assertEquals("Savings Account", result?.account)
    }

    @Test fun choosesDebitAmountInsteadOfAvailableBalance() {
        val result = BankSmsParser.parse("Avl Bal Rs 9,000. Your account was debited by INR 1,250 at SWIGGY")
        assertEquals(1250.0, result?.amount ?: 0.0, 0.001)
    }

    @Test fun parsesCreditCardPurchase() {
        val result = BankSmsParser.parse("Credit Card purchase of Rs. 499 at AMAZON")
        assertEquals(499.0, result?.amount ?: 0.0, 0.001)
        assertEquals("AMAZON", result?.merchant)
        assertEquals("Shopping", result?.category)
        assertEquals("Credit Card", result?.account)
    }

    @Test fun parsesDebitAmountBeforeDebitKeyword() {
        val result = BankSmsParser.parse("INR 240.00 has been debited from your account for UPI to ZOMATO")
        assertEquals(240.0, result?.amount ?: 0.0, 0.001)
        assertEquals("Food", result?.category)
        assertEquals("ZOMATO", result?.merchant)
    }

    @Test fun identifiesTransportAndCardAccount() {
        val result = BankSmsParser.parse("Rs 350 spent on your VISA card at UBER")
        assertEquals("Transport", result?.category)
        assertEquals("Credit Card", result?.account)
    }

    @Test fun ignoresCreditAndRefundMessages() {
        assertNull(BankSmsParser.parse("Your account is credited with INR 5,000"))
        assertNull(BankSmsParser.parse("Refund of Rs. 499 for AMAZON has been credited"))
    }

    @Test fun recognisesSalaryCreditSeparatelyFromExpense() {
        val result = BankSmsParser.parseIncome("Your A/c XX1234 credited with INR 85,000.00 towards SALARY")
        assertEquals(85000.0, result?.amount ?: 0.0, 0.001)
        assertEquals(true, result?.isSalary)
        assertEquals("Salary", result?.merchant)
    }

    @Test fun recognisesNonSalaryBankCredit() {
        val result = BankSmsParser.parseIncome("Your account credited with Rs 2,500")
        assertEquals(2500.0, result?.amount ?: 0.0, 0.001)
        assertEquals(false, result?.isSalary)
    }

    @Test fun doesNotTreatCardBillPaymentAsIncome() {
        assertNull(BankSmsParser.parseIncome("Credit card bill payment received"))
    }

    @Test fun ignoresOtpAndNonTransactionMessages() {
        assertNull(BankSmsParser.parse("Your OTP is 123456. Do not share it."))
        assertNull(BankSmsParser.parse("Your statement is ready"))
    }

    @Test fun rejectsZeroAmount() {
        assertNull(BankSmsParser.parse("Your account debited INR 0"))
    }
}
