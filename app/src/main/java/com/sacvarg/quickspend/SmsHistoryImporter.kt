package com.sacvarg.quickspend

import android.content.Context
import android.provider.Telephony
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar

object SmsHistoryImporter {

    /**
     * Imports bank/card alerts from the SMS inbox that fall inside the selected
     * salary cycle. Uses the same classifier and deduplication path as live SMS
     * reception, so messages already captured live are skipped.
     */
    suspend fun importCycle(
        context: Context,
        dao: SpendDao,
        selectedMonth: Calendar
    ): Int = withContext(Dispatchers.IO) {
        val year = selectedMonth.get(Calendar.YEAR)
        val month = selectedMonth.get(Calendar.MONTH)
        val start = SalaryCycle.cycleStart(year, month)
        val end = SalaryCycle.cycleEnd(year, month)
        val cursor = context.contentResolver.query(
            Telephony.Sms.Inbox.CONTENT_URI,
            arrayOf(Telephony.Sms.DATE, Telephony.Sms.BODY),
            "${Telephony.Sms.DATE} >= ? AND ${Telephony.Sms.DATE} <= ?",
            arrayOf(start.toString(), end.toString()),
            "${Telephony.Sms.DATE} ASC"
        ) ?: return@withContext 0
        var imported = 0
        cursor.use {
            val dateIndex = it.getColumnIndexOrThrow(Telephony.Sms.DATE)
            val bodyIndex = it.getColumnIndexOrThrow(Telephony.Sms.BODY)
            while (it.moveToNext()) {
                val timestamp = it.getLong(dateIndex)
                val body = it.getString(bodyIndex).orEmpty()
                val parsed = BankSmsParser.parseTransaction(body) ?: continue
                if (SmsIngest.ingest(dao, parsed, timestamp)) {
                    imported++
                }
            }
        }
        imported
    }
}
