package com.example.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "staff_members",
    indices = [Index(value = ["username"], unique = true)]
)
data class StaffMemberEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fullName: String,
    val username: String,
    val role: String, // StaffRole.name
    val passwordHash: String,
    val pinHash: String,
    val salt: String,
    val isActive: Boolean = true,
    val canRecordExpense: Boolean = true,
    val canRecordIncome: Boolean = true,
    val canTransfer: Boolean = false,
    val canViewAllTransactions: Boolean = false,
    val canViewReports: Boolean = true,
    val canManageAccounts: Boolean = false,
    val canManageBudgets: Boolean = false,
    val canDeleteTransactions: Boolean = false,
    val canExportReports: Boolean = false,
    val canAccessBusiness: Boolean = true,
    val canAccessPersonal: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "financial_accounts")
data class FinancialAccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val accountType: String, // AccountType.name
    val scope: String, // FinanceScope.name
    val openingBalanceCents: Long = 0L,
    val isArchived: Boolean = false,
    val institutionName: String = "",
    val accountLastFour: String = "",
    val colorHex: Long = 0xFF0B4F3E,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val scope: String, // CategoryScope.name
    val type: String, // EXPENSE or INCOME
    val iconKey: String = "receipt",
    val colorHex: Long = 0xFF0B4F3E,
    val parentCategoryId: Long? = null,
    val isDefault: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["dateEpochMillis"]),
        Index(value = ["scope"]),
        Index(value = ["type"]),
        Index(value = ["categoryId"]),
        Index(value = ["accountId"])
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String, // TransactionType.name
    val scope: String, // FinanceScope.name
    val title: String,
    val amountCents: Long,
    val categoryId: Long? = null,
    val subcategoryName: String = "",
    val accountId: Long,
    val toAccountId: Long? = null,
    val dateEpochMillis: Long,
    val paymentMethod: String, // PaymentMethod.name
    val partyName: String = "", // Shop / Supplier / Customer
    val personName: String = "",
    val referenceNumber: String = "",
    val description: String = "",
    val notes: String = "",
    val attachmentPaths: String = "", // newline-delimited internal file paths/URIs
    val isOutstanding: Boolean = false,
    val createdByStaffId: Long = 1L,
    val createdByStaffName: String = "Admin",
    val updatedByStaffId: Long? = null,
    val updatedByStaffName: String = "",
    val recurringRuleId: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    fun attachmentsList(): List<String> =
        attachmentPaths.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
}

@Entity(
    tableName = "budgets",
    indices = [Index(value = ["scope", "categoryId", "yearMonth"], unique = true)]
)
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val scope: String, // FinanceScope.name
    val categoryId: Long? = null, // null means total monthly budget for scope
    val yearMonth: String, // YYYY-MM
    val limitCents: Long,
    val lastAlertLevelSent: Int = 0, // 0, 75, 90, 100
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "recurring_transactions")
data class RecurringTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val type: String, // EXPENSE or INCOME
    val scope: String, // FinanceScope.name
    val amountCents: Long,
    val categoryId: Long? = null,
    val accountId: Long,
    val paymentMethod: String,
    val partyName: String = "",
    val notes: String = "",
    val frequency: String, // RecurrenceFrequency.name
    val nextDueDateMillis: Long,
    val lastProcessedDateMillis: Long? = null,
    val reminderDaysBefore: Int = 2,
    val isActive: Boolean = true,
    val createdByStaffId: Long = 1L,
    val createdByStaffName: String = "Admin",
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "activity_logs",
    indices = [Index(value = ["timestampMillis"])]
)
data class ActivityLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val staffId: Long,
    val staffName: String,
    val action: String,
    val entityType: String,
    val entityId: Long? = null,
    val summary: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "quick_shortcuts")
data class QuickShortcutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val type: String,
    val scope: String,
    val amountCents: Long,
    val categoryId: Long? = null,
    val accountId: Long,
    val paymentMethod: String,
    val partyName: String = "",
    val usageCount: Int = 0
)
