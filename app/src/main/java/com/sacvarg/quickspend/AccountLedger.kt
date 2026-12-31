package com.sacvarg.quickspend

import java.util.Locale
import kotlin.math.abs

object AccountLabels {

    fun isCreditCard(account: String, accountType: String? = null): Boolean =
        accountType == ACCOUNT_CREDIT_CARD ||
            account.contains("credit card", ignoreCase = true) ||
            account.contains("creditcard", ignoreCase = true)

    fun isCreditCard(expense: Expense): Boolean =
        isCreditCard(expense.account, expense.accountType)

    /** "HDFC Credit Card" + 1234 -> "HDFC Credit Card ****1234". */
    fun display(account: String, cardLast4: String?): String {
        val base = account.ifBlank { "Unknown Account" }
        if (isCreditCard(base, null) && !base.contains("****") && !base.contains("*", true)) {
            val last4 = cardLast4?.takeIf { it.length == 4 }
            return if (last4 != null) "$base ****$last4" else base
        }
        return base
    }

    fun display(expense: Expense): String = display(expense.account, expense.cardLast4)

    fun key(account: String, cardLast4: String?): String =
        account.trim().lowercase(Locale.ROOT) + "|" + (cardLast4 ?: "")
}

data class CardIdentity(
    val account: String,
    val cardLast4: String?
) {
    val display: String get() = AccountLabels.display(account, cardLast4)
    val key: String get() = AccountLabels.key(account, cardLast4)
}

data class RepaymentEvent(
    val representative: Expense,
    val card: CardIdentity?,
    val amount: Double
)

data class CategorySpending(
    val category: String,
    val total: Double,
    val count: Int,
    val share: Double
)

data class CardLedger(
    val card: CardIdentity,
    val purchases: Double,
    val refunds: Double,
    val repayments: Double,
    val outstanding: Double,
    val reportedDue: Double?,
    val fullyPaid: Boolean
)

data class AccountSummary(
    val filter: String?,
    val label: String,
    val spending: Double,
    val refunds: Double,
    val netSpending: Double,
    val transactionCount: Int,
    val repaymentTotal: Double,
    val unmatchedRepayments: Double,
    val categories: List<CategorySpending>,
    val card: CardLedger?,
    val isCardView: Boolean
)

object AccountLedger {

    fun isSpendingKind(kind: String): Boolean = normalizeKind(kind) == KIND_EXPENSE
    fun isRefundKind(kind: String): Boolean {
        val k = normalizeKind(kind)
        return k == KIND_REFUND || k == KIND_REVERSAL
    }

    fun cardIdentities(rows: List<Expense>, accounts: List<Account> = emptyList()): List<CardIdentity> {
        val result = linkedMapOf<String, CardIdentity>()
        fun add(account: String, last4: String?) {
            if (!AccountLabels.isCreditCard(account, null) && last4 == null) return
            val cleanLast4 = last4?.takeIf { it.length == 4 }
            val key = AccountLabels.key(account, cleanLast4)
            result.putIfAbsent(key, CardIdentity(account, cleanLast4))
        }
        rows.forEach { row ->
            if (row.duplicateOfId != null) return@forEach
            if (AccountLabels.isCreditCard(row.account, row.accountType) || row.cardLast4 != null) {
                add(row.account, row.cardLast4)
            }
            row.targetAccount?.let { target ->
                if (AccountLabels.isCreditCard(target, null) || row.targetCardLast4 != null) {
                    add(target, row.targetCardLast4)
                }
            }
        }
        accounts.filter { it.type.contains("credit", ignoreCase = true) }.forEach { add(it.name, null) }
        return result.values.sortedBy { it.display.lowercase(Locale.ROOT) }
    }

