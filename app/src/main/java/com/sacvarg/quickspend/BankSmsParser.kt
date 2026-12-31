package com.sacvarg.quickspend

import java.util.Locale

/**
 * Conservative on-device parser for common Indian bank transaction alerts.
 * It intentionally ignores ambiguous messages rather than mis-recording them.
 */
data class ParsedBankDebit(
    val amount: Double,
    val merchant: String,
    val category: String,
    val account: String
)

data class ParsedBankIncome(
    val amount: Double,
    val merchant: String,
    val account: String,
    val isSalary: Boolean
)

object BankSmsParser {

    private val debitSignal = Regex(
        "(?i)\\b(debited|debit|spent|purchase|withdrawn|withdrawal|paid|payment to|sent to|transferred to|txn of|transaction of)\\b"
    )

    private val incomeSignal = Regex(
        "(?i)\\b(credited|credit received|received from|received in your|salary|payroll|deposit received|deposited|neft cr|imps cr|upi received)\\b"
    )

    private val badSignal = Regex(
        "(?i)\\b(refund(ed)?|reversed|reversal|cashback|chargeback|failed|declined|unsuccessful|otp|one.?time password)\\b"
    )

    private val debitAmounts = listOf(
        Regex(
            "(?i)(?:debited|debit|spent|purchase|withdrawn|paid|payment|txn|transaction)" +
                "(?:\\s+(?:by|for|of))?\\s*(?:of\\s*)?(?:INR|Rs\\.?|₹)?\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)"
        ),
        Regex("(?i)(?:INR|Rs\\.?|₹)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)")
    )

    private val creditAmounts = listOf(
        Regex(
            "(?i)(?:credited|credit received|received|salary|payroll|deposit(?:ed)?)" +
                "(?:\\s+(?:with|by|of|for))?\\s*(?:INR|Rs\\.?|₹)?\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)"
        ),
        Regex("(?i)(?:INR|Rs\\.?|₹)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)")
    )

    private val salarySignal = Regex("(?i)\\b(salary|payroll)\\b")
    private val cardBillPattern =
        Regex("(?i)(credit.?card.{0,35}(?:bill|payment)|(?:bill|payment).{0,35}credit.?card)")

    fun parseIncome(body: String): ParsedBankIncome? {
        if (debitSignal.containsMatchIn(body) || badSignal.containsMatchIn(body) || !incomeSignal.containsMatchIn(body)) {
            return null
        }
        val salary = salarySignal.containsMatchIn(body)
        val raw = creditAmounts.firstNotNullOfOrNull { it.find(body)?.groupValues?.get(1) } ?: return null
        val amount = raw.replace(",", "").toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null
        val account = detectAccount(body).takeUnless { it == "Credit Card" } ?: "Savings Account"
        return ParsedBankIncome(amount, if (salary) "Salary" else "Other Income", account, salary)
    }

    fun isCreditCardBillPayment(body: String): Boolean = cardBillPattern.containsMatchIn(body)

    fun parse(body: String): ParsedBankDebit? {
        if (!debitSignal.containsMatchIn(body) || badSignal.containsMatchIn(body)) return null
        val raw = debitAmounts.firstNotNullOfOrNull { it.find(body)?.groupValues?.get(1) } ?: return null
        val amount = raw.replace(",", "").toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null
        val merchant = extractMerchant(body)
        return ParsedBankDebit(amount, merchant, categorize(body, merchant), detectAccount(body))
    }

