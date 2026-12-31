package com.sacvarg.quickspend.ui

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CreditCard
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
        emptySubtitle = "Add one or import SMS from Accounts",
        header = {
            Column {
                MonthSelector(selected = selectedMonth, onSelect = onSelectMonth)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = activeFilter == null,
                        onClick = { onSelectFilter(null) },
                        label = { Text("All Transactions") }
                    )
                    filters.forEach { filter ->
                        val isCard = AccountLabels.isCreditCard(filter, null) ||
                            cards.any { it.display == filter }
                        FilterChip(
                            selected = activeFilter == filter,
                            onClick = { onSelectFilter(filter) },
                            label = { Text(filter) },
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
                Spacer(Modifier.height(10.dp))
                AccountSummaryCard(summary = summary)
            }
        },
        onUpdate = onUpdate,
        onDelete = onDelete
    )
}

@Composable
private fun AccountSummaryCard(summary: AccountSummary) {
    var showAllCategories by remember(
        summary.label,
        summary.spending,
        summary.categories.size
    ) { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            val card = summary.card
            if (card != null) {
                Text(
                    "Outstanding (recorded)",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    Format.inr(card.outstanding),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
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
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Spacer(Modifier.height(10.dp))
                SummaryLine("Purchases", card.purchases, MaterialTheme.colorScheme.primary)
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
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    Format.inr(summary.netSpending),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(8.dp))
                SummaryLine("Total spending", summary.spending, MaterialTheme.colorScheme.primary)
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
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            if (summary.categories.isNotEmpty()) {
                Text(
                    "Spending by category",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 14.dp, bottom = 2.dp)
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
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 10.dp)
                )
            }
        }
    }
}

@Composable
private fun SummaryLine(
    label: String,
    value: Double,
    tone: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
    raw: Boolean = false
) {
    val valueText = if (raw) value.toInt().toString() else Format.inr(value)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(valueText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = tone)
    }
}

@Composable
private fun CategorySpendingRow(category: CategorySpending) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(category.category, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Text(
                "${Format.inr(category.total)} · ${(category.share * 100).roundToInt()}% · ${category.count} txn" +
                    if (category.count != 1) "s" else "",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        MeterBar(
            fraction = category.share.toFloat(),
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}
