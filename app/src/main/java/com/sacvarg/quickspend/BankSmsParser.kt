package com.sacvarg.quickspend

import java.util.Locale

/** Kept for backwards compatibility with existing callers/tests. */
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

/** Full classification result for one bank/credit-card SMS. */
data class ParsedTransaction(
    val amount: Double,
    val merchant: String,
    val category: String,
    val type: String,
    val account: String,
    val accountType: String,
    val bankName: String?,
    val cardLast4: String?,
    val accountLast4: String?,
    val upiId: String?,
    val paymentMethod: String?,
    val reference: String?,
    val balanceAfter: Double?,
    val outstandingDue: Double?,
    val targetAccount: String?,
    val targetCardLast4: String?,
    val originalSms: String
)

/**
 * Conservative on-device parser/classifier for common Indian bank and card
 * transaction alerts. Ignores messages without a clear money-movement signal
 * and records uncertain payment sources as "Unknown Account".
 */
object BankSmsParser {

    private val debitSignal = Regex(
        "(?i)\\b(debited|debit|spent|purchase|withdrawn|withdrawal|paid|payment to|sent to|transferred to|txn of|transaction of)\\b"
    )

    private val incomeSignal = Regex(
        "(?i)\\b(credited|credit received|received from|received in your|salary|payroll|deposit received|deposited|neft cr|imps cr|upi received|interest credited|cashback credited)\\b"
    )

    private val failedSignal = Regex(
        "(?i)\\b(failed|declined|unsuccessful|not\\s+processed|could\\s+not\\s+be\\s+processed|transaction\\s+failed|payment\\s+failed)\\b"
    )

    private val refundSignal = Regex("(?i)\\b(refund(?:ed)?|chargeback|money\\s+back)\\b")
    private val reversalSignal = Regex("(?i)\\b(reversed|reversal|reverted|reversing)\\b")

    private val cardRepaymentSignal = Regex(
        "(?i)(" +
            "credit\\s*card(?:\\s+(?:xx+|\\*{2,}|x{2,}|ending\\s+\\d{4}|\\d{4}))?\\s+(?:bill\\s+)?payment|" +
            "credit\\s*card(?:\\s+(?:xx+|\\*{2,}|x{2,}|ending\\s+\\d{4}|\\d{4}))?\\s+bill|" +
            "payment\\s+(?:received\\s+)?towards\\s+(?:your\\s+)?(?:(?:[a-z]+\\s+)?credit\\s*)?card|" +
            "towards\\s+(?:your\\s+)?(?:[a-z]+\\s+)?credit\\s*card|" +
            "credit\\s*card\\s+repayment|card\\s+repayment|" +
            "outstanding\\s+(?:amount|balance|due)\\s+(?:is\\s+)?paid|" +
            "total\\s+amount\\s+due\\s+(?:cleared|paid|settled)|" +
            "minimum\\s+amount\\s+due\\s+(?:cleared|paid|settled)|" +
            "amount\\s+due\\s+(?:cleared|paid|settled)|" +
            "bill\\s+payment\\s+(?:received|successful)|" +
            "payment\\s+(?:of\\s+(?:INR|Rs\\.?|₹)?\\s*[0-9,.]+\\s+)?received\\s+(?:on|for|towards|in)\\s+" +
            "(?:your\\s+)?(?:[a-z]+\\s+)?(?:credit\\s*)?card|" +
            "payment\\s+received\\s+(?:on|for|towards)\\s+(?:your\\s+)?(?:[a-z]+\\s+)?credit\\s*card|" +
            "credit\\s*card\\s+payment\\s+received" +
            ")"
    )

    private val salarySignal = Regex("(?i)\\b(salary|payroll)\\b")
    private val otpSignal = Regex("(?i)\\b(otp|one.?time password|verification code)\\b")

    private val transferSelfSignal = Regex(
        "(?i)(own\\s+account|self\\s+transfer|between\\s+your\\s+accounts|internal\\s+transfer|to\\s+your\\s+(?:own\\s+)?(?:savings|current|bank)?\\s*account|linked\\s+account)"
    )

    private val creditCardMention = Regex(
        "(?i)credit\\s*card|creditcard|card\\s+(?:ending|no\\.?|number|xx+|\\*{2,})"
    )
    private val debitCardMention = Regex("(?i)debit\\s*card")