    fun resolveRepaymentCard(row: Expense, cards: List<CardIdentity>): CardIdentity? {
        if (normalizeKind(row.kind) != KIND_CARD_REPAYMENT) return null
        var targetName = row.targetAccount
        var last4 = row.targetCardLast4
        if (targetName == null && AccountLabels.isCreditCard(row.account, row.accountType)) {
            targetName = row.account
            last4 = row.cardLast4
        }
        if (targetName == null && last4 == null) return null
        if (last4 != null) {
            val byLast4 = cards.filter { it.cardLast4 == last4 }
            if (byLast4.size == 1) return byLast4.first()
            if (byLast4.isNotEmpty() && targetName != null &&
                !targetName.equals("Credit Card", ignoreCase = true)
            ) {
                byLast4.firstOrNull { sameBase(it.account, targetName!!) }?.let { return it }
            }
            return byLast4.firstOrNull()
        }
        val name = targetName ?: return null
        if (name.equals("Credit Card", ignoreCase = true)) return null
        val sameName = cards.filter { sameBase(it.account, name) }
        return if (sameName.size == 1) sameName.first() else null
    }

    private fun sameBase(a: String, b: String): Boolean =
        a.trim().equals(b.trim(), ignoreCase = true) ||
            a.contains(b.trim(), ignoreCase = true) ||
            b.contains(a.trim(), ignoreCase = true)

    /**
     * Deduplicated repayment events. A bank-side "bill payment" alert and a
     * card-side "payment received" alert describing the same payment within the
     * time window are collapsed into one event so repayments are not counted twice.
     */
    fun repaymentEvents(
        rows: List<Expense>,
        cards: List<CardIdentity>,
        timeWindowMillis: Long = DuplicateConfig.Default.timeWindowMillis
    ): List<RepaymentEvent> {
        val repayments = rows
            .filter { normalizeKind(it.kind) == KIND_CARD_REPAYMENT && it.duplicateOfId == null }
            .sortedWith(compareBy<Expense> { it.date }.thenBy { it.id })
        val paired = mutableSetOf<Long>()
        val events = mutableListOf<RepaymentEvent>()

        // Prefer bank-side alerts as the representative record for paired events.
        val ordered = repayments.sortedWith(
            compareBy<Expense> { if (AccountLabels.isCreditCard(it)) 1 else 0 }
                .thenBy { it.date }
                .thenBy { it.id }
        )
        for (row in ordered) {
            if (row.id in paired) continue
            val card = resolveRepaymentCard(row, cards)
            var partner: Expense? = null
            if (card != null) {
                partner = repayments.firstOrNull { other ->
                    other.id != row.id &&
                        other.id !in paired &&
                        abs(other.amount - row.amount) <= 0.01 &&
                        abs(other.date - row.date) <= timeWindowMillis &&
                        AccountLabels.isCreditCard(other) != AccountLabels.isCreditCard(row) &&
                        resolveRepaymentCard(other, cards)?.key == card.key &&
                        referencesCompatible(row, other)
                }
            }
            if (partner != null) {
                paired += partner.id
                events += RepaymentEvent(row, card, row.amount)
            } else {
                events += RepaymentEvent(row, card, row.amount)
            }
        }
        return events
    }

    private fun referencesCompatible(a: Expense, b: Expense): Boolean {
        val ra = a.reference?.takeIf { it.isNotBlank() }
        val rb = b.reference?.takeIf { it.isNotBlank() }
        if (ra != null && rb != null) {
            return DuplicateDetector.normalizeReference(ra) == DuplicateDetector.normalizeReference(rb) ||
                abs(a.date - b.date) <= 2 * 60 * 1000L
        }
        return true
    }

    fun cardLedgers(
        rows: List<Expense>,
        cards: List<CardIdentity>,
        events: List<RepaymentEvent> = repaymentEvents(rows, cards)
    ): List<CardLedger> = cards.map { card ->
        val cardRows = rows.filter {
            val sameSource = AccountLabels.key(it.account, it.cardLast4) == card.key && AccountLabels.isCreditCard(it)
            val repaymentTarget = normalizeKind(it.kind) == KIND_CARD_REPAYMENT &&
                resolveRepaymentCard(it, cards)?.key == card.key
            sameSource || repaymentTarget
        }
        val purchases = cardRows
            .filter { normalizeKind(it.kind) == KIND_EXPENSE && AccountLabels.key(it.account, it.cardLast4) == card.key }
            .sumOf { it.amount }
        val refunds = cardRows
            .filter {
                isRefundKind(it.kind) &&
                    AccountLabels.key(it.account, it.cardLast4) == card.key
            }
            .sumOf { it.amount }
        val repayments = events.filter { it.card?.key == card.key }.sumOf { it.amount }
        val outstanding = (purchases - refunds - repayments).coerceAtLeast(0.0)
        val reportedDue = cardRows
            .filter { it.outstandingDue != null }
            .maxByOrNull { it.date }
            ?.outstandingDue
        val fullyPaid = purchases > 0.0 && repayments > 0.0 && outstanding <= 0.005
        CardLedger(
            card = card,
            purchases = purchases,
            refunds = refunds,
            repayments = repayments,
            outstanding = outstanding,
            reportedDue = reportedDue,
            fullyPaid = fullyPaid
        )
    }

