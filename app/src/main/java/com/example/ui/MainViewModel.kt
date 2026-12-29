package com.example.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.db.ActivityLogEntity
import com.example.data.db.BudgetEntity
import com.example.data.db.CategoryEntity
import com.example.data.db.FinancialAccountEntity
import com.example.data.db.QuickShortcutEntity
import com.example.data.db.RecurringTransactionEntity
import com.example.data.db.StaffMemberEntity
import com.example.data.db.TransactionEntity
import com.example.data.model.FinanceScope
import com.example.data.model.PaymentMethod
import com.example.data.model.ReportPeriod
import com.example.data.model.ReportType
import com.example.data.model.ScopeFilter
import com.example.data.model.StaffRole
import com.example.data.model.TransactionSort
import com.example.data.model.TransactionType
import com.example.data.prefs.AppPreferences
import com.example.data.repo.AccountBalance
import com.example.data.repo.BudgetStatus
import com.example.data.repo.DashboardSummary
import com.example.data.repo.FinancialEngine
import com.example.data.repo.FinancialInsights
import com.example.data.repo.FinancialReportData
import com.example.data.repo.SmartExpenseRepository
import com.example.util.MoneyFormatter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

sealed interface AuthState {
    data object Loading : AuthState
    data object NeedsAdminSetup : AuthState
    data object SignedOut : AuthState
    data class Authenticated(val staff: StaffMemberEntity) : AuthState
}

data class SearchFilterState(
    val query: String = "",
    val typeFilter: TransactionType? = null,
    val scopeFilter: ScopeFilter = ScopeFilter.ALL,
    val categoryId: Long? = null,
    val accountId: Long? = null,
    val paymentMethod: PaymentMethod? = null,
    val staffName: String? = null,
    val outstandingOnly: Boolean = false,
    val startMillis: Long? = null,
    val endMillis: Long? = null,
    val sort: TransactionSort = TransactionSort.DATE_DESC
)

data class ReportFilterState(
    val reportType: ReportType = ReportType.CASH_FLOW,
    val period: ReportPeriod = ReportPeriod.MONTHLY,
    val scopeFilter: ScopeFilter = ScopeFilter.ALL,
    val anchorMillis: Long = System.currentTimeMillis(),
    val customStartMillis: Long? = null,
    val customEndMillis: Long? = null,
    val categoryId: Long? = null,
    val accountId: Long? = null,
    val paymentMethod: PaymentMethod? = null,
    val staffName: String? = null
)

