package com.sacvarg.quickspend.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallReceived
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sacvarg.quickspend.AccountLabels
import com.sacvarg.quickspend.CardIdentity
import com.sacvarg.quickspend.CATEGORIES
import com.sacvarg.quickspend.Expense
import com.sacvarg.quickspend.KIND_CARD_REPAYMENT
import com.sacvarg.quickspend.KIND_EXPENSE
import com.sacvarg.quickspend.KIND_FAILED
import com.sacvarg.quickspend.KIND_INCOME
import com.sacvarg.quickspend.KIND_REFUND
import com.sacvarg.quickspend.KIND_REVERSAL
import com.sacvarg.quickspend.KIND_SALARY
import com.sacvarg.quickspend.KIND_TRANSFER
import com.sacvarg.quickspend.SOURCE_SMS
import com.sacvarg.quickspend.kindLabel
import com.sacvarg.quickspend.normalizeKind

/**
 * Scrollable list of transactions with built-in edit/delete dialogs and an
 * optional header (used by the dashboard and account-filtered transaction view).
 */
@Composable
fun TransactionList(
    expenses: List<Expense>,
    accountOptions: List<String>,
    modifier: Modifier = Modifier,
    emptyTitle: String = "No expenses yet",
    emptySubtitle: String = "Add an expense to get started",
    cardOptions: List<CardIdentity> = emptyList(),
    header: (@Composable () -> Unit)? = null,
    onUpdate: (Expense) -> Unit,
    onDelete: (Expense) -> Unit
) {
    var editing by remember { mutableStateOf<Expense?>(null) }
    var deleting by remember { mutableStateOf<Expense?>(null) }

    if (expenses.isEmpty() && header == null) {
        EmptyState(emptyTitle, emptySubtitle)
    } else {
        LazyColumn(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(bottom = 88.dp)
        ) {
            if (header != null) {
                item(key = "header") { header() }
            }
            if (expenses.isEmpty()) {
                item(key = "empty") { EmptyState(emptyTitle, emptySubtitle) }
            } else {
                itemsIndexed(expenses, key = { _, expense -> expense.id }) { index, expense ->
                    if (index > 0) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 54.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        )
                    }
                    TransactionRow(
                        expense = expense,
                        onClick = { editing = expense }
                    )
                }
            }
        }
    }

    editing?.let { expense ->
        EditExpenseDialog(
            expense = expense,
            accountOptions = accountOptions,
            cardOptions = cardOptions,
            onDismiss = { editing = null },
            onDeleteRequest = {
                editing = null
                deleting = expense
            },
            onSave = { updated ->
                onUpdate(updated)
                editing = null
            }
        )
    }

    deleting?.let { expense ->
        DeleteExpenseDialog(
            expense = expense,
            onDismiss = { deleting = null },
            onConfirm = {
                onDelete(expense)
                deleting = null
            }
        )
    }
}

