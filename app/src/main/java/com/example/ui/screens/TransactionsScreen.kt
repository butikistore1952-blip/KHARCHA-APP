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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.db.CategoryEntity
import com.example.data.db.FinancialAccountEntity
import com.example.data.db.TransactionEntity
import com.example.data.model.PaymentMethod
import com.example.data.model.ScopeFilter
import com.example.data.model.TransactionSort
import com.example.data.model.TransactionType
import com.example.data.prefs.AppPreferences
import com.example.ui.SearchFilterState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.TransactionListRow
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.MoneyStyleSmall
import com.example.util.MoneyFormatter
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun TransactionsScreen(
    transactions: List<TransactionEntity>,
    allVisibleTransactions: List<TransactionEntity>,
    searchFilter: SearchFilterState,
    categories: List<CategoryEntity>,
    accounts: List<FinancialAccountEntity>,
    prefs: AppPreferences,
    onUpdateFilter: ((SearchFilterState) -> SearchFilterState) -> Unit,
    onResetFilters: () -> Unit,
    onTransactionClick: (TransactionEntity) -> Unit,
    onAddOnDate: (Long) -> Unit
) {
    var activeTab by remember { mutableIntStateOf(0) }
    var showFilterDialog by remember { mutableStateOf(false) }

    val catMap = remember(categories) { categories.associateBy { it.id } }
    val accMap = remember(accounts) { accounts.associateBy { it.id } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Ledger & Calendar", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                IconButton(
                    onClick = { showFilterDialog = true },
                    modifier = Modifier.testTag("open_filters_button")
                ) {
                    Icon(Icons.Default.FilterList, contentDescription = "Advanced filters")
                }
            }
            Spacer(Modifier.height(6.dp))
            PrimaryTabRow(selectedTabIndex = activeTab) {
                Tab(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    text = { Text("History") },
                    icon = { Icon(Icons.Default.FormatListBulleted, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                Tab(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    text = { Text("Calendar") },
                    icon = { Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
            }
        }

        if (activeTab == 0) {
            HistoryTabContent(
                transactions = transactions,
                searchFilter = searchFilter,
                catMap = catMap,
                accMap = accMap,
                prefs = prefs,
                onUpdateFilter = onUpdateFilter,
                onResetFilters = onResetFilters,
                onTransactionClick = onTransactionClick
            )
        } else {
            CalendarTabContent(
                transactions = allVisibleTransactions,
                catMap = catMap,
                accMap = accMap,
                prefs = prefs,
                onTransactionClick = onTransactionClick,
                onAddOnDate = onAddOnDate
            )
        }
    }

    if (showFilterDialog) {
        AdvancedFilterDialog(
            filter = searchFilter,
            categories = categories,
            accounts = accounts,
            onDismiss = { showFilterDialog = false },
            onApply = { updated ->
                onUpdateFilter { updated }
                showFilterDialog = false
            },
            onReset = {
                onResetFilters()
                showFilterDialog = false
            }
        )
    }
}

@Composable
private fun HistoryTabContent(
    transactions: List<TransactionEntity>,
    searchFilter: SearchFilterState,
    catMap: Map<Long, CategoryEntity>,
    accMap: Map<Long, FinancialAccountEntity>,
    prefs: AppPreferences,
    onUpdateFilter: ((SearchFilterState) -> SearchFilterState) -> Unit,
    onResetFilters: () -> Unit,
    onTransactionClick: (TransactionEntity) -> Unit
) {
    val totalIncome = transactions.filter { it.type == TransactionType.INCOME.name && !it.isOutstanding }.sumOf { it.amountCents }
    val totalExpense = transactions.filter { it.type == TransactionType.EXPENSE.name && !it.isOutstanding }.sumOf { it.amountCents }
    val financeColors = LocalFinanceColors.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = searchFilter.query,
                onValueChange = { q -> onUpdateFilter { it.copy(query = q) } },
                placeholder = { Text("Search title, amount, party, ref, staff...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchFilter.query.isNotEmpty()) {
                        IconButton(onClick = { onUpdateFilter { it.copy(query = "") } }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("smart_search_input")
            )
        }
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = searchFilter.typeFilter == null,
                    onClick = { onUpdateFilter { it.copy(typeFilter = null) } },
                    label = { Text("All") }
                )
                TransactionType.entries.forEach { t ->
                    FilterChip(
                        selected = searchFilter.typeFilter == t,
                        onClick = { onUpdateFilter { it.copy(typeFilter = if (it.typeFilter == t) null else t) } },
                        label = { Text(t.label) }
                    )
                }
                FilterChip(
                    selected = searchFilter.outstandingOnly,
                    onClick = { onUpdateFilter { it.copy(outstandingOnly = !it.outstandingOnly) } },
                    label = { Text("Outstanding") }
                )
                if (searchFilter.accountId != null || searchFilter.categoryId != null || searchFilter.paymentMethod != null || searchFilter.scopeFilter != ScopeFilter.ALL) {
                    TextButton(onClick = onResetFilters) { Text("Clear Filters") }
                }
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("${transactions.size} entries", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("+${MoneyFormatter.formatCentsCompact(totalIncome, prefs.currency)}", style = MoneyStyleSmall, color = financeColors.income)
                        Text("-${MoneyFormatter.formatCentsCompact(totalExpense, prefs.currency)}", style = MoneyStyleSmall, color = financeColors.expense)
                    }
                }
            }
        }
        if (transactions.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No matching transactions",
                    subtitle = "Try adjusting your search query or filters, or record a new transaction."
                )
            }
        } else {
            items(transactions, key = { it.id }) { tx ->
                TransactionListRow(
                    tx = tx,
                    category = tx.categoryId?.let { catMap[it] },
                    account = accMap[tx.accountId],
                    toAccount = tx.toAccountId?.let { accMap[it] },
                    currency = prefs.currency,
                    datePattern = prefs.dateFormatPattern,
                    onClick = { onTransactionClick(tx) }
                )
            }
        }
    }
}

