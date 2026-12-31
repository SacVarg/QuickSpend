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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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

    var name by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf(ACCOUNT_TYPES.first()) }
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
            .padding(horizontal = SpendSpacing.lg)
    ) {
        Text(
            "Accounts & cards",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier
                .padding(top = SpendSpacing.sm)
                .semantics { heading() }
        )

        if (bankFilterLabels.isEmpty() && cardFilterLabels.isEmpty()) {
            EmptyState(
                title = "No accounts or cards yet",
                subtitle = "Add an expense or import bank SMS to see them here.",
                icon = Icons.Filled.AccountBalance,
                actionLabel = "Import SMS",
                onAction = onImportSms
            )
        } else {
            if (bankFilterLabels.isNotEmpty()) {
                SectionLabel("Bank accounts", top = SpendSpacing.md)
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
                SectionLabel("Credit cards", top = SpendSpacing.sm)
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
                .padding(top = SpendSpacing.lg),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Custom account labels",
                style = MaterialTheme.typography.labelMedium,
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
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (accounts.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(SpendSpacing.sm)) {
                accounts.forEach { account ->
                    AccountCard(account)
                }
            }
        }
        if (showAddAccount) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = SpendSpacing.md),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(
                    modifier = Modifier.padding(SpendSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(SpendSpacing.sm)
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Account name") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "Type",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(SpendSpacing.sm),
                        verticalArrangement = Arrangement.spacedBy(SpendSpacing.sm)
                    ) {
                        ACCOUNT_TYPES.forEach { option ->
                            FilterChip(
                                selected = option == type,
                                onClick = { type = option },
                                label = { Text(option, style = MaterialTheme.typography.labelMedium) }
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
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) { Text("Add account") }
                }
            }
        }

        HorizontalDivider(
            Modifier.padding(vertical = SpendSpacing.xxl),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
        )

        Text(
            "SMS detection",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() }
        )
        Text(
            if (smsGranted) {
                "New-alert detection is enabled. Incoming debits, credits and salary are parsed on-device. Bank formats vary, so review imported entries."
            } else {
                "Grant SMS permission to auto-import alerts. Messages are processed on your device and never uploaded."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = SpendSpacing.xs + SpendSpacing.xxs)
        )
        if (!smsGranted) {
            Button(
                onClick = {
                    smsPermissionLauncher.launch(arrayOf(Manifest.permission.RECEIVE_SMS))
                },
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = SpendSpacing.md)
                    .height(48.dp)
            ) { Text("Enable new SMS detection") }
        }
        Text(
            "Import month",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = SpendSpacing.lg)
        )
        MonthSelector(selected = selectedMonth, onSelect = onSelectMonth)
        OutlinedButton(
            onClick = onImportSms,
            enabled = !smsImporting,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = SpendSpacing.xs + SpendSpacing.xxs)
                .height(48.dp)
        ) {
            if (smsImporting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp
                )
                Spacer(Modifier.width(SpendSpacing.sm))
                Text("Importing…")
            } else {
                Text("Import SMS for ${Format.monthLabel(selectedMonth)}")
            }
        }
        Text(
            "Imports bank alerts from your inbox that fall inside the selected salary cycle. Reading the inbox requires an additional permission.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = SpendSpacing.sm)
        )
        smsStatus?.let { message ->
            StatusBanner(
                message = message,
                isError = smsStatusFailed,
                modifier = Modifier.padding(top = SpendSpacing.sm),
                actionLabel = if (!smsStatusFailed) "Review transactions" else null,
                onAction = if (!smsStatusFailed) onReviewSms else null
            )
        }

        HorizontalDivider(
            Modifier.padding(vertical = SpendSpacing.xxl),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
        )

        Text(
            "Backup & restore",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() }
        )
        Text(
            "Export transactions, accounts and budgets to a JSON file, or restore from a previous QuickSpend backup. Restoring replaces current data.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = SpendSpacing.xs + SpendSpacing.xxs)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = SpendSpacing.md),
            horizontalArrangement = Arrangement.spacedBy(SpendSpacing.sm)
        ) {
            OutlinedButton(
                onClick = onExportBackup,
                enabled = !backupBusy,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) { Text("Export backup") }
            OutlinedButton(
                onClick = onRestoreBackup,
                enabled = !backupBusy,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) { Text("Restore backup") }
        }
        if (backupBusy) {
            BusyIndicator(
                message = "Working…",
                modifier = Modifier.padding(top = SpendSpacing.sm)
            )
        }
        backupMessage?.let { message ->
            StatusBanner(
                message = message,
                isError = backupFailed,
                modifier = Modifier.padding(top = SpendSpacing.sm)
            )
        }

        HorizontalDivider(
            Modifier.padding(vertical = SpendSpacing.xxl),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Duplicate check",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() }
            )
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
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = SpendSpacing.xs + SpendSpacing.xxs)
        )
        if (showDuplicateCheck) {
            if (duplicateCandidates.isEmpty()) {
                Text(
                    "No suspected duplicates found among active transactions.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = SpendSpacing.sm)
                )
            } else {
                duplicateCandidates.forEach { candidate ->
                    DuplicateCandidateCard(candidate = candidate, onMarkDuplicate = onMarkDuplicate)
                }
            }
            if (hiddenDuplicates.isNotEmpty()) {
                Text(
                    "Hidden duplicates (recoverable)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = SpendSpacing.lg)
                )
                hiddenDuplicates.forEach { hidden ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = SpendSpacing.sm),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${hidden.merchant} · ${Format.inr(hidden.amount)}",
                                style = MaterialTheme.typography.titleSmall.tabular()
                            )
                            Text(
                                "${Format.dateTime(hidden.date)} · ${AccountLabels.display(hidden)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(SpendSpacing.sm))
                        OutlinedButton(
                            onClick = { onRestoreDuplicate(hidden) },
                            shape = MaterialTheme.shapes.small
                        ) { Text("Restore") }
                    }
                }
            }
            if (duplicateEvents.isNotEmpty()) {
                TextButton(
                    onClick = { showAuditLog = !showAuditLog },
                    modifier = Modifier.padding(top = SpendSpacing.sm)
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
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = SpendSpacing.xs)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(SpendSpacing.xxxl))
    }
}

