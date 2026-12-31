package com.sacvarg.quickspend.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

/** Dialog for entering a new expense with category chips and an account dropdown. */
@Composable
fun AddExpenseDialog(
    accountOptions: List<String>,
    onDismiss: () -> Unit,
    onSave: (amount: Double, merchant: String, category: String, account: String) -> Unit
) {
    var amount by remember { mutableStateOf("") }
    var merchant by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(CATEGORIES.first()) }
    var account by remember { mutableStateOf(accountOptions.firstOrNull() ?: "Savings Account") }
    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add expense") },
        text = {
            ExpenseFormFields(
                amount = amount,
                onAmountChange = {
                    amount = it
                    error = ""
                },
                merchant = merchant,
                onMerchantChange = {
                    merchant = it
                    error = ""
                },
                category = category,
                onCategoryChange = { category = it },
                account = account,
                onAccountChange = { account = it },
                accountOptions = accountOptions,
                error = error
            )
        },
        confirmButton = {
            TextButton(onClick = {
                val value = amount.toDoubleOrNull()
                when {
                    value == null || value <= 0.0 -> error = "Enter a valid amount greater than zero"
                    merchant.isBlank() -> error = "Enter a merchant or note"
                    else -> onSave(value, merchant.trim(), category, account)
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/** Dialog for correcting an existing transaction, including SMS-derived labels. */
@Composable
fun EditExpenseDialog(
    expense: Expense,
    accountOptions: List<String>,
    cardOptions: List<CardIdentity> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (Expense) -> Unit
) {
    var amount by remember(expense.id) { mutableStateOf(expense.amount.toString()) }
    var merchant by remember(expense.id) { mutableStateOf(expense.merchant) }
    var category by remember(expense.id) { mutableStateOf(expense.category) }
    var account by remember(expense.id) {
        mutableStateOf(
            if (AccountLabels.isCreditCard(expense.account, expense.accountType)) {
                AccountLabels.display(expense.account, expense.cardLast4)
            } else {
                expense.account
            }
        )
    }
    var type by remember(expense.id) { mutableStateOf(normalizeKind(expense.kind)) }
    var targetAccount by remember(expense.id) { mutableStateOf(expense.targetAccount) }
    var targetCardLast4 by remember(expense.id) { mutableStateOf(expense.targetCardLast4) }
    var error by remember(expense.id) { mutableStateOf("") }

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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit expense") },
        text = {
            ExpenseFormFields(
                amount = amount,
                onAmountChange = {
                    amount = it
                    error = ""
                },
                merchant = merchant,
                onMerchantChange = {
                    merchant = it
                    error = ""
                },
                category = category,
                onCategoryChange = { category = it },
                account = account,
                onAccountChange = { account = it },
                accountOptions = accountChoices,
                error = error,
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
        },
        confirmButton = {
            TextButton(onClick = {
                val value = amount.toDoubleOrNull()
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
                when {
                    value == null || value <= 0.0 -> error = "Enter a valid amount greater than zero"
                    merchant.isBlank() -> error = "Enter a merchant or note"
                    else -> onSave(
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
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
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
    error: String,
    type: String = KIND_EXPENSE,
    onTypeChange: ((String) -> Unit)? = null,
    targetDisplay: String? = null,
    targetLabels: List<String> = emptyList(),
    onTargetChange: ((String) -> Unit)? = null
) {
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedTextField(
            value = amount,
            onValueChange = onAmountChange,
            label = { Text("Amount (₹)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = merchant,
            onValueChange = onMerchantChange,
            label = { Text("Merchant / note") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            "Category",
            fontSize = 13.sp,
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
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
        if (error.isNotBlank()) {
            Text(
                error,
                color = MaterialTheme.colorScheme.error,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 2.dp)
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
    var value by remember { mutableStateOf(current.toString()) }
    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Monthly budget") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = value,
                    onValueChange = {
                        value = it
                        error = ""
                    },
                    label = { Text("INR budget") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error.isNotBlank()) {
                    Text(
                        error,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp
                    )
                }
            }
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
        title = { Text("Delete expense?") },
        text = { Text("This removes ${expense.merchant} from your transaction history.") },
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
