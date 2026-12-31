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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sacvarg.quickspend.CardIdentity
import com.sacvarg.quickspend.Expense
import java.time.YearMonth
import java.util.Locale

private val HeroGradient =
    Brush.linearGradient(listOf(Color(0xFF1B3A2C), Color(0xFF2E7D5B)))

private val HeroWarning = Color(0xFFFFE0A3)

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
    onUpdate: (Expense) -> Unit,
    onDelete: (Expense) -> Unit
) {
    TransactionList(
        expenses = expenses.take(6),
        accountOptions = accountOptions,
        cardOptions = cardOptions,
        modifier = Modifier.fillMaxSize(),
        emptyTitle = "No transactions in ${Format.monthLabel(summary.month)}",
        emptySubtitle = "Add one or import SMS from Accounts",
        header = {
            Column {
                MonthSelector(selected = summary.month, onSelect = onSelectMonth)
                Spacer(Modifier.height(8.dp))
                BudgetHeroCard(
                    summary = summary,
                    budget = budget,
                    onEditBudget = onEditBudget
                )
                Spacer(Modifier.height(12.dp))
                CycleSnapshot(summary = summary)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 20.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Recent transactions", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    TextButton(onClick = onViewAll) { Text("See all") }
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
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .background(HeroGradient, RoundedCornerShape(26.dp)),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(Modifier.padding(22.dp)) {
            Text(
                "SALARY CYCLE · ${Format.monthLabel(summary.month).uppercase(Locale.getDefault())}",
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.1.sp
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Net spent",
                color = Color.White.copy(alpha = 0.75f),
                fontSize = 12.sp
            )
            Text(
                Format.inr(netSpent),
                color = Color.White,
                fontSize = 34.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button, onClick = onEditBudget),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Monthly budget", color = Color.White.copy(alpha = 0.8f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        Format.inr(budget),
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        Icons.Filled.Edit,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            MeterBar(
                fraction = (netSpent / budget.coerceAtLeast(1.0)).toFloat(),
                color = if (isOverBudget) HeroWarning else Mint,
                trackColor = Color.White.copy(alpha = 0.25f),
                modifier = Modifier.padding(top = 8.dp)
            )
            if (isOverBudget) {
                Row(
                    modifier = Modifier.padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.Warning,
                        contentDescription = null,
                        tint = HeroWarning,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        "Over budget by ${Format.inr(overBy)}",
                        color = HeroWarning,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            } else {
                Text(
                    "Remaining: ${Format.inr(remaining)}",
                    color = Mint,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun CycleSnapshot(summary: CycleSummary) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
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
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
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
                Spacer(Modifier.height(12.dp))
                Text(
                    buildString {
                        if (summary.refunds > 0.0) append("Refunds ${Format.inr(summary.refunds)}")
                        if (summary.refunds > 0.0 && summary.repayments > 0.0) append("  ·  ")
                        if (summary.repayments > 0.0) {
                            append("Card repayments ${Format.inr(summary.repayments)} (excluded)")
                        }
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "Salary expected: ${summary.expectedSalaryDate}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp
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
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp
        )
        Text(
            Format.inr(value),
            color = valueColor,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
