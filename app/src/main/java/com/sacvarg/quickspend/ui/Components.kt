package com.sacvarg.quickspend.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CallReceived
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sacvarg.quickspend.AccountLabels
import com.sacvarg.quickspend.CATEGORIES
import com.sacvarg.quickspend.CardIdentity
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
import java.time.YearMonth

/**
 * Scrollable list of transactions with built-in edit/delete dialogs and an
 * optional header (used by the account-filtered transaction view).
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
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (header != null) {
                item(key = "header") { header() }
            }
            if (expenses.isEmpty()) {
                item(key = "empty") { EmptyState(emptyTitle, emptySubtitle) }
            } else {
                items(expenses, key = { it.id }) { expense ->
                    TransactionRow(
                        expense = expense,
                        onClick = { editing = expense },
                        onDeleteRequest = { deleting = expense }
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
    onClick: () -> Unit,
    onDeleteRequest: () -> Unit
) {
    var expanded by remember(expense.id) { mutableStateOf(false) }
    val kind = normalizeKind(expense.kind)
    val isCredit = kind == KIND_INCOME || kind == KIND_SALARY ||
        kind == KIND_REFUND || kind == KIND_REVERSAL
    val sign = when (kind) {
        KIND_EXPENSE -> "−"
        KIND_INCOME, KIND_SALARY, KIND_REFUND, KIND_REVERSAL -> "+"
        KIND_CARD_REPAYMENT -> "↔ "
        KIND_TRANSFER -> "⇄ "
        KIND_FAILED -> "✕ "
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
    val meta = buildList {
        add(expense.category)
        add(accountLabel)
        expense.paymentMethod?.takeIf { it.isNotBlank() }?.let { add(it) }
    }.joinToString(" · ")

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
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
                        buildString {
                            append(Format.dateTime(expense.date))
                            append(" · ")
                            append(typeLabel)
                            expense.reference?.let { append(" · Ref ").append(it) }
                        },
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        sign + Format.inr(expense.amount),
                        fontWeight = FontWeight.Bold,
                        color = amountColor
                    )
                    if (expense.source == SOURCE_SMS) {
                        Text(
                            "SMS",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    if (expense.manuallyEdited) {
                        Text(
                            "Edited",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (kind == KIND_CARD_REPAYMENT && expense.targetAccount == null &&
                        !AccountLabels.isCreditCard(expense.account, expense.accountType)
                    ) {
                        Text(
                            "Unmatched repayment",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                IconButton(onClick = onDeleteRequest) {
                    Icon(
                        Icons.Outlined.Delete,
                        contentDescription = "Delete expense",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            if (!expense.originalSms.isNullOrBlank()) {
                Text(
                    if (expanded) "Hide original SMS" else "View original SMS",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expanded = !expanded }
                        .padding(start = 14.dp, end = 14.dp, bottom = 10.dp)
                )
                if (expanded) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 14.dp, bottom = 12.dp)
                    ) {
                        Text(
                            expense.originalSms.orEmpty(),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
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

/** Month stepper used on the dashboard and insights screens. */
@Composable
fun MonthSelector(
    selected: YearMonth,
    onSelect: (YearMonth) -> Unit,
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
        horizontalArrangement = Arrangement.spacedBy(8.dp)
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

/** Read-only dropdown for picking an account or target card. */
@Composable
fun AccountDropdown(
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Paid from"
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedTextField(
            value = selected,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            singleLine = true,
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null) },
            modifier = Modifier.fillMaxWidth()
        )
        // Read-only fields do not open the menu themselves; this transparent
        // overlay turns the whole field into the dropdown trigger.
        Box(
            Modifier
                .matchParentSize()
                .clickable { expanded = true }
        )
        DropdownMenu(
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

private fun categoryIcon(category: String): ImageVector = when (category) {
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
