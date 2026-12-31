package com.sacvarg.quickspend

import org.json.JSONArray
import org.json.JSONObject

/** Exports and restores the full dataset as a user-managed JSON file. */
object BackupManager {

    private const val BACKUP_FORMAT = "quickspend-backup"
    private const val BACKUP_VERSION = 2

    suspend fun export(dao: SpendDao): String {
        val root = JSONObject()
            .put("format", BACKUP_FORMAT)
            .put("version", BACKUP_VERSION)

        val transactions = JSONArray()
        dao.snapshot().forEach { expense ->
            val item = JSONObject()
                .put("id", expense.id)
                .put("amount", expense.amount)
                .put("merchant", expense.merchant)
                .put("category", expense.category)
                .put("account", expense.account)
                .put("date", expense.date)
                .put("note", expense.note)
                .put("source", expense.source)
                .put("kind", expense.kind)
                .put("accountType", expense.accountType)
                .put("manuallyEdited", expense.manuallyEdited)
            expense.fingerprint?.let { item.put("fingerprint", it) }
            expense.cycleMonth?.let { item.put("cycleMonth", it) }
            expense.reference?.let { item.put("reference", it) }
            expense.paymentMethod?.let { item.put("paymentMethod", it) }
            expense.bankName?.let { item.put("bankName", it) }
            expense.cardLast4?.let { item.put("cardLast4", it) }
            expense.accountLast4?.let { item.put("accountLast4", it) }
            expense.upiId?.let { item.put("upiId", it) }
            expense.originalSms?.let { item.put("originalSms", it) }
            expense.normalizedSms?.let { item.put("normalizedSms", it) }
            expense.balanceAfter?.let { item.put("balanceAfter", it) }
            expense.outstandingDue?.let { item.put("outstandingDue", it) }
            expense.targetAccount?.let { item.put("targetAccount", it) }
            expense.targetCardLast4?.let { item.put("targetCardLast4", it) }
            expense.duplicateOfId?.let { item.put("duplicateOfId", it) }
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

        val events = JSONArray()
        dao.duplicateEventSnapshot().forEach { event ->
            val item = JSONObject()
                .put("incomingFingerprint", event.incomingFingerprint)
                .put("reason", event.reason)
                .put("action", event.action)
                .put("createdAt", event.createdAt)
            if (event.id != 0L) item.put("id", event.id)
            event.existingExpenseId?.let { item.put("existingExpenseId", it) }
            event.existingFingerprint?.let { item.put("existingFingerprint", it) }
            event.smsBody?.let { item.put("smsBody", it) }
            events.put(item)
        }

        root.put("transactions", transactions)
        root.put("accounts", accounts)
        root.put("budgets", budgets)
        root.put("duplicateEvents", events)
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
                val account = item.optString("account", "Bank Account")
                val kind = normalizeKind(item.optString("kind", KIND_EXPENSE))
                val accountType = item.optString("accountType", "").takeIf { it in ACCOUNT_TYPES }
                    ?: inferAccountType(account, item.optString("cardLast4", ""))
                add(
                    Expense(
                        id = item.optLong("id", 0L).coerceAtLeast(0L),
                        amount = amount,
                        merchant = item.optString("merchant", "Expense"),
                        category = item.optString("category", "Other"),
                        account = account,
                        date = item.optLong("date", System.currentTimeMillis()),
                        note = item.optString("note", ""),
                        source = item.optString("source", SOURCE_MANUAL),
                        fingerprint = item.nullableString("fingerprint"),
                        kind = kind,
                        cycleMonth = item.optString("cycleMonth", "")
                            .takeIf { it.length == 7 && it[4] == '-' },
                        reference = item.nullableString("reference"),
                        paymentMethod = item.nullableString("paymentMethod"),
                        accountType = accountType,
                        bankName = item.nullableString("bankName"),
                        cardLast4 = item.nullableString("cardLast4"),
                        accountLast4 = item.nullableString("accountLast4"),
                        upiId = item.nullableString("upiId"),
                        originalSms = item.nullableString("originalSms"),
                        normalizedSms = item.nullableString("normalizedSms"),
                        balanceAfter = item.nullableDouble("balanceAfter"),
                        outstandingDue = item.nullableDouble("outstandingDue"),
                        targetAccount = item.nullableString("targetAccount"),
                        targetCardLast4 = item.nullableString("targetCardLast4"),
                        manuallyEdited = item.optBoolean("manuallyEdited", false),
                        duplicateOfId = if (item.has("duplicateOfId") && !item.isNull("duplicateOfId")) {
                            item.optLong("duplicateOfId")
                        } else {
                            null
                        }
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

        val eventArray = root.optJSONArray("duplicateEvents") ?: JSONArray()
        val events = buildList {
            for (i in 0 until eventArray.length()) {
                val item = eventArray.getJSONObject(i)
                val incoming = item.optString("incomingFingerprint", "")
                if (incoming.isBlank()) continue
                add(
                    DuplicateEvent(
                        id = item.optLong("id", 0L).coerceAtLeast(0L),
                        existingExpenseId = if (item.has("existingExpenseId") &&
                            !item.isNull("existingExpenseId")
                        ) {
                            item.optLong("existingExpenseId")
                        } else {
                            null
                        },
                        incomingFingerprint = incoming,
                        existingFingerprint = item.nullableString("existingFingerprint"),
                        reason = item.optString("reason", "duplicate"),
                        smsBody = item.nullableString("smsBody"),
                        action = item.optString("action", "SKIPPED"),
                        createdAt = item.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }
        }

        dao.replaceAllData(expenses, accounts, budgets, events)
    }

    private fun inferAccountType(account: String, cardLast4: String): String = when {
        AccountLabels.isCreditCard(account) || cardLast4.isNotBlank() -> ACCOUNT_CREDIT_CARD
        account.contains("current", true) -> ACCOUNT_CURRENT
        account.contains("savings", true) -> ACCOUNT_SAVINGS
        else -> ACCOUNT_UNKNOWN
    }

    private fun JSONObject.nullableString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return optString(key, "").takeIf { it.isNotBlank() }
    }

    private fun JSONObject.nullableDouble(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        return optDouble(key, Double.NaN).takeIf { !it.isNaN() }
    }
}
