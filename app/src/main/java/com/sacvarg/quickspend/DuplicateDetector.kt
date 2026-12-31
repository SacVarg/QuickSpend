package com.sacvarg.quickspend

import java.security.MessageDigest
import java.util.Locale
import kotlin.math.abs

/**
 * Matching configuration for duplicate detection.
 *
 * Reference numbers are always the strongest identifier. When neither message
 * carries a reference, amount + type + merchant + account must match within the
 * time window AND the normalized message text must still be similar, and
 * conflicting balances are rejected. That extra guard prevents two genuinely
 * separate same-priced purchases from being merged.
 */
data class DuplicateConfig(
    val timeWindowMillis: Long = 10 * 60 * 1000L,
    val textSimilarityThreshold: Double = 0.72,
    val legacyTextlessWindowMillis: Long = 5_000L
) {
    companion object {
        val Default = DuplicateConfig()
    }
}

data class DuplicateMatch(
    val existingId: Long,
    val reason: String,
    val score: Double
)

data class DuplicateCandidate(
    val original: Expense,
    val duplicate: Expense,
    val reason: String
)

object DuplicateDetector {

    private val sha256 = MessageDigest.getInstance("SHA-256")

    private val signaturePatterns = listOf(
        Regex(
            "(?i)\\b(?:avl|avail|available)\\.?\\s*bal(?:ance)?\\s*(?:is|:)?\\s*(?:inr|rs\\.?|₹)?\\s*[0-9][0-9,]*(?:\\.[0-9]{1,2})?"
        ),
        Regex(
            "(?i)\\b(?:updated|closing|current)\\s+balance\\s*(?:is|:)?\\s*(?:inr|rs\\.?|₹)?\\s*[0-9][0-9,]*(?:\\.[0-9]{1,2})?"
        ),
        Regex(
            "(?i)(?:\\.\\s*)?(?:for (?:any )?queries.*|call\\s+[0-9-]+.*|sms\\s+[a-z0-9]+.*|" +
                "to know your balance.*|not for marketing.*|this is an automated.*|do not reply.*|" +
                "thank you for banking.*|warm regards.*)$"
        )
    )

    /**
     * Normalizes an SMS for comparison: case, whitespace, punctuation, bank
     * signatures and available-balance text are removed.
     */
    fun normalizeSms(body: String): String {
        var text = body.lowercase(Locale.ROOT)
        signaturePatterns.forEach { pattern -> text = pattern.replace(text, " ") }
        text = text
            .replace("₹", " ")
            .replace("&", " and ")
            .replace("a/c", " account ")
            .replace("ac/", " account ")
        text = text.replace(Regex("[^a-z0-9]+"), " ").trim()
        val tokens = text.split(Regex("\\s+")).filter { it.isNotEmpty() }.map { token ->
            when (token) {
                "rs", "inr", "rupees", "amt", "amount", "xx", "xxx", "xxxx" -> null
                "debited", "debit", "spent" -> "debit"
                "credited", "credit", "received" -> "credit"
                "on", "from", "at", "for", "to", "the", "of", "via", "through",
                "using", "your", "has", "been", "is", "was", "by", "with", "in" -> null
                else -> token
            }
        }.filterNotNull()
        return tokens.joinToString(" ")
    }

    /** Token Jaccard similarity between two normalized messages. */
    fun textSimilarity(a: String?, b: String?): Double {
        if (a.isNullOrBlank() || b.isNullOrBlank()) return 0.0
        val setA = a.split(' ').filter { it.isNotBlank() }.toSet()
        val setB = b.split(' ').filter { it.isNotBlank() }.toSet()
        if (setA.isEmpty() || setB.isEmpty()) return 0.0
        val intersection = setA.intersect(setB).size.toDouble()
        val union = setA.union(setB).size.toDouble()
        return if (union == 0.0) 0.0 else intersection / union
    }

