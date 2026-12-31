package com.sacvarg.quickspend.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sacvarg.quickspend.Expense
import kotlin.math.roundToInt

/**
 * Month-to-date spending breakdown. Both the category and account sections
 * use the same month window as the dashboard so percentages stay consistent.
 */
@Composable
fun InsightsScreen(monthExpenses: List<Expense>) {
    val total = monthExpenses.sumOf { it.amount }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        Text(
            "Insights",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(vertical = 16.dp)
        )

        if (monthExpenses.isEmpty()) {
            EmptyState(
                title = "Nothing to analyse yet",
                subtitle = "Add expenses to see your spending patterns here"
            )
        } else {
            Text(
                "By category · this month",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            monthExpenses
                .groupBy { it.category }
                .mapValues { (_, rows) -> rows.sumOf { it.amount } }
                .entries
                .sortedByDescending { it.value }
                .forEach { (name, value) ->
                    CategoryBar(name = name, value = value, total = total)
                }

            HorizontalDivider(Modifier.padding(vertical = 20.dp))

            Text(
                "By account · this month",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            monthExpenses
                .groupBy { it.account }
                .mapValues { (_, rows) -> rows.sumOf { it.amount } }
                .entries
                .sortedByDescending { it.value }
                .forEach { (name, value) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(name)
                        Text(
                            Format.inr(value),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun CategoryBar(name: String, value: Double, total: Double) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(name, fontWeight = FontWeight.SemiBold)
            Text(
                "${Format.inr(value)} · ${(value / total * 100).roundToInt()}%",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        MeterBar(
            fraction = (value / total).toFloat(),
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}