    private val cardSideRepaymentSignal = Regex(
        "(?i)(payment(?:\\s+of\\s+(?:INR|Rs\\.?|₹)?\\s*[0-9,.]+)?\\s+received|" +
            "received\\s+your\\s+payment|thank\\s+you\\s+for\\s+your\\s+payment|" +
            "credited\\s+to\\s+(?:your\\s+)?(?:credit\\s*)?card|card\\s+(?:is\\s+)?credited|" +
            "cleared|settled|bill\\s+paid|payment\\s+successful)"
    )

    private val bankAccountMention = Regex(
        "(?i)\\b(a/c|account|acct|savings|current)\\b|\\baccount\\s+(?:ending|no\\.?|number|xx+|\\*{2,})"
    )

    private val amountRegexes = listOf(
        Regex(
            "(?i)(?:debited|debit|spent|purchase|withdrawn|withdrawal|paid|payment|refund(?:ed)?|" +
                "reversed|reversal|credited|credit|received|deposited|salary|payroll|transferred|" +
                "txn|transaction|amount)(?:\\s+(?:of|by|for|with|towards))?\\s*" +
                "(?:INR|Rs\\.?|₹)?\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)"
        ),
        Regex("(?i)(?:INR|Rs\\.?|₹)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)")
    )

    private val balanceAfterPattern = Regex(
        "(?i)\\b(?:(?:avl|avail|available)\\.?\\s*bal(?:ance)?|updated\\s+balance|" +
            "closing\\s+balance|balance)\\s*(?:is|:)?\\s*(?:INR|Rs\\.?|₹)?\\s*" +
            "([0-9][0-9,]*(?:\\.[0-9]{1,2})?)"
    )

    private val outstandingDuePattern = Regex(
        "(?i)\\b(?:outstanding\\s+(?:balance|amount|due)|total\\s+amount\\s+due|remaining\\s+due|" +
            "amount\\s+due|balance\\s+due|unbilled\\s+amount|total\\s+due)\\s*" +
            "(?:(?:is|was|of|:)\\s*)?(?:now\\s+)?(?:INR|Rs\\.?|₹)?\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)"
    )

    private val referencePatterns = listOf(
        Regex(
            "(?i)\\b(?:UTR|RRN|Ref\\s*(?:No\\.?|Number)?|Reference\\s*(?:No\\.?|Number)?|" +
                "Txn\\s*(?:Ref|ID|No\\.?)?|Transaction\\s*(?:ID|Ref|No\\.?)?|IMPS\\s*Ref|UPI\\s*Ref)" +
                "\\s*[:#.\\-]?\\s*([A-Z0-9]{6,})"
        ),
        Regex("(?i)\\bUPI/(?:P2A|P2M)/([0-9]{6,})/"),
        Regex("(?i)\\b(?:UPI|IMPS|NEFT)\\s*(?:Ref(?:erence)?\\s*(?:No\\.?)?\\s*[:#-]?)?\\s*([0-9]{6,})"),
        Regex("\\b([0-9]{12})\\b")
    )

    private val upiIdPattern = Regex("\\b([A-Za-z0-9._-]{2,}@[A-Za-z]{2,})\\b")

    private val cardLast4Patterns = listOf(
        Regex(
            "(?i)(?:credit\\s*card|card)(?:\\s+(?:ending(?:\\s+in)?|no\\.?|number))?\\s*[:#\\-]?\\s*" +
                "(?:(?:xx+|\\*{2,}|x{2,})\\s*)?([0-9]{4})\\b"
        ),
        Regex(
            "(?i)(?:ending\\s+in|ending|last\\s*4(?:\\s*digits)?)\\s*(?:is|:)?\\s*" +
                "(?:(?:xx+|\\*{2,}|x{2,})\\s*)?([0-9]{4})\\b"
        )
    )

    private val accountLast4Patterns = listOf(
        Regex(
            "(?i)\\b(?:a/c|account|acct)\\s*(?:no\\.?|number|#)?\\s*[:\\-]?\\s*" +
                "(?:(?:xx+|\\*{2,}|x{2,})\\s*)?([0-9]{4})\\b"
        ),
        Regex(
            "(?i)\\baccount\\s+(?:ending\\s+in|ending|last\\s*4)\\s*(?:is|:)?\\s*" +
                "(?:(?:xx+|\\*{2,}|x{2,})\\s*)?([0-9]{4})\\b"
        )
    )