    /**
     * Canonical transaction fingerprint derived from meaning rather than the
     * exact wording: type, amount, time, reference, merchant and account/card.
     */
    fun canonicalFingerprint(
        kind: String,
        amount: Double,
        date: Long,
        reference: String?,
        merchant: String,
        account: String,
        cardLast4: String? = null,
        accountLast4: String? = null,
        balanceAfter: Double? = null
    ): String {
        val amountKey = String.format(Locale.US, "%.2f", amount)
        val refKey = reference?.let { normalizeReference(it) }.orEmpty()
        val merchantKey = normalizeMerchant(merchant)
        val accountKey = buildString {
            append(account.trim().lowercase(Locale.ROOT))
            cardLast4?.takeIf { it.isNotBlank() }?.let { append("|card:").append(it) }
            accountLast4?.takeIf { it.isNotBlank() }?.let { append("|acct:").append(it) }
        }
        val balanceKey = balanceAfter?.let { String.format(Locale.US, "%.2f", it) }.orEmpty()
        val raw = listOf(
            normalizeKind(kind),
            amountKey,
            (date / 1000L).toString(),
            refKey,
            merchantKey,
            accountKey,
            balanceKey
        ).joinToString("|")
        return sha256Hex(raw)
    }

    /** Fingerprint used by QuickSpend <= 1.2.0; lets upgraded installs catch old duplicates. */
    fun legacyFingerprint(timestamp: Long, body: String): String =
        sha256Hex("$timestamp|${body.trim().lowercase(Locale.ROOT)}")

    fun normalizeReference(raw: String): String =
        raw.filter { it.isLetterOrDigit() }.uppercase(Locale.ROOT)

