package com.sacvarg.quickspend

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

/** Canonical category labels used across manual entry and SMS auto-categorisation. */
val CATEGORIES = listOf(
    "Food", "Groceries", "Transport", "Fuel", "Shopping", "Bills", "Health",
    "Entertainment", "Travel", "Education", "Home", "Personal Care",
    "Fees & Charges", "Credit Card Repayment", "Other"
)

/** Fallback monthly budget until the user sets one. */
const val DEFAULT_BUDGET = 15000.0

/** Provenance labels for transactions. */
const val SOURCE_MANUAL = "MANUAL"
const val SOURCE_SMS = "SMS"

/** Transaction types. The database column is still named `kind` for migration compatibility. */
const val KIND_EXPENSE = "EXPENSE"
const val KIND_INCOME = "INCOME"
const val KIND_SALARY = "SALARY"
const val KIND_REFUND = "REFUND"
const val KIND_CARD_REPAYMENT = "CREDIT_CARD_REPAYMENT"
const val KIND_TRANSFER = "TRANSFER"
const val KIND_REVERSAL = "REVERSAL"
const val KIND_FAILED = "FAILED_TRANSACTION"
/** Legacy stored value; normalized to [KIND_CARD_REPAYMENT]. */
const val KIND_CARD_PAYMENT = "CARD_PAYMENT"

val TRANSACTION_TYPES = listOf(
    KIND_EXPENSE,
    KIND_INCOME,
    KIND_SALARY,
    KIND_REFUND,
    KIND_CARD_REPAYMENT,
    KIND_TRANSFER,
    KIND_REVERSAL,
    KIND_FAILED
)

fun normalizeKind(raw: String?): String = when (raw) {
    KIND_INCOME, KIND_SALARY, KIND_REFUND, KIND_CARD_REPAYMENT, KIND_TRANSFER,
    KIND_REVERSAL, KIND_FAILED, KIND_EXPENSE -> raw
    KIND_CARD_PAYMENT -> KIND_CARD_REPAYMENT
    else -> KIND_EXPENSE
}

fun kindLabel(kind: String): String = when (normalizeKind(kind)) {
    KIND_EXPENSE -> "Expense"
    KIND_INCOME -> "Income"
    KIND_SALARY -> "Salary"
    KIND_REFUND -> "Refund"
    KIND_CARD_REPAYMENT -> "Card repayment"
    KIND_TRANSFER -> "Transfer"
    KIND_REVERSAL -> "Reversal"
    KIND_FAILED -> "Failed"
    else -> "Expense"
}

/** Detected payment source kinds. */
const val ACCOUNT_SAVINGS = "SAVINGS"
const val ACCOUNT_CURRENT = "CURRENT"
const val ACCOUNT_CREDIT_CARD = "CREDIT_CARD"
const val ACCOUNT_UPI_LINKED = "UPI_LINKED"
const val ACCOUNT_UNKNOWN = "UNKNOWN"

val ACCOUNT_TYPES = listOf(
    ACCOUNT_SAVINGS, ACCOUNT_CURRENT, ACCOUNT_CREDIT_CARD, ACCOUNT_UPI_LINKED, ACCOUNT_UNKNOWN
)

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["fingerprint"], unique = true),
        Index(value = ["reference"])
    ]
)
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amount: Double,
    val merchant: String,
    val category: String,
    val account: String,
    val date: Long = System.currentTimeMillis(),
    val note: String = "",
    val source: String = SOURCE_MANUAL,
    val fingerprint: String? = null,
    val kind: String = KIND_EXPENSE,
    /** Salary-cycle month ("yyyy-MM") the transaction is attributed to; null = derive from date. */
    val cycleMonth: String? = null,
    /** UTR / RRN / UPI / bank transaction reference, normalized uppercase when present. */
    val reference: String? = null,
    /** UPI, Card, NetBanking, IMPS, NEFT, Auto-debit, Cash, ... */
    val paymentMethod: String? = null,
    val accountType: String = ACCOUNT_UNKNOWN,
    val bankName: String? = null,
    val cardLast4: String? = null,
    val accountLast4: String? = null,
    val upiId: String? = null,
    /** Raw SMS body retained so the user can verify the parsed transaction. */
    val originalSms: String? = null,
    /** Normalized SMS body used by duplicate similarity checks. */
    val normalizedSms: String? = null,
    /** Post-transaction balance mentioned in the SMS, when available. */
    val balanceAfter: Double? = null,
    /** Card outstanding / amount due / remaining due reported by the bank SMS. */
    val outstandingDue: Double? = null,
    /** For card repayments: the card account that was paid, when matched. */
    val targetAccount: String? = null,
    val targetCardLast4: String? = null,
    /** True once the user edits merchant/category/account/type/target card. */
    val manuallyEdited: Boolean = false,
    /** Non-null when hidden by the safe duplicate cleanup; points at the preserved original. */
    val duplicateOfId: Long? = null
)

