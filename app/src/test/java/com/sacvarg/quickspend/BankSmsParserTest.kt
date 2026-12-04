package com.sacvarg.quickspend

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BankSmsParserTest {
 @Test fun parsesDebitAmountMerchantAndCategory() {
  val result=BankSmsParser.parse("Your A/c is debited by INR 1,250.50 at SWIGGY")
  assertEquals(1250.50,result?.first)
  assertEquals("SWIGGY",result?.second)
  assertEquals("Food|Savings Account",result?.third)
 }
 @Test fun parsesCreditCardPurchase() {
  val result=BankSmsParser.parse("Credit Card purchase of Rs. 499 at AMAZON")
  assertEquals(499.0,result?.first)
  assertEquals("Shopping|Credit Card",result?.third)
 }
 @Test fun ignoresNonExpenseMessage() {
  assertNull(BankSmsParser.parse("Your OTP is 123456. Do not share it."))
 }
 @Test fun rejectsZeroAmount() {
  assertNull(BankSmsParser.parse("Your account debited INR 0"))
 }
}
