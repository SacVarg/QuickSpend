package com.sacvarg.quickspend.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sacvarg.quickspend.AccountLabels
import com.sacvarg.quickspend.Expense
import java.time.YearMonth
import kotlin.math.roundToInt

/**
 * Salary-cycle insights. Category and account sections use the same cycle
 * window as the dashboard so percentages stay consistent.
 */
@Composable
fun InsightsScreen(
    summary: CycleSummary,
    monthExpenses: List<Expense>,
    onSelectMonth: (YearMonth) -> Unit,
    onAddExpense: () -> Unit
) {
    val total = monthExpenses.sumOf { it.amount }
    val categories = monthExpenses
        .groupBy { it.category }
        .map { (name, rows) -> CategoryInsight(name, rows.sumOf { it.amount }, rows.size) }
        .sortedByDescending { it.total }
    val accounts = monthExpenses
        .groupBy { it.account }
        .map { (name, rows) -> name to rows.sumOf { it.amount } }
        .sortedByDescending { it.second }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = SpendSpacing.lg)
    ) {
        MonthSelector(selected = summary.month, onSelect = onSelectMonth)
        InsightsOverview(summary)

        if (monthExpenses.isEmpty()) {
            EmptyState(
                title = "Nothing to analyse yet",
                subtitle = "Add an expense to see your spending patterns here.",
                icon = Icons.Filled.BarChart,
                actionLabel = "Add expense",
                onAction = onAddExpense
            )
        } else {
            Text(
                "By category · ${Format.monthLabel(summary.month)}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(top = SpendSpacing.xl)
                    .semantics { heading() }
            )
            categories.forEachIndexed { index, item ->
                CategoryInsightRow(
                    item = item,
                    total = total,
                    isTop = index == 0
                )
            }

            HorizontalDivider(
                Modifier.padding(vertical = SpendSpacing.xl),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
            )

            Text(
                "By account · ${Format.monthLabel(summary.month)}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { heading() }
            )
            accounts.forEach { (name, value) ->
                val isCard = AccountLabels.isCreditCard(name, null)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = SpendSpacing.md),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isCard) {
                                Icons.Filled.CreditCard
                            } else {
                                Icons.Filled.AccountBalance
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(SpendSpacing.sm))
                        Text(name, style = MaterialTheme.typography.bodyLarge)
                    }
                    Spacer(Modifier.width(SpendSpacing.md))
                    Text(
                        Format.inr(value),
                        style = MaterialTheme.typography.titleSmall.tabular(),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(Modifier.height(SpendSpacing.xxl))
        }
    }
}

@Composable
private fun InsightsOverview(summary: CycleSummary) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = SpendSpacing.sm),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(Modifier.padding(SpendSpacing.lg)) {
            Text(
                "Net spending",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                Format.inr(summary.netSpent),
                style = MaterialTheme.typography.headlineMedium.tabular()
            )
            Spacer(Modifier.height(SpendSpacing.lg))
            Text(
                "Bank vs credit card",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(SpendSpacing.sm))
            val chartTotal = summary.bankSpend + summary.cardSpend
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                if (chartTotal > 0.0) {
                    Row(Modifier.fillMaxSize()) {
                        if (summary.bankSpend > 0.0) {
                            Box(
                                Modifier
                                    .weight(summary.bankSpend.toFloat())
                                    .fillMaxHeight()
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                        if (summary.cardSpend > 0.0) {
                            Box(
                                Modifier
                                    .weight(summary.cardSpend.toFloat())
                                    .fillMaxHeight()
                                    .background(MaterialTheme.colorScheme.secondary)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(SpendSpacing.md))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SpendSpacing.md)
            ) {
                BankMetric(
                    label = "Bank spending",
                    value = summary.bankSpend,
                    indicator = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                BankMetric(
                    label = "Credit-card purchases",
                    value = summary.cardSpend,
                    indicator = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
            }
            HorizontalDivider(
                Modifier.padding(vertical = SpendSpacing.md),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
            )
            SummaryLine(
                label = "Salary received",
                value = Format.inr(summary.salaryIncome),
                tone = MaterialTheme.colorScheme.secondary
            )
            SummaryLine("Other income", Format.inr(summary.otherIncome))
            SummaryLine("Refunds / reversals", Format.inr(summary.refunds))
            SummaryLine(
                label = "Card repayments (excluded)",
                value = Format.inr(summary.repayments),
                tone = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BankMetric(
    label: String,
    value: Double,
    indicator: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(indicator)
            )
            Spacer(Modifier.width(SpendSpacing.xs + SpendSpacing.xxs))
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            Format.inr(value),
            style = MaterialTheme.typography.titleSmall.tabular(),
            modifier = Modifier.padding(top = SpendSpacing.xxs)
        )
    }
}

@Composable
private fun SummaryLine(
    label: String,
    value: String,
    tone: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = SpendSpacing.xs),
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
            value,
            style = MaterialTheme.typography.bodyMedium.tabular(),
            fontWeight = FontWeight.SemiBold,
            color = tone
        )
    }
}

@Composable
private fun CategoryInsightRow(
    item: CategoryInsight,
    total: Double,
    isTop: Boolean
) {
    val share = if (total > 0.0) item.total / total else 0.0
    val tint = categoryTint(item.name)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = SpendSpacing.md)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = categoryIcon(item.name),
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(SpendSpacing.sm))
            Column(Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            item.name,
                            style = if (isTop) {
                                MaterialTheme.typography.titleSmall
                            } else {
                                MaterialTheme.typography.bodyLarge
                            },
                            fontWeight = if (isTop) FontWeight.Bold else FontWeight.Medium
                        )
                        if (isTop) {
                            Spacer(Modifier.width(SpendSpacing.xs + SpendSpacing.xxs))
                            Text(
                                "TOP",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary,
                                letterSpacing = 0.6.sp
                            )
                        }
                    }
                    Text(
                        "${Format.inr(item.total)} · ${(share * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        fontWeight = if (isTop) FontWeight.SemiBold else FontWeight.Normal,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    "${item.count} transaction" + if (item.count != 1) "s" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        MeterBar(
            fraction = share.toFloat(),
            color = if (isTop) tint else tint.copy(alpha = 0.65f),
            modifier = Modifier.padding(top = SpendSpacing.sm)
        )
    }
}

private data class CategoryInsight(
    val name: String,
    val total: Double,
    val count: Int
)