    private fun extractMerchant(body: String): String {
        val patterns = listOf(
            Regex("(?i)\\bUPI/(?:P2A|P2M)/[^/\\s]+/([^/\\r\\n]+)"),
            Regex("(?i)\\b(?:UPI\\s+)?(?:to|at|towards|merchant|VPA)\\s*[:.-]?\\s*([A-Za-z][A-Za-z0-9 &._-]{1,45})"),
            Regex("(?i)\\b(?:paid|payment|purchase|txn|transaction)\\s+(?:of\\s+.+?\\s+)?(?:to|at)\\s+([A-Za-z][A-Za-z0-9 &._-]{1,45})")
        )
        val stop = Regex("(?i)\\b(?:on|ref|upi|from|avl|available|balance|date|txn|through|using|via|at|for|auth)\\b")
        val excluded = setOf("your", "account", "a/c", "card", "the", "bank", "merchant")
        for (pattern in patterns) {
            val raw = pattern.find(body)?.groupValues?.get(1) ?: continue
            val end = stop.find(raw)?.range?.first
            val candidate = (if (end == null) raw else raw.substring(0, end))
                .trim(' ', '.', ',', '-', ':', '/', ';')
                .replace(Regex("\\s+"), " ")
                .take(40)
            if (candidate.length >= 2 && candidate.lowercase(Locale.ROOT) !in excluded) return candidate
        }
        return "Unknown merchant"
    }

    private fun categorize(body: String, merchant: String): String {
        val text = "$body $merchant".lowercase(Locale.ROOT)
        return when {
            Regex("\\b(swiggy|zomato|dominos|pizza hut|mcdonald|kfc|starbucks|restaurant|cafe|food delivery|eatclub)\\b")
                .containsMatchIn(text) -> "Food"
            Regex("\\b(blinkit|zepto|bigbasket|jiomart|dmart|more supermarket|reliance fresh|grocery|supermarket)\\b")
                .containsMatchIn(text) -> "Groceries"
            Regex("\\b(uber|ola|rapido|metro|irctc|railway|flight|airlines|redbus|bus ticket|taxi)\\b")
                .containsMatchIn(text) -> "Transport"
            Regex("\\b(petrol|diesel|fuel|indian oil|bharat petroleum|hindustan petroleum|hpcl|iocl|bpcl)\\b")
                .containsMatchIn(text) -> "Fuel"
            Regex("\\b(amazon|flipkart|myntra|ajio|meesho|nykaa|shopping|retail)\\b")
                .containsMatchIn(text) -> "Shopping"
            Regex("\\b(electricity|electric bill|water bill|gas bill|broadband|wifi|airtel|jio|vi recharge|recharge|bescom|tneb|kseb|utility bill)\\b")
                .containsMatchIn(text) -> "Bills"
            Regex("\\b(hospital|pharmacy|medical|clinic|apollo|medplus|1mg|doctor|diagnostic|health)\\b")
                .containsMatchIn(text) -> "Health"
            Regex("\\b(netflix|prime video|hotstar|spotify|youtube premium|bookmyshow|pvr|inox|cinema|movie)\\b")
                .containsMatchIn(text) -> "Entertainment"
            Regex("\\b(hotel|oyo|makemytrip|goibibo|airbnb|booking.com|holiday|travel)\\b")
                .containsMatchIn(text) -> "Travel"
            Regex("\\b(school|college|university|tuition|udemy|coursera|education|exam fee)\\b")
                .containsMatchIn(text) -> "Education"
            Regex("\\b(rent|landlord|maintenance|housing society|property)\\b")
                .containsMatchIn(text) -> "Home"
            Regex("\\b(salon|spa|barber|beauty|grooming)\\b")
                .containsMatchIn(text) -> "Personal Care"
            Regex("\\b(annual fee|late fee|processing fee|service charge|bank charge|gst on|interest charged)\\b")
                .containsMatchIn(text) -> "Fees & Charges"
            else -> "Other"
        }
    }

    private fun detectAccount(body: String): String = when {
        Regex("(?i)credit.?card|card ending|card no\\.?|\\bcc\\b|VISA|MASTERCARD|RUPAY")
            .containsMatchIn(body) -> "Credit Card"
        Regex("(?i)UPI|a/c|account|savings|NEFT|IMPS")
            .containsMatchIn(body) -> "Savings Account"
        else -> "Bank Account"
    }
}