    private val bankPatterns = listOf(
        Regex("(?i)\\bHDFC\\b") to "HDFC",
        Regex("(?i)\\bICICI\\b") to "ICICI",
        Regex("(?i)\\b(?:SBI|State\\s+Bank\\s+of\\s+India)\\b") to "SBI",
        Regex("(?i)\\bAxis\\b") to "Axis",
        Regex("(?i)\\bKotak\\b") to "Kotak",
        Regex("(?i)\\bYes\\s+Bank\\b") to "Yes Bank",
        Regex("(?i)\\bIDFC(?:\\s+First)?\\b") to "IDFC FIRST",
        Regex("(?i)\\bIndusInd\\b") to "IndusInd",
        Regex("(?i)\\b(?:Punjab\\s+National\\s+Bank|PNB)\\b") to "PNB",
        Regex("(?i)\\bBank\\s+of\\s+Baroda\\b|\\bBOB\\b") to "Bank of Baroda",
        Regex("(?i)\\bCanara(?:\\s+Bank)?\\b") to "Canara",
        Regex("(?i)\\bUnion\\s+Bank\\b") to "Union Bank",
        Regex("(?i)\\bFederal\\s+Bank\\b") to "Federal Bank",
        Regex("(?i)\\bRBL\\b") to "RBL",
        Regex("(?i)\\bAU\\s+Small\\s+Finance\\b") to "AU Small Finance",
        Regex("(?i)\\bStandard\\s+Chartered\\b") to "Standard Chartered",
        Regex("(?i)\\b(?:Citibank|Citi)\\b") to "Citibank",
        Regex("(?i)\\bHSBC\\b") to "HSBC",
        Regex("(?i)\\b(?:American\\s+Express|Amex)\\b") to "American Express"
    )

