package com.sacvarg.quickspend.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sacvarg.quickspend.AccountLabels
import com.sacvarg.quickspend.AccountLedger
import com.sacvarg.quickspend.AccountSummary
import com.sacvarg.quickspend.CardIdentity
import com.sacvarg.quickspend.CategorySpending
import com.sacvarg.quickspend.Expense
import java.time.YearMonth
import kotlin.math.roundToInt

@Composable
fun ActivityScreen(
    rows: List<Expense>,
    filters: List<String>,
    cards: List<CardIdentity>,
    selectedMonth: YearMonth,
    accountOptions: List<String>,
    selectedFilter: String?,
    onSelectFilter: (String?) -> Unit,
    onSelectMonth: (YearMonth) -> Unit,
    onAddExpense: () -> Unit,
    onUpdate: (Expense) -> Unit,
    onDelete: (Expense) -> Unit
) {
    val activeFilter = selectedFilter?.takeIf { it in filters }
    val summary = remember(activeFilter, rows, cards) {
        AccountLedger.summary(activeFilter, rows, cards)
    }
    val filteredRows = remember(rows, activeFilter, cards) {
        rows.filter { AccountLedger.matchesFilter(it, activeFilter, cards) }
    }

    TransactionList(
        expenses = filteredRows,
        accountOptions = accountOptions,
        cardOptions = cards,
        emptyTitle = "No transactions for ${Format.monthLabel(selectedMonth)}",
        emptySubtitle = if (activeFilter == null) {
            "Add one manually or import SMS from Accounts."
        } else {
            "Nothing recorded for $activeFilter in this cycle."
        },
        emptyIcon = Icons.Filled.ReceiptLong,
        emptyActionLabel = "Add expense",
        onEmptyAction = onAddExpense,
        header = {
            Column {
                MonthSelector(selected = selectedMonth, onSelect = onSelectMonth)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(top = SpendSpacing.sm),
                    horizontalArrangement = Arrangement.spacedBy(SpendSpacing.sm)
                ) {
                    FilterChip(
                        selected = activeFilter == null,
                        onClick = { onSelectFilter(null) },
                        label = { Text("All Transactions", style = MaterialTheme.typography.labelMedium) }
                    )
                    filters.forEach { filter ->
                        val isCard = AccountLabels.isCreditCard(filter, null) ||
                            cards.any { it.display == filter }
                        FilterChip(
                            selected = activeFilter == filter,
                            onClick = { onSelectFilter(filter) },
                            label = { Text(filter, style = MaterialTheme.typography.labelMedium) },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (isCard) {
                                        Icons.Filled.CreditCard
                                    } else {
                                        Icons.Filled.AccountBalance
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }
                }
                Spacer(Modifier.height(SpendSpacing.md))
                AccountSummaryCard(summary = summary)
            }
        },
        onUpdate = onUpdate,
        onDelete = onDelete
    )
}

@Composable
private fun AccountSummaryCard(summary: AccountSummary) {
    var showAllCategories by rememberSaveable(
        summary.label,
        summary.spending,
        summary.categories.size
    ) { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = tween(
                    durationMillis = SpendMotion.standard,
                    easing = SpendMotion.easing
                )
            )
            .padding(bottom = SpendSpacing.xs),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(Modifier.padding(SpendSpacing.lg)) {
            val card = summary.card
            if (card != null) {
                Text(
                    "Outstanding (recorded)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    Format.inr(card.outstanding),
                    style = MaterialTheme.typography.headlineSmall.tabular(),
                    color = if (card.fullyPaid) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
                Text(
                    when {
                        card.fullyPaid ->
                            "Paid off based on recorded purchases and repayments."
                        card.purchases > 0.0 && card.repayments > 0.0 ->
                            "Partially paid: ${Format.inr(card.outstanding)} remains (recorded)."
                        card.purchases == 0.0 && card.repayments > 0.0 ->
                            "Payments recorded; no purchases for this period to offset."
                        card.purchases > 0.0 ->
                            "No matched repayment recorded yet."
                        else -> "No card activity in this period."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = SpendSpacing.xs)
                )
                Spacer(Modifier.height(SpendSpacing.md))
                SummaryLine("Purchases", card.purchases, MaterialTheme.colorScheme.onSurface)
                SummaryLine("Payments made", card.repayments)
                if (card.refunds > 0.0) SummaryLine("Refunds / reversals", card.refunds)
                card.reportedDue?.let { reported ->
                    SummaryLine(
                        "Bank-reported due",
                        reported,
                        MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Text(
                    "Net spending",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    Format.inr(summary.netSpending),
                    style = MaterialTheme.typography.headlineSmall.tabular(),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(SpendSpacing.sm))
                SummaryLine("Total spending", summary.spending, MaterialTheme.colorScheme.onSurface)
                if (summary.refunds > 0.0) SummaryLine("Refunds / reversals", summary.refunds)
                SummaryLine(
                    "Transactions",
                    summary.transactionCount.toDouble(),
                    MaterialTheme.colorScheme.onSurface,
                    raw = true
                )
                if (summary.label == "All Transactions") {
                    SummaryLine(
                        "Card repayments (excluded)",
                        summary.repaymentTotal,
                        MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    SummaryLine(
                        "Debited for card repayments",
                        summary.repaymentTotal,
                        MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (summary.unmatchedRepayments > 0.0) {
                Text(
                    "Unmatched card repayments: ${Format.inr(summary.unmatchedRepayments)} — edit the transaction to assign a card.",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = SpendSpacing.sm)
                )
            }

            if (summary.categories.isNotEmpty()) {
                Text(
                    "Spending by category",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(top = SpendSpacing.lg, bottom = SpendSpacing.xxs)
                        .semantics { heading() }
                )
                val visibleCategories = if (showAllCategories) {
                    summary.categories
                } else {
                    summary.categories.take(3)
                }
                visibleCategories.forEach { category ->
                    CategorySpendingRow(category)
                }
                if (summary.categories.size > 3) {
                    TextButton(onClick = { showAllCategories = !showAllCategories }) {
                        Text(
                            if (showAllCategories) {
                                "Show fewer categories"
                            } else {
                                "Show all ${summary.categories.size} categories"
                            }
                        )
                    }
                }
            } else {
                Text(
                    "No spending in this selection.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = SpendSpacing.md)
                )
            }
        }
    }
}

@Composable
private fun SummaryLine(
    label: String,
    value: Double,
    tone: Color = MaterialTheme.colorScheme.onSurface,
    raw: Boolean = false
) {
    val valueText = if (raw) value.toInt().toString() else Format.inr(value)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(SpendSpacing.sm))
        Text(
            valueText,
            style = MaterialTheme.typography.bodyMedium.tabular(),
            fontWeight = FontWeight.SemiBold,
            color = tone
        )
    }
}

@Composable
private fun CategorySpendingRow(category: CategorySpending) {
    val tint = categoryTint(category.category)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = SpendSpacing.md)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = categoryIcon(category.category),
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(SpendSpacing.sm))
                Text(
                    category.category,
                    style = MaterialTheme.typography.titleSmall
                )
            }
            Spacer(Modifier.width(SpendSpacing.sm))
            Text(
                "${Format.inr(category.total)} · ${(category.share * 100).roundToInt()}% · ${category.count} txn" +
                    if (category.count != 1) "s" else "",
                style = MaterialTheme.typography.labelMedium.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        MeterBar(
            fraction = category.share.toFloat(),
            color = tint,
            modifier = Modifier.padding(top = SpendSpacing.sm)
        )
    }
}
