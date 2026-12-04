package com.sacvarg.quickspend
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
class BankSmsParserTest {
 @Test fun parsesFoodDebit(){val r=BankSmsParser.parse("Your A/c XX1234 is debited by INR 1,250.50 at SWIGGY on 04-Dec");assertEquals(1250.50,r?.amount?:0.0,0.001);assertEquals("SWIGGY",r?.merchant);assertEquals("Food",r?.category);assertEquals("Savings Account",r?.account)}
 @Test fun choosesDebitAmountNotAvailableBalance(){val r=BankSmsParser.parse("Avl Bal Rs 9,000. Your account was debited by INR 1,250 at SWIGGY");assertEquals(1250.0,r?.amount?:0.0,0.001)}
 @Test fun cardPurchaseIsExpenseNotIncome(){val b="Your credit card purchase of Rs. 499 at AMAZON";val r=BankSmsParser.parse(b);assertEquals(499.0,r?.amount?:0.0,0.001);assertEquals("AMAZON",r?.merchant);assertEquals("Shopping",r?.category);assertEquals("Credit Card",r?.account);assertNull(BankSmsParser.parseIncome(b))}
 @Test fun parsesDebitWithAmountBeforeKeyword(){val r=BankSmsParser.parse("INR 240.00 has been debited from your account for UPI to ZOMATO");assertEquals(240.0,r?.amount?:0.0,0.001);assertEquals("Food",r?.category);assertEquals("ZOMATO",r?.merchant)}
 @Test fun recognisesUpiNarration(){val r=BankSmsParser.parse("Rs. 275 debited. UPI/P2A/123456789/Swiggy");assertEquals("Swiggy",r?.merchant);assertEquals("Food",r?.category)}
 @Test fun categorisesOtherCommonSpends(){assertEquals("Groceries",BankSmsParser.parse("Rs 850 debited at BIGBASKET")?.category);assertEquals("Fuel",BankSmsParser.parse("Rs 1500 spent at INDIAN OIL")?.category);assertEquals("Bills",BankSmsParser.parse("Rs 900 paid for KSEB electricity bill")?.category);assertEquals("Health",BankSmsParser.parse("Rs 320 paid at MEDPLUS pharmacy")?.category)}
 @Test fun salaryIsIncome(){val r=BankSmsParser.parseIncome("Your A/c XX1234 credited with INR 85,000.00 towards SALARY");assertEquals(85000.0,r?.amount?:0.0,0.001);assertEquals(true,r?.isSalary);assertEquals("Salary",r?.merchant)}
 @Test fun otherCreditIsIncome(){val r=BankSmsParser.parseIncome("Your account credited with Rs 2,500");assertEquals(2500.0,r?.amount?:0.0,0.001);assertEquals(false,r?.isSalary)}
 @Test fun debitSignalWinsOverCreditCardAndBalanceWording(){val b="Your credit card is debited by Rs 499 at AMAZON. Available credit balance Rs 5,000";assertNull(BankSmsParser.parseIncome(b));assertEquals("Shopping",BankSmsParser.parse(b)?.category)}
 @Test fun ignoresRefundsAndOtp(){assertNull(BankSmsParser.parse("Refund of Rs. 499 for AMAZON has been credited"));assertNull(BankSmsParser.parseIncome("Refund of Rs. 499 for AMAZON has been credited"));assertNull(BankSmsParser.parse("Your OTP is 123456. Do not share it."))}
 @Test fun ignoresCreditInExpenseParser(){assertNull(BankSmsParser.parse("Your account is credited with INR 5,000"))}
 @Test fun rejectsZero(){assertNull(BankSmsParser.parse("Your account debited INR 0"))}
}