    /**
     * Parses and classifies one SMS. Returns null when the message does not
     * describe a transaction (OTP/info/balance-only messages, missing amount).
     */
    fun parseTransaction(body: String): ParsedTransaction? {
        val original = body.trim()
        if (original.isEmpty()) return null
        val text = original.replace(Regex("\\s+"), " ")

        val amount = extractAmount(text) ?: return null
        if (amount <= 0.0) return null

        val hasFailed = failedSignal.containsMatchIn(text)
        val hasRefund = refundSignal.containsMatchIn(text)
        val hasReversal = reversalSignal.containsMatchIn(text)
        val isRepayment = cardRepaymentSignal.containsMatchIn(text)
        val hasDebit = debitSignal.containsMatchIn(text)
        val hasIncome = incomeSignal.containsMatchIn(text)
        val hasFinancialVerb = hasDebit || hasIncome || isRepayment || hasFailed || hasRefund || hasReversal
        if (!hasFinancialVerb) return null
        if (otpSignal.containsMatchIn(text) &&
            !Regex("(?i)\\b(?:debited|credited|successful|paid)\\b").containsMatchIn(text)
        ) {
            return null
        }

        val type = when {
            hasFailed && (hasDebit || hasIncome || isRepayment || hasRefund || hasReversal ||
                Regex("(?i)\\btransaction\\b").containsMatchIn(text)) -> KIND_FAILED
            hasReversal -> KIND_REVERSAL
            hasRefund -> KIND_REFUND
            isRepayment -> KIND_CARD_REPAYMENT
            hasDebit -> if (transferSelfSignal.containsMatchIn(text)) KIND_TRANSFER else KIND_EXPENSE
            hasIncome -> if (salarySignal.containsMatchIn(text)) KIND_SALARY else KIND_INCOME
            else -> return null
        }

        val bankName = detectBank(text)
        val cardMention = creditCardMention.containsMatchIn(text) &&
            !(debitCardMention.containsMatchIn(text) && !Regex("(?i)credit\\s*card").containsMatchIn(text))
        val cardLast4 = if (cardMention) extractCardLast4(text) else null
        val accountLast4 = extractAccountLast4(text)
        val upiId = upiIdPattern.find(text)?.groupValues?.get(1)?.takeIf { !it.contains("bank", true) }
        val reference = extractReference(text)
        val balanceAfter = extractBalance(text)
        val outstandingDue = extractOutstandingDue(text)
        val paymentMethod = detectPaymentMethod(text, cardMention, cardLast4, upiId)

        val targetCardLast4: String?
        val targetAccount: String?
        val source: DetectedSource
        if (type == KIND_CARD_REPAYMENT) {
            val cardSide = cardSideRepaymentSignal.containsMatchIn(text) &&
                !Regex("(?i)\\bdebited\\b").containsMatchIn(text) &&
                !Regex("(?i)\\bfrom\\s+(?:your\\s+)?(?:a/c|account|savings|current)\\b").containsMatchIn(text)
            // A generic "credit card bill payment" with no bank/last4 is an
            // unmatched repayment rather than a guess at a specific card.
            val targetBase = if (bankName != null || cardLast4 != null) {
                cardAccountName(bankName, cardLast4, present = cardMention || cardLast4 != null)
            } else {
                null
            }
            targetCardLast4 = cardLast4
            targetAccount = targetBase
            source = if (cardSide && cardMention) {
                DetectedSource(
                    account = targetBase ?: "Credit Card",
                    accountType = ACCOUNT_CREDIT_CARD,
                    bankName = bankName,
                    cardLast4 = cardLast4,
                    accountLast4 = null,
                    upiId = upiId,
                    paymentMethod = paymentMethod ?: "Card"
                )
            } else {
                detectSource(
                    text = text,
                    bankName = bankName,
                    cardMention = false,
                    cardLast4 = null,
                    accountLast4 = accountLast4,
                    upiId = upiId,
                    paymentMethod = paymentMethod
                )
            }
        } else {
            val failedRepayment = type == KIND_FAILED && isRepayment
            targetCardLast4 = if (failedRepayment) cardLast4 else null
            targetAccount = if (failedRepayment && (bankName != null || cardLast4 != null)) {
                cardAccountName(bankName, cardLast4, present = cardMention || cardLast4 != null)
            } else {
                null
            }
            val sourceIsCard = cardMention && (
                type == KIND_EXPENSE ||
                    Regex(
                        "(?i)\\b(?:spent|purchase|debited|paid|used|credited|refund(?:ed)?|reversed)\\b" +
                            "[^.]{0,80}credit\\s*card|credit\\s*card[^.]{0,80}" +
                            "\\b(?:spent|purchase|debited|used|credited|refund(?:ed)?|reversed)\\b"
                    ).containsMatchIn(text)
                ) && !Regex("(?i)\\bfrom\\s+(?:your\\s+)?(?:a/c|account|savings)\\b").containsMatchIn(text)
            source = detectSource(
                text = text,
                bankName = bankName,
                cardMention = sourceIsCard,
                cardLast4 = if (sourceIsCard) cardLast4 else null,
                accountLast4 = if (!sourceIsCard) accountLast4 else null,
                upiId = upiId,
                paymentMethod = paymentMethod
            )
        }

        val merchant = when (type) {
            KIND_INCOME -> "Other Income"
            KIND_SALARY -> "Salary"
            KIND_CARD_REPAYMENT -> targetAccount ?: "Credit Card Repayment"
            KIND_FAILED -> if (isRepayment) targetAccount ?: "Credit Card Repayment" else extractMerchant(text)
            else -> extractMerchant(text)
        }
        val category = when (type) {
            KIND_INCOME, KIND_SALARY -> merchant
            KIND_CARD_REPAYMENT -> "Credit Card Repayment"
            KIND_FAILED -> if (isRepayment) "Credit Card Repayment" else categorize(text, merchant)
            else -> categorize(text, merchant)
        }

        return ParsedTransaction(
            amount = amount,
            merchant = merchant,
            category = category,
            type = type,
            account = source.account,
            accountType = source.accountType,
            bankName = source.bankName,
            cardLast4 = source.cardLast4,
            accountLast4 = source.accountLast4,
            upiId = source.upiId,
            paymentMethod = source.paymentMethod,
            reference = reference,
            balanceAfter = balanceAfter,
            outstandingDue = outstandingDue,
            targetAccount = targetAccount,
            targetCardLast4 = targetCardLast4,
            originalSms = original
        )
    }

