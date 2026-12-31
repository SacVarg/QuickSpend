package com.sacvarg.quickspend.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.sacvarg.quickspend.Account
import com.sacvarg.quickspend.DuplicateCandidate
import com.sacvarg.quickspend.DuplicateEvent
import com.sacvarg.quickspend.Expense

private val ACCOUNT_TYPES = listOf("Savings", "Credit Card", "Other")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountsScreen(
    accounts: List<Account>,
    monthLabel: String,
    smsStatus: String?,
    smsStatusFailed: Boolean,
    onAddAccount: (name: String, type: String) -> Unit,
    onImportSms: () -> Unit,
    onExportBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
    backupMessage: String?,
    backupFailed: Boolean,
    duplicateCandidates: List<DuplicateCandidate>,
    hiddenDuplicates: List<Expense>,
    duplicateEvents: List<DuplicateEvent>,
    onMarkDuplicate: (DuplicateCandidate) -> Unit,
    onRestoreDuplicate: (Expense) -> Unit
) {
    val context = LocalContext.current
    var smsGranted by remember { mutableStateOf(hasSmsPermission(context)) }
    val smsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        smsGranted = grants[Manifest.permission.RECEIVE_SMS] == true
    }

    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(ACCOUNT_TYPES.first()) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        Text(
            "Accounts",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(vertical = 16.dp)
        )

        if (accounts.isEmpty()) {
            Text(
                "No custom accounts yet. Add one below, or just use the built-in options when creating expenses.",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                accounts.forEach { account ->
                    AccountCard(account)
                }
            }
        }

        Spacer(Modifier.height(24.dp))

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Account name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            "Type",
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 14.dp, bottom = 8.dp)
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ACCOUNT_TYPES.forEach { option ->
                FilterChip(
                    selected = option == type,
                    onClick = { type = option },
                    label = { Text(option) }
                )
            }
        }
        Button(
            onClick = {
                val trimmed = name.trim()
                if (trimmed.isNotEmpty()) {
                    onAddAccount(trimmed, type)
                    name = ""
                }
            },
            enabled = name.isNotBlank(),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 14.dp)
        ) { Text("Add account") }

        HorizontalDivider(Modifier.padding(vertical = 24.dp))

        Text("SMS detection", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text(
            if (smsGranted) {
                "New-alert detection is enabled. Incoming debits, credits and salary are parsed on-device. Bank formats vary, so review imported entries."
            } else {
                "Grant SMS permission to auto-import alerts. Messages are processed on your device and never uploaded."
            },
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp)
        )
        if (!smsGranted) {
            Button(
                onClick = {
                    smsPermissionLauncher.launch(arrayOf(Manifest.permission.RECEIVE_SMS))
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
            ) { Text("Enable new SMS detection") }
        }
        OutlinedButton(
            onClick = onImportSms,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp)
        ) { Text("Import SMS for $monthLabel") }
        Text(
            "Imports bank alerts from your SMS inbox that fall inside the selected salary cycle. Reading the inbox requires an additional permission.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp)
        )
        smsStatus?.let { message ->
            Text(
                message,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (smsStatusFailed) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.secondary
                },
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        HorizontalDivider(Modifier.padding(vertical = 24.dp))

        Text("Backup & restore", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text(
            "Export transactions, accounts and budgets to a JSON file, or restore from a previous QuickSpend backup. Restoring replaces current data.",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp)
        )
        Row(
            modifier = Modifier.padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(onClick = onExportBackup) { Text("Export backup") }
            OutlinedButton(onClick = onRestoreBackup) { Text("Restore backup") }
        }
        backupMessage?.let { message ->
            Text(
                message,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (backupFailed) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.secondary
                },
                modifier = Modifier.padding(top = 8.dp)
            )
        }
        HorizontalDivider(Modifier.padding(vertical = 24.dp))

        Text("Duplicate check", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text(
            "Suspected duplicates are never deleted automatically. Hiding a duplicate excludes it from totals while preserving both records; you can restore it at any time.",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp)
        )
        if (duplicateCandidates.isEmpty()) {
            Text(
                "No suspected duplicates found among active transactions.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )
        } else {
            duplicateCandidates.forEach { candidate ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text(
                            "Keep original",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            "${candidate.original.merchant} · ${Format.inr(candidate.original.amount)} · ${Format.dateTime(candidate.original.date)}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "${candidate.original.account} · ${candidate.original.category}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Suspected duplicate",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error
                        )
                        Text(
                            "${candidate.duplicate.merchant} · ${Format.inr(candidate.duplicate.amount)} · ${Format.dateTime(candidate.duplicate.date)}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "${candidate.duplicate.account} · ${candidate.reason}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = { onMarkDuplicate(candidate) },
                            modifier = Modifier.padding(top = 8.dp)
                        ) { Text("Hide duplicate") }
                    }
                }
            }
        }
        if (hiddenDuplicates.isNotEmpty()) {
            Text(
                "Hidden duplicates (recoverable)",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 14.dp)
            )
            hiddenDuplicates.forEach { hidden ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${hidden.merchant} · ${Format.inr(hidden.amount)}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "${Format.dateTime(hidden.date)} · ${hidden.account}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(onClick = { onRestoreDuplicate(hidden) }) { Text("Restore") }
                }
            }
        }
        if (duplicateEvents.isNotEmpty()) {
            Text(
                "Recent duplicate detections",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 14.dp)
            )
            duplicateEvents.take(5).forEach { event ->
                Text(
                    "${Format.dateTime(event.createdAt)} · ${event.action} · ${event.reason}" +
                        (event.smsBody?.let { " · ${it.take(70)}" } ?: ""),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }

        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun AccountCard(account: Account) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = CircleShape
            ) {
                Icon(
                    imageVector = Icons.Filled.AccountBalance,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier
                        .padding(9.dp)
                        .size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(account.name, fontWeight = FontWeight.SemiBold)
                Text(
                    account.type,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun hasSmsPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) ==
        PackageManager.PERMISSION_GRANTED