@Composable
private fun CalendarTabContent(
    transactions: List<TransactionEntity>,
    catMap: Map<Long, CategoryEntity>,
    accMap: Map<Long, FinancialAccountEntity>,
    prefs: AppPreferences,
    onTransactionClick: (TransactionEntity) -> Unit,
    onAddOnDate: (Long) -> Unit
) {
    val financeColors = LocalFinanceColors.current
    var monthAnchor by remember { mutableLongStateOf(MoneyFormatter.startOfMonth(System.currentTimeMillis())) }
    var selectedDateMillis by remember { mutableLongStateOf(MoneyFormatter.startOfDay(System.currentTimeMillis())) }

    val cal = remember(monthAnchor) { Calendar.getInstance().apply { timeInMillis = monthAnchor } }
    val monthTitle = remember(monthAnchor) { SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).format(cal.time) }
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val firstDayOfWeek = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7 // Mon = 0 .. Sun = 6

    val dayMap = remember(transactions, monthAnchor) {
        val mStart = MoneyFormatter.startOfMonth(monthAnchor)
        val mEnd = MoneyFormatter.endOfMonth(monthAnchor)
        transactions.filter { it.dateEpochMillis in mStart..mEnd }.groupBy {
            Calendar.getInstance().apply { timeInMillis = it.dateEpochMillis }.get(Calendar.DAY_OF_MONTH)
        }
    }

    val selectedDayStart = MoneyFormatter.startOfDay(selectedDateMillis)
    val selectedDayEnd = MoneyFormatter.endOfDay(selectedDateMillis)
    val selectedDayTx = remember(transactions, selectedDateMillis) {
        transactions.filter { it.dateEpochMillis in selectedDayStart..selectedDayEnd }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = {
                            monthAnchor = Calendar.getInstance().apply {
                                timeInMillis = monthAnchor; add(Calendar.MONTH, -1)
                            }.timeInMillis
                        }) {
                            Icon(Icons.Default.ChevronLeft, contentDescription = "Previous month")
                        }
                        Text(monthTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        IconButton(onClick = {
                            monthAnchor = Calendar.getInstance().apply {
                                timeInMillis = monthAnchor; add(Calendar.MONTH, 1)
                            }.timeInMillis
                        }) {
                            Icon(Icons.Default.ChevronRight, contentDescription = "Next month")
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth()) {
                        listOf("M", "T", "W", "T", "F", "S", "S").forEach { d ->
                            Text(
                                d,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    val totalCells = firstDayOfWeek + daysInMonth
                    val rows = (totalCells + 6) / 7
                    for (r in 0 until rows) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            for (c in 0 until 7) {
                                val cellIndex = r * 7 + c
                                val dayNum = cellIndex - firstDayOfWeek + 1
                                if (dayNum in 1..daysInMonth) {
                                    val dayMillis = Calendar.getInstance().apply {
                                        timeInMillis = monthAnchor
                                        set(Calendar.DAY_OF_MONTH, dayNum)
                                        set(Calendar.HOUR_OF_DAY, 12)
                                    }.timeInMillis
                                    val isSelected = MoneyFormatter.startOfDay(dayMillis) == selectedDayStart
                                    val dayEntries = dayMap[dayNum].orEmpty()
                                    val hasInc = dayEntries.any { it.type == TransactionType.INCOME.name }
                                    val hasExp = dayEntries.any { it.type == TransactionType.EXPENSE.name }

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .padding(2.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                if (isSelected) MaterialTheme.colorScheme.primary
                                                else Color.Transparent
                                            )
                                            .clickable { selectedDateMillis = MoneyFormatter.startOfDay(dayMillis) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                dayNum.toString(),
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = if (isSelected || dayEntries.isNotEmpty()) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                                if (hasInc) Box(Modifier.size(5.dp).clip(CircleShape).background(if (isSelected) Color.White else financeColors.income))
                                                if (hasExp) Box(Modifier.size(5.dp).clip(CircleShape).background(if (isSelected) Color(0xFFFFB4AB) else financeColors.expense))
                                            }
                                        }
                                    }
                                } else {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        MoneyFormatter.formatDate(selectedDateMillis, prefs.dateFormatPattern),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text("${selectedDayTx.size} transaction(s)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(onClick = { onAddOnDate(selectedDateMillis) }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Entry")
                }
            }
        }

        if (selectedDayTx.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No transactions on this date",
                    subtitle = "Tap Add Entry to record a transaction for ${MoneyFormatter.formatDate(selectedDateMillis, prefs.dateFormatPattern)}."
                )
            }
        } else {
            items(selectedDayTx, key = { it.id }) { tx ->
                TransactionListRow(
                    tx = tx,
                    category = tx.categoryId?.let { catMap[it] },
                    account = accMap[tx.accountId],
                    toAccount = tx.toAccountId?.let { accMap[it] },
                    currency = prefs.currency,
                    datePattern = prefs.dateFormatPattern,
                    onClick = { onTransactionClick(tx) }
                )
            }
        }
    }
}