@Composable
private fun TransactionRow(
    expense: Expense,
    onClick: () -> Unit
) {
    var expanded by remember(expense.id) { mutableStateOf(false) }
    val kind = normalizeKind(expense.kind)
    val isCredit = kind == KIND_INCOME || kind == KIND_SALARY ||
        kind == KIND_REFUND || kind == KIND_REVERSAL
    val sign = when (kind) {
        KIND_EXPENSE -> "−"
        KIND_INCOME, KIND_SALARY, KIND_REFUND, KIND_REVERSAL -> "+"
        else -> ""
    }
    val amountColor = when {
        kind == KIND_FAILED -> MaterialTheme.colorScheme.error
        isCredit -> MaterialTheme.colorScheme.secondary
        kind == KIND_CARD_REPAYMENT || kind == KIND_TRANSFER ->
            MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.primary
    }
    val accountLabel = AccountLabels.display(expense)
    val typeLabel = kindLabel(kind)
    val rowTint = when (kind) {
        KIND_FAILED -> MaterialTheme.colorScheme.error
        KIND_REFUND, KIND_REVERSAL, KIND_INCOME, KIND_SALARY -> MaterialTheme.colorScheme.secondary
        KIND_CARD_REPAYMENT, KIND_TRANSFER -> MaterialTheme.colorScheme.primary
        else -> categoryTint(expense.category)
    }
    val rowIcon = when (kind) {
        KIND_CARD_REPAYMENT -> Icons.Filled.CreditCard
        KIND_TRANSFER -> Icons.Filled.SwapHoriz
        KIND_REFUND, KIND_REVERSAL -> Icons.Filled.Replay
        KIND_FAILED -> Icons.Filled.ErrorOutline
        KIND_INCOME, KIND_SALARY -> Icons.Filled.CallReceived
        else -> categoryIcon(expense.category)
    }
    val meta = "${expense.category} · $accountLabel"
    val detailLines = buildList {
        if (expense.manuallyEdited) add("Edited by you")
        expense.paymentMethod?.takeIf { it.isNotBlank() }?.let { add("Payment method · $it") }
        expense.reference?.takeIf { it.isNotBlank() }?.let { add("Reference · $it") }
        if (expense.source == SOURCE_SMS) add("Imported from SMS")
    }
    val hasDetails = detailLines.isNotEmpty() || !expense.originalSms.isNullOrBlank()
    val unmatchedRepayment = kind == KIND_CARD_REPAYMENT && expense.targetAccount == null &&
        !AccountLabels.isCreditCard(expense.account, expense.accountType)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = rowTint.copy(alpha = 0.15f),
                shape = CircleShape
            ) {
                Icon(
                    imageVector = rowIcon,
                    contentDescription = typeLabel,
                    tint = rowTint,
                    modifier = Modifier
                        .padding(9.dp)
                        .size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    expense.merchant,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    meta,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${Format.dateTime(expense.date)} · $typeLabel",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    sign + Format.inr(expense.amount),
                    fontWeight = FontWeight.Bold,
                    color = amountColor
                )
                if (unmatchedRepayment) {
                    Text(
                        "Unmatched",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
        if (hasDetails) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { expanded = !expanded }
                    .padding(start = 54.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    when {
                        expanded -> "Hide details"
                        !expense.originalSms.isNullOrBlank() -> "View original SMS"
                        else -> "View details"
                    },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            if (expanded) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 54.dp, end = 4.dp, bottom = 12.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        detailLines.forEach { line ->
                            Text(
                                line,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        expense.originalSms?.takeIf { it.isNotBlank() }?.let { sms ->
                            if (detailLines.isNotEmpty()) Spacer(Modifier.height(4.dp))
                            Text(
                                sms,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StatusBanner(
    message: String,
    isError: Boolean,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val container = if (isError) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val content = if (isError) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        shape = RoundedCornerShape(12.dp),
        color = container,
        contentColor = content
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = if (isError) Icons.Filled.ErrorOutline else Icons.Filled.CheckCircle,
                contentDescription = null,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(message, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                if (actionLabel != null && onAction != null) {
                    TextButton(onClick = onAction) { Text(actionLabel) }
                }
            }
        }
    }
}

@Composable
fun EmptyState(title: String, subtitle: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(48.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Filled.Savings,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(44.dp)
            )
            Spacer(Modifier.height(10.dp))
            Text(title, fontWeight = FontWeight.Bold)
            Text(
                subtitle,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Month stepper used on the dashboard, activity, insights and SMS-import sections. */
@Composable
fun MonthSelector(
    selected: java.time.YearMonth,
    onSelect: (java.time.YearMonth) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(onClick = { onSelect(selected.minusMonths(1)) }) {
            Icon(Icons.Filled.ChevronLeft, contentDescription = "Previous month")
        }
        Text(
            Format.monthLabel(selected),
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp
        )
        IconButton(onClick = { onSelect(selected.plusMonths(1)) }) {
            Icon(Icons.Filled.ChevronRight, contentDescription = "Next month")
        }
    }
}

/** Slim rounded progress bar used on the dashboard and insights screens. */
@Composable
fun MeterBar(
    fraction: Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant
) {
    Box(
        modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(trackColor)
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .fillMaxHeight()
                .background(color)
        )
    }
}

/** Tap-to-select category picker shown as a row of chips. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryChips(
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CATEGORIES.forEach { category ->
            FilterChip(
                selected = category == selected,
                onClick = { onSelect(category) },
                label = { Text(category) }
            )
        }
    }
}

/** Accessible Material dropdown for picking an account or target card. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountDropdown(
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Paid from"
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = modifier
    ) {
        OutlinedTextField(
            value = selected,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor()
                .fillMaxWidth()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option) },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    }
                )
            }
        }
    }
}

fun categoryIcon(category: String): ImageVector = when (category) {
    "Food" -> Icons.Filled.Restaurant
    "Transport" -> Icons.Filled.DirectionsCar
    "Shopping" -> Icons.Filled.ShoppingBag
    "Bills" -> Icons.Filled.ReceiptLong
    "Health" -> Icons.Filled.LocalHospital
    else -> Icons.Filled.Receipt
}

private fun categoryTint(category: String): Color = when (category) {
    "Food" -> Color(0xFFE85C3A)
    "Transport" -> Color(0xFF3D7DC8)
    "Shopping" -> Color(0xFF8A67C7)
    "Bills" -> Color(0xFFC9922E)
    "Health" -> Color(0xFFD2566B)
    else -> Color(0xFF53876B)
}
