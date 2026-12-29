package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.db.BudgetEntity
import com.example.data.db.CategoryEntity
import com.example.data.db.FinancialAccountEntity
import com.example.data.db.RecurringTransactionEntity
import com.example.data.db.StaffMemberEntity
import com.example.data.model.FinanceScope
import com.example.data.model.PaymentMethod
import com.example.data.model.RecurrenceFrequency
import com.example.data.model.StaffRole
import com.example.data.model.TransactionType
import com.example.data.prefs.AppPreferences
import com.example.data.repo.BudgetStatus
import com.example.data.repo.FinancialInsights
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.IncomeExpenseBarChart
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.MoneyStyleMedium
import com.example.ui.theme.MoneyStyleSmall
import com.example.util.MoneyFormatter

@Composable
fun PlanningScreen(
    staff: StaffMemberEntity,
    budgets: List<BudgetStatus>,
    recurringRules: List<RecurringTransactionEntity>,
    insights: FinancialInsights,
    categories: List<CategoryEntity>,
    accounts: List<FinancialAccountEntity>,
    prefs: AppPreferences,
    onSaveBudget: (BudgetEntity) -> Unit,
    onDeleteBudget: (BudgetEntity) -> Unit,
    onSaveRecurring: (RecurringTransactionEntity) -> Unit,
    onDeleteRecurring: (RecurringTransactionEntity) -> Unit,
    onProcessRecurringNow: () -> Unit,
    initialTab: Int = 0
) {
    var tab by remember { mutableIntStateOf(initialTab) }
    var showBudgetDialog by remember { mutableStateOf(false) }
    var showRecurringDialog by remember { mutableStateOf(false) }
    val canManageBudgets = staff.role == StaffRole.ADMIN.name || staff.canManageBudgets

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
            Text("Planning & Analysis", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            PrimaryTabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Budgets") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Recurring") })
                Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Insights") })
            }
        }

        when (tab) {
            0 -> BudgetsTab(
                budgets = budgets,
                prefs = prefs,
                canManage = canManageBudgets,
                onAdd = { showBudgetDialog = true },
                onDelete = onDeleteBudget
            )
            1 -> RecurringTab(
                rules = recurringRules,
                categories = categories,
                accounts = accounts,
                prefs = prefs,
                onAdd = { showRecurringDialog = true },
                onDelete = onDeleteRecurring,
                onProcessNow = onProcessRecurringNow
            )
            else -> InsightsTab(insights = insights, prefs = prefs)
        }
    }

    if (showBudgetDialog) {
        BudgetFormDialog(
            categories = categories.filter { it.type == "EXPENSE" && it.parentCategoryId == null },
            onDismiss = { showBudgetDialog = false },
            onSave = {
                onSaveBudget(it)
                showBudgetDialog = false
            }
        )
    }

    if (showRecurringDialog) {
        RecurringFormDialog(
            staff = staff,
            categories = categories.filter { it.parentCategoryId == null },
            accounts = accounts.filter { !it.isArchived },
            onDismiss = { showRecurringDialog = false },
            onSave = {
                onSaveRecurring(it)
                showRecurringDialog = false
            }
        )
    }
}

