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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
    onSelectMonth: (YearMonth) -> Unit,
    onUpdate: (Expense) -> Unit,
    onDelete: (Expense) -> Unit
) {
    var selectedFilter by remember { mutableStateOf<String?>(null) }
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
                Text(
                    "Transactions",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 16.dp)
                )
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
                        onClick = { selectedFilter = null },
                        label = { Text("All Transactions") }
                    )
                    filters.forEach { filter ->
                        FilterChip(
                            selected = activeFilter == filter,
                            onClick = { selectedFilter = filter },
                            label = { Text(filter) }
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
            Text(
                summary.label,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))

            val card = summary.card
            if (card != null) {
                SummaryLine("Purchases", card.purchases, MaterialTheme.colorScheme.primary)
                SummaryLine("Payments made", card.repayments, MaterialTheme.colorScheme.secondary)
                if (card.refunds > 0.0) SummaryLine("Refunds / reversals", card.refunds)
                SummaryLine(
                    "Outstanding (recorded)",
                    card.outstanding,
                    if (card.outstanding > 0.0) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.secondary
                )
                card.reportedDue?.let { reported ->
                    SummaryLine("Bank-reported due", reported)
                }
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
                    modifier = Modifier.padding(top = 6.dp)
                )
            } else {
                SummaryLine("Total spending", summary.spending, MaterialTheme.colorScheme.primary)
                if (summary.refunds > 0.0) SummaryLine("Refunds / reversals", summary.refunds)
                SummaryLine("Net spending", summary.netSpending, MaterialTheme.colorScheme.primary)
                SummaryLine(
                    "Transactions",
                    summary.transactionCount.toDouble(),
                    MaterialTheme.colorScheme.primary,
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
                summary.categories.forEach { category ->
                    CategorySpendingRow(category)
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