@Composable
private fun SectionLabel(text: String, top: androidx.compose.ui.unit.Dp) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .padding(top = top, bottom = SpendSpacing.xs)
            .semantics { heading() }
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
            .padding(bottom = SpendSpacing.sm)
            .clip(MaterialTheme.shapes.medium)
            .clickable(
                role = Role.Button,
                onClickLabel = "View transactions for $label",
                onClick = onClick
            ),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(SpendSpacing.md + SpendSpacing.xxs),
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
            Spacer(Modifier.width(SpendSpacing.md))
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.titleSmall)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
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
            .padding(top = SpendSpacing.md),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(Modifier.padding(SpendSpacing.md)) {
            Text(
                "Keep original",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.secondary
            )
            Text(
                "${candidate.original.merchant} · ${Format.inr(candidate.original.amount)} · ${Format.dateTime(candidate.original.date)}",
                style = MaterialTheme.typography.bodyMedium.tabular(),
                fontWeight = FontWeight.SemiBold
            )
            Text(
                "${AccountLabels.display(candidate.original)} · ${candidate.original.category}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(SpendSpacing.sm))
            Text(
                "Suspected duplicate",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.error
            )
            Text(
                "${candidate.duplicate.merchant} · ${Format.inr(candidate.duplicate.amount)} · ${Format.dateTime(candidate.duplicate.date)}",
                style = MaterialTheme.typography.bodyMedium.tabular(),
                fontWeight = FontWeight.SemiBold
            )
            Text(
                "${AccountLabels.display(candidate.duplicate)} · ${friendlyDuplicateReason(candidate.reason)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
                onClick = { onMarkDuplicate(candidate) },
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.padding(top = SpendSpacing.sm)
            ) { Text("Hide duplicate") }
        }
    }
}

@Composable
private fun AccountCard(account: Account) {
    val isCard = account.type.contains("credit", ignoreCase = true)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(SpendSpacing.md + SpendSpacing.xxs),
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
            Spacer(Modifier.width(SpendSpacing.md))
            Column {
                Text(account.name, style = MaterialTheme.typography.titleSmall)
                Text(
                    account.type,
                    style = MaterialTheme.typography.bodySmall,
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