    /** Compatibility wrapper: returns only debit/expense-style transactions. */
    fun parse(body: String): ParsedBankDebit? {
        val tx = parseTransaction(body) ?: return null
        if (tx.type != KIND_EXPENSE && tx.type != KIND_TRANSFER) return null
        return ParsedBankDebit(tx.amount, tx.merchant, tx.category, tx.account)
    }

    /** Compatibility wrapper: returns only true income/salary credits. */
    fun parseIncome(body: String): ParsedBankIncome? {
        val tx = parseTransaction(body) ?: return null
        if (tx.type != KIND_INCOME && tx.type != KIND_SALARY) return null
        return ParsedBankIncome(tx.amount, tx.merchant, tx.account, tx.type == KIND_SALARY)
    }

    fun isCreditCardBillPayment(body: String): Boolean {
        val text = body.replace(Regex("\\s+"), " ")
        return cardRepaymentSignal.containsMatchIn(text) &&
            !failedSignal.containsMatchIn(text) &&
            !refundSignal.containsMatchIn(text) &&
            !reversalSignal.containsMatchIn(text)
    }

    private data class DetectedSource(
        val account: String,
        val accountType: String,
        val bankName: String?,
        val cardLast4: String?,
        val accountLast4: String?,
        val upiId: String?,
        val paymentMethod: String?
    )

    private fun detectSource(
        text: String,
        bankName: String?,
        cardMention: Boolean,
        cardLast4: String?,
        accountLast4: String?,
        upiId: String?,
        paymentMethod: String?
    ): DetectedSource {
        if (cardMention) {
            val name = cardAccountName(bankName, cardLast4, present = true) ?: "Credit Card"
            return DetectedSource(
                account = name,
                accountType = ACCOUNT_CREDIT_CARD,
                bankName = bankName,
                cardLast4 = cardLast4,
                accountLast4 = null,
                upiId = upiId,
                paymentMethod = paymentMethod ?: "Card"
            )
        }
        val lower = text.lowercase(Locale.ROOT)
        val hasAccountInfo = bankAccountMention.containsMatchIn(text) || accountLast4 != null ||
            Regex("(?i)\\b(?:savings|current|debit\\s+card)\\b").containsMatchIn(text)
        if (Regex("(?i)\\bcurrent\\s+(?:account|a/c)\\b").containsMatchIn(text)) {
            return accountSource(ACCOUNT_CURRENT, "Current Account", bankName, accountLast4, upiId, paymentMethod)
        }
        if (Regex("(?i)\\bsavings\\s+(?:account|a/c)\\b").containsMatchIn(text)) {
            return accountSource(ACCOUNT_SAVINGS, "Savings Account", bankName, accountLast4, upiId, paymentMethod)
        }
        if (hasAccountInfo && !(lower.contains("upi") && !bankAccountMention.containsMatchIn(text) && accountLast4 == null && bankName == null)) {
            return accountSource(ACCOUNT_SAVINGS, "Savings Account", bankName, accountLast4, upiId, paymentMethod)
        }
        if ((lower.contains("upi") || upiId != null) && bankName != null) {
            return accountSource(ACCOUNT_UPI_LINKED, "$bankName UPI Account", bankName, accountLast4, upiId, paymentMethod ?: "UPI")
        }
        return DetectedSource(
            account = "Unknown Account",
            accountType = ACCOUNT_UNKNOWN,
            bankName = bankName,
            cardLast4 = null,
            accountLast4 = accountLast4,
            upiId = upiId,
            paymentMethod = paymentMethod
        )
    }

    private fun accountSource(
        type: String,
        baseName: String,
        bankName: String?,
        accountLast4: String?,
        upiId: String?,
        paymentMethod: String?
    ): DetectedSource {
        val name = if (bankName != null) "$bankName $baseName" else baseName
        return DetectedSource(
            account = name,
            accountType = type,
            bankName = bankName,
            cardLast4 = null,
            accountLast4 = accountLast4,
            upiId = upiId,
            paymentMethod = paymentMethod
        )
    }

    private fun cardAccountName(bankName: String?, cardLast4: String?, present: Boolean): String? {
        if (!present && cardLast4 == null) return null
        return if (bankName != null) "$bankName Credit Card" else "Credit Card"
    }

