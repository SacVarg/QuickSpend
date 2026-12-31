package com.sacvarg.quickspend.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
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
    emptyIcon: ImageVector = Icons.Filled.Savings,
    emptyActionLabel: String? = null,
    onEmptyAction: (() -> Unit)? = null,
    cardOptions: List<CardIdentity> = emptyList(),
    header: (@Composable () -> Unit)? = null,
    onUpdate: (Expense) -> Unit,
    onDelete: (Expense) -> Unit
) {
    var editing by remember { mutableStateOf<Expense?>(null) }
    var deleting by remember { mutableStateOf<Expense?>(null) }

    if (expenses.isEmpty() && header == null) {
        EmptyState(
            title = emptyTitle,
            subtitle = emptySubtitle,
            icon = emptyIcon,
            actionLabel = emptyActionLabel,
            onAction = onEmptyAction
        )
    } else {
        LazyColumn(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = SpendSpacing.lg),
            contentPadding = PaddingValues(bottom = 88.dp)
        ) {
            if (header != null) {
                item(key = "header") { header() }
            }
            if (expenses.isEmpty()) {
                item(key = "empty") {
                    EmptyState(
                        title = emptyTitle,
                        subtitle = emptySubtitle,
                        icon = emptyIcon,
                        actionLabel = emptyActionLabel,
                        onAction = onEmptyAction
                    )
                }
            } else {
                itemsIndexed(expenses, key = { _, expense -> expense.id }) { index, expense ->
                    if (index > 0) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 52.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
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
    var expanded by rememberSaveable(expense.id) { mutableStateOf(false) }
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
        else -> MaterialTheme.colorScheme.onSurface
    }
    val accountLabel = AccountLabels.display(expense)
    val typeLabel = kindLabel(kind)
    val rowTint = when (kind) {
        KIND_FAILED -> MaterialTheme.colorScheme.error
        KIND_REFUND, KIND_REVERSAL, KIND_INCOME, KIND_SALARY -> MaterialTheme.colorScheme.secondary
        KIND_CARD_REPAYMENT, KIND_TRANSFER -> MaterialTheme.colorScheme.tertiary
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
            .clip(MaterialTheme.shapes.small)
            .clickable(
                role = Role.Button,
                onClickLabel = "Edit ${expense.merchant}",
                onClick = onClick
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SpendSpacing.xs, vertical = SpendSpacing.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = rowTint.copy(alpha = 0.14f),
                shape = CircleShape
            ) {
                Icon(
                    imageVector = rowIcon,
                    contentDescription = null,
                    tint = rowTint,
                    modifier = Modifier
                        .padding(9.dp)
                        .size(20.dp)
                )
            }
            Spacer(Modifier.width(SpendSpacing.md))
            Column(Modifier.weight(1f)) {
                Text(
                    expense.merchant,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${Format.dateTime(expense.date)} · $typeLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.9f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(SpendSpacing.sm))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    sign + Format.inr(expense.amount),
                    style = MaterialTheme.typography.titleSmall.tabular(),
                    fontWeight = FontWeight.Bold,
                    color = amountColor
                )
                if (unmatchedRepayment) {
                    Text(
                        "Unmatched",
                        style = MaterialTheme.typography.labelSmall,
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
                    .clickable(
                        role = Role.Button,
                        onClickLabel = if (expanded) "Hide details" else "View details",
                        onClick = { expanded = !expanded }
                    )
                    .semantics {
                        stateDescription = if (expanded) "Expanded" else "Collapsed"
                    }
                    .padding(start = 52.dp, end = SpendSpacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    when {
                        expanded -> "Hide details"
                        !expense.originalSms.isNullOrBlank() -> "View original SMS"
                        else -> "View details"
                    },
                    style = MaterialTheme.typography.labelMedium,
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
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(
                    animationSpec = tween(
                        durationMillis = SpendMotion.standard,
                        easing = SpendMotion.easing
                    )
                ) + fadeIn(tween(SpendMotion.fast)),
                exit = shrinkVertically(
                    animationSpec = tween(
                        durationMillis = SpendMotion.fast,
                        easing = SpendMotion.easing
                    )
                ) + fadeOut(tween(SpendMotion.fast))
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 52.dp, end = SpendSpacing.xs, bottom = SpendSpacing.md)
                ) {
                    Column(
                        modifier = Modifier.padding(SpendSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(SpendSpacing.xs)
                    ) {
                        detailLines.forEach { line ->
                            Text(
                                line,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        expense.originalSms?.takeIf { it.isNotBlank() }?.let { sms ->
                            if (detailLines.isNotEmpty()) Spacer(Modifier.height(SpendSpacing.xs))
                            Text(
                                sms,
                                style = MaterialTheme.typography.bodySmall,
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
            .semantics {
                liveRegion = if (isError) LiveRegionMode.Assertive else LiveRegionMode.Polite
            },
        shape = MaterialTheme.shapes.small,
        color = container,
        contentColor = content
    ) {
        Row(
            modifier = Modifier.padding(horizontal = SpendSpacing.md, vertical = SpendSpacing.sm),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = if (isError) Icons.Filled.ErrorOutline else Icons.Filled.CheckCircle,
                contentDescription = null,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(18.dp)
            )
            Spacer(Modifier.width(SpendSpacing.sm))
            Column(Modifier.weight(1f)) {
                Text(
                    message,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium
                )
                if (actionLabel != null && onAction != null) {
                    TextButton(onClick = onAction) {
                        Text(actionLabel, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyState(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Filled.Savings,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(SpendSpacing.xxxl),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.size(44.dp)
            )
            Spacer(Modifier.height(SpendSpacing.md))
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(Modifier.height(SpendSpacing.xs))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (actionLabel != null && onAction != null) {
                Button(
                    onClick = onAction,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.padding(top = SpendSpacing.lg)
                ) {
                    Text(actionLabel, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

/** Compact, accessible progress row used for SMS imports and backup operations. */
@Composable
fun BusyIndicator(
    message: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(16.dp),
            strokeWidth = 2.dp
        )
        Spacer(Modifier.width(SpendSpacing.sm))
        Text(
            message,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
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
            .padding(top = SpendSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(onClick = { onSelect(selected.minusMonths(1)) }) {
            Icon(Icons.Filled.ChevronLeft, contentDescription = "Previous month")
        }
        Text(
            Format.monthLabel(selected),
            style = MaterialTheme.typography.titleMedium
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
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = fraction.coerceIn(0f, 1f),
                    range = 0f..1f
                )
            }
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
        horizontalArrangement = Arrangement.spacedBy(SpendSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(SpendSpacing.sm)
    ) {
        CATEGORIES.forEach { category ->
            FilterChip(
                selected = category == selected,
                onClick = { onSelect(category) },
                label = { Text(category, style = MaterialTheme.typography.labelMedium) }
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
    var expanded by rememberSaveable { mutableStateOf(false) }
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
            shape = MaterialTheme.shapes.small,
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

@Composable
fun categoryTint(category: String): Color {
    val colors = MaterialTheme.spendColors
    return when (category) {
        "Food" -> colors.categoryFood
        "Transport" -> colors.categoryTransport
        "Shopping" -> colors.categoryShopping
        "Bills" -> colors.categoryBills
        "Health" -> colors.categoryHealth
        else -> colors.categoryOther
    }
}