    fun matchesFilter(
        row: Expense,
        filter: String?,
        cards: List<CardIdentity>
    ): Boolean {
        if (filter == null) return true
        if (AccountLabels.display(row) == filter) return true
        if (normalizeKind(row.kind) == KIND_CARD_REPAYMENT) {
            return resolveRepaymentCard(row, cards)?.display == filter
        }
        return false
    }

    fun filtersFor(rows: List<Expense>, cards: List<CardIdentity>): List<String> {
        val labels = linkedSetOf<String>()
        rows.forEach { row ->
            labels += AccountLabels.display(row)
            if (normalizeKind(row.kind) == KIND_CARD_REPAYMENT) {
                resolveRepaymentCard(row, cards)?.let { labels += it.display }
            }
        }
        cards.forEach { labels += it.display }
        return labels.sortedWith(
            compareBy<String> { label ->
                when {
                    label.equals("Savings Account", true) -> 0
                    label.contains("savings", true) -> 1
                    label.contains("current", true) -> 2
                    AccountLabels.isCreditCard(label, null) -> 3
                    label.equals("Unknown Account", true) -> 5
                    else -> 4
                }
            }.thenBy { it.lowercase(Locale.ROOT) }
        )
    }

    fun summary(
        filter: String?,
        rows: List<Expense>,
        cards: List<CardIdentity> = cardIdentities(rows)
    ): AccountSummary {
        val events = repaymentEvents(rows, cards)
        val ledgers = cardLedgers(rows, cards, events)
        val cardFilter = if (filter == null) null else cards.firstOrNull { it.display == filter }
        val filtered = rows.filter { matchesFilter(it, filter, cards) }

        fun belongsToFilter(expense: Expense): Boolean = when {
            filter == null -> true
            cardFilter != null -> AccountLabels.key(expense.account, expense.cardLast4) == cardFilter.key
            else -> AccountLabels.display(expense) == filter
        }
        val spendingRows = filtered.filter {
            normalizeKind(it.kind) == KIND_EXPENSE && belongsToFilter(it)
        }
        val refundRows = filtered.filter {
            isRefundKind(it.kind) && belongsToFilter(it)
        }
        val spending = spendingRows.sumOf { it.amount }
        val refunds = refundRows.sumOf { it.amount }
        val categories = spendingRows
            .groupBy { it.category }
            .map { (category, list) ->
                val total = list.sumOf { it.amount }
                CategorySpending(
                    category = category,
                    total = total,
                    count = list.size,
                    share = if (spending > 0.0) total / spending else 0.0
                )
            }
            .sortedByDescending { it.total }

        val ledger = if (cardFilter != null) ledgers.firstOrNull { it.card.key == cardFilter.key } else null
        val unmatchedEvents = events.filter {
            it.card == null && (filter == null || AccountLabels.display(it.representative) == filter)
        }
        val unmatchedTotal = unmatchedEvents.sumOf { it.amount }
        val repaymentTotal = when {
            cardFilter != null -> ledger?.repayments ?: 0.0
            filter != null -> filtered
                .filter { normalizeKind(it.kind) == KIND_CARD_REPAYMENT }
                .sumOf { it.amount }
            else -> events.sumOf { it.amount }
        }
        val netSpending = (spending - refunds).coerceAtLeast(0.0)
        return AccountSummary(
            filter = filter,
            label = filter ?: "All Transactions",
            spending = spending,
            refunds = refunds,
            netSpending = netSpending,
            transactionCount = filtered.count { normalizeKind(it.kind) != KIND_FAILED },
            repaymentTotal = repaymentTotal,
            unmatchedRepayments = if (filter == null) unmatchedTotal else unmatchedTotal,
            categories = categories,
            card = ledger,
            isCardView = cardFilter != null
        )
    }
}
