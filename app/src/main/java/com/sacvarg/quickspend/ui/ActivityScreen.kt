package com.sacvarg.quickspend.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sacvarg.quickspend.Expense
import com.sacvarg.quickspend.KIND_EXPENSE

@Composable
fun ActivityScreen(
    expenses: List<Expense>,
    accountOptions: List<String>,
    onUpdate: (Expense) -> Unit,
    onDelete: (Expense) -> Unit
) {
    // Credits and card repayments appear in the history but are not spending.
    val spent = expenses.filter { it.kind == KIND_EXPENSE }.sumOf { it.amount }
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Text(
            "All transactions",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 16.dp, bottom = 2.dp)
        )
        Text(
            "${expenses.size} recorded · ${Format.inr(spent)} spent",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 12.dp)
        )
        TransactionList(
            expenses = expenses,
            accountOptions = accountOptions,
            modifier = Modifier.weight(1f),
            onUpdate = onUpdate,
            onDelete = onDelete
        )
    }
}
