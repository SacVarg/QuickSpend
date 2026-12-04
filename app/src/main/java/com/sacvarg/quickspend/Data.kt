package com.sacvarg.quickspend

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import kotlinx.coroutines.flow.Flow

@Entity(tableName="transactions",indices=[Index(value=["fingerprint"],unique=true)])
data class Expense(@PrimaryKey(autoGenerate=true) val id:Long=0,val amount:Double,val merchant:String,val category:String,val account:String,val date:Long=System.currentTimeMillis(),val note:String="",val source:String="MANUAL",val fingerprint:String?=null,val kind:String="EXPENSE",val cycleMonth:String?=null)
@Entity(tableName="accounts") data class Account(@PrimaryKey val name:String,val type:String,val balance:Double=0.0)
@Entity(tableName="budgets") data class Budget(@PrimaryKey val month:String,val amount:Double)

@Dao interface SpendDao {
 @Query("SELECT * FROM transactions ORDER BY date DESC") fun all():Flow<List<Expense>>
 @Query("SELECT * FROM transactions ORDER BY date DESC") suspend fun snapshot():List<Expense>
 @Insert(onConflict=OnConflictStrategy.IGNORE) suspend fun add(e:Expense):Long
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun insertAll(items:List<Expense>)
 @Query("DELETE FROM transactions") suspend fun clearTransactions()
 @Query("SELECT COUNT(*) FROM transactions WHERE fingerprint=:fingerprint") suspend fun fingerprintCount(fingerprint:String):Int
 @Update suspend fun update(e:Expense)
 @Delete suspend fun delete(e:Expense)
 @Query("SELECT * FROM accounts ORDER BY name") fun accounts():Flow<List<Account>>
 @Query("SELECT * FROM accounts ORDER BY name") suspend fun accountSnapshot():List<Account>
 @Query("DELETE FROM accounts") suspend fun clearAccounts()
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun saveAccount(a:Account)
 @Query("SELECT * FROM budgets WHERE month=:month LIMIT 1") suspend fun budget(month:String):Budget?
 @Query("SELECT * FROM budgets") suspend fun budgetSnapshot():List<Budget>
 @Query("DELETE FROM budgets") suspend fun clearBudgets()
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun insertBudgets(items:List<Budget>)
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun saveBudget(b:Budget)
}

@Database(entities=[Expense::class,Account::class,Budget::class],version=4,exportSchema=true)
abstract class SpendDb:RoomDatabase(){
 abstract fun dao():SpendDao
 companion object {
  @Volatile private var INSTANCE:SpendDb?=null
  private val MIGRATION_1_2=object:Migration(1,2){override fun migrate(db:androidx.sqlite.db.SupportSQLiteDatabase){db.execSQL("ALTER TABLE transactions ADD COLUMN fingerprint TEXT")}}
  private val MIGRATION_2_3=object:Migration(2,3){override fun migrate(db:androidx.sqlite.db.SupportSQLiteDatabase){db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_transactions_fingerprint ON transactions(fingerprint)")}}
  private val MIGRATION_3_4=object:Migration(3,4){override fun migrate(db:androidx.sqlite.db.SupportSQLiteDatabase){db.execSQL("ALTER TABLE transactions ADD COLUMN kind TEXT NOT NULL DEFAULT 'EXPENSE'");db.execSQL("ALTER TABLE transactions ADD COLUMN cycleMonth TEXT")}}
  fun get(c:Context)=INSTANCE?: synchronized(this){INSTANCE?:Room.databaseBuilder(c.applicationContext,SpendDb::class.java,"quickspend.db").addMigrations(MIGRATION_1_2,MIGRATION_2_3,MIGRATION_3_4).build().also{INSTANCE=it}}
 }
}
