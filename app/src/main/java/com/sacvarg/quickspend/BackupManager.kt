package com.sacvarg.quickspend

import org.json.JSONArray
import org.json.JSONObject

/** Exports and restores the full dataset as a user-managed JSON file. */
object BackupManager {

    private const val BACKUP_FORMAT = "quickspend-backup"
    private const val BACKUP_VERSION = 1
    private val VALID_KINDS = setOf(KIND_EXPENSE, KIND_SALARY, KIND_INCOME, KIND_CARD_PAYMENT)

    suspend fun export(dao: SpendDao): String {
        val root = JSONObject()
            .put("format", BACKUP_FORMAT)
            .put("version", BACKUP_VERSION)

        val transactions = JSONArray()
        dao.snapshot().forEach { expense ->
            val item = JSONObject()
                .put("amount", expense.amount)
                .put("merchant", expense.merchant)
                .put("category", expense.category)
                .put("account", expense.account)
                .put("date", expense.date)
                .put("note", expense.note)
                .put("source", expense.source)
                .put("kind", expense.kind)
            // Preserve SMS fingerprints so restored entries still block duplicate imports.
            expense.fingerprint?.let { item.put("fingerprint", it) }
            expense.cycleMonth?.let { item.put("cycleMonth", it) }
            transactions.put(item)
        }

        val accounts = JSONArray()
        dao.accountSnapshot().forEach { account ->
            accounts.put(
                JSONObject()
                    .put("name", account.name)
                    .put("type", account.type)
                    .put("balance", account.balance)
            )
        }

        val budgets = JSONArray()
        dao.budgetSnapshot().forEach { budget ->
            budgets.put(
                JSONObject()
                    .put("month", budget.month)
                    .put("amount", budget.amount)
            )
        }

        root.put("transactions", transactions)
        root.put("accounts", accounts)
        root.put("budgets", budgets)
        return root.toString(2)
    }

    suspend fun restore(dao: SpendDao, json: String) {
        val root = JSONObject(json)
        require(root.optString("format") == BACKUP_FORMAT) { "This is not a QuickSpend backup" }

        val transactionArray = root.optJSONArray("transactions")
            ?: error("Backup is missing its transaction list")

        val expenses = buildList {
            for (i in 0 until transactionArray.length()) {
                val item = transactionArray.getJSONObject(i)
                val amount = item.getDouble("amount")
                require(amount > 0) { "Backup contains an invalid transaction" }
                val fingerprint = item.optString("fingerprint", "").takeIf { it.isNotBlank() }
                val cycleMonth = item.optString("cycleMonth", "")
                    .takeIf { it.length == 7 && it[4] == '-' }
                val kind = item.optString("kind", KIND_EXPENSE)
                    .takeIf { it in VALID_KINDS } ?: KIND_EXPENSE
                add(
                    Expense(
                        amount = amount,
                        merchant = item.optString("merchant", "Expense"),
                        category = item.optString("category", "Other"),
                        account = item.optString("account", "Bank Account"),
                        date = item.optLong("date", System.currentTimeMillis()),
                        note = item.optString("note", ""),
                        source = item.optString("source", SOURCE_MANUAL),
                        fingerprint = fingerprint,
                        kind = kind,
                        cycleMonth = cycleMonth
                    )
                )
            }
        }

        val accountArray = root.optJSONArray("accounts") ?: JSONArray()
        val accounts = buildList {
            for (i in 0 until accountArray.length()) {
                val item = accountArray.getJSONObject(i)
                val name = item.optString("name")
                if (name.isNotBlank()) {
                    add(
                        Account(
                            name = name,
                            type = item.optString("type", "Other"),
                            balance = item.optDouble("balance", 0.0)
                        )
                    )
                }
            }
        }

        val budgetArray = root.optJSONArray("budgets") ?: JSONArray()
        val budgets = buildList {
            for (i in 0 until budgetArray.length()) {
                val item = budgetArray.getJSONObject(i)
                val month = item.optString("month")
                val amount = item.optDouble("amount", 0.0)
                if (month.length == 7 && month[4] == '-' && amount > 0) add(Budget(month, amount))
            }
        }

        dao.replaceAllData(expenses, accounts, budgets)
    }
}