@Entity(tableName = "accounts")
data class Account(
    @PrimaryKey val name: String,
    val type: String,
    val balance: Double = 0.0
)

@Entity(tableName = "budgets")
data class Budget(
    @PrimaryKey val month: String,
    val amount: Double
)

/** Debug/audit record of duplicate detections and manual cleanup decisions. */
@Entity(tableName = "duplicate_events")
data class DuplicateEvent(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val existingExpenseId: Long? = null,
    val incomingFingerprint: String,
    val existingFingerprint: String? = null,
    val reason: String,
    val smsBody: String? = null,
    val action: String = "SKIPPED",
    val createdAt: Long = System.currentTimeMillis()
)

@Dao
interface SpendDao {

    /** Active (non-hidden) transactions, newest first. */
    @Query("SELECT * FROM transactions WHERE duplicateOfId IS NULL ORDER BY date DESC")
    fun all(): Flow<List<Expense>>

    /** All transactions including hidden duplicates, used by backup. */
    @Query("SELECT * FROM transactions ORDER BY date DESC")
    suspend fun snapshot(): List<Expense>

    @Query("SELECT * FROM transactions WHERE duplicateOfId IS NULL ORDER BY date DESC")
    suspend fun activeSnapshot(): List<Expense>

    @Query("SELECT * FROM transactions WHERE duplicateOfId IS NOT NULL ORDER BY date DESC")
    fun hiddenDuplicates(): Flow<List<Expense>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun add(e: Expense): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<Expense>)

    @Query("DELETE FROM transactions")
    suspend fun clearTransactions()

    @Query("SELECT COUNT(*) FROM transactions WHERE fingerprint=:fingerprint")
    suspend fun fingerprintCount(fingerprint: String): Int

    @Query("SELECT * FROM transactions WHERE fingerprint=:fingerprint LIMIT 1")
    suspend fun findByFingerprint(fingerprint: String): Expense?

    @Update
    suspend fun update(e: Expense)

    @Delete
    suspend fun delete(e: Expense)

    @Query("UPDATE transactions SET duplicateOfId=:originalId WHERE id=:id")
    suspend fun markDuplicate(id: Long, originalId: Long)

    @Query("UPDATE transactions SET duplicateOfId=NULL WHERE id=:id")
    suspend fun restoreDuplicate(id: Long)

    @Query("SELECT * FROM accounts ORDER BY name")
    fun accounts(): Flow<List<Account>>

    @Query("SELECT * FROM accounts ORDER BY name")
    suspend fun accountSnapshot(): List<Account>

    @Query("DELETE FROM accounts")
    suspend fun clearAccounts()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveAccount(a: Account)

    @Query("SELECT * FROM budgets WHERE month=:month LIMIT 1")
    suspend fun budget(month: String): Budget?

    @Query("SELECT * FROM budgets")
    suspend fun budgetSnapshot(): List<Budget>

    @Query("DELETE FROM budgets")
    suspend fun clearBudgets()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBudgets(items: List<Budget>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveBudget(b: Budget)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addDuplicateEvent(event: DuplicateEvent): Long

    @Query("SELECT * FROM duplicate_events ORDER BY createdAt DESC")
    fun duplicateEvents(): Flow<List<DuplicateEvent>>

    @Query("SELECT * FROM duplicate_events ORDER BY createdAt DESC")
    suspend fun duplicateEventSnapshot(): List<DuplicateEvent>

    @Query("DELETE FROM duplicate_events")
    suspend fun clearDuplicateEvents()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDuplicateEvents(events: List<DuplicateEvent>)

    /**
     * Replaces every table in one atomic transaction so a failed restore
     * can never leave the database half-written.
     */
    @Transaction
    suspend fun replaceAllData(
        expenses: List<Expense>,
        accounts: List<Account>,
        budgets: List<Budget>,
        duplicateEvents: List<DuplicateEvent> = emptyList()
    ) {
        clearTransactions()
        insertAll(expenses)
        clearAccounts()
        accounts.forEach { saveAccount(it) }
        clearBudgets()
        insertBudgets(budgets)
        clearDuplicateEvents()
        insertDuplicateEvents(duplicateEvents)
    }
}

