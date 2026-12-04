package com.sacvarg.quickspend
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.security.MessageDigest
import java.util.Locale

data class ParsedBankDebit(val amount:Double,val merchant:String,val category:String,val account:String)
data class ParsedBankIncome(val amount:Double,val merchant:String,val account:String,val isSalary:Boolean)

object BankSmsParser {
 private val debitSignal=Regex("(?i)\\b(debited|debit|spent|purchase|withdrawn|withdrawal|paid|payment to|sent to|transferred to|txn of|transaction of)\\b")
 private val incomeSignal=Regex("(?i)\\b(credited|credit received|received from|received in your|salary|payroll|deposit received|deposited|neft cr|imps cr|upi received)\\b")
 private val badSignal=Regex("(?i)\\b(refund(ed)?|reversed|reversal|cashback|chargeback|failed|declined|unsuccessful|otp|one.?time password)\\b")
 private val debitAmounts=listOf(
  Regex("(?i)(?:debited|debit|spent|purchase|withdrawn|paid|payment|txn|transaction)(?:\\s+(?:by|for|of))?\\s*(?:of\\s*)?(?:INR|Rs\\.?|₹)?\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)"),
  Regex("(?i)(?:INR|Rs\\.?|₹)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)"))
 private val creditAmounts=listOf(
  Regex("(?i)(?:credited|credit received|received|salary|payroll|deposit(?:ed)?)(?:\\s+(?:with|by|of|for))?\\s*(?:INR|Rs\\.?|₹)?\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)"),
  Regex("(?i)(?:INR|Rs\\.?|₹)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)"))

