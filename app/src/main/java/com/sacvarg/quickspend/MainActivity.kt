package com.sacvarg.quickspend

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sacvarg.quickspend.ui.AccountsScreen
import com.sacvarg.quickspend.ui.ActivityScreen
import com.sacvarg.quickspend.ui.AddExpenseDialog
import com.sacvarg.quickspend.ui.CycleSummary
import com.sacvarg.quickspend.ui.EditBudgetDialog
import com.sacvarg.quickspend.ui.Format
import com.sacvarg.quickspend.ui.HomeScreen
import com.sacvarg.quickspend.ui.InsightsScreen
import com.sacvarg.quickspend.ui.QuickSpendTheme
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.util.Calendar

/** Bottom navigation destinations. */
enum class Page(val label: String, val icon: ImageVector, val selectedIcon: ImageVector) {
    HOME("Home", Icons.Outlined.Home, Icons.Filled.Home),
    ACTIVITY("Activity", Icons.Outlined.ReceiptLong, Icons.Filled.ReceiptLong),
    INSIGHTS("Insights", Icons.Outlined.BarChart, Icons.Filled.BarChart),
    ACCOUNTS("Accounts", Icons.Outlined.AccountBalanceWallet, Icons.Filled.AccountBalanceWallet);
}

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { QuickSpendApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickSpendApp() {
    QuickSpendTheme {
        val context = LocalContext.current
        val dao = remember { SpendDb.get(context).dao() }
        val scope = rememberCoroutineScope()
        val allExpenses by dao.all().collectAsStateWithLifecycle(emptyList())
        val accounts by dao.accounts().collectAsStateWithLifecycle(emptyList())
        val hiddenDuplicates by dao.hiddenDuplicates().collectAsStateWithLifecycle(emptyList())
        val duplicateEvents by dao.duplicateEvents().collectAsStateWithLifecycle(emptyList())

        val accountOptions = remember(accounts, allExpenses) {
            (accounts.map { it.name } +
                listOf("Savings Account", "Current Account", "Credit Card", "Unknown Account") +
                allExpenses.map { it.account }).distinct()
        }
        val cards = remember(allExpenses, accounts) {
            AccountLedger.cardIdentities(allExpenses, accounts)
        }
        val accountFilters = remember(allExpenses, cards) {
            AccountLedger.filtersFor(allExpenses, cards)
        }
        val duplicateCandidates = remember(allExpenses) {
            DuplicateDetector.findExistingDuplicates(allExpenses)
        }

        var page by remember { mutableStateOf(Page.HOME) }
        var showAddDialog by remember { mutableStateOf(false) }
        var showBudgetDialog by remember { mutableStateOf(false) }
        var selectedMonth by remember { mutableStateOf(YearMonth.now()) }

        val monthKey = selectedMonth.toString()
        var savedBudget by remember(monthKey) { mutableStateOf<Double?>(null) }
        LaunchedEffect(monthKey) { savedBudget = dao.budget(monthKey)?.amount }
        val budgetAmount = savedBudget ?: DEFAULT_BUDGET

        val cycleRows = remember(allExpenses, monthKey) {
            allExpenses.filter { expense ->
                val cycle = expense.cycleMonth ?: if (normalizeKind(expense.kind) == KIND_SALARY) {
                    SalaryCycle.salaryCycleFor(expense.date)
                } else {
                    SalaryCycle.expenseCycleFor(expense.date)
                }
                cycle == monthKey
            }
        }
        val cycleExpenses = remember(cycleRows) {
            cycleRows.filter { normalizeKind(it.kind) == KIND_EXPENSE }
        }
        val cycleRefunds = remember(cycleRows) {
            cycleRows.filter {
                val kind = normalizeKind(it.kind)
                kind == KIND_REFUND || kind == KIND_REVERSAL
            }
        }
        val summary = remember(cycleRows, cycleExpenses, cycleRefunds, selectedMonth, cards) {
            val previousMonth = selectedMonth.minusMonths(1)
            val expenses = cycleExpenses
            CycleSummary(
                month = selectedMonth,
                spent = expenses.sumOf { it.amount },
                refunds = cycleRefunds.sumOf { it.amount },
                salaryIncome = cycleRows
                    .filter { normalizeKind(it.kind) == KIND_SALARY }
                    .sumOf { it.amount },
                otherIncome = cycleRows
                    .filter { normalizeKind(it.kind) == KIND_INCOME }
                    .sumOf { it.amount },
                bankSpend = expenses
                    .filter { !AccountLabels.isCreditCard(it) }
                    .sumOf { it.amount },
                cardSpend = expenses
                    .filter { AccountLabels.isCreditCard(it) }
                    .sumOf { it.amount },
                repayments = AccountLedger.repaymentEvents(cycleRows, cards)
                    .sumOf { it.amount },
                expectedSalaryDate = Format.date(
                    SalaryCycle.lastWorkingDay(previousMonth.year, previousMonth.monthValue - 1)
                )
            )
        }

        var backupMessage by remember { mutableStateOf<String?>(null) }
        var backupFailed by remember { mutableStateOf(false) }
        val exportBackup = rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/json")
        ) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                try {
                    val json = BackupManager.export(dao)
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                        it.write(json)
                    } ?: error("Could not open the selected file")
                    backupMessage = "Backup exported"
                    backupFailed = false
                } catch (e: Exception) {
                    backupMessage = "Backup export failed"
                    backupFailed = true
                }
            }
        }
        val importBackup = rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocument()
        ) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                try {
                    val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                        it.readText()
                    } ?: error("Could not read the selected file")
                    BackupManager.restore(dao, json)
                    backupMessage = "Backup restored"
                    backupFailed = false
                } catch (e: Exception) {
                    backupMessage = "Restore failed: invalid backup"
                    backupFailed = true
                }
            }
        }

        var smsStatus by remember { mutableStateOf<String?>(null) }
        var smsStatusFailed by remember { mutableStateOf(false) }
        val importMonth = remember(selectedMonth) {
            Calendar.getInstance().apply {
                set(selectedMonth.year, selectedMonth.monthValue - 1, 1, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }
        }
        val importSmsHistory = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) {
                val month = importMonth
                val label = Format.monthLabel(selectedMonth)
                scope.launch {
                    try {
                        val count = SmsHistoryImporter.importCycle(context, dao, month)
                        smsStatus = "Imported $count new SMS transactions for $label"
                        smsStatusFailed = false
                    } catch (e: Exception) {
                        smsStatus = "SMS import failed"
                        smsStatusFailed = true
                    }
                }
            } else {
                smsStatus = "SMS reading permission was not granted"
                smsStatusFailed = true
            }
        }

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            "QuickSpend",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 20.sp
                        )
                    },
                    actions = {
                        Text(
                            "₹ INR",
                            modifier = Modifier.padding(end = 16.dp),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                )
            },
            bottomBar = {
                NavigationBar {
                    Page.entries.forEach { destination ->
                        NavigationBarItem(
                            selected = page == destination,
                            onClick = { page = destination },
                            icon = {
                                Icon(
                                    imageVector = if (page == destination) {
                                        destination.selectedIcon
                                    } else {
                                        destination.icon
                                    },
                                    contentDescription = destination.label
                                )
                            },
                            label = { Text(destination.label) }
                        )
                    }
                }
            },
            floatingActionButton = {
                if (page != Page.ACCOUNTS) {
                    FloatingActionButton(
                        onClick = { showAddDialog = true },
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Add expense")
                    }
                }
            }
        ) { innerPadding ->
            Column(
                Modifier
                    .padding(innerPadding)
                    .fillMaxSize()
            ) {
                when (page) {
                    Page.HOME -> HomeScreen(
                        expenses = cycleRows,
                        summary = summary,
                        budget = budgetAmount,
                        accountOptions = accountOptions,
                        cardOptions = cards,
                        onSelectMonth = { selectedMonth = it },
                        onEditBudget = { showBudgetDialog = true },
                        onViewAll = { page = Page.ACTIVITY },
                        onUpdate = { expense -> scope.launch { dao.update(expense) } },
                        onDelete = { expense -> scope.launch { dao.delete(expense) } }
                    )
                    Page.ACTIVITY -> ActivityScreen(
                        rows = cycleRows,
                        filters = accountFilters,
                        cards = cards,
                        selectedMonth = selectedMonth,
                        accountOptions = accountOptions,
                        onSelectMonth = { selectedMonth = it },
                        onUpdate = { expense -> scope.launch { dao.update(expense) } },
                        onDelete = { expense -> scope.launch { dao.delete(expense) } }
                    )
                    Page.INSIGHTS -> InsightsScreen(
                        summary = summary,
                        monthExpenses = cycleExpenses,
                        onSelectMonth = { selectedMonth = it }
                    )
                    Page.ACCOUNTS -> AccountsScreen(
                        accounts = accounts,
                        monthLabel = Format.monthLabel(selectedMonth),
                        smsStatus = smsStatus,
                        smsStatusFailed = smsStatusFailed,
                        onAddAccount = { name, type ->
                            scope.launch { dao.saveAccount(Account(name, type)) }
                        },
                        onImportSms = {
                            importSmsHistory.launch(Manifest.permission.READ_SMS)
                        },
                        onExportBackup = { exportBackup.launch("QuickSpend-backup.json") },
                        onRestoreBackup = {
                            importBackup.launch(arrayOf("application/json", "text/*"))
                        },
                        backupMessage = backupMessage,
                        backupFailed = backupFailed,
                        duplicateCandidates = duplicateCandidates,
                        hiddenDuplicates = hiddenDuplicates,
                        duplicateEvents = duplicateEvents,
                        onMarkDuplicate = { candidate ->
                            scope.launch {
                                dao.markDuplicate(candidate.duplicate.id, candidate.original.id)
                                dao.addDuplicateEvent(
                                    DuplicateEvent(
                                        existingExpenseId = candidate.original.id,
                                        incomingFingerprint = candidate.duplicate.fingerprint
                                            ?: "manual-hide-${candidate.duplicate.id}",
                                        existingFingerprint = candidate.original.fingerprint,
                                        reason = candidate.reason,
                                        smsBody = candidate.duplicate.originalSms,
                                        action = "HIDDEN_BY_USER"
                                    )
                                )
                            }
                        },
                        onRestoreDuplicate = { hidden ->
                            scope.launch {
                                dao.restoreDuplicate(hidden.id)
                                dao.addDuplicateEvent(
                                    DuplicateEvent(
                                        existingExpenseId = hidden.duplicateOfId,
                                        incomingFingerprint = hidden.fingerprint
                                            ?: "manual-restore-${hidden.id}",
                                        reason = "restored by user",
                                        smsBody = hidden.originalSms,
                                        action = "RESTORED_BY_USER"
                                    )
                                )
                            }
                        }
                    )
                }
            }
        }

        if (showAddDialog) {
            AddExpenseDialog(
                accountOptions = accountOptions,
                onDismiss = { showAddDialog = false },
                onSave = { amount, merchant, category, account ->
                    scope.launch {
                        val accountType = when {
                            AccountLabels.isCreditCard(account, null) -> ACCOUNT_CREDIT_CARD
                            account.contains("current", true) -> ACCOUNT_CURRENT
                            account.contains("savings", true) ||
                                account.contains("bank", true) -> ACCOUNT_SAVINGS
                            else -> ACCOUNT_UNKNOWN
                        }
                        dao.add(
                            Expense(
                                amount = amount,
                                merchant = merchant,
                                category = category,
                                account = account,
                                accountType = accountType
                            )
                        )
                    }
                    showAddDialog = false
                }
            )
        }
        if (showBudgetDialog) {
            EditBudgetDialog(
                current = budgetAmount,
                onDismiss = { showBudgetDialog = false },
                onSave = { value ->
                    scope.launch { dao.saveBudget(Budget(monthKey, value)) }
                    savedBudget = value
                    showBudgetDialog = false
                }
            )
        }
    }
}