/**
 * Raw migration statements kept in one place so unit tests can exercise the
 * exact SQL against a SQLite database without an Android device.
 */
object DbMigrations {
    val MIGRATION_4_5_STATEMENTS = listOf(
        "ALTER TABLE transactions ADD COLUMN reference TEXT",
        "ALTER TABLE transactions ADD COLUMN paymentMethod TEXT",
        "ALTER TABLE transactions ADD COLUMN accountType TEXT NOT NULL DEFAULT 'UNKNOWN'",
        "ALTER TABLE transactions ADD COLUMN bankName TEXT",
        "ALTER TABLE transactions ADD COLUMN cardLast4 TEXT",
        "ALTER TABLE transactions ADD COLUMN accountLast4 TEXT",
        "ALTER TABLE transactions ADD COLUMN upiId TEXT",
        "ALTER TABLE transactions ADD COLUMN originalSms TEXT",
        "ALTER TABLE transactions ADD COLUMN normalizedSms TEXT",
        "ALTER TABLE transactions ADD COLUMN balanceAfter REAL",
        "ALTER TABLE transactions ADD COLUMN outstandingDue REAL",
        "ALTER TABLE transactions ADD COLUMN targetAccount TEXT",
        "ALTER TABLE transactions ADD COLUMN targetCardLast4 TEXT",
        "ALTER TABLE transactions ADD COLUMN manuallyEdited INTEGER NOT NULL DEFAULT 0",
        "ALTER TABLE transactions ADD COLUMN duplicateOfId INTEGER",
        "UPDATE transactions SET kind='CREDIT_CARD_REPAYMENT' WHERE kind='CARD_PAYMENT'",
        "UPDATE transactions SET accountType='CREDIT_CARD' WHERE lower(account) LIKE '%credit%'",
        "UPDATE transactions SET accountType='SAVINGS' WHERE accountType='UNKNOWN' AND " +
            "(lower(account) LIKE '%savings%' OR lower(account) LIKE '%bank account%')",
        "CREATE INDEX IF NOT EXISTS index_transactions_reference ON transactions(reference)",
        "CREATE TABLE IF NOT EXISTS duplicate_events (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
            "existingExpenseId INTEGER, " +
            "incomingFingerprint TEXT NOT NULL, " +
            "existingFingerprint TEXT, " +
            "reason TEXT NOT NULL, " +
            "smsBody TEXT, " +
            "action TEXT NOT NULL, " +
            "createdAt INTEGER NOT NULL)"
    )
}

@Database(
    entities = [Expense::class, Account::class, Budget::class, DuplicateEvent::class],
    version = 5,
    exportSchema = true
)
abstract class SpendDb : RoomDatabase() {

    abstract fun dao(): SpendDao

    companion object {
        @Volatile
        private var INSTANCE: SpendDb? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN fingerprint TEXT")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_transactions_fingerprint ON transactions(fingerprint)"
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN kind TEXT NOT NULL DEFAULT 'EXPENSE'")
                db.execSQL("ALTER TABLE transactions ADD COLUMN cycleMonth TEXT")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                DbMigrations.MIGRATION_4_5_STATEMENTS.forEach { db.execSQL(it) }
            }
        }

        fun get(context: Context): SpendDb =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SpendDb::class.java,
                    "quickspend.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
