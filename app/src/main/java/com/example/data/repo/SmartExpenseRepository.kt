package com.example.data.repo

import android.content.Context
import android.net.Uri
import com.example.data.db.ActivityLogEntity
import com.example.data.db.AppDatabase
import com.example.data.db.BudgetEntity
import com.example.data.db.CategoryEntity
import com.example.data.db.DefaultSeeds
import com.example.data.db.FinancialAccountEntity
import com.example.data.db.QuickShortcutEntity
import com.example.data.db.RecurringTransactionEntity
import com.example.data.db.StaffMemberEntity
import com.example.data.db.TransactionEntity
import com.example.data.model.PaymentMethod
import com.example.data.model.RecurrenceFrequency
import com.example.data.model.StaffRole
import com.example.data.model.TransactionType
import com.example.data.prefs.FinancePreferences
import com.example.util.MoneyFormatter
import com.example.util.SecurityUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Calendar
import java.util.UUID

class SmartExpenseRepository(
    private val context: Context,
    private val db: AppDatabase,
    val preferences: FinancePreferences
) {
    val staffFlow: Flow<List<StaffMemberEntity>> = db.staffDao().observeAll()
    val accountsFlow: Flow<List<FinancialAccountEntity>> = db.accountDao().observeAll()
    val categoriesFlow: Flow<List<CategoryEntity>> = db.categoryDao().observeAll()
    val transactionsFlow: Flow<List<TransactionEntity>> = db.transactionDao().observeAll()
    val budgetsFlow: Flow<List<BudgetEntity>> = db.budgetDao().observeAll()
    val recurringFlow: Flow<List<RecurringTransactionEntity>> = db.recurringDao().observeAll()
    val activityLogsFlow: Flow<List<ActivityLogEntity>> = db.activityLogDao().observeRecent()
    val shortcutsFlow: Flow<List<QuickShortcutEntity>> = db.quickShortcutDao().observeAll()

    suspend fun ensureSeededDefaults() = withContext(Dispatchers.IO) {
        if (db.categoryDao().count() == 0) {
            db.categoryDao().insertAll(DefaultSeeds.defaultExpenseCategories)
            db.categoryDao().insertAll(DefaultSeeds.defaultIncomeCategories)
        }
        if (db.accountDao().count() == 0) {
            val defaults = DefaultSeeds.defaultAccounts()
            val ids = defaults.map { db.accountDao().insert(it) }
            val cats = db.categoryDao().getAllOnce()
            val foodId = cats.firstOrNull { it.name.startsWith("Food") }?.id
            val fuelId = cats.firstOrNull { it.name.startsWith("Transport") }?.id
            val supId = cats.firstOrNull { it.name.startsWith("Supplier") }?.id
            if (ids.size >= 5) {
                DefaultSeeds.defaultShortcuts(foodId, fuelId, supId, ids[0], ids[4]).forEach {
                    db.quickShortcutDao().insert(it)
                }
            }
        }
    }

    suspend fun hasAdminAccount(): Boolean = withContext(Dispatchers.IO) {
        db.staffDao().count() > 0
    }

    suspend fun createInitialAdmin(
        fullName: String,
        username: String,
        password: String,
        pin: String
    ): StaffMemberEntity = withContext(Dispatchers.IO) {
        val salt = SecurityUtil.generateSalt()
        val admin = StaffMemberEntity(
            fullName = fullName.trim(),
            username = username.trim().lowercase(),
            role = StaffRole.ADMIN.name,
            passwordHash = SecurityUtil.hashSecret(password, salt),
            pinHash = SecurityUtil.hashSecret(pin, salt),
            salt = salt,
            isActive = true,
            canRecordExpense = true,
            canRecordIncome = true,
            canTransfer = true,
            canViewAllTransactions = true,
            canViewReports = true,
            canManageAccounts = true,
            canManageBudgets = true,
            canDeleteTransactions = true,
            canExportReports = true,
            canAccessBusiness = true,
            canAccessPersonal = true
        )
        val id = db.staffDao().insert(admin)
        val created = admin.copy(id = id)
        logActivity(created, "STAFF_CHANGE", "STAFF", id, "Created Administrator account '${created.fullName}'")
        created
    }

    suspend fun addStaffMember(
        actor: StaffMemberEntity,
        staff: StaffMemberEntity,
        rawPassword: String,
        rawPin: String
    ): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val salt = SecurityUtil.generateSalt()
            val entity = staff.copy(
                username = staff.username.trim().lowercase(),
                fullName = staff.fullName.trim(),
                salt = salt,
                passwordHash = SecurityUtil.hashSecret(rawPassword, salt),
                pinHash = SecurityUtil.hashSecret(rawPin, salt)
            )
            val id = db.staffDao().insert(entity)
            logActivity(actor, "STAFF_CHANGE", "STAFF", id, "Added staff member '${entity.fullName}'")
            id
        }
    }

    suspend fun updateStaffMember(
        actor: StaffMemberEntity,
        staff: StaffMemberEntity,
        newPassword: String? = null,
        newPin: String? = null
    ) = withContext(Dispatchers.IO) {
        val salt = if (!newPassword.isNullOrEmpty() || !newPin.isNullOrEmpty()) SecurityUtil.generateSalt() else staff.salt
        val updated = staff.copy(
            salt = staff.salt,
            passwordHash = if (!newPassword.isNullOrEmpty()) SecurityUtil.hashSecret(newPassword, staff.salt) else staff.passwordHash,
            pinHash = if (!newPin.isNullOrEmpty()) SecurityUtil.hashSecret(newPin, staff.salt) else staff.pinHash
        )
        db.staffDao().update(updated)
        logActivity(actor, "STAFF_CHANGE", "STAFF", staff.id, "Updated staff permissions for '${staff.fullName}'")
    }

    suspend fun deleteStaffMember(actor: StaffMemberEntity, staff: StaffMemberEntity) = withContext(Dispatchers.IO) {
        db.staffDao().delete(staff)
        logActivity(actor, "STAFF_CHANGE", "STAFF", staff.id, "Removed staff member '${staff.fullName}'")
    }

    suspend fun authenticateByPassword(username: String, password: String): StaffMemberEntity? = withContext(Dispatchers.IO) {
        val user = db.staffDao().getByUsername(username.trim()) ?: return@withContext null
        if (!user.isActive) return@withContext null
        if (SecurityUtil.verifySecret(password, user.salt, user.passwordHash)) {
            logActivity(user, "LOGIN", "AUTH", user.id, "Signed in with password")
            user
        } else null
    }

    suspend fun authenticateByPin(staffId: Long, pin: String): StaffMemberEntity? = withContext(Dispatchers.IO) {
        val user = db.staffDao().getById(staffId) ?: return@withContext null
        if (!user.isActive) return@withContext null
        if (SecurityUtil.verifySecret(pin, user.salt, user.pinHash)) {
            logActivity(user, "LOGIN", "AUTH", user.id, "Unlocked with PIN")
            user
        } else null
    }

    suspend fun findDuplicateWarnings(
        type: String,
        scope: String,
        amountCents: Long,
        dateEpochMillis: Long,
        title: String,
        excludeId: Long? = null
    ): List<TransactionEntity> = withContext(Dispatchers.IO) {
        val dayStart = dateEpochMillis - 24L * 60L * 60L * 1000L
        val dayEnd = dateEpochMillis + 24L * 60L * 60L * 1000L
        db.transactionDao().getAllOnce().filter { tx ->
            tx.id != excludeId &&
                tx.type == type &&
                tx.scope == scope &&
                tx.amountCents == amountCents &&
                tx.dateEpochMillis in dayStart..dayEnd &&
                tx.title.equals(title.trim(), ignoreCase = true)
        }
    }

    suspend fun saveTransaction(
        actor: StaffMemberEntity,
        tx: TransactionEntity,
        isEdit: Boolean
    ): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val finalTx = if (isEdit) {
            tx.copy(
                title = tx.title.trim(),
                updatedByStaffId = actor.id,
                updatedByStaffName = actor.fullName,
                updatedAtMillis = now
            )
        } else {
            tx.copy(
                title = tx.title.trim(),
                createdByStaffId = actor.id,
                createdByStaffName = actor.fullName,
                createdAtMillis = now,
                updatedAtMillis = now
            )
        }
        val id = if (isEdit) {
            db.transactionDao().update(finalTx)
            finalTx.id
        } else {
            db.transactionDao().insert(finalTx)
        }
        val actionLabel = if (finalTx.type == TransactionType.TRANSFER.name) "TRANSFER" else if (isEdit) "EDIT" else "CREATE"
        logActivity(
            actor,
            actionLabel,
            "TRANSACTION",
            id,
            "${if (isEdit) "Edited" else "Recorded"} ${finalTx.type.lowercase()} '${finalTx.title}' (${MoneyFormatter.formatCents(finalTx.amountCents)})"
        )
        id
    }

    suspend fun deleteTransaction(actor: StaffMemberEntity, tx: TransactionEntity) = withContext(Dispatchers.IO) {
        db.transactionDao().deleteById(tx.id)
        logActivity(
            actor,
            "DELETE",
            "TRANSACTION",
            tx.id,
            "Deleted ${tx.type.lowercase()} '${tx.title}' (${MoneyFormatter.formatCents(tx.amountCents)})"
        )
    }

    suspend fun duplicateTransaction(actor: StaffMemberEntity, tx: TransactionEntity): Long = withContext(Dispatchers.IO) {
        val copy = tx.copy(
            id = 0,
            title = "${tx.title} (Copy)",
            dateEpochMillis = System.currentTimeMillis(),
            createdByStaffId = actor.id,
            createdByStaffName = actor.fullName,
            updatedByStaffId = null,
            updatedByStaffName = "",
            recurringRuleId = null,
            createdAtMillis = System.currentTimeMillis(),
            updatedAtMillis = System.currentTimeMillis()
        )
        val id = db.transactionDao().insert(copy)
        logActivity(actor, "CREATE", "TRANSACTION", id, "Duplicated '${tx.title}'")
        id
    }

    suspend fun markTransactionPaid(actor: StaffMemberEntity, tx: TransactionEntity) = withContext(Dispatchers.IO) {
        val updated = tx.copy(
            isOutstanding = false,
            updatedByStaffId = actor.id,
            updatedByStaffName = actor.fullName,
            updatedAtMillis = System.currentTimeMillis()
        )
        db.transactionDao().update(updated)
        logActivity(actor, "EDIT", "TRANSACTION", tx.id, "Marked '${tx.title}' as settled")
    }

    suspend fun saveAccount(actor: StaffMemberEntity, account: FinancialAccountEntity): Long = withContext(Dispatchers.IO) {
        val isEdit = account.id > 0
        val id = db.accountDao().insert(account.copy(name = account.name.trim()))
        logActivity(actor, if (isEdit) "EDIT" else "CREATE", "ACCOUNT", id, "${if (isEdit) "Updated" else "Created"} account '${account.name}'")
        id
    }

    suspend fun toggleArchiveAccount(actor: StaffMemberEntity, account: FinancialAccountEntity) = withContext(Dispatchers.IO) {
        val next = account.copy(isArchived = !account.isArchived)
        db.accountDao().update(next)
        logActivity(
            actor,
            "EDIT",
            "ACCOUNT",
            account.id,
            "${if (next.isArchived) "Archived" else "Restored"} account '${account.name}'"
        )
    }

    suspend fun saveCategory(actor: StaffMemberEntity, category: CategoryEntity): Long = withContext(Dispatchers.IO) {
        val isEdit = category.id > 0
        val id = db.categoryDao().insert(category.copy(name = category.name.trim()))
        logActivity(actor, if (isEdit) "EDIT" else "CREATE", "CATEGORY", id, "${if (isEdit) "Updated" else "Added"} category '${category.name}'")
        id
    }

    suspend fun deleteCategoryIfUnused(actor: StaffMemberEntity, category: CategoryEntity): Boolean = withContext(Dispatchers.IO) {
        val usage = db.categoryDao().countUsageInTransactions(category.id)
        if (usage > 0) return@withContext false
        db.categoryDao().deleteById(category.id)
        logActivity(actor, "DELETE", "CATEGORY", category.id, "Deleted unused category '${category.name}'")
        true
    }

    suspend fun upsertBudget(actor: StaffMemberEntity, budget: BudgetEntity): Long = withContext(Dispatchers.IO) {
        val id = db.budgetDao().upsert(budget.copy(updatedAtMillis = System.currentTimeMillis()))
        logActivity(actor, "EDIT", "BUDGET", id, "Saved ${budget.scope.lowercase()} budget (${budget.yearMonth})")
        id
    }

    suspend fun deleteBudget(actor: StaffMemberEntity, budget: BudgetEntity) = withContext(Dispatchers.IO) {
        db.budgetDao().deleteById(budget.id)
        logActivity(actor, "DELETE", "BUDGET", budget.id, "Removed budget (${budget.yearMonth})")
    }

    suspend fun saveRecurring(actor: StaffMemberEntity, item: RecurringTransactionEntity): Long = withContext(Dispatchers.IO) {
        val id = db.recurringDao().insert(item)
        logActivity(actor, "CREATE", "RECURRING", id, "Saved recurring rule '${item.title}' (${item.frequency})")
        id
    }

    suspend fun deleteRecurring(actor: StaffMemberEntity, item: RecurringTransactionEntity) = withContext(Dispatchers.IO) {
        db.recurringDao().deleteById(item.id)
        logActivity(actor, "DELETE", "RECURRING", item.id, "Deleted recurring rule '${item.title}'")
    }

    /**
     * Checks all active recurring rules due on or before today and inserts them
     * only if no occurrence exists for that rule in that due day window (prevents duplicates).
     */
    suspend fun processDueRecurringTransactions(actor: StaffMemberEntity): Int = withContext(Dispatchers.IO) {
        val nowEnd = MoneyFormatter.endOfDay(System.currentTimeMillis())
        val rules = db.recurringDao().getAllOnce().filter { it.isActive }
        var createdCount = 0
        for (rule in rules) {
            var due = rule.nextDueDateMillis
            val freq = runCatching { RecurrenceFrequency.valueOf(rule.frequency) }.getOrDefault(RecurrenceFrequency.MONTHLY)
            var guard = 0
            while (due <= nowEnd && guard < 12) {
                guard++
                val dayStart = MoneyFormatter.startOfDay(due)
                val dayEnd = MoneyFormatter.endOfDay(due)
                val exists = db.transactionDao().countRecurringOccurrence(rule.id, dayStart, dayEnd) > 0
                if (!exists) {
                    val tx = TransactionEntity(
                        type = rule.type,
                        scope = rule.scope,
                        title = rule.title,
                        amountCents = rule.amountCents,
                        categoryId = rule.categoryId,
                        accountId = rule.accountId,
                        dateEpochMillis = due,
                        paymentMethod = rule.paymentMethod.ifBlank { PaymentMethod.EFT.name },
                        partyName = rule.partyName,
                        notes = if (rule.notes.isBlank()) "Auto-recorded from recurring schedule" else rule.notes,
                        createdByStaffId = rule.createdByStaffId,
                        createdByStaffName = rule.createdByStaffName,
                        recurringRuleId = rule.id
                    )
                    db.transactionDao().insert(tx)
                    createdCount++
                }
                due = advanceDate(due, freq)
            }
            if (due != rule.nextDueDateMillis) {
                db.recurringDao().update(
                    rule.copy(
                        nextDueDateMillis = due,
                        lastProcessedDateMillis = System.currentTimeMillis()
                    )
                )
            }
        }
        if (createdCount > 0) {
            logActivity(actor, "CREATE", "RECURRING", null, "Processed $createdCount due recurring transaction(s)")
        }
        createdCount
    }

    private fun advanceDate(millis: Long, frequency: RecurrenceFrequency): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        when (frequency) {
            RecurrenceFrequency.DAILY -> cal.add(Calendar.DAY_OF_YEAR, 1)
            RecurrenceFrequency.WEEKLY -> cal.add(Calendar.WEEK_OF_YEAR, 1)
            RecurrenceFrequency.MONTHLY -> cal.add(Calendar.MONTH, 1)
            RecurrenceFrequency.YEARLY -> cal.add(Calendar.YEAR, 1)
        }
        return cal.timeInMillis
    }

    suspend fun incrementShortcutUsage(shortcut: QuickShortcutEntity) = withContext(Dispatchers.IO) {
        db.quickShortcutDao().update(shortcut.copy(usageCount = shortcut.usageCount + 1))
    }

    suspend fun logActivity(
        actor: StaffMemberEntity,
        action: String,
        entityType: String,
        entityId: Long?,
        summary: String
    ) = withContext(Dispatchers.IO) {
        db.activityLogDao().insert(
            ActivityLogEntity(
                staffId = actor.id,
                staffName = actor.fullName,
                action = action,
                entityType = entityType,
                entityId = entityId,
                summary = summary,
                timestampMillis = System.currentTimeMillis()
            )
        )
    }

    /**
     * Copies a picked gallery/camera URI into app-private receipt storage so it survives
     * across app restarts without broad storage permissions.
     */
    suspend fun copyReceiptToInternalStorage(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, "receipts").apply { mkdirs() }
            val file = File(dir, "receipt_${UUID.randomUUID()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                file.outputStream().use { output -> input.copyTo(output) }
            }
            file.absolutePath
        }.getOrNull()
    }

    fun createCameraOutputFile(): File {
        val dir = File(context.filesDir, "receipts").apply { mkdirs() }
        return File(dir, "scan_${System.currentTimeMillis()}.jpg")
    }

    /**
     * Exports full relational database to JSON (optionally AES-256-GCM encrypted).
     */
    suspend fun createBackupPayload(actor: StaffMemberEntity, passphrase: String? = null): String = withContext(Dispatchers.IO) {
        val root = JSONObject()
        root.put("app", "SmartExpensePro")
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())

        val staffArr = JSONArray()
        db.staffDao().getAllOnce().forEach { s ->
            staffArr.put(JSONObject().apply {
                put("id", s.id); put("fullName", s.fullName); put("username", s.username)
                put("role", s.role); put("passwordHash", s.passwordHash); put("pinHash", s.pinHash)
                put("salt", s.salt); put("isActive", s.isActive)
                put("canRecordExpense", s.canRecordExpense); put("canRecordIncome", s.canRecordIncome)
                put("canTransfer", s.canTransfer); put("canViewAllTransactions", s.canViewAllTransactions)
                put("canViewReports", s.canViewReports); put("canManageAccounts", s.canManageAccounts)
                put("canManageBudgets", s.canManageBudgets); put("canDeleteTransactions", s.canDeleteTransactions)
                put("canExportReports", s.canExportReports); put("canAccessBusiness", s.canAccessBusiness)
                put("canAccessPersonal", s.canAccessPersonal); put("createdAtMillis", s.createdAtMillis)
            })
        }
        root.put("staff", staffArr)

        val accArr = JSONArray()
        db.accountDao().getAllOnce().forEach { a ->
            accArr.put(JSONObject().apply {
                put("id", a.id); put("name", a.name); put("accountType", a.accountType)
                put("scope", a.scope); put("openingBalanceCents", a.openingBalanceCents)
                put("isArchived", a.isArchived); put("institutionName", a.institutionName)
                put("accountLastFour", a.accountLastFour); put("colorHex", a.colorHex)
                put("createdAtMillis", a.createdAtMillis)
            })
        }
        root.put("accounts", accArr)

        val catArr = JSONArray()
        db.categoryDao().getAllOnce().forEach { c ->
            catArr.put(JSONObject().apply {
                put("id", c.id); put("name", c.name); put("scope", c.scope)
                put("type", c.type); put("iconKey", c.iconKey); put("colorHex", c.colorHex)
                put("parentCategoryId", c.parentCategoryId ?: JSONObject.NULL)
                put("isDefault", c.isDefault); put("createdAtMillis", c.createdAtMillis)
            })
        }
        root.put("categories", catArr)

        val txArr = JSONArray()
        db.transactionDao().getAllOnce().forEach { t ->
            txArr.put(JSONObject().apply {
                put("id", t.id); put("type", t.type); put("scope", t.scope); put("title", t.title)
                put("amountCents", t.amountCents); put("categoryId", t.categoryId ?: JSONObject.NULL)
                put("subcategoryName", t.subcategoryName); put("accountId", t.accountId)
                put("toAccountId", t.toAccountId ?: JSONObject.NULL)
                put("dateEpochMillis", t.dateEpochMillis); put("paymentMethod", t.paymentMethod)
                put("partyName", t.partyName); put("personName", t.personName)
                put("referenceNumber", t.referenceNumber); put("description", t.description)
                put("notes", t.notes); put("attachmentPaths", t.attachmentPaths)
                put("isOutstanding", t.isOutstanding)
                put("createdByStaffId", t.createdByStaffId); put("createdByStaffName", t.createdByStaffName)
                put("updatedByStaffId", t.updatedByStaffId ?: JSONObject.NULL)
                put("updatedByStaffName", t.updatedByStaffName)
                put("recurringRuleId", t.recurringRuleId ?: JSONObject.NULL)
                put("createdAtMillis", t.createdAtMillis); put("updatedAtMillis", t.updatedAtMillis)
            })
        }
        root.put("transactions", txArr)

        val bArr = JSONArray()
        db.budgetDao().getAllOnce().forEach { b ->
            bArr.put(JSONObject().apply {
                put("id", b.id); put("scope", b.scope)
                put("categoryId", b.categoryId ?: JSONObject.NULL)
                put("yearMonth", b.yearMonth); put("limitCents", b.limitCents)
                put("lastAlertLevelSent", b.lastAlertLevelSent); put("updatedAtMillis", b.updatedAtMillis)
            })
        }
        root.put("budgets", bArr)

        val rArr = JSONArray()
        db.recurringDao().getAllOnce().forEach { r ->
            rArr.put(JSONObject().apply {
                put("id", r.id); put("title", r.title); put("type", r.type); put("scope", r.scope)
                put("amountCents", r.amountCents); put("categoryId", r.categoryId ?: JSONObject.NULL)
                put("accountId", r.accountId); put("paymentMethod", r.paymentMethod)
                put("partyName", r.partyName); put("notes", r.notes); put("frequency", r.frequency)
                put("nextDueDateMillis", r.nextDueDateMillis)
                put("lastProcessedDateMillis", r.lastProcessedDateMillis ?: JSONObject.NULL)
                put("reminderDaysBefore", r.reminderDaysBefore); put("isActive", r.isActive)
                put("createdByStaffId", r.createdByStaffId); put("createdByStaffName", r.createdByStaffName)
                put("createdAtMillis", r.createdAtMillis)
            })
        }
        root.put("recurring", rArr)

        val plain = root.toString(2)
        val payload = if (!passphrase.isNullOrBlank()) SecurityUtil.encryptBackup(plain, passphrase) else plain
        preferences.setLastBackup(System.currentTimeMillis())
        logActivity(
            actor,
            "BACKUP",
            "DATABASE",
            null,
            if (!passphrase.isNullOrBlank()) "Created encrypted database backup" else "Created JSON database backup"
        )
        payload
    }

    suspend fun restoreFromBackup(
        actor: StaffMemberEntity,
        rawPayload: String,
        passphrase: String? = null
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val jsonStr = if (rawPayload.trim().startsWith("SEP_ENC_V1:")) {
                require(!passphrase.isNullOrBlank()) { "Passphrase required to decrypt this backup." }
                SecurityUtil.decryptBackup(rawPayload.trim(), passphrase)
            } else {
                rawPayload
            }
            val root = JSONObject(jsonStr)
            require(root.optString("app") == "SmartExpensePro") { "Invalid Smart Expense Pro backup file." }

            // Clear and restore in relational order
            db.transactionDao().clearAll()
            db.budgetDao().clearAll()
            db.recurringDao().clearAll()
            db.categoryDao().clearAll()
            db.accountDao().clearAll()
            db.staffDao().clearAll()

            val staffArr = root.optJSONArray("staff") ?: JSONArray()
            for (i in 0 until staffArr.length()) {
                val o = staffArr.getJSONObject(i)
                db.staffDao().insertReplace(
                    StaffMemberEntity(
                        id = o.getLong("id"),
                        fullName = o.getString("fullName"),
                        username = o.getString("username"),
                        role = o.getString("role"),
                        passwordHash = o.getString("passwordHash"),
                        pinHash = o.getString("pinHash"),
                        salt = o.getString("salt"),
                        isActive = o.optBoolean("isActive", true),
                        canRecordExpense = o.optBoolean("canRecordExpense", true),
                        canRecordIncome = o.optBoolean("canRecordIncome", true),
                        canTransfer = o.optBoolean("canTransfer", false),
                        canViewAllTransactions = o.optBoolean("canViewAllTransactions", false),
                        canViewReports = o.optBoolean("canViewReports", true),
                        canManageAccounts = o.optBoolean("canManageAccounts", false),
                        canManageBudgets = o.optBoolean("canManageBudgets", false),
                        canDeleteTransactions = o.optBoolean("canDeleteTransactions", false),
                        canExportReports = o.optBoolean("canExportReports", false),
                        canAccessBusiness = o.optBoolean("canAccessBusiness", true),
                        canAccessPersonal = o.optBoolean("canAccessPersonal", false),
                        createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis())
                    )
                )
            }

            val accArr = root.optJSONArray("accounts") ?: JSONArray()
            for (i in 0 until accArr.length()) {
                val o = accArr.getJSONObject(i)
                db.accountDao().insert(
                    FinancialAccountEntity(
                        id = o.getLong("id"),
                        name = o.getString("name"),
                        accountType = o.getString("accountType"),
                        scope = o.getString("scope"),
                        openingBalanceCents = o.getLong("openingBalanceCents"),
                        isArchived = o.optBoolean("isArchived", false),
                        institutionName = o.optString("institutionName", ""),
                        accountLastFour = o.optString("accountLastFour", ""),
                        colorHex = o.optLong("colorHex", 0xFF0B4F3E),
                        createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis())
                    )
                )
            }

            val catArr = root.optJSONArray("categories") ?: JSONArray()
            for (i in 0 until catArr.length()) {
                val o = catArr.getJSONObject(i)
                db.categoryDao().insert(
                    CategoryEntity(
                        id = o.getLong("id"),
                        name = o.getString("name"),
                        scope = o.getString("scope"),
                        type = o.getString("type"),
                        iconKey = o.optString("iconKey", "receipt"),
                        colorHex = o.optLong("colorHex", 0xFF0B4F3E),
                        parentCategoryId = if (o.isNull("parentCategoryId")) null else o.getLong("parentCategoryId"),
                        isDefault = o.optBoolean("isDefault", false),
                        createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis())
                    )
                )
            }

            val txArr = root.optJSONArray("transactions") ?: JSONArray()
            val txList = mutableListOf<TransactionEntity>()
            for (i in 0 until txArr.length()) {
                val o = txArr.getJSONObject(i)
                txList.add(
                    TransactionEntity(
                        id = o.getLong("id"),
                        type = o.getString("type"),
                        scope = o.getString("scope"),
                        title = o.getString("title"),
                        amountCents = o.getLong("amountCents"),
                        categoryId = if (o.isNull("categoryId")) null else o.getLong("categoryId"),
                        subcategoryName = o.optString("subcategoryName", ""),
                        accountId = o.getLong("accountId"),
                        toAccountId = if (o.isNull("toAccountId")) null else o.getLong("toAccountId"),
                        dateEpochMillis = o.getLong("dateEpochMillis"),
                        paymentMethod = o.getString("paymentMethod"),
                        partyName = o.optString("partyName", ""),
                        personName = o.optString("personName", ""),
                        referenceNumber = o.optString("referenceNumber", ""),
                        description = o.optString("description", ""),
                        notes = o.optString("notes", ""),
                        attachmentPaths = o.optString("attachmentPaths", ""),
                        isOutstanding = o.optBoolean("isOutstanding", false),
                        createdByStaffId = o.optLong("createdByStaffId", actor.id),
                        createdByStaffName = o.optString("createdByStaffName", actor.fullName),
                        updatedByStaffId = if (o.isNull("updatedByStaffId")) null else o.getLong("updatedByStaffId"),
                        updatedByStaffName = o.optString("updatedByStaffName", ""),
                        recurringRuleId = if (o.isNull("recurringRuleId")) null else o.getLong("recurringRuleId"),
                        createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis()),
                        updatedAtMillis = o.optLong("updatedAtMillis", System.currentTimeMillis())
                    )
                )
            }
            db.transactionDao().insertAll(txList)

            val bArr = root.optJSONArray("budgets") ?: JSONArray()
            for (i in 0 until bArr.length()) {
                val o = bArr.getJSONObject(i)
                db.budgetDao().upsert(
                    BudgetEntity(
                        id = o.getLong("id"),
                        scope = o.getString("scope"),
                        categoryId = if (o.isNull("categoryId")) null else o.getLong("categoryId"),
                        yearMonth = o.getString("yearMonth"),
                        limitCents = o.getLong("limitCents"),
                        lastAlertLevelSent = o.optInt("lastAlertLevelSent", 0),
                        updatedAtMillis = o.optLong("updatedAtMillis", System.currentTimeMillis())
                    )
                )
            }

            val rArr = root.optJSONArray("recurring") ?: JSONArray()
            for (i in 0 until rArr.length()) {
                val o = rArr.getJSONObject(i)
                db.recurringDao().insert(
                    RecurringTransactionEntity(
                        id = o.getLong("id"),
                        title = o.getString("title"),
                        type = o.getString("type"),
                        scope = o.getString("scope"),
                        amountCents = o.getLong("amountCents"),
                        categoryId = if (o.isNull("categoryId")) null else o.getLong("categoryId"),
                        accountId = o.getLong("accountId"),
                        paymentMethod = o.getString("paymentMethod"),
                        partyName = o.optString("partyName", ""),
                        notes = o.optString("notes", ""),
                        frequency = o.getString("frequency"),
                        nextDueDateMillis = o.getLong("nextDueDateMillis"),
                        lastProcessedDateMillis = if (o.isNull("lastProcessedDateMillis")) null else o.getLong("lastProcessedDateMillis"),
                        reminderDaysBefore = o.optInt("reminderDaysBefore", 2),
                        isActive = o.optBoolean("isActive", true),
                        createdByStaffId = o.optLong("createdByStaffId", actor.id),
                        createdByStaffName = o.optString("createdByStaffName", actor.fullName),
                        createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis())
                    )
                )
            }

            logActivity(actor, "RESTORE", "DATABASE", null, "Restored backup with ${txList.size} transaction(s)")
            txList.size
        }
    }
}
