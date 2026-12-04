package com.sacvarg.quickspend

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

private val ink=Color(0xFF17221F); private val mint=Color(0xFFB9F2D0); private val bg=Color(0xFFF5F7F5)
class MainActivity:ComponentActivity(){override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);setContent{QuickSpend()}}}
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun QuickSpend(){
 val ctx=androidx.compose.ui.platform.LocalContext.current; val dao=remember{SpendDb.get(ctx).dao()}; val rows by dao.all().collectAsStateWithLifecycle(emptyList()); val accounts by dao.accounts().collectAsStateWithLifecycle(emptyList()); val accountOptions=(accounts.map{it.name}+listOf("Savings Account","Credit Card")).distinct(); val scope=rememberCoroutineScope()
 var page by remember{mutableStateOf("Home")}; var add by remember{mutableStateOf(false)}; var budgetDialog by remember{mutableStateOf(false)}; var amount by remember{mutableStateOf("")}; var merchant by remember{mutableStateOf("")}; var formError by remember{mutableStateOf("")}; var cat by remember{mutableStateOf("Food")}; var account by remember{mutableStateOf("Savings Account")}; var budget by remember{mutableStateOf("15000")}
 var selectedMonth by remember { mutableStateOf(Calendar.getInstance().apply { set(Calendar.DAY_OF_MONTH, 1) }) }
 val monthKey=SimpleDateFormat("yyyy-MM",Locale.US).format(selectedMonth.time)
 val monthLabel=SimpleDateFormat("MMMM yyyy",Locale.getDefault()).format(selectedMonth.time)
 val previousMonth=(selectedMonth.clone() as Calendar).apply{add(Calendar.MONTH,-1)}
 val expectedSalaryDate=SimpleDateFormat("dd MMM yyyy",Locale.getDefault()).format(Date(SalaryCycle.lastWorkingDay(previousMonth.get(Calendar.YEAR),previousMonth.get(Calendar.MONTH))))
 LaunchedEffect(monthKey){dao.budget(monthKey)?.let{budget=it.amount.toString()}}
 var backupStatus by remember{mutableStateOf("")}
 val exportBackup=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){uri->if(uri!=null)scope.launch{try{ctx.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use{it.write(BackupManager.export(dao))};backupStatus="Backup exported"}catch(e:Exception){backupStatus="Backup export failed"}}}
 val importBackup=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null)scope.launch{try{val json=ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use{it.readText()}?:error("Cannot read selected file");BackupManager.restore(dao,json);backupStatus="Backup restored"}catch(e:Exception){backupStatus="Restore failed: invalid backup"}}}
 val sms=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()){}
 val historySms=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->if(granted)scope.launch{try{val count=SmsHistoryImporter.importCycle(ctx,dao,selectedMonth);backupStatus="Imported $count SMS transactions for $monthLabel"}catch(e:Exception){backupStatus="SMS import failed"}}else backupStatus="SMS reading permission was not granted"}
 val cycleRows=rows.filter{(it.cycleMonth ?: if(it.kind=="SALARY") SalaryCycle.salaryCycleFor(it.date) else SalaryCycle.expenseCycleFor(it.date))==monthKey}
 val expenses=cycleRows.filter{it.kind=="EXPENSE"}
 val spent=expenses.sumOf{it.amount}
 val salaryIncome=cycleRows.filter{it.kind=="SALARY"}.sumOf{it.amount}
 val otherIncome=cycleRows.filter{it.kind=="INCOME"}.sumOf{it.amount}
 val bankSpent=expenses.filter{!it.account.contains("credit",true)}.sumOf{it.amount}
 val cardSpent=expenses.filter{it.account.contains("credit",true)}.sumOf{it.amount}
 val fmt:(Double)->String={java.text.NumberFormat.getCurrencyInstance(Locale("en","IN")).format(it)}
 MaterialTheme(colorScheme=lightColorScheme(primary=ink,secondary=Color(0xFF34845D),background=bg,surface=Color.White)){
 Scaffold(containerColor=bg,topBar={TopAppBar(title={Text("QuickSpend",fontWeight=FontWeight.ExtraBold)},actions={Text("₹ INR",Modifier.padding(end=16.dp),fontWeight=FontWeight.Bold)})},bottomBar={NavigationBar{listOf("Home","Activity","Insights","Accounts").forEach{p->NavigationBarItem(selected=page==p,onClick={page=p},icon={Icon(when(p){"Home"->Icons.Default.Home;"Activity"->Icons.Default.ReceiptLong;"Insights"->Icons.Default.BarChart;else->Icons.Default.AccountBalanceWallet},null)},label={Text(p)})}}},floatingActionButton={if(page!="Accounts")FloatingActionButton(onClick={add=true},containerColor=mint){Icon(Icons.Default.Add,null)}}){padding->
 Column(Modifier.padding(padding).fillMaxSize().padding(horizontal=16.dp)){
 when(page){
 "Home"->{MonthSelector(selectedMonth,{selectedMonth=it});Spacer(Modifier.height(12.dp));Card(colors=CardDefaults.cardColors(containerColor=ink),shape=RoundedCornerShape(24.dp),modifier=Modifier.fillMaxWidth()){Column(Modifier.padding(22.dp)){Text("SPENT IN $monthLabel",color=Color.LightGray,fontSize=11.sp,fontWeight=FontWeight.Bold);Text(fmt(spent),color=Color.White,fontSize=32.sp,fontWeight=FontWeight.Bold);Spacer(Modifier.height(16.dp));Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("Monthly budget",color=Color.LightGray);Text(fmt(budget.toDoubleOrNull()?:15000.0),color=mint)};LinearProgressIndicator(progress={(spent/(budget.toDoubleOrNull()?:15000.0).coerceAtLeast(1.0)).toFloat().coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth().padding(top=8.dp),color=mint,trackColor=Color.DarkGray);Text("Remaining: "+fmt(((budget.toDoubleOrNull()?:15000.0)-spent).coerceAtLeast(0.0)),color=mint,modifier=Modifier.padding(top=8.dp));Text("Salary received: "+fmt(salaryIncome),color=Color.White,modifier=Modifier.padding(top=8.dp));Text("Additional credits: "+fmt(otherIncome),color=Color.White,fontSize=12.sp,modifier=Modifier.padding(top=3.dp));Text("Expected salary date: $expectedSalaryDate (last weekday)",color=Color.LightGray,fontSize=12.sp,modifier=Modifier.padding(top=3.dp));Text("Spent from bank: "+fmt(bankSpent)+"  ·  Card purchases: "+fmt(cardSpent),color=Color.LightGray,fontSize=12.sp,modifier=Modifier.padding(top=4.dp))}};Row(Modifier.fillMaxWidth().padding(vertical=18.dp),horizontalArrangement=Arrangement.SpaceBetween){Text("Recent transactions",fontSize=18.sp,fontWeight=FontWeight.Bold);Text("Edit budget",color=Color(0xFF34845D),modifier=Modifier.clickable{budgetDialog=true})};Rows(rows.take(6),fmt,onUpdate={e->scope.launch{dao.update(e)}},onDelete={e->scope.launch{dao.delete(e)}})}
 "Activity"->{Text("All transactions",fontSize=22.sp,fontWeight=FontWeight.Bold,modifier=Modifier.padding(vertical=16.dp));Rows(rows,fmt,onUpdate={e->scope.launch{dao.update(e)}},onDelete={e->scope.launch{dao.delete(e)}})}
 "Insights"->{MonthSelector(selectedMonth,{selectedMonth=it});Text("Spending breakdown · $monthLabel",fontSize=20.sp,fontWeight=FontWeight.Bold,modifier=Modifier.padding(vertical=12.dp));Text("Salary received: "+fmt(salaryIncome)+"  ·  Other income: "+fmt(otherIncome),fontSize=13.sp,color=Color.Gray);Text("Bank spending: "+fmt(bankSpent)+"  ·  Credit-card purchases: "+fmt(cardSpent),fontSize=13.sp,color=Color.Gray,modifier=Modifier.padding(top=4.dp,bottom=10.dp));val groups=expenses.groupBy{it.category}.mapValues{it.value.sumOf{e->e.amount}}.toList().sortedByDescending{it.second};if(groups.isEmpty())Text("Add expenses to see your spending insights",color=Color.Gray);groups.forEach{(name,value)->Column(Modifier.fillMaxWidth().padding(vertical=9.dp)){Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(name,fontWeight=FontWeight.SemiBold);Text(fmt(value))};LinearProgressIndicator(progress={(value/(spent.takeIf{it>0}?:1.0)).toFloat().coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth().padding(top=6.dp))}}
 Text("By account",fontSize=18.sp,fontWeight=FontWeight.Bold,modifier=Modifier.padding(top=18.dp,bottom=8.dp))
 expenses.groupBy{it.account}.mapValues{it.value.sumOf{e->e.amount}}.toList().sortedByDescending{it.second}.forEach{(name,value)->Row(Modifier.fillMaxWidth().padding(vertical=6.dp),horizontalArrangement=Arrangement.SpaceBetween){Text(name);Text(fmt(value),fontWeight=FontWeight.SemiBold)}}
 }
 else->{Text("Accounts",fontSize=22.sp,fontWeight=FontWeight.Bold,modifier=Modifier.padding(vertical=16.dp));accounts.forEach{ListItem(headlineContent={Text(it.name)},supportingContent={Text(it.type)},leadingContent={Icon(Icons.Default.AccountBalance,null)})};var name by remember{mutableStateOf("")};var type by remember{mutableStateOf("Savings")};OutlinedTextField(name,{name=it},label={Text("Account name")},modifier=Modifier.fillMaxWidth());OutlinedTextField(type,{type=it},label={Text("Type (Savings / Credit Card)")},modifier=Modifier.fillMaxWidth());Button(onClick={if(name.isNotBlank())scope.launch{dao.saveAccount(Account(name,type));name=""}},enabled=name.isNotBlank()){Text("Add account")};Divider(Modifier.padding(vertical=12.dp));Text("Automatic SMS detection",fontWeight=FontWeight.Bold);Text("Transaction alerts are parsed on-device after you grant permission. Bank message formats vary, so review imported entries for accuracy.",fontSize=13.sp,color=Color.Gray);Button(onClick={sms.launch(arrayOf(Manifest.permission.RECEIVE_SMS))}){Text("Enable new SMS detection")}
 Button(onClick={historySms.launch(Manifest.permission.READ_SMS)}){Text("Import SMS for $monthLabel")}
 Divider(Modifier.padding(vertical=12.dp))
 Text("Backup & restore",fontWeight=FontWeight.Bold)
 Text("Export transactions and account labels to JSON, or restore a previous QuickSpend backup.",fontSize=13.sp,color=Color.Gray)
 Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){OutlinedButton(onClick={exportBackup.launch("QuickSpend-backup.json")}){Text("Export backup")};OutlinedButton(onClick={importBackup.launch(arrayOf("application/json","text/*"))}){Text("Restore backup")}}
 if(backupStatus.isNotBlank())Text(backupStatus,fontSize=12.sp,color=Color(0xFF34845D))}
 }
 }
 }
 }
 if(add)AlertDialog(onDismissRequest={add=false},title={Text("Add expense")},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){OutlinedTextField(amount,{amount=it},label={Text("Amount (₹)")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal));OutlinedTextField(merchant,{merchant=it;formError=""},label={Text("Merchant / note")});if(formError.isNotBlank())Text(formError,color=Color.Red,fontSize=12.sp);Text("Category: $cat",Modifier.clickable{cat=listOf("Food","Groceries","Transport","Fuel","Shopping","Bills","Health","Entertainment","Travel","Education","Home","Personal Care","Fees & Charges","Other")[(listOf("Food","Groceries","Transport","Fuel","Shopping","Bills","Health","Entertainment","Travel","Education","Home","Personal Care","Fees & Charges","Other").indexOf(cat)+1)%6]});Text("Account: $account",Modifier.clickable{val i=accountOptions.indexOf(account);account=accountOptions[(i+1).mod(accountOptions.size)]})}},confirmButton={TextButton(onClick={val n=amount.toDoubleOrNull();if(n!=null&&n>0&&merchant.isNotBlank()){scope.launch{dao.add(Expense(amount=n,merchant=merchant.trim(),category=cat,account=account))};amount="";merchant="";formError="";add=false}else{formError="Enter a valid amount greater than zero and a description"}}){Text("Save")}},dismissButton={TextButton(onClick={add=false}){Text("Cancel")}})
 if(budgetDialog)AlertDialog(onDismissRequest={budgetDialog=false},title={Text("Monthly budget")},text={OutlinedTextField(budget,{budget=it},label={Text("INR budget")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal))},confirmButton={TextButton(onClick={val value=budget.toDoubleOrNull();if(value!=null&&value>0)scope.launch{dao.saveBudget(Budget(monthKey,value));budgetDialog=false}}){Text("Save")}})
}
@Composable
private fun MonthSelector(selected: Calendar, onChange: (Calendar) -> Unit) {
    val label = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(selected.time)
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        IconButton(onClick = { onChange((selected.clone() as Calendar).apply { add(Calendar.MONTH, -1) }) }) { Icon(Icons.Default.ChevronLeft, contentDescription = "Previous month") }
        Text(label, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        IconButton(onClick = { onChange((selected.clone() as Calendar).apply { add(Calendar.MONTH, 1) }) }) { Icon(Icons.Default.ChevronRight, contentDescription = "Next month") }
    }
}

