package com.sacvarg.quickspend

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
import com.sacvarg.quickspend.ui.EditBudgetDialog
import com.sacvarg.quickspend.ui.Format
import com.sacvarg.quickspend.ui.HomeScreen
import com.sacvarg.quickspend.ui.InsightsScreen
import com.sacvarg.quickspend.ui.QuickSpendTheme
import kotlinx.coroutines.launch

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
        val accountOptions = remember(accounts) {
            (accounts.map { it.name } + listOf("Savings Account", "Credit Card")).distinct()
        }

        var page by remember { mutableStateOf(Page.HOME) }
        var showAddDialog by remember { mutableStateOf(false) }
        var showBudgetDialog by remember { mutableStateOf(false) }

        val monthKey = remember { Format.currentMonthKey() }
        val monthStart = remember { Format.monthStart() }
        var savedBudget by remember { mutableStateOf<Double?>(null) }
        LaunchedEffect(monthKey) { savedBudget = dao.budget(monthKey)?.amount }
        val budgetAmount = savedBudget ?: DEFAULT_BUDGET

        val monthExpenses = remember(allExpenses, monthStart) {
            allExpenses.filter { it.date >= monthStart }
        }
        val monthSpend = remember(monthExpenses) { monthExpenses.sumOf { it.amount } }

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
                        expenses = allExpenses,
                        monthSpend = monthSpend,
                        budget = budgetAmount,
                        accountOptions = accountOptions,
                        onEditBudget = { showBudgetDialog = true },
                        onViewAll = { page = Page.ACTIVITY },
                        onUpdate = { expense -> scope.launch { dao.update(expense) } },
                        onDelete = { expense -> scope.launch { dao.delete(expense) } }
                    )
                    Page.ACTIVITY -> ActivityScreen(
                        expenses = allExpenses,
                        accountOptions = accountOptions,
                        onUpdate = { expense -> scope.launch { dao.update(expense) } },
                        onDelete = { expense -> scope.launch { dao.delete(expense) } }
                    )
                    Page.INSIGHTS -> InsightsScreen(monthExpenses)
                    Page.ACCOUNTS -> AccountsScreen(
                        accounts = accounts,
                        onAddAccount = { name, type ->
                            scope.launch { dao.saveAccount(Account(name, type)) }
                        },
                        onExportBackup = { exportBackup.launch("QuickSpend-backup.json") },
                        onRestoreBackup = {
                            importBackup.launch(arrayOf("application/json", "text/*"))
                        },
                        backupMessage = backupMessage,
                        backupFailed = backupFailed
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
                        dao.add(
                            Expense(
                                amount = amount,
                                merchant = merchant,
                                category = category,
                                account = account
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
