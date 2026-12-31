package com.sacvarg.quickspend

import android.content.Context
import android.provider.Telephony
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.util.Calendar
import java.util.Locale

/** Imports existing SMS inbox messages that fall inside a selected salary cycle. */
object SmsHistoryImporter {

    suspend fun importCycle(context: Context, dao: SpendDao, selectedMonth: Calendar): Int =
        withContext(Dispatchers.IO) {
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
                    val income = BankSmsParser.parseIncome(body)
                    val debit = if (income == null) BankSmsParser.parse(body) else null
                    if (income == null && debit == null) continue

                    val fingerprint = MessageDigest.getInstance("SHA-256")
                        .digest("$timestamp|${body.trim().lowercase(Locale.ROOT)}".toByteArray())
                        .joinToString("") { byte -> "%02x".format(byte) }
                    if (dao.fingerprintCount(fingerprint) > 0) continue

                    val cardPayment = BankSmsParser.isCreditCardBillPayment(body)
                    val id = dao.add(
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
                    if (id > 0) imported++
                }
            }
            imported
        }
}
