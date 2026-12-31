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

/**
 * Detects incoming bank alerts (debits, credits, salary) and stores them once
 * per unique message body + timestamp, guarded by a database-unique fingerprint.
 */
class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent).filterNotNull()
        if (messages.isEmpty()) return

        val body = messages.joinToString(" ") { it.messageBody.orEmpty() }
        val income = BankSmsParser.parseIncome(body)
        val debit = if (income == null) BankSmsParser.parse(body) else null
        if (income == null && debit == null) return

        val timestamp = messages.minOfOrNull { it.timestampMillis } ?: System.currentTimeMillis()
        val fingerprint = MessageDigest.getInstance("SHA-256")
            .digest("$timestamp|${body.trim().lowercase(Locale.ROOT)}".toByteArray())
            .joinToString("") { "%02x".format(it) }

        val dao = SpendDb.get(context).dao()
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (dao.fingerprintCount(fingerprint) == 0) {
                    val cardPayment = BankSmsParser.isCreditCardBillPayment(body)
                    dao.add(
                        Expense(
                            amount = income?.amount ?: debit!!.amount,
                            merchant = income?.merchant ?: debit!!.merchant,
                            category = if (income != null) income.merchant else debit!!.category,
                            account = if (cardPayment) "Savings Account" else income?.account ?: debit!!.account,
                            date = timestamp,
                            source = SOURCE_SMS,
                            fingerprint = fingerprint,
                            kind = when {
                                income?.isSalary == true -> KIND_SALARY
                                income != null -> KIND_INCOME
                                cardPayment -> KIND_CARD_PAYMENT
                                else -> KIND_EXPENSE
                            },
                            cycleMonth = if (income?.isSalary == true) {
                                SalaryCycle.salaryCycleFor(timestamp)
                            } else {
                                SalaryCycle.expenseCycleFor(timestamp)
                            }
                        )
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
