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
 * Conservative on-device parser for common Indian bank debit alerts.
 * It intentionally ignores ambiguous messages rather than recording credits as expenses.
 */
data class ParsedBankDebit(
    val amount: Double,
    val merchant: String,
    val category: String,
    val account: String
)
data class ParsedBankIncome(val amount: Double, val merchant: String, val account: String, val isSalary: Boolean)

object BankSmsParser {
    private val debitSignal = Regex(
        "(?i)\\b(debited|debit|spent|purchase|withdrawn|withdrawal|paid|payment of|txn of|transaction of)\\b"
    )
    private val nonExpenseSignal = Regex(
        "(?i)\\b(credited|credit received|refund(ed)?|reversed|reversal|cashback|chargeback|failed|declined|unsuccessful|otp|one.?time password)\\b"
    )
    private val amountPatterns = listOf(
        Regex("(?i)(?:debited|spent|purchase|withdrawn|paid|payment)(?:\\s+(?:by|for|of))?\\s*(?:INR|Rs\\.?|₹)?\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)"),
        Regex("(?i)(?:INR|Rs\\.?|₹)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)")
    )

    fun parseIncome(body: String): ParsedBankIncome? {
        if (Regex("(?i)credit.?card").containsMatchIn(body) && Regex("(?i)payment received|card payment|bill payment").containsMatchIn(body)) return null
        val salary = Regex("(?i)salary|payroll|sal(?:ary)?\\s+cr").containsMatchIn(body)
        val creditSignal = Regex("(?i)\\b(credited|credit received|salary|payroll|deposit received)\\b")
        if (!creditSignal.containsMatchIn(body) || Regex("(?i)refund|reversal|cashback|chargeback|failed|declined|otp").containsMatchIn(body)) return null
        val patterns = listOf(
            Regex("(?i)(?:credited|salary|payroll|deposit received)(?:\\s+(?:with|by|of))?\\s*(?:INR|Rs\\.?|₹)?\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)"),
            Regex("(?i)(?:INR|Rs\\.?|₹)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)")
        )
        val raw = patterns.firstNotNullOfOrNull { it.find(body)?.groupValues?.get(1) } ?: return null
        val amount = raw.replace(",", "").toDoubleOrNull()?.takeIf { it > 0 } ?: return null
        val account = detectAccount(body).takeUnless { it == "Credit Card" } ?: "Savings Account"
        return ParsedBankIncome(amount, if (salary) "Salary" else "Other Income", account, salary)
    }

    fun isCreditCardBillPayment(body: String): Boolean =
        Regex("(?i)(credit.?card.{0,25}(?:bill|payment)|(?:bill|payment).{0,25}credit.?card)").containsMatchIn(body)

    fun parse(body: String): ParsedBankDebit? {
        if (!debitSignal.containsMatchIn(body) || nonExpenseSignal.containsMatchIn(body)) return null
        val rawAmount = amountPatterns.firstNotNullOfOrNull { it.find(body)?.groupValues?.get(1) } ?: return null
        val amount = rawAmount.replace(",", "").toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null

        val merchant = extractMerchant(body)
        val category = categorize(body, merchant)
        val account = detectAccount(body)
        return ParsedBankDebit(amount, merchant, category, account)
    }

    private fun extractMerchant(body: String): String {
        val patterns = listOf(
            Regex("(?i)\\b(?:at|to|towards|merchant)\\s*[:.-]?\\s*([A-Za-z0-9][A-Za-z0-9 &._-]{1,34})"),
            Regex("(?i)\\bUPI(?:\\s+transaction)?\\s+(?:to|at)\\s+([A-Za-z0-9][A-Za-z0-9 &._-]{1,34})")
        )
        val excluded = setOf("your", "account", "a/c", "card", "the", "bank")
        for (pattern in patterns) {
            val candidate = pattern.find(body)?.groupValues?.get(1)
                ?.let { value -> val stop = Regex("(?i)\\b(?:on|ref|upi|from|avl|available|balance)\\b").find(value)?.range?.first; if (stop == null) value else value.substring(0, stop) }
                ?.trim(' ', '.', ',', '-', ':')
                ?.take(35)
            if (!candidate.isNullOrBlank() && candidate.lowercase(Locale.ROOT) !in excluded && !candidate.lowercase(Locale.ROOT).startsWith("your account")) return candidate
        }
        return "Unknown merchant"
    }

    private fun categorize(body: String, merchant: String): String {
        val text = "$body $merchant"
        return when {
            Regex("(?i)swiggy|zomato|restaurant|cafe|food|dominos|pizza|blinkit|zepto").containsMatchIn(text) -> "Food"
            Regex("(?i)uber|ola|rapido|fuel|petrol|diesel|metro|irctc|railway|flight|bus").containsMatchIn(text) -> "Transport"
            Regex("(?i)amazon|flipkart|myntra|ajio|meesho|shopping").containsMatchIn(text) -> "Shopping"
            Regex("(?i)bill|electricity|recharge|broadband|airtel|jio|bescom|water bill").containsMatchIn(text) -> "Bills"
            Regex("(?i)hospital|pharmacy|medical|clinic|apollo|medplus").containsMatchIn(text) -> "Health"
            else -> "Other"
        }
    }

    private fun detectAccount(body: String): String {
        return when {
            Regex("(?i)credit.?card|card ending|card no\\.?|\\bcc\\b|VISA|MASTERCARD|RUPAY").containsMatchIn(body) -> "Credit Card"
            Regex("(?i)UPI|a/c|account|savings|NEFT|IMPS").containsMatchIn(body) -> "Savings Account"
            else -> "Bank Account"
        }
    }
}

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isEmpty()) return
        val body = messages.joinToString(" ") { it.messageBody.orEmpty() }
        val income = BankSmsParser.parseIncome(body)
        val parsed = if (income == null) BankSmsParser.parse(body) else null
        if (income == null && parsed == null) return
        val timestamp = messages.minOfOrNull { it.timestampMillis } ?: System.currentTimeMillis()
        val fingerprint = MessageDigest.getInstance("SHA-256")
            .digest("$timestamp|${body.trim().lowercase(Locale.ROOT)}".toByteArray())
            .joinToString("") { "%02x".format(it) }
        val dao = SpendDb.get(context).dao()
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (dao.fingerprintCount(fingerprint) == 0) {
                    dao.add(
                        Expense(
                            amount = income?.amount ?: parsed!!.amount,
                            merchant = income?.merchant ?: parsed!!.merchant,
                            category = if (income != null) income.merchant else parsed!!.category,
                            account = if (BankSmsParser.isCreditCardBillPayment(body)) "Savings Account" else income?.account ?: parsed!!.account,
                            date = timestamp,
                            source = "SMS",
                            fingerprint = fingerprint,
                            kind = when { income?.isSalary == true -> "SALARY"; income != null -> "INCOME"; BankSmsParser.isCreditCardBillPayment(body) -> "CARD_PAYMENT"; else -> "EXPENSE" },
                            cycleMonth = if (income?.isSalary == true) SalaryCycle.salaryCycleFor(timestamp) else SalaryCycle.expenseCycleFor(timestamp)
                        )
                    )
                }
            } finally {
                pending.finish()
            }
        }
    }
}
