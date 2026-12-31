package com.sacvarg.quickspend.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sacvarg.quickspend.CardIdentity
import com.sacvarg.quickspend.Expense
import java.time.YearMonth
import java.util.Locale

@Composable
fun HomeScreen(
    expenses: List<Expense>,
    summary: CycleSummary,
    budget: Double,
    accountOptions: List<String>,
    cardOptions: List<CardIdentity>,
    onSelectMonth: (YearMonth) -> Unit,
    onEditBudget: () -> Unit,
    onViewAll: () -> Unit,
    onAddExpense: () -> Unit,
    onUpdate: (Expense) -> Unit,
    onDelete: (Expense) -> Unit
) {
    TransactionList(
        expenses = expenses.take(6),
        accountOptions = accountOptions,
        cardOptions = cardOptions,
        modifier = Modifier.fillMaxSize(),
        emptyTitle = "No transactions in ${Format.monthLabel(summary.month)}",
        emptySubtitle = "Add one manually or import SMS from Accounts.",
        emptyIcon = Icons.Filled.ReceiptLong,
        emptyActionLabel = "Add expense",
        onEmptyAction = onAddExpense,
        header = {
            Column {
                MonthSelector(selected = summary.month, onSelect = onSelectMonth)
                Spacer(Modifier.height(SpendSpacing.sm))
                BudgetHeroCard(
                    summary = summary,
                    budget = budget,
                    onEditBudget = onEditBudget
                )
                Spacer(Modifier.height(SpendSpacing.md))
                CycleSnapshot(summary = summary)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = SpendSpacing.xl, bottom = SpendSpacing.xs),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Recent transactions",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.semantics { heading() }
                    )
                    TextButton(onClick = onViewAll) {
                        Text("See all", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        },
        onUpdate = onUpdate,
        onDelete = onDelete
    )
}

@Composable
private fun BudgetHeroCard(
    summary: CycleSummary,
    budget: Double,
    onEditBudget: () -> Unit
) {
    val netSpent = summary.netSpent
    val overBy = (netSpent - budget).coerceAtLeast(0.0)
    val remaining = (budget - netSpent).coerceAtLeast(0.0)
    val isOverBudget = overBy > 0.0
    val heroColors = MaterialTheme.spendColors
    val heroGradient = Brush.linearGradient(listOf(heroColors.heroStart, heroColors.heroEnd))
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .background(heroGradient, MaterialTheme.shapes.extraLarge),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(Modifier.padding(SpendSpacing.xxl)) {
            Text(
                "SALARY CYCLE · ${Format.monthLabel(summary.month).uppercase(Locale.getDefault())}",
                style = MaterialTheme.typography.labelSmall,
                color = heroColors.onHeroMuted,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.1.sp
            )
            Spacer(Modifier.height(SpendSpacing.sm))
            Text(
                "Net spent",
                style = MaterialTheme.typography.labelMedium,
                color = heroColors.onHeroMuted
            )
            Text(
                Format.inr(netSpent),
                style = MaterialTheme.typography.displaySmall.tabular(),
                color = heroColors.onHero
            )
            Spacer(Modifier.height(SpendSpacing.lg))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(MaterialTheme.shapes.small)
                    .clickable(role = Role.Button, onClick = onEditBudget),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Monthly budget",
                    style = MaterialTheme.typography.bodyMedium,
                    color = heroColors.onHeroMuted
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        Format.inr(budget),
                        style = MaterialTheme.typography.titleSmall.tabular(),
                        color = heroColors.onHero
                    )
                    Spacer(Modifier.width(SpendSpacing.xs + SpendSpacing.xxs))
                    Icon(
                        Icons.Filled.Edit,
                        contentDescription = null,
                        tint = heroColors.onHeroMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(Modifier.height(SpendSpacing.xxs))
            MeterBar(
                fraction = (netSpent / budget.coerceAtLeast(1.0)).toFloat(),
                color = if (isOverBudget) heroColors.warning else heroColors.heroAccent,
                trackColor = heroColors.onHero.copy(alpha = 0.22f),
                modifier = Modifier.padding(top = SpendSpacing.sm)
            )
            if (isOverBudget) {
                Row(
                    modifier = Modifier.padding(top = SpendSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.Warning,
                        contentDescription = null,
                        tint = heroColors.warning,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(SpendSpacing.xs + SpendSpacing.xxs))
                    Text(
                        "Over budget by ${Format.inr(overBy)}",
                        style = MaterialTheme.typography.labelLarge.tabular(),
                        color = heroColors.warning
                    )
                }
            } else {
                Text(
                    "Remaining: ${Format.inr(remaining)}",
                    style = MaterialTheme.typography.labelLarge.tabular(),
                    color = heroColors.heroAccent,
                    modifier = Modifier.padding(top = SpendSpacing.sm)
                )
            }
        }
    }
}

@Composable
private fun CycleSnapshot(summary: CycleSummary) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(Modifier.padding(SpendSpacing.lg)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SpendSpacing.md)
            ) {
                SnapshotMetric(
                    label = "Salary received",
                    value = summary.salaryIncome,
                    valueColor = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
                SnapshotMetric(
                    label = "Other income",
                    value = summary.otherIncome,
                    modifier = Modifier.weight(1f),
                    alignEnd = true
                )
            }
            Spacer(Modifier.height(SpendSpacing.md))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SpendSpacing.md)
            ) {
                SnapshotMetric(
                    label = "Bank spending",
                    value = summary.bankSpend,
                    modifier = Modifier.weight(1f)
                )
                SnapshotMetric(
                    label = "Credit-card purchases",
                    value = summary.cardSpend,
                    modifier = Modifier.weight(1f),
                    alignEnd = true
                )
            }
            if (summary.refunds > 0.0 || summary.repayments > 0.0) {
                Spacer(Modifier.height(SpendSpacing.md))
                Text(
                    buildString {
                        if (summary.refunds > 0.0) append("Refunds ${Format.inr(summary.refunds)}")
                        if (summary.refunds > 0.0 && summary.repayments > 0.0) append("  ·  ")
                        if (summary.repayments > 0.0) {
                            append("Card repayments ${Format.inr(summary.repayments)} (excluded)")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(SpendSpacing.sm))
            Text(
                "Salary expected: ${summary.expectedSalaryDate}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SnapshotMetric(
    label: String,
    value: Double,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    alignEnd: Boolean = false
) {
    Column(
        modifier = modifier,
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            Format.inr(value),
            style = MaterialTheme.typography.titleSmall.tabular(),
            color = valueColor
        )
    }
}
