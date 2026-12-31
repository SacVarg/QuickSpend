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
import com.sacvarg.quickspend.Expense

private val HeroGradient =
    Brush.linearGradient(listOf(Color(0xFF1B3A2C), Color(0xFF2E7D5B)))

@Composable
fun HomeScreen(
    expenses: List<Expense>,
    monthSpend: Double,
    budget: Double,
    accountOptions: List<String>,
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
        Spacer(Modifier.height(12.dp))
        BudgetCard(
            monthSpend = monthSpend,
            budget = budget,
            onEditBudget = onEditBudget
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 20.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Recent transactions", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            TextButton(onClick = onViewAll) { Text("See all") }
        }
        TransactionList(
            expenses = expenses.take(6),
            accountOptions = accountOptions,
            modifier = Modifier.weight(1f),
            onUpdate = onUpdate,
            onDelete = onDelete
        )
    }
}

@Composable
private fun BudgetCard(
    monthSpend: Double,
    budget: Double,
    onEditBudget: () -> Unit
) {
    val remaining = (budget - monthSpend).coerceAtLeast(0.0)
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
                "SPENT THIS MONTH",
                color = Color.White.copy(alpha = 0.75f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp
            )
            Spacer(Modifier.height(6.dp))
            Text(
                Format.inr(monthSpend),
                color = Color.White,
                fontSize = 34.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(Modifier.height(18.dp))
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
                fraction = (monthSpend / budget.coerceAtLeast(1.0)).toFloat(),
                color = Mint,
                trackColor = Color.White.copy(alpha = 0.25f),
                modifier = Modifier.padding(top = 10.dp)
            )
            Text(
                if (remaining > 0.0) "Remaining: ${Format.inr(remaining)}" else "Budget exceeded",
                color = Mint,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 10.dp)
            )
        }
    }
}