@Composable
private fun AdvancedFilterDialog(
    filter: SearchFilterState,
    categories: List<CategoryEntity>,
    accounts: List<FinancialAccountEntity>,
    onDismiss: () -> Unit,
    onApply: (SearchFilterState) -> Unit,
    onReset: () -> Unit
) {
    var draft by remember { mutableStateOf(filter) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Filters & Sorting", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Scope", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ScopeFilter.entries.forEach { s ->
                        FilterChip(
                            selected = draft.scopeFilter == s,
                            onClick = { draft = draft.copy(scopeFilter = s) },
                            label = { Text(s.label) }
                        )
                    }
                }
                Text("Sort Order", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TransactionSort.entries.forEach { s ->
                        FilterChip(
                            selected = draft.sort == s,
                            onClick = { draft = draft.copy(sort = s) },
                            label = { Text(s.label) }
                        )
                    }
                }
                Text("Payment Method", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PaymentMethod.entries.forEach { pm ->
                        FilterChip(
                            selected = draft.paymentMethod == pm,
                            onClick = { draft = draft.copy(paymentMethod = if (draft.paymentMethod == pm) null else pm) },
                            label = { Text(pm.label) }
                        )
                    }
                }
                Text("Account", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    accounts.forEach { acc ->
                        FilterChip(
                            selected = draft.accountId == acc.id,
                            onClick = { draft = draft.copy(accountId = if (draft.accountId == acc.id) null else acc.id) },
                            label = { Text(acc.name) }
                        )
                    }
                }
                Text("Category", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categories.take(15).forEach { cat ->
                        FilterChip(
                            selected = draft.categoryId == cat.id,
                            onClick = { draft = draft.copy(categoryId = if (draft.categoryId == cat.id) null else cat.id) },
                            label = { Text(cat.name) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onApply(draft) }) { Text("Apply") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onReset) { Text("Reset") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}