    private fun extractAmount(text: String): Double? {
        for (pattern in amountRegexes) {
            val match = pattern.find(text) ?: continue
            val amount = parseAmount(match.groupValues[1]) ?: continue
            if (amount > 0.0) return amount
        }
        return null
    }

    private fun extractBalance(text: String): Double? {
        val match = balanceAfterPattern.find(text) ?: return null
        return parseAmount(match.groupValues[1])
    }

    private fun extractOutstandingDue(text: String): Double? {
        val match = outstandingDuePattern.find(text) ?: return null
        val tail = text.substring(match.range.last + 1).trimStart()
        if (Regex("(?i)^(?:has\\s+been\\s+|is\\s+|was\\s+)?(?:paid|cleared|settled|received)").containsMatchIn(tail)) {
            return null
        }
        return parseAmount(match.groupValues[1])
    }

    private fun parseAmount(raw: String): Double? =
        raw.replace(",", "").toDoubleOrNull()?.takeIf { it > 0.0 }

    private fun extractReference(text: String): String? {
        for (pattern in referencePatterns) {
            val raw = pattern.find(text)?.groupValues?.get(1) ?: continue
            val normalized = DuplicateDetector.normalizeReference(raw)
            if (normalized.length >= 6) return normalized
        }
        return null
    }

    private fun extractCardLast4(text: String): String? {
        for (pattern in cardLast4Patterns) {
            val value = pattern.find(text)?.groupValues?.get(1)
            if (value != null && value.length == 4) return value
        }
        return null
    }

    private fun extractAccountLast4(text: String): String? {
        for (pattern in accountLast4Patterns) {
            val value = pattern.find(text)?.groupValues?.get(1)
            if (value != null && value.length == 4) return value
        }
        return null
    }

    private fun detectBank(text: String): String? =
        bankPatterns.firstOrNull { (pattern, _) -> pattern.containsMatchIn(text) }?.second

    private fun detectPaymentMethod(
        text: String,
        cardMention: Boolean,
        cardLast4: String?,
        upiId: String?
    ): String? = when {
        Regex("(?i)\\bupi\\b").containsMatchIn(text) || upiId != null -> "UPI"
        cardMention || cardLast4 != null -> "Card"
        Regex("(?i)debit\\s+card").containsMatchIn(text) -> "Debit card"
        Regex("(?i)net\\s*banking|internet\\s+banking").containsMatchIn(text) -> "NetBanking"
        Regex("(?i)\\bIMPS\\b").containsMatchIn(text) -> "IMPS"
        Regex("(?i)\\bNEFT\\b").containsMatchIn(text) -> "NEFT"
        Regex("(?i)\\bRTGS\\b").containsMatchIn(text) -> "RTGS"
        Regex("(?i)\\b(?:atm|cash\\s+withdrawal)\\b").containsMatchIn(text) -> "ATM"
        Regex("(?i)auto.?debit|standing\\s+instruction|\\bECS\\b|\\bmandate\\b").containsMatchIn(text) -> "Auto-debit"
        Regex("(?i)\\bcheque\\b").containsMatchIn(text) -> "Cheque"
        else -> null
    }

    private fun extractMerchant(body: String): String {
        val patterns = listOf(
            Regex("(?i)\\bUPI/(?:P2A|P2M)/[^/\\s]+/([^/\\r\\n]+)"),
            Regex("(?i)\\b(?:UPI\\s+)?(?:to|at|towards|merchant|VPA)\\s*[:.-]?\\s*([A-Za-z][A-Za-z0-9 &._-]{1,45})"),
            Regex("(?i)\\b(?:paid|payment|purchase|txn|transaction)\\s+(?:of\\s+.+?\\s+)?(?:to|at)\\s+([A-Za-z][A-Za-z0-9 &._-]{1,45})"),
            Regex("(?i)\\b(?:refund(?:ed)?|reversal)\\s+(?:of\\s+.+?\\s+)?(?:for|from)\\s+([A-Za-z][A-Za-z0-9 &._-]{1,45})")
        )
        val stop = Regex(
            "(?i)\\b(?:on|ref|upi|from|avl|available|balance|date|txn|through|using|via|at|for|auth|" +
                "has|have|been|is|was|credited|debited|paid|sent)\\b"
        )
        val excluded = setOf("your", "account", "a/c", "card", "the", "bank", "merchant", "credit")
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
}
