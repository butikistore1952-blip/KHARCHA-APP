package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.db.QuickShortcutEntity
import com.example.data.db.TransactionEntity
import com.example.data.model.FinanceScope
import com.example.data.model.PaymentMethod
import com.example.data.model.ScopeFilter
import com.example.data.model.StaffRole
import com.example.data.model.TransactionType
import com.example.ui.AuthState
import com.example.ui.MainViewModel
import com.example.ui.screens.AccountsScreen
import com.example.ui.screens.AdminSetupScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.MoreAndSettingsScreen
import com.example.ui.screens.PlanningScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SignInScreen
import com.example.ui.screens.TransactionDetailDialog
import com.example.ui.screens.TransactionEditorScreen
import com.example.ui.screens.TransactionsScreen
import com.example.ui.theme.SmartExpenseTheme

private enum class AppTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DASHBOARD("Home", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    HISTORY("Ledger", Icons.Filled.History, Icons.Outlined.History),
    PLANNING("Plan", Icons.Filled.Insights, Icons.Outlined.Insights),
    REPORTS("Reports", Icons.Filled.Assessment, Icons.Outlined.Assessment),
    MORE("More", Icons.Filled.MoreHoriz, Icons.Outlined.MoreHoriz)
}

private data class EditorRequest(
    val type: TransactionType = TransactionType.EXPENSE,
    val scope: FinanceScope = FinanceScope.PERSONAL,
    val dateMillis: Long = System.currentTimeMillis(),
    val existing: TransactionEntity? = null,
    val prefillTitle: String = "",
    val prefillAmountCents: Long = 0L,
    val prefillCategoryId: Long? = null,
    val prefillAccountId: Long? = null,
    val prefillPaymentMethod: PaymentMethod? = null
)

class MainActivity : ComponentActivity() {
    private lateinit var mainViewModel: MainViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as SmartExpenseApp
        setContent {
            val vm: MainViewModel = viewModel(factory = MainViewModel.Factory(app.container.repository))
            mainViewModel = vm
            val prefs by vm.preferences.collectAsStateWithLifecycle()

            SmartExpenseTheme(themeMode = prefs.themeMode) {
                SmartExpenseRoot(vm)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::mainViewModel.isInitialized) {
            mainViewModel.checkAutoLock()
        }
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        if (::mainViewModel.isInitialized) {
            mainViewModel.touchActivity()
        }
    }
}