 fun parseIncome(body:String):ParsedBankIncome? {
  if(debitSignal.containsMatchIn(body)||badSignal.containsMatchIn(body)||!incomeSignal.containsMatchIn(body)) return null
  val salary=Regex("(?i)\\b(salary|payroll)\\b").containsMatchIn(body)
  val raw=creditAmounts.firstNotNullOfOrNull{it.find(body)?.groupValues?.get(1)}?:return null
  val amount=raw.replace(",","").toDoubleOrNull()?.takeIf{it>0.0}?:return null
  val account=detectAccount(body).takeUnless{it=="Credit Card"}?:"Savings Account"
  return ParsedBankIncome(amount,if(salary)"Salary" else "Other Income",account,salary)
 }
 fun isCreditCardBillPayment(body:String):Boolean=Regex("(?i)(credit.?card.{0,35}(?:bill|payment)|(?:bill|payment).{0,35}credit.?card)").containsMatchIn(body)
 fun parse(body:String):ParsedBankDebit? {
  if(!debitSignal.containsMatchIn(body)||badSignal.containsMatchIn(body)) return null
  val raw=debitAmounts.firstNotNullOfOrNull{it.find(body)?.groupValues?.get(1)}?:return null
  val amount=raw.replace(",","").toDoubleOrNull()?.takeIf{it>0.0}?:return null
  val merchant=extractMerchant(body)
  return ParsedBankDebit(amount,merchant,categorize(body,merchant),detectAccount(body))
 }
 private fun extractMerchant(body:String):String {
  val patterns=listOf(
   Regex("(?i)\\bUPI/(?:P2A|P2M)/[^/\\s]+/([^/\\r\\n]+)"),
   Regex("(?i)\\b(?:UPI\\s+)?(?:to|at|towards|merchant|VPA)\\s*[:.-]?\\s*([A-Za-z][A-Za-z0-9 &._-]{1,45})"),
   Regex("(?i)\\b(?:paid|payment|purchase|txn|transaction)\\s+(?:of\\s+.+?\\s+)?(?:to|at)\\s+([A-Za-z][A-Za-z0-9 &._-]{1,45})"))
  val stop=Regex("(?i)\\b(?:on|ref|upi|from|avl|available|balance|date|txn|through|using|via|at|for|auth)\\b")
  for(pattern in patterns){
   val raw=pattern.find(body)?.groupValues?.get(1)?:continue
   val end=stop.find(raw)?.range?.first
   val candidate=(if(end==null)raw else raw.substring(0,end)).trim(' ','.',',','-',':','/',';').replace(Regex("\\s+")," ").take(40)
   if(candidate.length>=2&&candidate.lowercase(Locale.ROOT) !in setOf("your","account","a/c","card","the","bank","merchant"))return candidate
  }
  return "Unknown merchant"
 }
 private fun categorize(body:String,merchant:String):String {
  val t="$"+"{body} $merchant".lowercase(Locale.ROOT)
  return when {
   Regex("\\b(swiggy|zomato|dominos|pizza hut|mcdonald|kfc|starbucks|restaurant|cafe|food delivery|eatclub)\\b").containsMatchIn(t)->"Food"
   Regex("\\b(blinkit|zepto|bigbasket|jiomart|dmart|more supermarket|reliance fresh|grocery|supermarket)\\b").containsMatchIn(t)->"Groceries"
   Regex("\\b(uber|ola|rapido|metro|irctc|railway|flight|airlines|redbus|bus ticket|taxi)\\b").containsMatchIn(t)->"Transport"
   Regex("\\b(petrol|diesel|fuel|indian oil|bharat petroleum|hindustan petroleum|hpcl|iocl|bpcl)\\b").containsMatchIn(t)->"Fuel"
   Regex("\\b(amazon|flipkart|myntra|ajio|meesho|nykaa|shopping|retail)\\b").containsMatchIn(t)->"Shopping"
   Regex("\\b(electricity|electric bill|water bill|gas bill|broadband|wifi|airtel|jio|vi recharge|recharge|bescom|tneb|kseb|utility bill)\\b").containsMatchIn(t)->"Bills"
   Regex("\\b(hospital|pharmacy|medical|clinic|apollo|medplus|1mg|doctor|diagnostic|health)\\b").containsMatchIn(t)->"Health"
   Regex("\\b(netflix|prime video|hotstar|spotify|youtube premium|bookmyshow|pvr|inox|cinema|movie)\\b").containsMatchIn(t)->"Entertainment"
   Regex("\\b(hotel|oyo|makemytrip|goibibo|airbnb|booking.com|holiday|travel)\\b").containsMatchIn(t)->"Travel"
   Regex("\\b(school|college|university|tuition|udemy|coursera|education|exam fee)\\b").containsMatchIn(t)->"Education"
   Regex("\\b(rent|landlord|maintenance|housing society|property)\\b").containsMatchIn(t)->"Home"
   Regex("\\b(salon|spa|barber|beauty|grooming)\\b").containsMatchIn(t)->"Personal Care"
   Regex("\\b(annual fee|late fee|processing fee|service charge|bank charge|gst on|interest charged)\\b").containsMatchIn(t)->"Fees & Charges"
   else->"Other"
  }
 }
 private fun detectAccount(body:String):String=when{
  Regex("(?i)credit.?card|card ending|card no\\.?|\\bcc\\b|VISA|MASTERCARD|RUPAY").containsMatchIn(body)->"Credit Card"
  Regex("(?i)UPI|a/c|account|savings|NEFT|IMPS").containsMatchIn(body)->"Savings Account"
  else->"Bank Account"
 }
}
class SmsReceiver:BroadcastReceiver(){
 override fun onReceive(context:Context,intent:Intent){
  if(intent.action!=Telephony.Sms.Intents.SMS_RECEIVED_ACTION)return
  val messages=Telephony.Sms.Intents.getMessagesFromIntent(intent)
  if(messages.isEmpty())return
  val body=messages.joinToString(" "){it.messageBody.orEmpty()}
  val income=BankSmsParser.parseIncome(body)
  val debit=if(income==null)BankSmsParser.parse(body) else null
  if(income==null&&debit==null)return
  val timestamp=messages.minOfOrNull{it.timestampMillis}?:System.currentTimeMillis()
  val fingerprint=MessageDigest.getInstance("SHA-256").digest("$"+"{timestamp}|$"+"{body.trim().lowercase(Locale.ROOT)}".toByteArray()).joinToString(""){"%02x".format(it)}
  val dao=SpendDb.get(context).dao()
  val pending=goAsync()
  CoroutineScope(Dispatchers.IO).launch{
   try{
    if(dao.fingerprintCount(fingerprint)==0){
     val cardPayment=BankSmsParser.isCreditCardBillPayment(body)
     dao.add(Expense(amount=income?.amount?:debit!!.amount,merchant=income?.merchant?:debit!!.merchant,
      category=if(income!=null)income.merchant else debit!!.category,
      account=if(cardPayment)"Savings Account" else income?.account?:debit!!.account,date=timestamp,source="SMS",fingerprint=fingerprint,
      kind=when{income?.isSalary==true->"SALARY";income!=null->"INCOME";cardPayment->"CARD_PAYMENT";else->"EXPENSE"},
      cycleMonth=if(income?.isSalary==true)SalaryCycle.salaryCycleFor(timestamp) else SalaryCycle.expenseCycleFor(timestamp)))
    }
   }finally{pending.finish()}
  }
 }
}
