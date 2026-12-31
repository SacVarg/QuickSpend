package com.sacvarg.quickspend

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

object BankSmsParser {

    private val debitSignal = Regex(
        "(?i)\\b(debited|debit|spent|purchase|withdrawn|withdrawal|paid|payment of|txn of|transaction of)\\b"
    )

    private val nonExpenseSignal = Regex(
        "(?i)\\b(credited|credit received|refund(ed)?|reversed|reversal|cashback|chargeback|failed|declined|unsuccessful|otp|one.?time password)\\b"
    )

    private val amountPatterns = listOf(
        Regex(
            "(?i)(?:debited|spent|purchase|withdrawn|paid|payment)(?:\\s+(?:by|for|of))?\\s*" +
                "(?:INR|Rs\\.?|₹)?\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)"
        ),
        Regex("(?i)(?:INR|Rs\\.?|₹)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)")
    )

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
                ?.let { value ->
                    val stop = Regex("(?i)\\b(?:on|ref|upi|from|avl|available|balance)\\b")
                        .find(value)?.range?.first
                    if (stop == null) value else value.substring(0, stop)
                }
                ?.trim(' ', '.', ',', '-', ':')
                ?.take(35)
            val normalized = candidate?.lowercase(Locale.ROOT)
            if (!candidate.isNullOrBlank() && normalized !in excluded && !normalized.startsWith("your account")) {
                return candidate
            }
        }
        return "Unknown merchant"
    }

    private fun categorize(body: String, merchant: String): String {
        val text = "$body $merchant"
        return when {
            Regex("(?i)swiggy|zomato|restaurant|cafe|food|dominos|pizza|blinkit|zepto")
                .containsMatchIn(text) -> "Food"
            Regex("(?i)uber|ola|rapido|fuel|petrol|diesel|metro|irctc|railway|flight|bus")
                .containsMatchIn(text) -> "Transport"
            Regex("(?i)amazon|flipkart|myntra|ajio|meesho|shopping")
                .containsMatchIn(text) -> "Shopping"
            Regex("(?i)bill|electricity|recharge|broadband|airtel|jio|bescom|water bill")
                .containsMatchIn(text) -> "Bills"
            Regex("(?i)hospital|pharmacy|medical|clinic|apollo|medplus")
                .containsMatchIn(text) -> "Health"
            else -> "Other"
        }
    }

    private fun detectAccount(body: String): String {
        return when {
            Regex("(?i)credit.?card|card ending|card no\\.?|\\bcc\\b|VISA|MASTERCARD|RUPAY")
                .containsMatchIn(body) -> "Credit Card"
            Regex("(?i)UPI|a/c|account|savings|NEFT|IMPS")
                .containsMatchIn(body) -> "Savings Account"
            else -> "Bank Account"
        }
    }
}
