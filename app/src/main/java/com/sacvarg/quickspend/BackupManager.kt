package com.sacvarg.quickspend

import org.json.JSONArray
import org.json.JSONObject

object BackupManager {
 suspend fun export(dao:SpendDao):String {
  val root=JSONObject().put("format","quickspend-backup").put("version",1)
  val tx=JSONArray()
  dao.snapshot().forEach{e->tx.put(JSONObject().put("amount",e.amount).put("merchant",e.merchant).put("category",e.category).put("account",e.account).put("date",e.date).put("note",e.note).put("source",e.source).put("fingerprint",e.fingerprint).put("kind",e.kind).put("cycleMonth",e.cycleMonth))}
  val ac=JSONArray()
  dao.accountSnapshot().forEach{a->ac.put(JSONObject().put("name",a.name).put("type",a.type).put("balance",a.balance))}
  val budgets=JSONArray()
  dao.budgetSnapshot().forEach{b->budgets.put(JSONObject().put("month",b.month).put("amount",b.amount))}
  root.put("transactions",tx).put("accounts",ac).put("budgets",budgets)
  return root.toString(2)
 }
 suspend fun restore(dao:SpendDao,json:String) {
  val root=JSONObject(json)
  require(root.optString("format")=="quickspend-backup"){"This is not a QuickSpend backup"}
  val tx=root.getJSONArray("transactions")
  val expenses=buildList {
   for(i in 0 until tx.length()){
    val o=tx.getJSONObject(i); val amount=o.getDouble("amount")
    require(amount>0){"Backup contains an invalid transaction"}
    add(Expense(amount=amount,merchant=o.optString("merchant","Expense"),category=o.optString("category","Other"),account=o.optString("account","Bank Account"),date=o.optLong("date",System.currentTimeMillis()),note=o.optString("note",""),source=o.optString("source","RESTORE"),fingerprint=o.optString("fingerprint").takeIf{it.isNotBlank()},kind=o.optString("kind","EXPENSE"),cycleMonth=o.optString("cycleMonth").takeIf{it.isNotBlank()}))
   }
  }
  val ac=root.optJSONArray("accounts")?:JSONArray()
  val accounts=buildList {
   for(i in 0 until ac.length()){val o=ac.getJSONObject(i);val name=o.optString("name");if(name.isNotBlank())add(Account(name,o.optString("type","Other"),o.optDouble("balance",0.0)))}
  }
  dao.clearTransactions()
  dao.insertAll(expenses)
  dao.clearAccounts()
  accounts.forEach{dao.saveAccount(it)}
  val bs=root.optJSONArray("budgets")?:JSONArray()
  val restoredBudgets=buildList{for(i in 0 until bs.length()){val o=bs.getJSONObject(i);val month=o.optString("month");val amount=o.optDouble("amount");if(month.length==7 && month[4]=='-' && amount>0)add(Budget(month,amount))}}
  dao.clearBudgets()
  dao.insertBudgets(restoredBudgets)
 }
}
