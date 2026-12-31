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
    "Fees & Charges", "Other"
)

/** Fallback monthly budget until the user sets one. */
const val DEFAULT_BUDGET = 15000.0

/** Provenance labels for transactions. */
const val SOURCE_MANUAL = "MANUAL"
const val SOURCE_SMS = "SMS"

/** Transaction kinds: income rows are credited, card payments are transfers. */
const val KIND_EXPENSE = "EXPENSE"
const val KIND_SALARY = "SALARY"
const val KIND_INCOME = "INCOME"
const val KIND_CARD_PAYMENT = "CARD_PAYMENT"

@Entity(
    tableName = "transactions",
    indices = [Index(value = ["fingerprint"], unique = true)]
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
    val cycleMonth: String? = null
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

@Dao
interface SpendDao {

    @Query("SELECT * FROM transactions ORDER BY date DESC")
    fun all(): Flow<List<Expense>>

    @Query("SELECT * FROM transactions ORDER BY date DESC")
    suspend fun snapshot(): List<Expense>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun add(e: Expense): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<Expense>)

    @Query("DELETE FROM transactions")
    suspend fun clearTransactions()

    @Query("SELECT COUNT(*) FROM transactions WHERE fingerprint=:fingerprint")
    suspend fun fingerprintCount(fingerprint: String): Int

    @Update
    suspend fun update(e: Expense)

    @Delete
    suspend fun delete(e: Expense)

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

    /**
     * Replaces every table in one atomic transaction so a failed restore
     * can never leave the database half-written.
     */
    @Transaction
    suspend fun replaceAllData(
        expenses: List<Expense>,
        accounts: List<Account>,
        budgets: List<Budget>
    ) {
        clearTransactions()
        insertAll(expenses)
        clearAccounts()
        accounts.forEach { saveAccount(it) }
        clearBudgets()
        insertBudgets(budgets)
    }
}

@Database(
    entities = [Expense::class, Account::class, Budget::class],
    version = 4,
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

        fun get(context: Context): SpendDb =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SpendDb::class.java,
                    "quickspend.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
