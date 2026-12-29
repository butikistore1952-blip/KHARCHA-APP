package com.example.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface StaffDao {
    @Query("SELECT * FROM staff_members ORDER BY CASE WHEN role = 'ADMIN' THEN 0 ELSE 1 END, fullName ASC")
    fun observeAll(): Flow<List<StaffMemberEntity>>

    @Query("SELECT * FROM staff_members ORDER BY id ASC")
    suspend fun getAllOnce(): List<StaffMemberEntity>

    @Query("SELECT * FROM staff_members WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): StaffMemberEntity?

    @Query("SELECT * FROM staff_members WHERE LOWER(username) = LOWER(:username) LIMIT 1")
    suspend fun getByUsername(username: String): StaffMemberEntity?

    @Query("SELECT COUNT(*) FROM staff_members")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(staff: StaffMemberEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReplace(staff: StaffMemberEntity): Long

    @Update
    suspend fun update(staff: StaffMemberEntity)

    @Delete
    suspend fun delete(staff: StaffMemberEntity)

    @Query("DELETE FROM staff_members")
    suspend fun clearAll()
}

@Dao
interface AccountDao {
    @Query("SELECT * FROM financial_accounts ORDER BY isArchived ASC, scope ASC, name ASC")
    fun observeAll(): Flow<List<FinancialAccountEntity>>

    @Query("SELECT * FROM financial_accounts ORDER BY id ASC")
    suspend fun getAllOnce(): List<FinancialAccountEntity>

    @Query("SELECT * FROM financial_accounts WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): FinancialAccountEntity?

    @Query("SELECT COUNT(*) FROM financial_accounts")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(account: FinancialAccountEntity): Long

    @Update
    suspend fun update(account: FinancialAccountEntity)

    @Query("DELETE FROM financial_accounts WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM financial_accounts")
    suspend fun clearAll()
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY type ASC, parentCategoryId IS NOT NULL ASC, name ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY id ASC")
    suspend fun getAllOnce(): List<CategoryEntity>

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM transactions WHERE categoryId = :categoryId")
    suspend fun countUsageInTransactions(categoryId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(category: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(categories: List<CategoryEntity>)

    @Update
    suspend fun update(category: CategoryEntity)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM categories")
    suspend fun clearAll()
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY dateEpochMillis DESC, id DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY dateEpochMillis DESC, id DESC")
    suspend fun getAllOnce(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TransactionEntity?

    @Query("SELECT COUNT(*) FROM transactions WHERE recurringRuleId = :ruleId AND dateEpochMillis >= :startMillis AND dateEpochMillis <= :endMillis")
    suspend fun countRecurringOccurrence(ruleId: Long, startMillis: Long, endMillis: Long): Int

    @Query("SELECT COUNT(*) FROM transactions WHERE accountId = :accountId OR toAccountId = :accountId")
    suspend fun countForAccount(accountId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(transaction: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(transactions: List<TransactionEntity>)

    @Update
    suspend fun update(transaction: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM transactions")
    suspend fun clearAll()
}

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets ORDER BY yearMonth DESC, scope ASC, categoryId ASC")
    fun observeAll(): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets ORDER BY id ASC")
    suspend fun getAllOnce(): List<BudgetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(budget: BudgetEntity): Long

    @Update
    suspend fun update(budget: BudgetEntity)

    @Query("DELETE FROM budgets WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM budgets")
    suspend fun clearAll()
}

@Dao
interface RecurringDao {
    @Query("SELECT * FROM recurring_transactions ORDER BY isActive DESC, nextDueDateMillis ASC")
    fun observeAll(): Flow<List<RecurringTransactionEntity>>

    @Query("SELECT * FROM recurring_transactions ORDER BY id ASC")
    suspend fun getAllOnce(): List<RecurringTransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: RecurringTransactionEntity): Long

    @Update
    suspend fun update(item: RecurringTransactionEntity)

    @Query("DELETE FROM recurring_transactions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM recurring_transactions")
    suspend fun clearAll()
}

@Dao
interface ActivityLogDao {
    @Query("SELECT * FROM activity_logs ORDER BY timestampMillis DESC LIMIT 500")
    fun observeRecent(): Flow<List<ActivityLogEntity>>

    @Query("SELECT * FROM activity_logs ORDER BY timestampMillis DESC")
    suspend fun getAllOnce(): List<ActivityLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: ActivityLogEntity): Long

    @Query("DELETE FROM activity_logs")
    suspend fun clearAll()
}

@Dao
interface QuickShortcutDao {
    @Query("SELECT * FROM quick_shortcuts ORDER BY usageCount DESC, id ASC")
    fun observeAll(): Flow<List<QuickShortcutEntity>>

    @Query("SELECT * FROM quick_shortcuts ORDER BY id ASC")
    suspend fun getAllOnce(): List<QuickShortcutEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(shortcut: QuickShortcutEntity): Long

    @Update
    suspend fun update(shortcut: QuickShortcutEntity)

    @Query("DELETE FROM quick_shortcuts WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM quick_shortcuts")
    suspend fun clearAll()
}
