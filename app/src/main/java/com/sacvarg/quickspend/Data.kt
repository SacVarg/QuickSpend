package com.sacvarg.quickspend

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "transactions") data class Expense(@PrimaryKey(autoGenerate=true) val id:Long=0,val amount:Double,val merchant:String,val category:String,val account:String,val date:Long=System.currentTimeMillis(),val note:String="",val source:String="MANUAL")
@Entity(tableName = "accounts") data class Account(@PrimaryKey val name:String,val type:String,val balance:Double=0.0)
@Entity(tableName = "budgets") data class Budget(@PrimaryKey val month:String,val amount:Double)
@Dao interface SpendDao {
 @Query("SELECT * FROM transactions ORDER BY date DESC") fun all():Flow<List<Expense>>
 @Query("SELECT * FROM transactions WHERE date >= :from AND date < :until ORDER BY date DESC") fun month(from:Long,until:Long):Flow<List<Expense>>
 @Insert suspend fun add(e:Expense)
 @Delete suspend fun delete(e:Expense)
 @Query("SELECT * FROM accounts") fun accounts():Flow<List<Account>>
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun saveAccount(a:Account)
 @Query("SELECT * FROM budgets WHERE month=:month LIMIT 1") suspend fun budget(month:String):Budget?
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun saveBudget(b:Budget)
}
@Database(entities=[Expense::class,Account::class,Budget::class],version=1,exportSchema=true)
abstract class SpendDb:RoomDatabase(){abstract fun dao():SpendDao; companion object { @Volatile private var INSTANCE:SpendDb?=null; fun get(c:Context)=INSTANCE?: synchronized(this){INSTANCE?:Room.databaseBuilder(c.applicationContext,SpendDb::class.java,"quickspend.db").build().also{INSTANCE=it}} } }
