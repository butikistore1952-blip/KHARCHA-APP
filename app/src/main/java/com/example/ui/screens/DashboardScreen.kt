package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RemoveCircle
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.CategoryEntity
import com.example.data.db.FinancialAccountEntity
import com.example.data.db.QuickShortcutEntity
import com.example.data.db.StaffMemberEntity
import com.example.data.db.TransactionEntity
import com.example.data.model.ScopeFilter
import com.example.data.model.StaffRole
import com.example.data.model.TransactionType
import com.example.data.prefs.AppPreferences
import com.example.data.repo.DashboardSummary
import com.example.ui.components.CategoryDonutChart
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.IncomeExpenseBarChart
import com.example.ui.components.ScopeSegmentedSwitch
import com.example.ui.components.SectionHeader
import com.example.ui.components.TransactionListRow
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.MoneyStyleLarge
import com.example.ui.theme.MoneyStyleMedium
import com.example.ui.theme.MoneyStyleSmall
import com.example.util.MoneyFormatter

@Composable
fun DashboardScreen(
    staff: StaffMemberEntity,
    summary: DashboardSummary,
    prefs: AppPreferences,
    categories: List<CategoryEntity>,
    accounts: List<FinancialAccountEntity>,
    shortcuts: List<QuickShortcutEntity>,
    onScopeChange: (ScopeFilter) -> Unit,
    onAddExpense: () -> Unit,
    onAddIncome: () -> Unit,
    onTransfer: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenBudgets: () -> Unit,
    onShortcutClick: (QuickShortcutEntity) -> Unit,
    onTransactionClick: (TransactionEntity) -> Unit,
    onLockClick: () -> Unit
) {
    val financeColors = LocalFinanceColors.current
    val currency = prefs.currency
    val catMap = categories.associateBy { it.id }
    val accMap = accounts.associateBy { it.id }

    val allowPersonal = staff.role == StaffRole.ADMIN.name || staff.canAccessPersonal
    val allowBusiness = staff.role == StaffRole.ADMIN.name || staff.canAccessBusiness

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Brand & Staff Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (prefs.activeScopeFilter == ScopeFilter.BUSINESS && prefs.businessName.isNotBlank())
                            prefs.businessName else "Smart Expense Pro",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${staff.fullName} • ${if (staff.role == StaffRole.ADMIN.name) "Administrator" else "Staff"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onLockClick,
                    modifier = Modifier.testTag("lock_session_button")
                ) {
                    Icon(
                        Icons.Default.Lock,
                        contentDescription = "Lock vault",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Scope Switcher
        item {
            ScopeSegmentedSwitch(
                selected = prefs.activeScopeFilter,
                allowPersonal = allowPersonal,
                allowBusiness = allowBusiness,
                onSelect = onScopeChange
            )
        }

        // Hero Balance Card
        item {
            val heroGradient = when (prefs.activeScopeFilter) {
                ScopeFilter.BUSINESS -> Brush.linearGradient(
                    listOf(Color(0xFF2563EB), Color(0xFF3B82F6), Color(0xFF1D4ED8))
                )
                else -> Brush.linearGradient(
                    listOf(Color(0xFF0D9488), Color(0xFF14B8A6), Color(0xFF0F766E))
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(heroGradient)
                    .padding(20.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "TOTAL AVAILABLE BALANCE",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.78f),
                            fontWeight = FontWeight.SemiBold
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(ChampagneGold.copy(alpha = 0.25f))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = prefs.activeScopeFilter.label.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = ChampagneGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = MoneyFormatter.formatCents(summary.totalAvailableBalanceCents, currency),
                        style = MoneyStyleLarge,
                        color = Color.White
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HeroMiniMetric(
                            label = "Cash",
                            value = MoneyFormatter.formatCentsCompact(summary.cashBalanceCents, currency),
                            icon = Icons.Default.AccountBalanceWallet,
                            modifier = Modifier.weight(1f)
                        )
                        HeroMiniMetric(
                            label = "Bank",
                            value = MoneyFormatter.formatCentsCompact(summary.bankBalanceCents, currency),
                            icon = Icons.Default.AccountBalance,
                            modifier = Modifier.weight(1f)
                        )
                        HeroMiniMetric(
                            label = "Savings",
                            value = MoneyFormatter.formatCentsCompact(summary.savingsBalanceCents, currency),
                            icon = Icons.Default.Savings,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (prefs.activeScopeFilter == ScopeFilter.ALL && allowPersonal && allowBusiness) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.1f))
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "Personal: ${MoneyFormatter.formatCentsCompact(summary.personalBalanceCents, currency)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                            Text(
                                "Business: ${MoneyFormatter.formatCentsCompact(summary.businessBalanceCents, currency)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ChampagneGold
                            )
                        }
                    }
                }
            }
        }

        // Budget Threshold Alert Banner
        if (summary.activeBudgetAlerts.isNotEmpty()) {
            item {
                val topAlert = summary.activeBudgetAlerts.first()
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenBudgets() },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (topAlert.alertLevel >= 100)
                            MaterialTheme.colorScheme.errorContainer
                        else MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Default.Warning,
                            contentDescription = "Budget warning",
                            tint = if (topAlert.alertLevel >= 100)
                                MaterialTheme.colorScheme.error
                            else financeColors.warning
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${topAlert.label}: ${topAlert.percentUsed.toInt()}% used",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Spent ${MoneyFormatter.formatCents(topAlert.spentCents, currency)} of ${MoneyFormatter.formatCents(topAlert.budget.limitCents, currency)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }

        // Today / Week / Month / Outstanding KPI Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(
                        title = "Today's Expense",
                        value = MoneyFormatter.formatCents(summary.todayExpenseCents, currency),
                        valueColor = financeColors.expense,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        title = "Today's Income",
                        value = MoneyFormatter.formatCents(summary.todayIncomeCents, currency),
                        valueColor = financeColors.income,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(
                        title = "This Month Expense",
                        value = MoneyFormatter.formatCents(summary.monthExpenseCents, currency),
                        valueColor = financeColors.expense,
                        subtitle = "This week: ${MoneyFormatter.formatCentsCompact(summary.weekExpenseCents, currency)}",
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        title = "This Month Income",
                        value = MoneyFormatter.formatCents(summary.monthIncomeCents, currency),
                        valueColor = financeColors.income,
                        subtitle = "Net: ${MoneyFormatter.formatCentsCompact(summary.netMonthSavingsCents, currency)}",
                        modifier = Modifier.weight(1f)
                    )
                }
                if (summary.outstandingPayableCents > 0L || summary.outstandingReceivableCents > 0L) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatTile(
                            title = "Outstanding Payable",
                            value = MoneyFormatter.formatCents(summary.outstandingPayableCents, currency),
                            valueColor = financeColors.warning,
                            modifier = Modifier.weight(1f)
                        )
                        StatTile(
                            title = "Outstanding Receivable",
                            value = MoneyFormatter.formatCents(summary.outstandingReceivableCents, currency),
                            valueColor = financeColors.transfer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Quick Actions (6 actions in 2x3 grid)
        item {
            SectionHeader(title = "Quick Actions")
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickActionTile(
                        label = "Add Expense",
                        icon = Icons.Default.RemoveCircle,
                        tint = financeColors.expense,
                        onClick = onAddExpense,
                        enabled = staff.role == StaffRole.ADMIN.name || staff.canRecordExpense,
                        modifier = Modifier.weight(1f).testTag("qa_add_expense")
                    )
                    QuickActionTile(
                        label = "Add Income",
                        icon = Icons.Default.AddCircle,
                        tint = financeColors.income,
                        onClick = onAddIncome,
                        enabled = staff.role == StaffRole.ADMIN.name || staff.canRecordIncome,
                        modifier = Modifier.weight(1f).testTag("qa_add_income")
                    )
                    QuickActionTile(
                        label = "Transfer",
                        icon = Icons.AutoMirrored.Filled.CompareArrows,
                        tint = financeColors.transfer,
                        onClick = onTransfer,
                        enabled = staff.role == StaffRole.ADMIN.name || staff.canTransfer,
                        modifier = Modifier.weight(1f).testTag("qa_transfer")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickActionTile(
                        label = "Reports",
                        icon = Icons.Default.Assessment,
                        tint = MaterialTheme.colorScheme.primary,
                        onClick = onOpenReports,
                        enabled = staff.role == StaffRole.ADMIN.name || staff.canViewReports,
                        modifier = Modifier.weight(1f).testTag("qa_reports")
                    )
                    QuickActionTile(
                        label = "History",
                        icon = Icons.Default.History,
                        tint = MaterialTheme.colorScheme.tertiary,
                        onClick = onOpenHistory,
                        modifier = Modifier.weight(1f).testTag("qa_history")
                    )
                    QuickActionTile(
                        label = "Accounts",
                        icon = Icons.Default.AccountBalance,
                        tint = ChampagneGold,
                        onClick = onOpenAccounts,
                        modifier = Modifier.weight(1f).testTag("qa_accounts")
                    )
                }
            }
        }

        // Frequently Used Shortcuts
        if (shortcuts.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    shortcuts.forEach { sc ->
                        AssistChip(
                            onClick = { onShortcutClick(sc) },
                            label = { Text(sc.title, maxLines = 1) },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.Bolt,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = if (sc.type == TransactionType.INCOME.name) financeColors.income else financeColors.expense
                                )
                            }
                        )
                    }
                }
            }
        }

        // Monthly Income vs Expense Chart
        if (prefs.showAnalyticsCard) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        SectionHeader(title = "Income vs Expense (6 Months)")
                        Spacer(Modifier.height(10.dp))
                        IncomeExpenseBarChart(points = summary.monthlySeries)
                    }
                }
            }
        }

        // Highest Spending Categories Donut
        if (prefs.showCategoryCard) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        SectionHeader(
                            title = "Top Spending Categories",
                            actionLabel = "Reports",
                            onAction = onOpenReports
                        )
                        Spacer(Modifier.height(10.dp))
                        CategoryDonutChart(items = summary.topCategories, currency = currency)
                    }
                }
            }
        }

        // Recent Transactions
        if (prefs.showRecentCard) {
            item {
                SectionHeader(
                    title = "Recent Transactions",
                    actionLabel = "View All",
                    onAction = onOpenHistory
                )
            }
            if (summary.recentTransactions.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "No transactions recorded yet",
                        subtitle = "Tap Add Expense or Add Income above to record your first entry."
                    )
                }
            } else {
                items(summary.recentTransactions, key = { it.id }) { tx ->
                    TransactionListRow(
                        tx = tx,
                        category = tx.categoryId?.let { catMap[it] },
                        account = accMap[tx.accountId],
                        toAccount = tx.toAccountId?.let { accMap[it] },
                        currency = currency,
                        datePattern = prefs.dateFormatPattern,
                        onClick = { onTransactionClick(tx) }
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroMiniMetric(
    label: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(icon, contentDescription = null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(13.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = value,
            style = MoneyStyleSmall,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StatTile(
    title: String,
    value: String,
    valueColor: Color,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
            Text(
                value,
                style = MoneyStyleMedium,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(74.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = if (enabled) 1f else 0.5f),
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.height(5.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
