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
 * Detects incoming bank debit alerts and stores them once per unique message
 * body, guarded by a database-unique fingerprint.
 */
class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent).filterNotNull()
        if (messages.isEmpty()) return

        val body = messages.joinToString(" ") { it.messageBody.orEmpty() }
        val parsed = BankSmsParser.parse(body) ?: return

        val timestamp = messages.minOfOrNull { it.timestampMillis } ?: System.currentTimeMillis()
        val fingerprint = MessageDigest.getInstance("SHA-256")
            .digest(body.trim().lowercase(Locale.ROOT).toByteArray())
            .joinToString("") { "%02x".format(it) }

        val dao = SpendDb.get(context).dao()
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (dao.fingerprintCount(fingerprint) == 0) {
                    dao.add(
                        Expense(
                            amount = parsed.amount,
                            merchant = parsed.merchant,
                            category = parsed.category,
                            account = parsed.account,
                            date = timestamp,
                            source = SOURCE_SMS,
                            fingerprint = fingerprint
                        )
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
