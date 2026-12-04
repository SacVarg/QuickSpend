package com.sacvarg.quickspend

import org.json.JSONArray
import org.json.JSONObject

object BackupManager {
 suspend fun export(dao:SpendDao):String {
  val root=JSONObject().put("format","quickspend-backup").put("version",1)
  val tx=JSONArray()
  dao.snapshot().forEach{e->tx.put(JSONObject().put("amount",e.amount).put("merchant",e.merchant).put("category",e.category).put("account",e.account).put("date",e.date).put("note",e.note).put("source",e.source))}
  val ac=JSONArray()
  dao.accountSnapshot().forEach{a->ac.put(JSONObject().put("name",a.name).put("type",a.type).put("balance",a.balance))}
  root.put("transactions",tx).put("accounts",ac)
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
    add(Expense(amount=amount,merchant=o.optString("merchant","Expense"),category=o.optString("category","Other"),account=o.optString("account","Bank Account"),date=o.optLong("date",System.currentTimeMillis()),note=o.optString("note",""),source="RESTORE"))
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
 }
}