@Composable
private fun BudgetsTab(
    budgets: List<BudgetStatus>,
    prefs: AppPreferences,
    canManage: Boolean,
    onAdd: () -> Unit,
    onDelete: (BudgetEntity) -> Unit
) {
    val financeColors = LocalFinanceColors.current
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Monthly Budgets", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Alerts at 75%, 90%, and 100% usage", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (canManage) {
                    Button(onClick = onAdd, modifier = Modifier.testTag("add_budget_button")) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Set Budget")
                    }
                }
            }
        }
        if (budgets.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No monthly budgets set",
                    subtitle = "Create personal, business, or category-level caps with automatic 75% / 90% / 100% alerts."
                )
            }
        } else {
            items(budgets, key = { it.budget.id }) { status ->
                val color = when (status.alertLevel) {
                    100 -> financeColors.expense
                    90, 75 -> financeColors.warning
                    else -> financeColors.income
                }
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(status.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "${status.budget.scope} • ${MoneyFormatter.formatMonthYear(status.budget.yearMonth)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (status.alertLevel >= 75) {
                                Icon(Icons.Default.Warning, contentDescription = "Alert", tint = color, modifier = Modifier.size(20.dp))
                            }
                            if (canManage) {
                                IconButton(onClick = { onDelete(status.budget) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove budget", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { (status.percentUsed / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(6.dp)),
                            color = color,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            strokeCap = StrokeCap.Round
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                "Spent: ${MoneyFormatter.formatCents(status.spentCents, prefs.currency)} (${status.percentUsed.toInt()}%)",
                                style = MaterialTheme.typography.labelSmall,
                                color = color,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "Left: ${MoneyFormatter.formatCents(status.remainingCents, prefs.currency)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecurringTab(
    rules: List<RecurringTransactionEntity>,
    categories: List<CategoryEntity>,
    accounts: List<FinancialAccountEntity>,
    prefs: AppPreferences,
    onAdd: () -> Unit,
    onDelete: (RecurringTransactionEntity) -> Unit,
    onProcessNow: () -> Unit
) {
    val catMap = remember(categories) { categories.associateBy { it.id } }
    val accMap = remember(accounts) { accounts.associateBy { it.id } }
    val financeColors = LocalFinanceColors.current

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Recurring Entries", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Auto-records without duplicates", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = onProcessNow) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(2.dp))
                        Text("Run")
                    }
                    Button(onClick = onAdd, modifier = Modifier.testTag("add_recurring_button")) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(2.dp))
                        Text("Add")
                    }
                }
            }
        }
        if (rules.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No recurring schedules",
                    subtitle = "Automate rent, school fees, electricity, salaries, insurance, and subscriptions."
                )
            }
        } else {
            items(rules, key = { it.id }) { rule ->
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Repeat,
                            contentDescription = null,
                            tint = if (rule.type == TransactionType.INCOME.name) financeColors.income else financeColors.expense
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rule.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "${rule.frequency} • ${rule.scope} • ${catMap[rule.categoryId]?.name ?: rule.type}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Next due: ${MoneyFormatter.formatDate(rule.nextDueDateMillis, prefs.dateFormatPattern)} • ${accMap[rule.accountId]?.name ?: "-"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                MoneyFormatter.formatCents(rule.amountCents, prefs.currency),
                                style = MoneyStyleSmall,
                                color = if (rule.type == TransactionType.INCOME.name) financeColors.income else financeColors.expense
                            )
                            IconButton(onClick = { onDelete(rule) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete schedule", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InsightsTab(insights: FinancialInsights, prefs: AppPreferences) {
    val financeColors = LocalFinanceColors.current
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Card(modifier = Modifier.weight(1f), shape = RoundedCornerShape(18.dp)) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Savings Rate", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            insights.savingsRatePercent?.let { "${it.toInt()}%" } ?: "—",
                            style = MoneyStyleMedium,
                            color = if ((insights.savingsRatePercent ?: 0f) >= 0) financeColors.income else financeColors.expense
                        )
                        Text("This month net %", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Card(modifier = Modifier.weight(1f), shape = RoundedCornerShape(18.dp)) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("vs Last Month", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            insights.expenseChangePercent?.let { "${if (it > 0) "+" else ""}${it.toInt()}%" } ?: "—",
                            style = MoneyStyleMedium,
                            color = if ((insights.expenseChangePercent ?: 0f) > 0) financeColors.expense else financeColors.income
                        )
                        Text("Expense change", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        if (insights.highestCategory != null) {
            item {
                Card(shape = RoundedCornerShape(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.AutoGraph, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Highest Spending Category", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(insights.highestCategory.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            "${MoneyFormatter.formatCents(insights.highestCategory.amountCents, prefs.currency)} (${insights.highestCategory.percentage.toInt()}%)",
                            style = MoneyStyleSmall,
                            color = financeColors.expense
                        )
                    }
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Lightbulb, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Text("Smart Recommendations", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    insights.recommendations.forEach { rec ->
                        Text("• $rec", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("6-Month Spending Trend", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    IncomeExpenseBarChart(points = insights.monthlyTrend)
                }
            }
        }
        if (insights.unusualTransactions.isNotEmpty()) {
            item {
                Card(shape = RoundedCornerShape(18.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Unusual High Expenses", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = financeColors.expense)
                        insights.unusualTransactions.forEach { tx ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(tx.title, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                Text(MoneyFormatter.formatCents(tx.amountCents, prefs.currency), style = MoneyStyleSmall, color = financeColors.expense)
                            }
                        }
                    }
                }
            }
        }
        if (insights.duplicateCandidates.isNotEmpty()) {
            item {
                Card(shape = RoundedCornerShape(18.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Possible Duplicate Pairs", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = financeColors.warning)
                        insights.duplicateCandidates.forEach { (a, b) ->
                            Text(
                                "• '${a.title}' (${MoneyFormatter.formatCents(a.amountCents, prefs.currency)}) on ${MoneyFormatter.formatDate(a.dateEpochMillis, prefs.dateFormatPattern)} & ${MoneyFormatter.formatDate(b.dateEpochMillis, prefs.dateFormatPattern)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BudgetFormDialog(
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onSave: (BudgetEntity) -> Unit
) {
    var scope by remember { mutableStateOf(FinanceScope.PERSONAL) }
    var selectedCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var catExpanded by remember { mutableStateOf(false) }
    var limitText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Set Monthly Budget", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FinanceScope.entries.forEach { s ->
                        FilterChip(selected = scope == s, onClick = { scope = s }, label = { Text(s.label) })
                    }
                }
                ExposedDropdownMenuBox(expanded = catExpanded, onExpandedChange = { catExpanded = it }) {
                    OutlinedTextField(
                        value = selectedCategory?.name ?: "Total Monthly Budget (All Categories)",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Category") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                        DropdownMenuItem(text = { Text("Total Monthly Budget") }, onClick = { selectedCategory = null; catExpanded = false })
                        categories.forEach { cat ->
                            DropdownMenuItem(text = { Text(cat.name) }, onClick = { selectedCategory = cat; catExpanded = false })
                        }
                    }
                }
                OutlinedTextField(
                    value = limitText,
                    onValueChange = { limitText = it },
                    label = { Text("Monthly Limit") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cents = MoneyFormatter.parseToCents(limitText) ?: return@Button
                    onSave(
                        BudgetEntity(
                            scope = scope.name,
                            categoryId = selectedCategory?.id,
                            yearMonth = MoneyFormatter.yearMonthFromMillis(System.currentTimeMillis()),
                            limitCents = cents
                        )
                    )
                },
                enabled = (MoneyFormatter.parseToCents(limitText) ?: 0L) > 0L
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecurringFormDialog(
    staff: StaffMemberEntity,
    categories: List<CategoryEntity>,
    accounts: List<FinancialAccountEntity>,
    onDismiss: () -> Unit,
    onSave: (RecurringTransactionEntity) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(TransactionType.EXPENSE) }
    var scope by remember { mutableStateOf(FinanceScope.PERSONAL) }
    var freq by remember { mutableStateOf(RecurrenceFrequency.MONTHLY) }
    var catId by remember { mutableStateOf(categories.firstOrNull { it.type == "EXPENSE" }?.id) }
    var accId by remember { mutableStateOf(accounts.firstOrNull()?.id ?: 0L) }
    var party by remember { mutableStateOf("") }
    var catExpanded by remember { mutableStateOf(false) }
    var accExpanded by remember { mutableStateOf(false) }

    val matchingCats = categories.filter { it.type == type.name }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Recurring Entry", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title (e.g. Monthly Rent)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = amountText, onValueChange = { amountText = it }, label = { Text("Amount") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = type == TransactionType.EXPENSE, onClick = { type = TransactionType.EXPENSE }, label = { Text("Expense") })
                    FilterChip(selected = type == TransactionType.INCOME, onClick = { type = TransactionType.INCOME }, label = { Text("Income") })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FinanceScope.entries.forEach { s ->
                        FilterChip(selected = scope == s, onClick = { scope = s }, label = { Text(s.label) })
                    }
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RecurrenceFrequency.entries.forEach { f ->
                        FilterChip(selected = freq == f, onClick = { freq = f }, label = { Text(f.label) })
                    }
                }
                ExposedDropdownMenuBox(expanded = catExpanded, onExpandedChange = { catExpanded = it }) {
                    OutlinedTextField(
                        value = matchingCats.firstOrNull { it.id == catId }?.name ?: "Category",
                        onValueChange = {}, readOnly = true, label = { Text("Category") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                        matchingCats.forEach { c -> DropdownMenuItem(text = { Text(c.name) }, onClick = { catId = c.id; catExpanded = false }) }
                    }
                }
                ExposedDropdownMenuBox(expanded = accExpanded, onExpandedChange = { accExpanded = it }) {
                    OutlinedTextField(
                        value = accounts.firstOrNull { it.id == accId }?.name ?: "Account",
                        onValueChange = {}, readOnly = true, label = { Text("Account") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = accExpanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = accExpanded, onDismissRequest = { accExpanded = false }) {
                        accounts.forEach { a -> DropdownMenuItem(text = { Text(a.name) }, onClick = { accId = a.id; accExpanded = false }) }
                    }
                }
                OutlinedTextField(value = party, onValueChange = { party = it }, label = { Text("Supplier / Payee (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cents = MoneyFormatter.parseToCents(amountText) ?: return@Button
                    onSave(
                        RecurringTransactionEntity(
                            title = title.trim(),
                            type = type.name,
                            scope = scope.name,
                            amountCents = cents,
                            categoryId = catId,
                            accountId = accId,
                            paymentMethod = PaymentMethod.EFT.name,
                            partyName = party.trim(),
                            frequency = freq.name,
                            nextDueDateMillis = System.currentTimeMillis(),
                            createdByStaffId = staff.id,
                            createdByStaffName = staff.fullName
                        )
                    )
                },
                enabled = title.isNotBlank() && (MoneyFormatter.parseToCents(amountText) ?: 0L) > 0L && accId > 0L
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
