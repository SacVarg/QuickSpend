package com.sacvarg.quickspend.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sacvarg.quickspend.ACCOUNT_CREDIT_CARD
import com.sacvarg.quickspend.ACCOUNT_CURRENT
import com.sacvarg.quickspend.ACCOUNT_SAVINGS
import com.sacvarg.quickspend.AccountLabels
import com.sacvarg.quickspend.CATEGORIES
import com.sacvarg.quickspend.CardIdentity
import com.sacvarg.quickspend.Expense
import com.sacvarg.quickspend.KIND_CARD_REPAYMENT
import com.sacvarg.quickspend.KIND_EXPENSE
import com.sacvarg.quickspend.TRANSACTION_TYPES
import com.sacvarg.quickspend.kindLabel
import com.sacvarg.quickspend.normalizeKind

/** Bottom-sheet form for entering a new expense with category chips and an account dropdown. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddExpenseDialog(
    accountOptions: List<String>,
    onDismiss: () -> Unit,
    onSave: (amount: Double, merchant: String, category: String, account: String) -> Unit
) {
    var amount by rememberSaveable { mutableStateOf("") }
    var merchant by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(CATEGORIES.first()) }
    var account by rememberSaveable {
        mutableStateOf(accountOptions.firstOrNull() ?: "Savings Account")
    }
    var amountError by rememberSaveable { mutableStateOf<String?>(null) }
    var merchantError by rememberSaveable { mutableStateOf<String?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val amountFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { amountFocusRequester.requestFocus() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.extraLarge,
        tonalElevation = 0.dp
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .imePadding()
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = SpendSpacing.xxl)
                    .padding(top = SpendSpacing.xs)
            ) {
                Text(
                    "Add expense",
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(Modifier.height(SpendSpacing.lg))
                ExpenseFormFields(
                    amount = amount,
                    onAmountChange = {
                        amount = it
                        amountError = null
                    },
                    merchant = merchant,
                    onMerchantChange = {
                        merchant = it
                        merchantError = null
                    },
                    category = category,
                    onCategoryChange = { category = it },
                    account = account,
                    onAccountChange = { account = it },
                    accountOptions = accountOptions,
                    amountFocusRequester = amountFocusRequester,
                    amountError = amountError,
                    merchantError = merchantError
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SpendSpacing.xxl)
                    .padding(top = SpendSpacing.sm, bottom = SpendSpacing.lg)
            ) {
                Button(
                    onClick = {
                        val value = amount.toDoubleOrNull()
                        amountError = if (value == null || value <= 0.0) {
                            "Enter a valid amount greater than zero"
                        } else {
                            null
                        }
                        merchantError = if (merchant.isBlank()) {
                            "Enter a merchant or note"
                        } else {
                            null
                        }
                        if (amountError == null && merchantError == null && value != null) {
                            onSave(value, merchant.trim(), category, account)
                        }
                    },
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) { Text("Save expense") }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Cancel") }
            }
        }
    }
}

/** Bottom-sheet form for correcting an existing transaction, including SMS-derived labels. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditExpenseDialog(
    expense: Expense,
    accountOptions: List<String>,
    cardOptions: List<CardIdentity> = emptyList(),
    onDismiss: () -> Unit,
    onDeleteRequest: (() -> Unit)? = null,
    onSave: (Expense) -> Unit
) {
    var amount by rememberSaveable(expense.id) { mutableStateOf(expense.amount.toString()) }
    var merchant by rememberSaveable(expense.id) { mutableStateOf(expense.merchant) }
    var category by rememberSaveable(expense.id) { mutableStateOf(expense.category) }
    var account by rememberSaveable(expense.id) {
        mutableStateOf(
            if (AccountLabels.isCreditCard(expense.account, expense.accountType)) {
                AccountLabels.display(expense.account, expense.cardLast4)
            } else {
                expense.account
            }
        )
    }
    var type by rememberSaveable(expense.id) { mutableStateOf(normalizeKind(expense.kind)) }
    var targetAccount by rememberSaveable(expense.id) { mutableStateOf(expense.targetAccount) }
    var targetCardLast4 by rememberSaveable(expense.id) { mutableStateOf(expense.targetCardLast4) }
    var amountError by rememberSaveable(expense.id) { mutableStateOf<String?>(null) }
    var merchantError by rememberSaveable(expense.id) { mutableStateOf<String?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val cardLabels = cardOptions.map { it.display }.distinct()
    val accountChoices = remember(accountOptions, cardLabels) {
        (accountOptions + cardLabels + listOf("Savings Account", "Unknown Account")).distinct()
    }
    val targetDisplay = cardOptions.firstOrNull { option ->
        option.account.equals(targetAccount, ignoreCase = true) &&
            (targetCardLast4 == null || option.cardLast4 == targetCardLast4)
    }?.display
        ?: targetAccount?.let { AccountLabels.display(it, targetCardLast4) }
        ?: "Unmatched"

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.extraLarge,
        tonalElevation = 0.dp
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .imePadding()
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = SpendSpacing.xxl)
                    .padding(top = SpendSpacing.xs)
            ) {
                Text(
                    "Edit transaction",
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(Modifier.height(SpendSpacing.lg))
                ExpenseFormFields(
                    amount = amount,
                    onAmountChange = {
                        amount = it
                        amountError = null
                    },
                    merchant = merchant,
                    onMerchantChange = {
                        merchant = it
                        merchantError = null
                    },
                    category = category,
                    onCategoryChange = { category = it },
                    account = account,
                    onAccountChange = { account = it },
                    accountOptions = accountChoices,
                    amountError = amountError,
                    merchantError = merchantError,
                    type = type,
                    onTypeChange = { type = it },
                    targetDisplay = targetDisplay,
                    targetLabels = cardLabels,
                    onTargetChange = { selected ->
                        if (selected == "Unmatched") {
                            targetAccount = null
                            targetCardLast4 = null
                        } else {
                            val option = cardOptions.firstOrNull { it.display == selected }
                            targetAccount = option?.account ?: selected
                            targetCardLast4 = option?.cardLast4
                        }
                    }
                )
                if (onDeleteRequest != null) {
                    HorizontalDivider(
                        Modifier.padding(top = SpendSpacing.xl),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                    )
                    TextButton(
                        onClick = onDeleteRequest,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.padding(top = SpendSpacing.xs)
                    ) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(SpendSpacing.sm))
                        Text("Delete transaction")
                    }
                }
                Spacer(Modifier.height(SpendSpacing.sm))
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SpendSpacing.xxl)
                    .padding(top = SpendSpacing.sm, bottom = SpendSpacing.lg)
            ) {
                Button(
                    onClick = {
                        val value = amount.toDoubleOrNull()
                        amountError = if (value == null || value <= 0.0) {
                            "Enter a valid amount greater than zero"
                        } else {
                            null
                        }
                        merchantError = if (merchant.isBlank()) {
                            "Enter a merchant or note"
                        } else {
                            null
                        }
                        if (amountError != null || merchantError != null || value == null) return@Button
                        val isRepayment = type == KIND_CARD_REPAYMENT
                        val matchedCard = cardOptions.firstOrNull { it.display == account }
                            ?: cardOptions.firstOrNull { it.account.equals(account, ignoreCase = true) }
                        val newAccount = matchedCard?.account ?: account
                        val newCardLast4 = matchedCard?.cardLast4
                            ?: if (AccountLabels.isCreditCard(newAccount, null)) expense.cardLast4 else null
                        val newAccountType = when {
                            matchedCard != null || AccountLabels.isCreditCard(newAccount, null) ->
                                ACCOUNT_CREDIT_CARD
                            newAccount.contains("current", ignoreCase = true) -> ACCOUNT_CURRENT
                            newAccount.contains("savings", ignoreCase = true) ||
                                newAccount.contains("bank", ignoreCase = true) -> ACCOUNT_SAVINGS
                            else -> expense.accountType
                        }
                        onSave(
                            expense.copy(
                                amount = value,
                                merchant = merchant.trim(),
                                category = category,
                                account = newAccount,
                                accountType = newAccountType,
                                cardLast4 = newCardLast4,
                                kind = type,
                                targetAccount = if (isRepayment) targetAccount else null,
                                targetCardLast4 = if (isRepayment) targetCardLast4 else null,
                                manuallyEdited = true
                            )
                        )
                    },
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) { Text("Save changes") }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Cancel") }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExpenseFormFields(
    amount: String,
    onAmountChange: (String) -> Unit,
    merchant: String,
    onMerchantChange: (String) -> Unit,
    category: String,
    onCategoryChange: (String) -> Unit,
    account: String,
    onAccountChange: (String) -> Unit,
    accountOptions: List<String>,
    amountFocusRequester: FocusRequester? = null,
    amountError: String? = null,
    merchantError: String? = null,
    type: String = KIND_EXPENSE,
    onTypeChange: ((String) -> Unit)? = null,
    targetDisplay: String? = null,
    targetLabels: List<String> = emptyList(),
    onTargetChange: ((String) -> Unit)? = null
) {
    val amountModifier = if (amountFocusRequester != null) {
        Modifier
            .fillMaxWidth()
            .focusRequester(amountFocusRequester)
    } else {
        Modifier.fillMaxWidth()
    }
    val amountErrorText = amountError
    val merchantErrorText = merchantError
    Column(verticalArrangement = Arrangement.spacedBy(SpendSpacing.md)) {
        OutlinedTextField(
            value = amount,
            onValueChange = onAmountChange,
            label = { Text("Amount") },
            prefix = { Text("₹") },
            textStyle = MaterialTheme.typography.headlineMedium.tabular(),
            isError = amountErrorText != null,
            supportingText = if (amountErrorText != null) {
                { Text(amountErrorText) }
            } else {
                null
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Next
            ),
            singleLine = true,
            shape = MaterialTheme.shapes.small,
            modifier = amountModifier.semantics {
                if (amountErrorText != null) error(amountErrorText)
            }
        )
        OutlinedTextField(
            value = merchant,
            onValueChange = onMerchantChange,
            label = { Text("Merchant / note") },
            isError = merchantErrorText != null,
            supportingText = if (merchantErrorText != null) {
                { Text(merchantErrorText) }
            } else {
                null
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            singleLine = true,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier
                .fillMaxWidth()
                .semantics {
                    if (merchantErrorText != null) error(merchantErrorText)
                }
        )
        Text(
            "Category",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        CategoryChips(selected = category, onSelect = onCategoryChange)
        AccountDropdown(
            options = accountOptions,
            selected = account,
            onSelect = onAccountChange,
            modifier = Modifier.fillMaxWidth()
        )
        if (onTypeChange != null) {
            Text(
                "Transaction type",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(SpendSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(SpendSpacing.sm)
            ) {
                TRANSACTION_TYPES.forEach { option ->
                    FilterChip(
                        selected = option == type,
                        onClick = { onTypeChange(option) },
                        label = { Text(kindLabel(option)) }
                    )
                }
            }
        }
        if (type == KIND_CARD_REPAYMENT && onTargetChange != null) {
            AccountDropdown(
                options = listOf("Unmatched") + targetLabels,
                selected = targetDisplay ?: "Unmatched",
                onSelect = onTargetChange,
                modifier = Modifier.fillMaxWidth(),
                label = "Card repaid"
            )
        }
    }
}

/** Dialog for the persistent monthly budget. */
@Composable
fun EditBudgetDialog(
    current: Double,
    onDismiss: () -> Unit,
    onSave: (Double) -> Unit
) {
    var value by rememberSaveable { mutableStateOf(current.toString()) }
    var error by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Monthly budget", style = MaterialTheme.typography.titleLarge) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = {
                    value = it
                    error = ""
                },
                label = { Text("INR budget") },
                prefix = { Text("₹") },
                isError = error.isNotBlank(),
                supportingText = if (error.isNotBlank()) {
                    { Text(error) }
                } else {
                    null
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = {
                val amount = value.toDoubleOrNull()
                if (amount != null && amount > 0.0) {
                    onSave(amount)
                } else {
                    error = "Enter a positive amount"
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/** Confirmation dialog before permanently deleting a transaction. */
@Composable
fun DeleteExpenseDialog(
    expense: Expense,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete transaction?", style = MaterialTheme.typography.titleLarge) },
        text = {
            Text(
                "This permanently removes ${expense.merchant} from your transaction history.",
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                )
            ) { Text("Delete") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
