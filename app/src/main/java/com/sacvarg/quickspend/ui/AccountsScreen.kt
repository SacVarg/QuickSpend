package com.sacvarg.quickspend.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.sacvarg.quickspend.Account
import com.sacvarg.quickspend.AccountLabels
import com.sacvarg.quickspend.AccountSummary
import com.sacvarg.quickspend.CardIdentity
import com.sacvarg.quickspend.DuplicateCandidate
import com.sacvarg.quickspend.DuplicateEvent
import com.sacvarg.quickspend.Expense
import java.time.YearMonth

private val ACCOUNT_TYPES = listOf("Savings", "Credit Card", "Other")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountsScreen(
    accounts: List<Account>,
    selectedMonth: YearMonth,
    onSelectMonth: (YearMonth) -> Unit,
    cards: List<CardIdentity>,
    accountFilters: List<String>,
    accountSummaries: Map<String, AccountSummary>,
    smsStatus: String?,
    smsStatusFailed: Boolean,
    smsImporting: Boolean,
    backupBusy: Boolean,
    onReviewSms: () -> Unit,
    onOpenAccount: (String) -> Unit,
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
    var showAddAccount by rememberSaveable { mutableStateOf(false) }
    var showDuplicateCheck by rememberSaveable { mutableStateOf(false) }
    var showAuditLog by rememberSaveable { mutableStateOf(false) }

    val monthLabel = Format.monthLabel(selectedMonth)
    val cardLabels = cards.map { it.display }.distinct()
    val cardFilterLabels = (
        cardLabels + accountFilters.filter { AccountLabels.isCreditCard(it, null) }
        ).distinct()
    val bankFilterLabels = accountFilters.filter {
        it !in cardFilterLabels && !AccountLabels.isCreditCard(it, null)
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        Text(
            "Accounts & cards",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 8.dp)
        )

        if (bankFilterLabels.isEmpty() && cardFilterLabels.isEmpty()) {
            Text(
                "No accounts or cards detected yet. Add an expense or import bank SMS to see them here.",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )
        } else {
            if (bankFilterLabels.isNotEmpty()) {
                SectionLabel("Bank accounts", top = 12.dp)
                bankFilterLabels.forEach { filter ->
                    AccountIdentityRow(
                        label = filter,
                        summary = accountSummaries[filter],
                        isCard = false,
                        monthLabel = monthLabel,
                        onClick = { onOpenAccount(filter) }
                    )
                }
            }
            if (cardFilterLabels.isNotEmpty()) {
                SectionLabel("Credit cards", top = 8.dp)
                cardFilterLabels.forEach { filter ->
                    AccountIdentityRow(
                        label = filter,
                        summary = accountSummaries[filter],
                        isCard = true,
                        monthLabel = monthLabel,
                        onClick = { onOpenAccount(filter) }
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Custom account labels",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = { showAddAccount = !showAddAccount }) {
                Text(if (showAddAccount) "Cancel" else "Add account")
            }
        }
        if (accounts.isEmpty() && !showAddAccount) {
            Text(
                "No custom account labels yet. You can still add one for manual entries.",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (accounts.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                accounts.forEach { account ->
                    AccountCard(account)
                }
            }
        }
        if (showAddAccount) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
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
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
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
                                showAddAccount = false
                            }
                        },
                        enabled = name.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Add account") }
                }
            }
        }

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
        Text(
            "Import month",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 14.dp)
        )
        MonthSelector(selected = selectedMonth, onSelect = onSelectMonth)
        OutlinedButton(
            onClick = onImportSms,
            enabled = !smsImporting,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
        ) {
            if (smsImporting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp
                )
                Spacer(Modifier.width(8.dp))
                Text("Importing…")
            } else {
                Text("Import SMS for ${Format.monthLabel(selectedMonth)}")
            }
        }
        Text(
            "Imports bank alerts from your inbox that fall inside the selected salary cycle. Reading the inbox requires an additional permission.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp)
        )
        smsStatus?.let { message ->
            StatusBanner(
                message = message,
                isError = smsStatusFailed,
                modifier = Modifier.padding(top = 8.dp),
                actionLabel = if (!smsStatusFailed) "Review transactions" else null,
                onAction = if (!smsStatusFailed) onReviewSms else null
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
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onExportBackup,
                enabled = !backupBusy,
                modifier = Modifier.weight(1f)
            ) { Text("Export backup") }
            OutlinedButton(
                onClick = onRestoreBackup,
                enabled = !backupBusy,
                modifier = Modifier.weight(1f)
            ) { Text("Restore backup") }
        }
        if (backupBusy) {
            Row(
                modifier = Modifier.padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "Working…",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        backupMessage?.let { message ->
            StatusBanner(
                message = message,
                isError = backupFailed,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        HorizontalDivider(Modifier.padding(vertical = 24.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Duplicate check", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            TextButton(onClick = { showDuplicateCheck = !showDuplicateCheck }) {
                Text(
                    when {
                        showDuplicateCheck -> "Hide"
                        duplicateCandidates.isNotEmpty() -> "Review (${duplicateCandidates.size})"
                        else -> "Review"
                    }
                )
            }
        }
        Text(
            "Suspected duplicates are never deleted automatically. Hiding a duplicate excludes it from totals while preserving both records; you can restore it at any time.",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp)
        )
        if (showDuplicateCheck) {
            if (duplicateCandidates.isEmpty()) {
                Text(
                    "No suspected duplicates found among active transactions.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            } else {
                duplicateCandidates.forEach { candidate ->
                    DuplicateCandidateCard(candidate = candidate, onMarkDuplicate = onMarkDuplicate)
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
                                "${Format.dateTime(hidden.date)} · ${AccountLabels.display(hidden)}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(onClick = { onRestoreDuplicate(hidden) }) { Text("Restore") }
                    }
                }
            }
            if (duplicateEvents.isNotEmpty()) {
                TextButton(
                    onClick = { showAuditLog = !showAuditLog },
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    Text(
                        if (showAuditLog) {
                            "Hide detection log"
                        } else {
                            "Detection log (${duplicateEvents.size})"
                        }
                    )
                }
                if (showAuditLog) {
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
            }
        }

        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun SectionLabel(text: String, top: androidx.compose.ui.unit.Dp) {
    Text(
        text,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = top, bottom = 4.dp)
    )
}

@Composable
private fun AccountIdentityRow(
    label: String,
    summary: AccountSummary?,
    isCard: Boolean,
    monthLabel: String,
    onClick: () -> Unit
) {
    val count = summary?.transactionCount ?: 0
    val subtitle = when {
        summary == null || count == 0 -> "No activity in $monthLabel"
        isCard -> {
            val outstanding = summary.card?.outstanding ?: 0.0
            "Outstanding ${Format.inr(outstanding)} · ${transactionCountLabel(count)}"
        }
        else -> "Spent ${Format.inr(summary.spending)} · ${transactionCountLabel(count)}"
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clickable(onClick = onClick),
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
                color = if (isCard) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                },
                shape = CircleShape
            ) {
                Icon(
                    imageVector = if (isCard) Icons.Filled.CreditCard else Icons.Filled.AccountBalance,
                    contentDescription = null,
                    tint = if (isCard) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
                    modifier = Modifier
                        .padding(9.dp)
                        .size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(label, fontWeight = FontWeight.SemiBold)
                Text(
                    subtitle,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                Icons.Filled.ChevronRight,
                contentDescription = "Open $label",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DuplicateCandidateCard(
    candidate: DuplicateCandidate,
    onMarkDuplicate: (DuplicateCandidate) -> Unit
) {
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
                "${AccountLabels.display(candidate.original)} · ${candidate.original.category}",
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
                "${AccountLabels.display(candidate.duplicate)} · ${friendlyDuplicateReason(candidate.reason)}",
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

@Composable
private fun AccountCard(account: Account) {
    val isCard = account.type.contains("credit", ignoreCase = true)
    Card(
        modifier = Modifier.fillMaxWidth(),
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
                    imageVector = if (isCard) Icons.Filled.CreditCard else Icons.Filled.AccountBalance,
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

private fun transactionCountLabel(count: Int): String =
    if (count == 1) "1 transaction" else "$count transactions"

private fun friendlyDuplicateReason(reason: String): String {
    val lower = reason.lowercase()
    return when {
        "canonical" in lower || "fingerprint" in lower -> "Same transaction details"
        "reference" in lower -> "Same payment reference"
        "near-duplicate" in lower || "similar" in lower -> "Similar wording and amount"
        "text" in lower -> "Matching message content"
        else -> "Looks like an existing transaction"
    }
}

private fun hasSmsPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) ==
        PackageManager.PERMISSION_GRANTED