class MainViewModel(
    val repository: SmartExpenseRepository
) : ViewModel() {

    private val _authState = MutableStateFlow<AuthState>(AuthState.Loading)
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _searchFilter = MutableStateFlow(SearchFilterState())
    val searchFilter: StateFlow<SearchFilterState> = _searchFilter.asStateFlow()

    private val _reportFilter = MutableStateFlow(ReportFilterState())
    val reportFilter: StateFlow<ReportFilterState> = _reportFilter.asStateFlow()

    val preferences: StateFlow<AppPreferences> = repository.preferences.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppPreferences())

    val staffList: StateFlow<List<StaffMemberEntity>> = repository.staffFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val accounts: StateFlow<List<FinancialAccountEntity>> = repository.accountsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categories: StateFlow<List<CategoryEntity>> = repository.categoriesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allTransactions: StateFlow<List<TransactionEntity>> = repository.transactionsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val budgets: StateFlow<List<BudgetEntity>> = repository.budgetsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recurringRules: StateFlow<List<RecurringTransactionEntity>> = repository.recurringFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activityLogs: StateFlow<List<ActivityLogEntity>> = repository.activityLogsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val shortcuts: StateFlow<List<QuickShortcutEntity>> = repository.shortcutsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var lastInteractionMillis: Long = System.currentTimeMillis()

    val visibleTransactions: StateFlow<List<TransactionEntity>> = combine(
        allTransactions,
        authState
    ) { list, auth ->
        val staff = (auth as? AuthState.Authenticated)?.staff ?: return@combine emptyList()
        list.filter { tx ->
            val scopeOk = when (tx.scope) {
                FinanceScope.PERSONAL.name -> staff.role == StaffRole.ADMIN.name || staff.canAccessPersonal
                FinanceScope.BUSINESS.name -> staff.role == StaffRole.ADMIN.name || staff.canAccessBusiness
                else -> true
            }
            val ownerOk = staff.role == StaffRole.ADMIN.name || staff.canViewAllTransactions || tx.createdByStaffId == staff.id
            scopeOk && ownerOk
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val visibleAccounts: StateFlow<List<FinancialAccountEntity>> = combine(
        accounts,
        authState
    ) { list, auth ->
        val staff = (auth as? AuthState.Authenticated)?.staff ?: return@combine emptyList()
        if (staff.role == StaffRole.ADMIN.name) return@combine list
        list.filter { acc ->
            when (acc.scope) {
                FinanceScope.PERSONAL.name -> staff.canAccessPersonal
                FinanceScope.BUSINESS.name -> staff.canAccessBusiness
                else -> true
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val accountBalances: StateFlow<List<AccountBalance>> = combine(
        visibleAccounts,
        allTransactions
    ) { accs, txs ->
        FinancialEngine.computeAccountBalances(accs, txs)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dashboardSummary: StateFlow<DashboardSummary> = combine(
        preferences,
        visibleAccounts,
        visibleTransactions,
        categories,
        budgets
    ) { prefs, accs, txs, cats, bgs ->
        FinancialEngine.computeDashboard(prefs.activeScopeFilter, accs, txs, cats, bgs)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardSummary())

    val filteredTransactions: StateFlow<List<TransactionEntity>> = combine(
        visibleTransactions,
        searchFilter,
        categories,
        accounts
    ) { txs, f, cats, accs ->
        val catMap = cats.associateBy { it.id }
        val accMap = accs.associateBy { it.id }
        val q = f.query.trim().lowercase()
        val matched = txs.filter { tx ->
            val typeOk = f.typeFilter == null || tx.type == f.typeFilter.name
            val scopeOk = f.scopeFilter.matches(runCatching { FinanceScope.valueOf(tx.scope) }.getOrDefault(FinanceScope.PERSONAL))
            val catOk = f.categoryId == null || tx.categoryId == f.categoryId
            val accOk = f.accountId == null || tx.accountId == f.accountId || tx.toAccountId == f.accountId
            val payOk = f.paymentMethod == null || tx.paymentMethod == f.paymentMethod.name
            val staffOk = f.staffName.isNullOrBlank() || tx.createdByStaffName.equals(f.staffName, ignoreCase = true)
            val outOk = !f.outstandingOnly || tx.isOutstanding
            val dateOk = (f.startMillis == null || tx.dateEpochMillis >= MoneyFormatter.startOfDay(f.startMillis)) &&
                (f.endMillis == null || tx.dateEpochMillis <= MoneyFormatter.endOfDay(f.endMillis))
            val queryOk = if (q.isEmpty()) true else {
                val catName = tx.categoryId?.let { catMap[it]?.name }.orEmpty()
                val accName = accMap[tx.accountId]?.name.orEmpty()
                val amtStr = MoneyFormatter.centsToPlainDecimal(tx.amountCents)
                val dateStr = MoneyFormatter.formatDate(tx.dateEpochMillis, "yyyy-MM-dd dd MMM yyyy")
                tx.title.lowercase().contains(q) ||
                    tx.partyName.lowercase().contains(q) ||
                    tx.personName.lowercase().contains(q) ||
                    tx.description.lowercase().contains(q) ||
                    tx.notes.lowercase().contains(q) ||
                    tx.referenceNumber.lowercase().contains(q) ||
                    tx.createdByStaffName.lowercase().contains(q) ||
                    tx.paymentMethod.lowercase().contains(q) ||
                    catName.lowercase().contains(q) ||
                    accName.lowercase().contains(q) ||
                    amtStr.contains(q) ||
                    dateStr.lowercase().contains(q)
            }
            typeOk && scopeOk && catOk && accOk && payOk && staffOk && outOk && dateOk && queryOk
        }
        when (f.sort) {
            TransactionSort.DATE_DESC -> matched.sortedWith(compareByDescending<TransactionEntity> { it.dateEpochMillis }.thenByDescending { it.id })
            TransactionSort.DATE_ASC -> matched.sortedBy { it.dateEpochMillis }
            TransactionSort.AMOUNT_DESC -> matched.sortedByDescending { it.amountCents }
            TransactionSort.AMOUNT_ASC -> matched.sortedBy { it.amountCents }
            TransactionSort.TITLE_ASC -> matched.sortedBy { it.title.lowercase() }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val currentBudgetStatuses: StateFlow<List<BudgetStatus>> = combine(
        budgets,
        visibleTransactions,
        categories
    ) { bgs, txs, cats ->
        FinancialEngine.computeBudgetStatuses(bgs, txs, cats, MoneyFormatter.yearMonthFromMillis(System.currentTimeMillis()))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val insights: StateFlow<FinancialInsights> = combine(
        preferences,
        visibleTransactions,
        categories
    ) { prefs, txs, cats ->
        FinancialEngine.computeInsights(prefs.activeScopeFilter, txs, cats)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        FinancialInsights(null, 0L, 0L, null, 0L, null, emptyList(), emptyList(), emptyList(), emptyList())
    )

    val reportData: StateFlow<FinancialReportData> = combine(
        reportFilter,
        visibleAccounts,
        visibleTransactions,
        categories,
        preferences
    ) { rf, accs, txs, cats, prefs ->
        val (start, end) = FinancialEngine.periodBounds(rf.period, rf.anchorMillis, rf.customStartMillis, rf.customEndMillis)
        FinancialEngine.buildReport(
            reportType = rf.reportType,
            period = rf.period,
            scopeFilter = rf.scopeFilter,
            startMillis = start,
            endMillis = end,
            allAccounts = accs,
            allTransactions = txs,
            categories = cats,
            filterCategoryId = rf.categoryId,
            filterAccountId = rf.accountId,
            filterStaffName = rf.staffName,
            filterPaymentMethod = rf.paymentMethod,
            datePattern = prefs.dateFormatPattern
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        FinancialEngine.buildReport(
            ReportType.CASH_FLOW, ReportPeriod.MONTHLY, ScopeFilter.ALL,
            MoneyFormatter.startOfMonth(System.currentTimeMillis()),
            MoneyFormatter.endOfMonth(System.currentTimeMillis()),
            emptyList(), emptyList(), emptyList()
        )
    )

    init {
        viewModelScope.launch {
            repository.ensureSeededDefaults()
            val hasAdmin = repository.hasAdminAccount()
            _authState.value = if (hasAdmin) AuthState.SignedOut else AuthState.NeedsAdminSetup
        }
    }

    fun currentStaff(): StaffMemberEntity? = (_authState.value as? AuthState.Authenticated)?.staff

    fun postMessage(text: String) {
        _message.value = text
    }

    fun clearMessage() {
        _message.value = null
    }

    fun touchActivity() {
        lastInteractionMillis = System.currentTimeMillis()
    }

    fun checkAutoLock() {
        val prefs = preferences.value
        val auth = _authState.value
        if (auth is AuthState.Authenticated && prefs.pinLockEnabled && prefs.autoLockTimeoutMinutes > 0) {
            val elapsed = System.currentTimeMillis() - lastInteractionMillis
            if (elapsed > prefs.autoLockTimeoutMinutes * 60_000L) {
                _authState.value = AuthState.SignedOut
                postMessage("Session locked after inactivity.")
            }
        }
    }

    fun setupInitialAdmin(fullName: String, username: String, password: String, pin: String) {
        viewModelScope.launch {
            if (fullName.isBlank() || username.isBlank() || password.length < 4 || pin.length < 4) {
                postMessage("Please fill all fields (password and PIN min 4 characters).")
                return@launch
            }
            val admin = repository.createInitialAdmin(fullName, username, password, pin)
            lastInteractionMillis = System.currentTimeMillis()
            _authState.value = AuthState.Authenticated(admin)
            repository.processDueRecurringTransactions(admin)
            postMessage("Welcome, ${admin.fullName}! Admin vault created.")
        }
    }

    fun signInPassword(username: String, password: String) {
        viewModelScope.launch {
            val staff = repository.authenticateByPassword(username, password)
            if (staff != null) {
                lastInteractionMillis = System.currentTimeMillis()
                _authState.value = AuthState.Authenticated(staff)
                val count = repository.processDueRecurringTransactions(staff)
                if (count > 0) postMessage("Auto-recorded $count due recurring transaction(s).")
            } else {
                postMessage("Invalid username, password, or inactive account.")
            }
        }
    }

    fun signInPin(staffId: Long, pin: String) {
        viewModelScope.launch {
            val staff = repository.authenticateByPin(staffId, pin)
            if (staff != null) {
                lastInteractionMillis = System.currentTimeMillis()
                _authState.value = AuthState.Authenticated(staff)
                val count = repository.processDueRecurringTransactions(staff)
                if (count > 0) postMessage("Auto-recorded $count due recurring transaction(s).")
            } else {
                postMessage("Incorrect PIN.")
            }
        }
    }

    fun unlockWithBiometric(staff: StaffMemberEntity) {
        viewModelScope.launch {
            if (!staff.isActive) {
                postMessage("This account is inactive.")
                return@launch
            }
            lastInteractionMillis = System.currentTimeMillis()
            _authState.value = AuthState.Authenticated(staff)
            repository.logActivity(staff, "LOGIN", "AUTH", staff.id, "Unlocked with biometric authentication")
            val count = repository.processDueRecurringTransactions(staff)
            if (count > 0) postMessage("Auto-recorded $count due recurring transaction(s).")
        }
    }

    fun lockSession() {
        _authState.value = AuthState.SignedOut
    }

    fun setScopeFilter(filter: ScopeFilter) {
        viewModelScope.launch {
            repository.preferences.setScopeFilter(filter)
            _reportFilter.value = _reportFilter.value.copy(scopeFilter = filter)
        }
    }

    fun updatePreferences(transform: (AppPreferences) -> AppPreferences) {
        viewModelScope.launch {
            repository.preferences.update(transform)
        }
    }

    fun updateSearchFilter(transform: (SearchFilterState) -> SearchFilterState) {
        _searchFilter.value = transform(_searchFilter.value)
    }

    fun resetSearchFilters() {
        _searchFilter.value = SearchFilterState()
    }

    fun updateReportFilter(transform: (ReportFilterState) -> ReportFilterState) {
        _reportFilter.value = transform(_reportFilter.value)
    }

    suspend fun findDuplicates(
        type: String,
        scope: String,
        amountCents: Long,
        dateMillis: Long,
        title: String,
        excludeId: Long? = null
    ): List<TransactionEntity> = repository.findDuplicateWarnings(type, scope, amountCents, dateMillis, title, excludeId)

    fun saveTransaction(tx: TransactionEntity, isEdit: Boolean, onSaved: () -> Unit = {}) {
        val actor = currentStaff() ?: return
        viewModelScope.launch {
            repository.saveTransaction(actor, tx, isEdit)
            postMessage(if (isEdit) "Transaction updated." else "${tx.type.lowercase().replaceFirstChar { it.uppercase() }} saved.")
            onSaved()
        }
    }

    fun deleteTransaction(tx: TransactionEntity, onDeleted: () -> Unit = {}) {
        val actor = currentStaff() ?: return
        if (actor.role != StaffRole.ADMIN.name && !actor.canDeleteTransactions) {
            postMessage("Permission denied: only authorized users can delete records.")
            return
        }
        viewModelScope.launch {
            repository.deleteTransaction(actor, tx)
            postMessage("Transaction deleted.")
            onDeleted()
        }
    }

    fun duplicateTransaction(tx: TransactionEntity) {
        val actor = currentStaff() ?: return
        viewModelScope.launch {
            repository.duplicateTransaction(actor, tx)
            postMessage("Transaction duplicated to today.")
        }
    }

    fun markTransactionPaid(tx: TransactionEntity) {
        val actor = currentStaff() ?: return
        viewModelScope.launch {
            repository.markTransactionPaid(actor, tx)
            postMessage("Marked '${tx.title}' as settled.")
        }
    }

    fun saveAccount(account: FinancialAccountEntity, onDone: () -> Unit = {}) {
        val actor = currentStaff() ?: return
        viewModelScope.launch {
            repository.saveAccount(actor, account)
            postMessage("Account saved.")
            onDone()
        }
    }

    fun toggleArchiveAccount(account: FinancialAccountEntity) {
        val actor = currentStaff() ?: return
        viewModelScope.launch {
            repository.toggleArchiveAccount(actor, account)
            postMessage(if (account.isArchived) "Account restored." else "Account archived.")
        }
    }

    fun saveCategory(category: CategoryEntity, onDone: () -> Unit = {}) {
        val actor = currentStaff() ?: return
        viewModelScope.launch {
            repository.saveCategory(actor, category)
            postMessage("Category saved.")
            onDone()
        }
    }

    fun deleteCategory(category: CategoryEntity) {
        val actor = currentStaff() ?: return
        viewModelScope.launch {
            val ok = repository.deleteCategoryIfUnused(actor, category)
            postMessage(if (ok) "Category removed." else "Cannot delete: category is used by existing transactions.")
        }
    }

    fun saveBudget(budget: BudgetEntity, onDone: () -> Unit = {}) {
        val actor = currentStaff() ?: return
        viewModelScope.launch {
            repository.upsertBudget(actor, budget)
            postMessage("Budget updated.")
            onDone()
        }
    }

    fun deleteBudget(budget: BudgetEntity) {
        val actor = currentStaff() ?: return
        viewModelScope.launch {
            repository.deleteBudget(actor, budget)
            postMessage("Budget removed.")
        }
    }

    fun saveRecurring(item: RecurringTransactionEntity, onDone: () -> Unit = {}) {
        val actor = currentStaff() ?: return
        viewModelScope.launch {
            repository.saveRecurring(actor, item)
            repository.processDueRecurringTransactions(actor)
            postMessage("Recurring schedule saved.")
            onDone()
        }
    }

    fun deleteRecurring(item: RecurringTransactionEntity) {
        val actor = currentStaff() ?: return
        viewModelScope.launch {
            repository.deleteRecurring(actor, item)
            postMessage("Recurring schedule deleted.")
        }
    }

    fun processRecurringNow() {
        val actor = currentStaff() ?: return
        viewModelScope.launch {
            val count = repository.processDueRecurringTransactions(actor)
            postMessage(if (count > 0) "Recorded $count due recurring transaction(s)." else "All recurring schedules are up to date.")
        }
    }

    fun addStaff(staff: StaffMemberEntity, password: String, pin: String, onDone: () -> Unit = {}) {
        val actor = currentStaff() ?: return
        viewModelScope.launch {
            val res = repository.addStaffMember(actor, staff, password, pin)
            if (res.isSuccess) {
                postMessage("Staff member '${staff.fullName}' added.")
                onDone()
            } else {
                postMessage("Could not add staff (username may already exist).")
            }
        }
    }

    fun updateStaff(staff: StaffMemberEntity, newPassword: String? = null, newPin: String? = null, onDone: () -> Unit = {}) {
        val actor = currentStaff() ?: return
        viewModelScope.launch {
            repository.updateStaffMember(actor, staff, newPassword, newPin)
            if (actor.id == staff.id) {
                _authState.value = AuthState.Authenticated(staff)
            }
            postMessage("Staff account updated.")
            onDone()
        }
    }

    fun deleteStaff(staff: StaffMemberEntity) {
        val actor = currentStaff() ?: return
        if (staff.id == actor.id) {
            postMessage("You cannot delete the currently signed-in account.")
            return
        }
        viewModelScope.launch {
            repository.deleteStaffMember(actor, staff)
            postMessage("Staff account removed.")
        }
    }

    suspend fun copyReceipt(uri: Uri): String? = repository.copyReceiptToInternalStorage(uri)

    fun createCameraFile(): File = repository.createCameraOutputFile()

    fun useShortcut(shortcut: QuickShortcutEntity) {
        viewModelScope.launch {
            repository.incrementShortcutUsage(shortcut)
        }
    }

    suspend fun buildBackup(passphrase: String?): String? {
        val actor = currentStaff() ?: return null
        return repository.createBackupPayload(actor, passphrase)
    }

    fun restoreBackup(rawPayload: String, passphrase: String?, onSuccess: () -> Unit = {}) {
        val actor = currentStaff() ?: return
        viewModelScope.launch {
            val res = repository.restoreFromBackup(actor, rawPayload, passphrase)
            res.onSuccess { count ->
                postMessage("Restored $count transaction(s) from backup.")
                onSuccess()
            }.onFailure { err ->
                postMessage("Restore failed: ${err.message ?: "Invalid backup or passphrase."}")
            }
        }
    }

    fun logExport(format: String) {
        val actor = currentStaff() ?: return
        viewModelScope.launch {
            repository.logActivity(actor, "EXPORT", "REPORT", null, "Exported $format financial report")
        }
    }

    class Factory(private val repository: SmartExpenseRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository) as T
        }
    }
}