@Composable
private fun SmartExpenseRoot(vm: MainViewModel) {
    val authState by vm.authState.collectAsStateWithLifecycle()
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val staffList by vm.staffList.collectAsStateWithLifecycle()
    val accounts by vm.visibleAccounts.collectAsStateWithLifecycle()
    val accountBalances by vm.accountBalances.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val visibleTransactions by vm.visibleTransactions.collectAsStateWithLifecycle()
    val filteredTransactions by vm.filteredTransactions.collectAsStateWithLifecycle()
    val dashboardSummary by vm.dashboardSummary.collectAsStateWithLifecycle()
    val searchFilter by vm.searchFilter.collectAsStateWithLifecycle()
    val reportFilter by vm.reportFilter.collectAsStateWithLifecycle()
    val reportData by vm.reportData.collectAsStateWithLifecycle()
    val budgetStatuses by vm.currentBudgetStatuses.collectAsStateWithLifecycle()
    val recurringRules by vm.recurringRules.collectAsStateWithLifecycle()
    val insights by vm.insights.collectAsStateWithLifecycle()
    val activityLogs by vm.activityLogs.collectAsStateWithLifecycle()
    val shortcuts by vm.shortcuts.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(message) {
        if (message != null) {
            snackbarHostState.showSnackbar(message!!)
            vm.clearMessage()
        }
    }

    var currentTab by remember { mutableStateOf(AppTab.DASHBOARD) }
    var showAccountsSubScreen by remember { mutableStateOf(false) }
    var editorRequest by remember { mutableStateOf<EditorRequest?>(null) }
    var selectedTxForDetail by remember { mutableStateOf<TransactionEntity?>(null) }

    when (val auth = authState) {
        is AuthState.Loading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }

        is AuthState.NeedsAdminSetup -> {
            Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { _ ->
                AdminSetupScreen(
                    onCreateAdmin = { name, user, pass, pin ->
                        vm.setupInitialAdmin(name, user, pass, pin)
                    }
                )
            }
        }

        is AuthState.SignedOut -> {
            Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { _ ->
                SignInScreen(
                    staffList = staffList,
                    biometricEnabled = prefs.biometricEnabled,
                    onSignInPassword = { u, p -> vm.signInPassword(u, p) },
                    onSignInPin = { id, pin -> vm.signInPin(id, pin) },
                    onBiometricSuccess = { vm.unlockWithBiometric(it) },
                    onShowError = { vm.postMessage(it) }
                )
            }
        }

        is AuthState.Authenticated -> {
            val activeStaff = auth.staff
            val defaultScope = when (prefs.activeScopeFilter) {
                ScopeFilter.BUSINESS -> FinanceScope.BUSINESS
                else -> if (activeStaff.role == StaffRole.ADMIN.name || activeStaff.canAccessPersonal)
                    FinanceScope.PERSONAL else FinanceScope.BUSINESS
            }

            // Full-screen Transaction Editor overlay
            if (editorRequest != null) {
                val req = editorRequest!!
                Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { _ ->
                    TransactionEditorScreen(
                        staff = activeStaff,
                        initialType = req.type,
                        initialScope = req.scope,
                        initialDateMillis = req.dateMillis,
                        existing = req.existing,
                        prefillTitle = req.prefillTitle,
                        prefillAmountCents = req.prefillAmountCents,
                        prefillCategoryId = req.prefillCategoryId,
                        prefillAccountId = req.prefillAccountId,
                        prefillPaymentMethod = req.prefillPaymentMethod,
                        accounts = accounts,
                        categories = categories,
                        prefs = prefs,
                        onCheckDuplicates = { t, s, amt, d, title, ex ->
                            vm.findDuplicates(t, s, amt, d, title, ex)
                        },
                        onCopyReceipt = { vm.copyReceipt(it) },
                        onCreateCameraFile = { vm.createCameraFile() },
                        onSave = { tx, isEdit ->
                            vm.saveTransaction(tx, isEdit) { editorRequest = null }
                        },
                        onClose = { editorRequest = null },
                        onMessage = { vm.postMessage(it) }
                    )
                }
                return@SmartExpenseRoot
            }

            if (showAccountsSubScreen) {
                BackHandler { showAccountsSubScreen = false }
            }

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                floatingActionButton = {
                    if (!showAccountsSubScreen && currentTab in listOf(AppTab.DASHBOARD, AppTab.HISTORY)) {
                        FloatingActionButton(
                            onClick = {
                                editorRequest = EditorRequest(
                                    type = TransactionType.EXPENSE,
                                    scope = defaultScope
                                )
                            },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("fab_add_transaction")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add transaction")
                        }
                    }
                },
                bottomBar = {
                    NavigationBar(
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = !showAccountsSubScreen && currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    showAccountsSubScreen = false
                                    currentTab = tab
                                },
                                icon = {
                                    Icon(
                                        if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (showAccountsSubScreen) {
                        AccountsScreen(
                            staff = activeStaff,
                            accountBalances = accountBalances,
                            prefs = prefs,
                            onSaveAccount = { vm.saveAccount(it) },
                            onToggleArchive = { vm.toggleArchiveAccount(it) },
                            onOpenTransfer = {
                                editorRequest = EditorRequest(type = TransactionType.TRANSFER, scope = defaultScope)
                            },
                            onViewAccountHistory = { acc ->
                                vm.updateSearchFilter { it.copy(accountId = acc.id) }
                                showAccountsSubScreen = false
                                currentTab = AppTab.HISTORY
                            }
                        )
                    } else {
                        when (currentTab) {
                            AppTab.DASHBOARD -> DashboardScreen(
                                staff = activeStaff,
                                summary = dashboardSummary,
                                prefs = prefs,
                                categories = categories,
                                accounts = accounts,
                                shortcuts = shortcuts,
                                onScopeChange = { vm.setScopeFilter(it) },
                                onAddExpense = { editorRequest = EditorRequest(TransactionType.EXPENSE, defaultScope) },
                                onAddIncome = { editorRequest = EditorRequest(TransactionType.INCOME, defaultScope) },
                                onTransfer = { editorRequest = EditorRequest(TransactionType.TRANSFER, defaultScope) },
                                onOpenReports = { currentTab = AppTab.REPORTS },
                                onOpenHistory = { currentTab = AppTab.HISTORY },
                                onOpenAccounts = { showAccountsSubScreen = true },
                                onOpenBudgets = { currentTab = AppTab.PLANNING },
                                onShortcutClick = { sc: QuickShortcutEntity ->
                                    vm.useShortcut(sc)
                                    editorRequest = EditorRequest(
                                        type = runCatching { TransactionType.valueOf(sc.type) }.getOrDefault(TransactionType.EXPENSE),
                                        scope = runCatching { FinanceScope.valueOf(sc.scope) }.getOrDefault(defaultScope),
                                        prefillTitle = sc.title,
                                        prefillAmountCents = sc.amountCents,
                                        prefillCategoryId = sc.categoryId,
                                        prefillAccountId = sc.accountId,
                                        prefillPaymentMethod = runCatching { PaymentMethod.valueOf(sc.paymentMethod) }.getOrDefault(PaymentMethod.CASH)
                                    )
                                },
                                onTransactionClick = { selectedTxForDetail = it },
                                onLockClick = { vm.lockSession() }
                            )

                            AppTab.HISTORY -> TransactionsScreen(
                                transactions = filteredTransactions,
                                allVisibleTransactions = visibleTransactions,
                                searchFilter = searchFilter,
                                categories = categories,
                                accounts = accounts,
                                prefs = prefs,
                                onUpdateFilter = { vm.updateSearchFilter(it) },
                                onResetFilters = { vm.resetSearchFilters() },
                                onTransactionClick = { selectedTxForDetail = it },
                                onAddOnDate = { dateMillis ->
                                    editorRequest = EditorRequest(
                                        type = TransactionType.EXPENSE,
                                        scope = defaultScope,
                                        dateMillis = dateMillis
                                    )
                                }
                            )

                            AppTab.PLANNING -> PlanningScreen(
                                staff = activeStaff,
                                budgets = budgetStatuses,
                                recurringRules = recurringRules,
                                insights = insights,
                                categories = categories,
                                accounts = accounts,
                                prefs = prefs,
                                onSaveBudget = { vm.saveBudget(it) },
                                onDeleteBudget = { vm.deleteBudget(it) },
                                onSaveRecurring = { vm.saveRecurring(it) },
                                onDeleteRecurring = { vm.deleteRecurring(it) },
                                onProcessRecurringNow = { vm.processRecurringNow() }
                            )

                            AppTab.REPORTS -> ReportsScreen(
                                staff = activeStaff,
                                report = reportData,
                                filterState = reportFilter,
                                categories = categories,
                                accounts = accounts,
                                prefs = prefs,
                                onUpdateFilter = { vm.updateReportFilter(it) },
                                onToggleLandscape = { land -> vm.updatePreferences { it.copy(pdfLandscape = land) } },
                                onLogExport = { vm.logExport(it) },
                                onMessage = { vm.postMessage(it) }
                            )

                            AppTab.MORE -> MoreAndSettingsScreen(
                                staff = activeStaff,
                                staffList = staffList,
                                categories = categories,
                                activityLogs = activityLogs,
                                transactions = visibleTransactions,
                                prefs = prefs,
                                onUpdatePrefs = { vm.updatePreferences(it) },
                                onSaveCategory = { vm.saveCategory(it) },
                                onDeleteCategory = { vm.deleteCategory(it) },
                                onAddStaff = { s, p, pin -> vm.addStaff(s, p, pin) },
                                onUpdateStaff = { s, p, pin -> vm.updateStaff(s, p, pin) },
                                onDeleteStaff = { vm.deleteStaff(it) },
                                onBuildBackup = { vm.buildBackup(it) },
                                onRestoreBackup = { raw, pass -> vm.restoreBackup(raw, pass) },
                                onLockSession = { vm.lockSession() },
                                onMessage = { vm.postMessage(it) }
                            )
                        }
                    }
                }
            }

            if (selectedTxForDetail != null) {
                val tx = selectedTxForDetail!!
                TransactionDetailDialog(
                    tx = tx,
                    category = tx.categoryId?.let { id -> categories.firstOrNull { it.id == id } },
                    account = accounts.firstOrNull { it.id == tx.accountId },
                    toAccount = tx.toAccountId?.let { id -> accounts.firstOrNull { it.id == id } },
                    staff = activeStaff,
                    prefs = prefs,
                    onDismiss = { selectedTxForDetail = null },
                    onEdit = {
                        selectedTxForDetail = null
                        editorRequest = EditorRequest(existing = tx)
                    },
                    onDuplicate = {
                        vm.duplicateTransaction(tx)
                        selectedTxForDetail = null
                    },
                    onMarkPaid = {
                        vm.markTransactionPaid(tx)
                        selectedTxForDetail = null
                    },
                    onDelete = {
                        vm.deleteTransaction(tx) { selectedTxForDetail = null }
                    }
                )
            }
        }
    }
}
