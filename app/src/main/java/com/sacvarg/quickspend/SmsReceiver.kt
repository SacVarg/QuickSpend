package com.sacvarg.quickspend

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Detects incoming bank/card alerts (debits, credits, salary, refunds and card
 * repayments) and passes them through the shared deduplicating ingestion path.
 */
class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent).filterNotNull()
        if (messages.isEmpty()) return

        val body = messages.joinToString(" ") { it.messageBody.orEmpty() }
        val parsed = BankSmsParser.parseTransaction(body) ?: return
        val timestamp = messages.minOfOrNull { it.timestampMillis } ?: System.currentTimeMillis()

        val dao = SpendDb.get(context).dao()
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                SmsIngest.ingest(dao, parsed, timestamp)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
