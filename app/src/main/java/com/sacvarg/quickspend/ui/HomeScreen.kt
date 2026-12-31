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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sacvarg.quickspend.CardIdentity
import com.sacvarg.quickspend.Expense
import java.time.YearMonth
import java.util.Locale

private val HeroGradient =
    Brush.linearGradient(listOf(Color(0xFF1B3A2C), Color(0xFF2E7D5B)))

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
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        MonthSelector(selected = summary.month, onSelect = onSelectMonth)
        Spacer(Modifier.height(8.dp))
        BudgetCard(summary = summary, budget = budget, onEditBudget = onEditBudget)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Recent transactions", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            TextButton(onClick = onViewAll) { Text("See all") }
        }
        TransactionList(
            expenses = expenses.take(6),
            accountOptions = accountOptions,
            cardOptions = cardOptions,
            modifier = Modifier.weight(1f),
            emptyTitle = "No transactions in ${Format.monthLabel(summary.month)}",
            emptySubtitle = "Add one or import SMS from Accounts",
            onUpdate = onUpdate,
            onDelete = onDelete
        )
    }
}

@Composable
private fun BudgetCard(
    summary: CycleSummary,
    budget: Double,
    onEditBudget: () -> Unit
) {
    val netSpent = summary.netSpent
    val remaining = (budget - netSpent).coerceAtLeast(0.0)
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
                "SPENT IN ${Format.monthLabel(summary.month).uppercase(Locale.getDefault())}",
                color = Color.White.copy(alpha = 0.75f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp
            )
            Spacer(Modifier.height(6.dp))
            Text(
                Format.inr(netSpent),
                color = Color.White,
                fontSize = 34.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Monthly budget", color = Color.White.copy(alpha = 0.75f))
                Text(
                    Format.inr(budget),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable(onClick = onEditBudget)
                )
            }
            MeterBar(
                fraction = (netSpent / budget.coerceAtLeast(1.0)).toFloat(),
                color = Mint,
                trackColor = Color.White.copy(alpha = 0.25f),
                modifier = Modifier.padding(top = 10.dp)
            )
            Text(
                if (remaining > 0.0) "Remaining: ${Format.inr(remaining)}" else "Budget exceeded",
                color = Mint,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 8.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        "Salary received",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 11.sp
                    )
                    Text(
                        Format.inr(summary.salaryIncome),
                        color = Mint,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "Other credits",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 11.sp
                    )
                    Text(
                        Format.inr(summary.otherIncome),
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Text(
                "Bank ${Format.inr(summary.bankSpend)}  ·  Card ${Format.inr(summary.cardSpend)}",
                color = Color.White.copy(alpha = 0.75f),
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 12.dp)
            )
            if (summary.refunds > 0.0 || summary.repayments > 0.0) {
                Text(
                    buildString {
                        if (summary.refunds > 0.0) append("Refunds ${Format.inr(summary.refunds)}  ·  ")
                        if (summary.repayments > 0.0) {
                            append("Card repayments ${Format.inr(summary.repayments)} (excluded)")
                        }
                    }.trim().trimEnd('·').trim(),
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            Text(
                "Expected salary: ${summary.expectedSalaryDate} (last weekday)",
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 11.sp,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}
