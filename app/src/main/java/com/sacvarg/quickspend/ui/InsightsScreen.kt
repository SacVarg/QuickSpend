package com.sacvarg.quickspend.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import java.time.YearMonth
import kotlin.math.roundToInt

/**
 * Salary-cycle spending breakdown. Category and account sections use the same
 * cycle window as the dashboard so percentages stay consistent.
 */
@Composable
fun InsightsScreen(
    summary: CycleSummary,
    monthExpenses: List<Expense>,
    onSelectMonth: (YearMonth) -> Unit
) {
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
            modifier = Modifier.padding(top = 16.dp)
        )
        MonthSelector(selected = summary.month, onSelect = onSelectMonth)
        SummaryCard(summary)

        if (monthExpenses.isEmpty()) {
            EmptyState(
                title = "Nothing to analyse yet",
                subtitle = "Add expenses to see your spending patterns here"
            )
        } else {
            Text(
                "By category · ${Format.monthLabel(summary.month)}",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 14.dp)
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
                "By account · ${Format.monthLabel(summary.month)}",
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
private fun SummaryCard(summary: CycleSummary) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            SummaryLine(
                label = "Salary received",
                value = Format.inr(summary.salaryIncome),
                tone = MaterialTheme.colorScheme.secondary
            )
            SummaryLine(
                label = "Other income",
                value = Format.inr(summary.otherIncome)
            )
            SummaryLine(
                label = "Bank spending",
                value = Format.inr(summary.bankSpend)
            )
            SummaryLine(
                label = "Credit-card purchases",
                value = Format.inr(summary.cardSpend)
            )
            SummaryLine(
                label = "Refunds / reversals",
                value = Format.inr(summary.refunds)
            )
            SummaryLine(
                label = "Net spending",
                value = Format.inr(summary.netSpent),
                tone = MaterialTheme.colorScheme.primary
            )
            SummaryLine(
                label = "Card repayments (excluded)",
                value = Format.inr(summary.repayments),
                tone = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SummaryLine(
    label: String,
    value: String,
    tone: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = tone)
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
