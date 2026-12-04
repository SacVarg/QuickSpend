package com.sacvarg.quickspend

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.security.MessageDigest

object BankSmsParser {
 private val money=Regex("(?i)(?:INR|Rs\\.?|₹)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)|(?:debited|spent|purchase of)\\s*(?:INR|Rs\\.?|₹)?\\s*([0-9,]+(?:\\.[0-9]{1,2})?)")
 fun parse(body:String):Triple<Double,String,String>? {
  if(!Regex("(?i)debited|spent|purchase|txn|transaction|withdrawn|paid").containsMatchIn(body))return null
  val m=money.find(body)?:return null
  val raw=m.groupValues.drop(1).firstOrNull{it.isNotBlank()}?:return null
  val amount=raw.replace(",","").toDoubleOrNull()?:return null
  if(amount<=0)return null
  val merchant=Regex("(?i)(?:at|to|towards|merchant)\\s+([A-Za-z0-9 &._-]{2,35})").find(body)?.groupValues?.get(1)?.trim()?.takeIf{it.isNotBlank()}?:"Bank transaction"
  val category=when{
   Regex("(?i)swiggy|zomato|restaurant|cafe|food").containsMatchIn(body)->"Food"
   Regex("(?i)uber|ola|fuel|petrol|metro").containsMatchIn(body)->"Transport"
   Regex("(?i)amazon|flipkart|myntra|shopping").containsMatchIn(body)->"Shopping"
   Regex("(?i)bill|electricity|recharge|broadband").containsMatchIn(body)->"Bills"
   else->"Other"
  }
  val account=when{
   Regex("(?i)credit.?card|card ending|cc\\s*\\*?\\d").containsMatchIn(body)->"Credit Card"
   Regex("(?i)UPI|a/c|account|savings").containsMatchIn(body)->"Savings Account"
   else->"Bank Account"
  }
  return Triple(amount,merchant,"$category|$account")
 }
}
class SmsReceiver:BroadcastReceiver(){
 override fun onReceive(context:Context,intent:Intent){
  if(intent.action!=Telephony.Sms.Intents.SMS_RECEIVED_ACTION)return
  val messages=Telephony.Sms.Intents.getMessagesFromIntent(intent)
  val body=messages.joinToString(" "){it.messageBody.orEmpty()}
  val parsed=BankSmsParser.parse(body)?:return
  val fingerprint=MessageDigest.getInstance("SHA-256").digest(body.trim().lowercase().toByteArray()).joinToString(""){"%02x".format(it)}
  val parts=parsed.third.split("|")
  val dao=SpendDb.get(context).dao()
  val pending=goAsync()
  CoroutineScope(Dispatchers.IO).launch {
   try {
    if(dao.fingerprintCount(fingerprint)==0)dao.add(Expense(amount=parsed.first,merchant=parsed.second,category=parts[0],account=parts[1],source="SMS",fingerprint=fingerprint))
   } finally {pending.finish()}
  }
 }
}
