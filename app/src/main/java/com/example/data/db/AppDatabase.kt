package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.AccountType
import com.example.data.model.CategoryScope
import com.example.data.model.FinanceScope
import com.example.data.model.PaymentMethod
import com.example.data.model.RecurrenceFrequency
import com.example.data.model.TransactionType
import java.util.Calendar

@Database(
    entities = [
        StaffMemberEntity::class,
        FinancialAccountEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        BudgetEntity::class,
        RecurringTransactionEntity::class,
        ActivityLogEntity::class,
        QuickShortcutEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun staffDao(): StaffDao
    abstract fun accountDao(): AccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun budgetDao(): BudgetDao
    abstract fun recurringDao(): RecurringDao
    abstract fun activityLogDao(): ActivityLogDao
    abstract fun quickShortcutDao(): QuickShortcutDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "smart_expense_pro.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

object DefaultSeeds {
    val defaultExpenseCategories: List<CategoryEntity> = listOf(
        CategoryEntity(name = "Food and groceries", scope = CategoryScope.PERSONAL.name, type = "EXPENSE", iconKey = "restaurant", colorHex = 0xFF148263, isDefault = true),
        CategoryEntity(name = "Transport and fuel", scope = CategoryScope.BOTH.name, type = "EXPENSE", iconKey = "directions_car", colorHex = 0xFF2864A8, isDefault = true),
        CategoryEntity(name = "Electricity", scope = CategoryScope.BOTH.name, type = "EXPENSE", iconKey = "bolt", colorHex = 0xFFD9820B, isDefault = true),
        CategoryEntity(name = "Water", scope = CategoryScope.BOTH.name, type = "EXPENSE", iconKey = "water_drop", colorHex = 0xFF00838F, isDefault = true),
        CategoryEntity(name = "Rent", scope = CategoryScope.BOTH.name, type = "EXPENSE", iconKey = "home", colorHex = 0xFF6B4C9A, isDefault = true),
        CategoryEntity(name = "Medical expenses", scope = CategoryScope.PERSONAL.name, type = "EXPENSE", iconKey = "local_hospital", colorHex = 0xFFC63D2F, isDefault = true),
        CategoryEntity(name = "Education", scope = CategoryScope.PERSONAL.name, type = "EXPENSE", iconKey = "school", colorHex = 0xFF3949AB, isDefault = true),
        CategoryEntity(name = "School fees", scope = CategoryScope.PERSONAL.name, type = "EXPENSE", iconKey = "menu_book", colorHex = 0xFF5C6BC0, isDefault = true),
        CategoryEntity(name = "Clothing", scope = CategoryScope.PERSONAL.name, type = "EXPENSE", iconKey = "checkroom", colorHex = 0xFFAD1457, isDefault = true),
        CategoryEntity(name = "Shopping", scope = CategoryScope.PERSONAL.name, type = "EXPENSE", iconKey = "shopping_bag", colorHex = 0xFFD81B60, isDefault = true),
        CategoryEntity(name = "Family expenses", scope = CategoryScope.PERSONAL.name, type = "EXPENSE", iconKey = "family_restroom", colorHex = 0xFF00897B, isDefault = true),
        CategoryEntity(name = "Children expenses", scope = CategoryScope.PERSONAL.name, type = "EXPENSE", iconKey = "child_care", colorHex = 0xFF43A047, isDefault = true),
        CategoryEntity(name = "Mobile and internet", scope = CategoryScope.BOTH.name, type = "EXPENSE", iconKey = "wifi", colorHex = 0xFF1E88E5, isDefault = true),
        CategoryEntity(name = "Business expenses", scope = CategoryScope.BUSINESS.name, type = "EXPENSE", iconKey = "business_center", colorHex = 0xFF1B3B5F, isDefault = true),
        CategoryEntity(name = "Staff salaries", scope = CategoryScope.BUSINESS.name, type = "EXPENSE", iconKey = "groups", colorHex = 0xFF2E5D88, isDefault = true),
        CategoryEntity(name = "Supplier payments", scope = CategoryScope.BUSINESS.name, type = "EXPENSE", iconKey = "local_shipping", colorHex = 0xFF455A64, isDefault = true),
        CategoryEntity(name = "House maintenance", scope = CategoryScope.PERSONAL.name, type = "EXPENSE", iconKey = "handyman", colorHex = 0xFF8D6E63, isDefault = true),
        CategoryEntity(name = "Vehicle maintenance", scope = CategoryScope.BOTH.name, type = "EXPENSE", iconKey = "build", colorHex = 0xFF546E7A, isDefault = true),
        CategoryEntity(name = "Travel", scope = CategoryScope.BOTH.name, type = "EXPENSE", iconKey = "flight", colorHex = 0xFF0288D1, isDefault = true),
        CategoryEntity(name = "Religious and charity", scope = CategoryScope.PERSONAL.name, type = "EXPENSE", iconKey = "volunteer_activism", colorHex = 0xFF558B2F, isDefault = true),
        CategoryEntity(name = "Entertainment", scope = CategoryScope.PERSONAL.name, type = "EXPENSE", iconKey = "movie", colorHex = 0xFF8E24AA, isDefault = true),
        CategoryEntity(name = "Insurance", scope = CategoryScope.BOTH.name, type = "EXPENSE", iconKey = "shield", colorHex = 0xFF0B4F3E, isDefault = true),
        CategoryEntity(name = "Other expenses", scope = CategoryScope.BOTH.name, type = "EXPENSE", iconKey = "category", colorHex = 0xFF757575, isDefault = true)
    )

    val defaultIncomeCategories: List<CategoryEntity> = listOf(
        CategoryEntity(name = "Salary", scope = CategoryScope.PERSONAL.name, type = "INCOME", iconKey = "payments", colorHex = 0xFF0B4F3E, isDefault = true),
        CategoryEntity(name = "Business income", scope = CategoryScope.BUSINESS.name, type = "INCOME", iconKey = "trending_up", colorHex = 0xFF148263, isDefault = true),
        CategoryEntity(name = "Customer payments", scope = CategoryScope.BUSINESS.name, type = "INCOME", iconKey = "receipt_long", colorHex = 0xFF1B3B5F, isDefault = true),
        CategoryEntity(name = "Cash received", scope = CategoryScope.BOTH.name, type = "INCOME", iconKey = "account_balance_wallet", colorHex = 0xFF2E7D32, isDefault = true),
        CategoryEntity(name = "Bank deposits", scope = CategoryScope.BOTH.name, type = "INCOME", iconKey = "account_balance", colorHex = 0xFF2864A8, isDefault = true),
        CategoryEntity(name = "Rental income", scope = CategoryScope.PERSONAL.name, type = "INCOME", iconKey = "home_work", colorHex = 0xFFC59B27, isDefault = true),
        CategoryEntity(name = "Other income", scope = CategoryScope.BOTH.name, type = "INCOME", iconKey = "add_card", colorHex = 0xFF00838F, isDefault = true)
    )

    fun defaultAccounts(): List<FinancialAccountEntity> = listOf(
        FinancialAccountEntity(
            name = "Personal Cash Wallet",
            accountType = AccountType.CASH.name,
            scope = FinanceScope.PERSONAL.name,
            openingBalanceCents = 0L,
            institutionName = "Cash on Hand",
            colorHex = 0xFF148263
        ),
        FinancialAccountEntity(
            name = "Personal Bank Account",
            accountType = AccountType.BANK.name,
            scope = FinanceScope.PERSONAL.name,
            openingBalanceCents = 0L,
            institutionName = "Primary Bank",
            colorHex = 0xFF0B4F3E
        ),
        FinancialAccountEntity(
            name = "Personal Savings",
            accountType = AccountType.SAVINGS.name,
            scope = FinanceScope.PERSONAL.name,
            openingBalanceCents = 0L,
            institutionName = "Savings Reserve",
            colorHex = 0xFFC59B27
        ),
        FinancialAccountEntity(
            name = "Business Cash Till",
            accountType = AccountType.CASH.name,
            scope = FinanceScope.BUSINESS.name,
            openingBalanceCents = 0L,
            institutionName = "Business Cash",
            colorHex = 0xFF2E5D88
        ),
        FinancialAccountEntity(
            name = "Business Bank Account",
            accountType = AccountType.BANK.name,
            scope = FinanceScope.BUSINESS.name,
            openingBalanceCents = 0L,
            institutionName = "Business Banking",
            colorHex = 0xFF1B3B5F
        )
    )

    fun currentYearMonth(millis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        return String.format(java.util.Locale.US, "%04d-%02d", y, m)
    }

    fun defaultShortcuts(
        foodCatId: Long?,
        fuelCatId: Long?,
        supplierCatId: Long?,
        personalCashId: Long,
        businessBankId: Long
    ): List<QuickShortcutEntity> = listOf(
        QuickShortcutEntity(
            title = "Groceries",
            type = TransactionType.EXPENSE.name,
            scope = FinanceScope.PERSONAL.name,
            amountCents = 0L,
            categoryId = foodCatId,
            accountId = personalCashId,
            paymentMethod = PaymentMethod.CASH.name
        ),
        QuickShortcutEntity(
            title = "Fuel Fill-Up",
            type = TransactionType.EXPENSE.name,
            scope = FinanceScope.PERSONAL.name,
            amountCents = 0L,
            categoryId = fuelCatId,
            accountId = personalCashId,
            paymentMethod = PaymentMethod.DEBIT_CARD.name
        ),
        QuickShortcutEntity(
            title = "Supplier Payment",
            type = TransactionType.EXPENSE.name,
            scope = FinanceScope.BUSINESS.name,
            amountCents = 0L,
            categoryId = supplierCatId,
            accountId = businessBankId,
            paymentMethod = PaymentMethod.EFT.name
        )
    )

    @Suppress("unused")
    fun nextDueDate(currentMillis: Long, frequency: RecurrenceFrequency): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = currentMillis }
        when (frequency) {
            RecurrenceFrequency.DAILY -> cal.add(Calendar.DAY_OF_YEAR, 1)
            RecurrenceFrequency.WEEKLY -> cal.add(Calendar.WEEK_OF_YEAR, 1)
            RecurrenceFrequency.MONTHLY -> cal.add(Calendar.MONTH, 1)
            RecurrenceFrequency.YEARLY -> cal.add(Calendar.YEAR, 1)
        }
        return cal.timeInMillis
    }
}