@Composable
private fun Rows(
    rows: List<Expense>,
    fmt: (Double) -> String,
    onUpdate: (Expense) -> Unit,
    onDelete: (Expense) -> Unit
) {
    var editing by remember { mutableStateOf<Expense?>(null) }
    var deleting by remember { mutableStateOf<Expense?>(null) }

    editing?.let { current ->
        var amount by remember(current.id) { mutableStateOf(current.amount.toString()) }
        var merchant by remember(current.id) { mutableStateOf(current.merchant) }
        var category by remember(current.id) { mutableStateOf(current.category) }
        var account by remember(current.id) { mutableStateOf(current.account) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("Edit expense") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(amount, { amount = it }, label = { Text("Amount (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    OutlinedTextField(merchant, { merchant = it }, label = { Text("Merchant") })
                    OutlinedTextField(category, { category = it }, label = { Text("Category") })
                    OutlinedTextField(account, { account = it }, label = { Text("Paid from / account") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val value = amount.toDoubleOrNull()
                    if (value != null && value > 0 && merchant.isNotBlank() && category.isNotBlank() && account.isNotBlank()) {
                        onUpdate(current.copy(amount = value, merchant = merchant.trim(), category = category.trim(), account = account.trim()))
                        editing = null
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel") } }
        )
    }

    deleting?.let { current ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete expense?") },
            text = { Text("This removes ${current.merchant} from your transaction history.") },
            confirmButton = {
                TextButton(onClick = { onDelete(current); deleting = null }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } }
        )
    }

    if (rows.isEmpty()) {
        Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.Savings, null, tint = Color.Gray, modifier = Modifier.size(40.dp))
                Text("No expenses yet", fontWeight = FontWeight.Bold)
                Text("Add an expense to get started", color = Color.Gray, fontSize = 12.sp)
            }
        }
    } else {
        LazyColumn {
            items(rows) { expense ->
                ListItem(
                    headlineContent = { Text(expense.merchant, fontWeight = FontWeight.SemiBold) },
                    supportingContent = {
                        Text("${expense.category} · ${expense.account} · ${SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(expense.date))}", fontSize = 12.sp)
                    },
                    leadingContent = {
                        Surface(color = mint, shape = RoundedCornerShape(12.dp)) {
                            Icon(Icons.Default.Receipt, null, Modifier.padding(10.dp), tint = ink)
                        }
                    },
                    trailingContent = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(horizontalAlignment = Alignment.End) {
                                Text((if(expense.kind=="SALARY" || expense.kind=="INCOME") "+" else if(expense.kind=="CARD_PAYMENT") "↔ " else "−") + fmt(expense.amount), fontWeight = FontWeight.Bold)
                                if (expense.source == "SMS") Text("SMS", fontSize = 10.sp, color = Color(0xFF34845D)); if(expense.kind=="SALARY") Text("Salary",fontSize=10.sp,color=Color(0xFF34845D)); if(expense.kind=="CARD_PAYMENT") Text("Card payment",fontSize=10.sp,color=Color.Gray)
                            }
                            IconButton(onClick = { editing = expense }) { Icon(Icons.Default.Edit, contentDescription = "Edit expense") }
                            IconButton(onClick = { deleting = expense }) { Icon(Icons.Default.Delete, contentDescription = "Delete expense") }
                        }
                    }
                )
                Divider()
            }
        }
    }
}