    private fun normalizeMerchant(merchant: String): String =
        merchant.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), " ").trim()

    private fun sha256Hex(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    /**
     * Finds whether [incoming] duplicates an existing active transaction.
     * [legacyFingerprint] is optional because imports know the raw SMS body.
     */
    fun findDuplicate(
        incoming: Expense,
        existing: List<Expense>,
        config: DuplicateConfig = DuplicateConfig.Default,
        legacyFingerprint: String? = null
    ): DuplicateMatch? {
        for (row in existing) {
            if (row.id != 0L && row.id == incoming.id) continue
            if (row.duplicateOfId != null) continue
            if (sameFingerprint(incoming, row, legacyFingerprint)) {
                return DuplicateMatch(row.id, "same canonical/legacy fingerprint", 1.0)
            }
            matchTransaction(incoming, row, config, checkId = false)?.let { (reason, score) ->
                return DuplicateMatch(row.id, reason, score)
            }
        }
        return null
    }

    /** Detects suspected duplicate groups already stored in the database. */
    fun findExistingDuplicates(
        rows: List<Expense>,
        config: DuplicateConfig = DuplicateConfig.Default
    ): List<DuplicateCandidate> {
        val active = rows
            .filter { it.duplicateOfId == null }
            .sortedWith(compareBy<Expense> { it.date }.thenBy { it.id })
        val kept = mutableListOf<Expense>()
        val result = mutableListOf<DuplicateCandidate>()
        for (candidate in active) {
            var matched: DuplicateMatch? = null
            for (existing in kept) {
                if (sameFingerprint(candidate, existing, null)) {
                    matched = DuplicateMatch(existing.id, "same canonical/legacy fingerprint", 1.0)
                    break
                }
                matchTransaction(candidate, existing, config, checkId = true)?.let { triple ->
                    matched = DuplicateMatch(existing.id, triple.first, triple.second)
                }
                if (matched != null) break
            }
            if (matched != null) {
                val original = kept.first { it.id == matched!!.existingId }
                result += DuplicateCandidate(original, candidate, matched!!.reason)
            } else {
                kept += candidate
            }
        }
        return result
    }

    private fun sameFingerprint(a: Expense, b: Expense, legacy: String?): Boolean {
        val aFp = a.fingerprint ?: return false
        if (b.fingerprint != null && aFp == b.fingerprint) return true
        if (legacy != null && b.fingerprint != null && legacy == b.fingerprint) return true
        return false
    }

    private fun matchTransaction(
        a: Expense,
        b: Expense,
        config: DuplicateConfig,
        checkId: Boolean
    ): Pair<String, Double>? {
        if (checkId && a.id != 0L && a.id == b.id) return null
        if (normalizeKind(a.kind) != normalizeKind(b.kind)) return null
        if (abs(a.amount - b.amount) > 0.01) return null

        val refA = a.reference?.takeIf { it.isNotBlank() }?.let(::normalizeReference)
        val refB = b.reference?.takeIf { it.isNotBlank() }?.let(::normalizeReference)
        if (refA != null && refB != null) {
            if (refA == refB) return "same transaction reference" to 1.0
            // Two different references mean two different transactions even if
            // the amount, merchant and timestamp look alike.
            return null
        }
        if (refA != null || refB != null) {
            // One side lacks a reference: only allow a very tight textual match.
            val similarity = similarityOf(a, b)
            if (similarity < 0.9) return null
        }

        if (abs(a.date - b.date) > config.timeWindowMillis) return null
        if (!sameMerchant(a.merchant, b.merchant)) return null
        if (!sameAccount(a, b)) return null

        // Conflicting post-transaction balances indicate two separate movements.
        if (a.balanceAfter != null && b.balanceAfter != null &&
            abs(a.balanceAfter - b.balanceAfter) > 0.01
        ) {
            return null
        }

        val normA = a.normalizedSms?.takeIf { it.isNotBlank() }
            ?: a.originalSms?.let(::normalizeSms)
        val normB = b.normalizedSms?.takeIf { it.isNotBlank() }
            ?: b.originalSms?.let(::normalizeSms)
        if (normA != null && normB != null) {
            val similarity = textSimilarity(normA, normB)
            if (similarity < config.textSimilarityThreshold) return null
            return "near-duplicate: amount, merchant, account, type and text match within " +
                "${config.timeWindowMillis / 1000}s window" to similarity
        }
        // Legacy/database-only rows without SMS text: require a tight window.
        if (abs(a.date - b.date) > config.legacyTextlessWindowMillis) return null
        return "near-duplicate: amount, merchant, account and type within tight window" to 0.75
    }

    private fun similarityOf(a: Expense, b: Expense): Double {
        val normA = a.normalizedSms?.takeIf { it.isNotBlank() }
            ?: a.originalSms?.let(::normalizeSms)
        val normB = b.normalizedSms?.takeIf { it.isNotBlank() }
            ?: b.originalSms?.let(::normalizeSms)
        return textSimilarity(normA, normB)
    }

    private fun sameMerchant(a: String, b: String): Boolean {
        val ma = normalizeMerchant(a)
        val mb = normalizeMerchant(b)
        return ma == mb || (ma.isNotEmpty() && mb.isNotEmpty() && (ma.contains(mb) || mb.contains(ma)))
    }

    private fun sameAccount(a: Expense, b: Expense): Boolean {
        val cardA = a.cardLast4
        val cardB = b.cardLast4
        if (cardA != null && cardB != null && cardA != cardB) return false
        val acctA = a.accountLast4
        val acctB = b.accountLast4
        if (acctA != null && acctB != null && acctA != acctB) return false
        val nameA = a.account.trim().lowercase(Locale.ROOT)
        val nameB = b.account.trim().lowercase(Locale.ROOT)
        if (nameA == nameB) return true
        // Bank renames/prettifies account labels between app versions occasionally.
        return nameA.isNotEmpty() && nameB.isNotEmpty() &&
            (nameA == "unknown account" || nameB == "unknown account" ||
                nameA.contains(nameB) || nameB.contains(nameA))
    }
}
