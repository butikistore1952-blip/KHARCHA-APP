package com.example.data.repo

import com.example.data.db.BudgetEntity
import com.example.data.db.CategoryEntity
import com.example.data.db.FinancialAccountEntity
import com.example.data.db.TransactionEntity
import com.example.data.model.AccountType
import com.example.data.model.FinanceScope
import com.example.data.model.PaymentMethod
import com.example.data.model.ReportPeriod
import com.example.data.model.ReportType
import com.example.data.model.ScopeFilter
import com.example.data.model.TransactionType
import com.example.util.MoneyFormatter
import java.util.Calendar
import kotlin.math.abs

data class AccountBalance(
    val account: FinancialAccountEntity,
    val balanceCents: Long,
    val totalIncomeCents: Long,
    val totalExpenseCents: Long,
    val transactionCount: Int
)

data class CategoryBreakdown(
    val categoryId: Long?,
    val name: String,
    val colorHex: Long,
    val amountCents: Long,
    val percentage: Float,
    val transactionCount: Int
)

data class MonthlyPoint(
    val label: String,
    val yearMonth: String,
    val incomeCents: Long,
    val expenseCents: Long
)

data class DashboardSummary(
    val todayExpenseCents: Long = 0L,
    val todayIncomeCents: Long = 0L,
    val weekExpenseCents: Long = 0L,
    val monthExpenseCents: Long = 0L,
    val monthIncomeCents: Long = 0L,
    val totalAvailableBalanceCents: Long = 0L,
    val cashBalanceCents: Long = 0L,
    val bankBalanceCents: Long = 0L,
    val savingsBalanceCents: Long = 0L,
    val outstandingPayableCents: Long = 0L,
    val outstandingReceivableCents: Long = 0L,
    val netMonthSavingsCents: Long = 0L,
    val personalBalanceCents: Long = 0L,
    val businessBalanceCents: Long = 0L,
    val monthlySeries: List<MonthlyPoint> = emptyList(),
    val topCategories: List<CategoryBreakdown> = emptyList(),
    val recentTransactions: List<TransactionEntity> = emptyList(),
    val activeBudgetAlerts: List<BudgetStatus> = emptyList()
)

data class BudgetStatus(
    val budget: BudgetEntity,
    val label: String,
    val spentCents: Long,
    val remainingCents: Long,
    val percentUsed: Float,
    val alertLevel: Int // 0, 75, 90, 100
)

data class FinancialReportData(
    val title: String,
    val periodLabel: String,
    val scopeFilter: ScopeFilter,
    val reportType: ReportType,
    val startMillis: Long,
    val endMillis: Long,
    val generatedAtMillis: Long,
    val openingBalanceCents: Long,
    val totalIncomeCents: Long,
    val totalExpenseCents: Long,
    val netSavingsCents: Long,
    val closingBalanceCents: Long,
    val categoryBreakdown: List<CategoryBreakdown>,
    val incomeCategoryBreakdown: List<CategoryBreakdown>,
    val paymentMethodBreakdown: List<Pair<String, Long>>,
    val staffBreakdown: List<Triple<String, Long, Long>>, // name, income, expense
    val accountBreakdown: List<Triple<String, Long, Long>>, // name, netFlow, currentBalance
    val partyBreakdown: List<Triple<String, Long, Int>>, // partyName, amount, count
    val transactions: List<TransactionEntity>
)

data class FinancialInsights(
    val highestCategory: CategoryBreakdown?,
    val currentMonthExpenseCents: Long,
    val previousMonthExpenseCents: Long,
    val expenseChangePercent: Float?,
    val currentMonthIncomeCents: Long,
    val savingsRatePercent: Float?,
    val unusualTransactions: List<TransactionEntity>,
    val duplicateCandidates: List<Pair<TransactionEntity, TransactionEntity>>,
    val monthlyTrend: List<MonthlyPoint>,
    val recommendations: List<String>
)

object FinancialEngine {

    fun computeAccountBalances(
        accounts: List<FinancialAccountEntity>,
        transactions: List<TransactionEntity>
    ): List<AccountBalance> {
        return accounts.map { acc ->
            var balance = acc.openingBalanceCents
            var income = 0L
            var expense = 0L
            var count = 0
            for (tx in transactions) {
                when (tx.type) {
                    TransactionType.INCOME.name -> {
                        if (tx.accountId == acc.id) {
                            count++
                            if (!tx.isOutstanding) {
                                balance += tx.amountCents
                                income += tx.amountCents
                            }
                        }
                    }
                    TransactionType.EXPENSE.name -> {
                        if (tx.accountId == acc.id) {
                            count++
                            if (!tx.isOutstanding) {
                                balance -= tx.amountCents
                                expense += tx.amountCents
                            }
                        }
                    }
                    TransactionType.TRANSFER.name -> {
                        if (tx.accountId == acc.id) {
                            count++
                            balance -= tx.amountCents
                        } else if (tx.toAccountId == acc.id) {
                            count++
                            balance += tx.amountCents
                        }
                    }
                }
            }
            AccountBalance(
                account = acc,
                balanceCents = balance,
                totalIncomeCents = income,
                totalExpenseCents = expense,
                transactionCount = count
            )
        }
    }

    fun computeDashboard(
        scopeFilter: ScopeFilter,
        accounts: List<FinancialAccountEntity>,
        transactions: List<TransactionEntity>,
        categories: List<CategoryEntity>,
        budgets: List<BudgetEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): DashboardSummary {
        val accountBalances = computeAccountBalances(accounts, transactions)
        val filteredBalances = accountBalances.filter {
            !it.account.isArchived && scopeFilter.matches(runCatching { FinanceScope.valueOf(it.account.scope) }.getOrDefault(FinanceScope.PERSONAL))
        }
        val personalBalance = accountBalances
            .filter { !it.account.isArchived && it.account.scope == FinanceScope.PERSONAL.name }
            .sumOf { it.balanceCents }
        val businessBalance = accountBalances
            .filter { !it.account.isArchived && it.account.scope == FinanceScope.BUSINESS.name }
            .sumOf { it.balanceCents }

        val cashBalance = filteredBalances
            .filter { it.account.accountType == AccountType.CASH.name || it.account.accountType == AccountType.WALLET.name }
            .sumOf { it.balanceCents }
        val bankBalance = filteredBalances
            .filter { it.account.accountType == AccountType.BANK.name }
            .sumOf { it.balanceCents }
        val savingsBalance = filteredBalances
            .filter { it.account.accountType == AccountType.SAVINGS.name }
            .sumOf { it.balanceCents }
        val totalAvailable = filteredBalances.sumOf { it.balanceCents }

        val scopedTx = transactions.filter {
            scopeFilter.matches(runCatching { FinanceScope.valueOf(it.scope) }.getOrDefault(FinanceScope.PERSONAL))
        }

        val todayStart = MoneyFormatter.startOfDay(nowMillis)
        val todayEnd = MoneyFormatter.endOfDay(nowMillis)
        val weekStart = MoneyFormatter.startOfWeek(nowMillis)
        val weekEnd = MoneyFormatter.endOfWeek(nowMillis)
        val monthStart = MoneyFormatter.startOfMonth(nowMillis)
        val monthEnd = MoneyFormatter.endOfMonth(nowMillis)

        var todayExp = 0L
        var todayInc = 0L
        var weekExp = 0L
        var monthExp = 0L
        var monthInc = 0L
        var outPay = 0L
        var outRec = 0L

        for (tx in scopedTx) {
            if (tx.type == TransactionType.TRANSFER.name) continue
            if (tx.isOutstanding) {
                if (tx.type == TransactionType.EXPENSE.name) outPay += tx.amountCents
                if (tx.type == TransactionType.INCOME.name) outRec += tx.amountCents
                continue
            }
            val t = tx.dateEpochMillis
            if (t in todayStart..todayEnd) {
                if (tx.type == TransactionType.EXPENSE.name) todayExp += tx.amountCents
                if (tx.type == TransactionType.INCOME.name) todayInc += tx.amountCents
            }
            if (t in weekStart..weekEnd && tx.type == TransactionType.EXPENSE.name) {
                weekExp += tx.amountCents
            }
            if (t in monthStart..monthEnd) {
                if (tx.type == TransactionType.EXPENSE.name) monthExp += tx.amountCents
                if (tx.type == TransactionType.INCOME.name) monthInc += tx.amountCents
            }
        }

        val monthlySeries = buildLast6MonthsSeries(scopedTx, nowMillis)
        val monthExpensesList = scopedTx.filter {
            it.type == TransactionType.EXPENSE.name && !it.isOutstanding && it.dateEpochMillis in monthStart..monthEnd
        }
        val topCategories = buildCategoryBreakdown(monthExpensesList, categories).take(5)

        val currentYm = MoneyFormatter.yearMonthFromMillis(nowMillis)
        val budgetStatuses = computeBudgetStatuses(budgets, transactions, categories, currentYm)
            .filter {
                scopeFilter.matches(runCatching { FinanceScope.valueOf(it.budget.scope) }.getOrDefault(FinanceScope.PERSONAL)) &&
                    it.alertLevel >= 75
            }

        return DashboardSummary(
            todayExpenseCents = todayExp,
            todayIncomeCents = todayInc,
            weekExpenseCents = weekExp,
            monthExpenseCents = monthExp,
            monthIncomeCents = monthInc,
            totalAvailableBalanceCents = totalAvailable,
            cashBalanceCents = cashBalance,
            bankBalanceCents = bankBalance,
            savingsBalanceCents = savingsBalance,
            outstandingPayableCents = outPay,
            outstandingReceivableCents = outRec,
            netMonthSavingsCents = monthInc - monthExp,
            personalBalanceCents = personalBalance,
            businessBalanceCents = businessBalance,
            monthlySeries = monthlySeries,
            topCategories = topCategories,
            recentTransactions = scopedTx.take(6),
            activeBudgetAlerts = budgetStatuses
        )
    }

    fun buildLast6MonthsSeries(
        transactions: List<TransactionEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<MonthlyPoint> {
        val monthLabels = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, -5)
        }
        return (0..5).map {
            val y = cal.get(Calendar.YEAR)
            val m = cal.get(Calendar.MONTH)
            val ym = String.format(java.util.Locale.US, "%04d-%02d", y, m + 1)
            val start = MoneyFormatter.startOfMonth(cal.timeInMillis)
            val end = MoneyFormatter.endOfMonth(cal.timeInMillis)
            var inc = 0L
            var exp = 0L
            for (tx in transactions) {
                if (!tx.isOutstanding && tx.dateEpochMillis in start..end) {
                    if (tx.type == TransactionType.INCOME.name) inc += tx.amountCents
                    if (tx.type == TransactionType.EXPENSE.name) exp += tx.amountCents
                }
            }
            cal.add(Calendar.MONTH, 1)
            MonthlyPoint(monthLabels[m], ym, inc, exp)
        }
    }

    fun buildCategoryBreakdown(
        transactions: List<TransactionEntity>,
        categories: List<CategoryEntity>
    ): List<CategoryBreakdown> {
        val catMap = categories.associateBy { it.id }
        val grouped = transactions.groupBy { it.categoryId }
        val total = transactions.sumOf { it.amountCents }
        return grouped.map { (catId, list) ->
            val sum = list.sumOf { it.amountCents }
            val cat = catId?.let { catMap[it] }
            val pct = if (total > 0L) (sum.toDouble() / total.toDouble() * 100.0).toFloat() else 0f
            CategoryBreakdown(
                categoryId = catId,
                name = cat?.name ?: "Uncategorized",
                colorHex = cat?.colorHex ?: 0xFF757575,
                amountCents = sum,
                percentage = pct,
                transactionCount = list.size
            )
        }.sortedByDescending { it.amountCents }
    }

    fun computeBudgetStatuses(
        budgets: List<BudgetEntity>,
        transactions: List<TransactionEntity>,
        categories: List<CategoryEntity>,
        yearMonth: String
    ): List<BudgetStatus> {
        val catMap = categories.associateBy { it.id }
        return budgets.filter { it.yearMonth == yearMonth }.map { budget ->
            val spent = transactions.filter { tx ->
                tx.type == TransactionType.EXPENSE.name &&
                    !tx.isOutstanding &&
                    tx.scope == budget.scope &&
                    MoneyFormatter.yearMonthFromMillis(tx.dateEpochMillis) == yearMonth &&
                    (budget.categoryId == null || tx.categoryId == budget.categoryId)
            }.sumOf { it.amountCents }
            val pct = if (budget.limitCents > 0L) {
                (spent.toDouble() / budget.limitCents.toDouble() * 100.0).toFloat()
            } else 0f
            val level = when {
                pct >= 100f -> 100
                pct >= 90f -> 90
                pct >= 75f -> 75
                else -> 0
            }
            val label = if (budget.categoryId == null) {
                "${budget.scope.lowercase().replaceFirstChar { it.uppercase() }} Total Budget"
            } else {
                catMap[budget.categoryId]?.name ?: "Category Budget"
            }
            BudgetStatus(
                budget = budget,
                label = label,
                spentCents = spent,
                remainingCents = budget.limitCents - spent,
                percentUsed = pct,
                alertLevel = level
            )
        }.sortedByDescending { it.percentUsed }
    }

    fun periodBounds(
        period: ReportPeriod,
        anchorMillis: Long,
        customStart: Long?,
        customEnd: Long?
    ): Pair<Long, Long> {
        return when (period) {
            ReportPeriod.DAILY -> MoneyFormatter.startOfDay(anchorMillis) to MoneyFormatter.endOfDay(anchorMillis)
            ReportPeriod.WEEKLY -> MoneyFormatter.startOfWeek(anchorMillis) to MoneyFormatter.endOfWeek(anchorMillis)
            ReportPeriod.MONTHLY -> MoneyFormatter.startOfMonth(anchorMillis) to MoneyFormatter.endOfMonth(anchorMillis)
            ReportPeriod.YEARLY -> MoneyFormatter.startOfYear(anchorMillis) to MoneyFormatter.endOfYear(anchorMillis)
            ReportPeriod.CUSTOM -> {
                val s = MoneyFormatter.startOfDay(customStart ?: MoneyFormatter.startOfMonth(anchorMillis))
                val e = MoneyFormatter.endOfDay(customEnd ?: anchorMillis)
                if (s <= e) s to e else e to s
            }
        }
    }

    fun buildReport(
        reportType: ReportType,
        period: ReportPeriod,
        scopeFilter: ScopeFilter,
        startMillis: Long,
        endMillis: Long,
        allAccounts: List<FinancialAccountEntity>,
        allTransactions: List<TransactionEntity>,
        categories: List<CategoryEntity>,
        filterCategoryId: Long? = null,
        filterAccountId: Long? = null,
        filterStaffName: String? = null,
        filterPaymentMethod: PaymentMethod? = null,
        datePattern: String = "dd MMM yyyy"
    ): FinancialReportData {
        val effectiveScope = when (reportType) {
            ReportType.PERSONAL -> ScopeFilter.PERSONAL
            ReportType.BUSINESS -> ScopeFilter.BUSINESS
            else -> scopeFilter
        }

        val scopedAccounts = allAccounts.filter {
            effectiveScope.matches(runCatching { FinanceScope.valueOf(it.scope) }.getOrDefault(FinanceScope.PERSONAL)) &&
                (filterAccountId == null || it.id == filterAccountId)
        }
        val accountIds = scopedAccounts.map { it.id }.toSet()

        // Opening balance strictly before startMillis
        val openingTotal = scopedAccounts.sumOf { acc ->
            var bal = acc.openingBalanceCents
            for (tx in allTransactions) {
                if (tx.dateEpochMillis >= startMillis || tx.isOutstanding) continue
                when (tx.type) {
                    TransactionType.INCOME.name -> if (tx.accountId == acc.id) bal += tx.amountCents
                    TransactionType.EXPENSE.name -> if (tx.accountId == acc.id) bal -= tx.amountCents
                    TransactionType.TRANSFER.name -> {
                        if (tx.accountId == acc.id) bal -= tx.amountCents
                        if (tx.toAccountId == acc.id) bal += tx.amountCents
                    }
                }
            }
            bal
        }

        val filteredTx = allTransactions.filter { tx ->
            val inDate = tx.dateEpochMillis in startMillis..endMillis
            val inScope = effectiveScope.matches(runCatching { FinanceScope.valueOf(tx.scope) }.getOrDefault(FinanceScope.PERSONAL))
            val inCat = filterCategoryId == null || tx.categoryId == filterCategoryId
            val inAcc = filterAccountId == null || tx.accountId == filterAccountId || tx.toAccountId == filterAccountId
            val inStaff = filterStaffName.isNullOrBlank() || tx.createdByStaffName.equals(filterStaffName, ignoreCase = true)
            val inPay = filterPaymentMethod == null || tx.paymentMethod == filterPaymentMethod.name
            val inType = when (reportType) {
                ReportType.EXPENSE, ReportType.SUPPLIER, ReportType.CATEGORY -> tx.type == TransactionType.EXPENSE.name
                ReportType.INCOME, ReportType.CUSTOMER -> tx.type == TransactionType.INCOME.name
                else -> true
            }
            inDate && inScope && inCat && inAcc && inStaff && inPay && inType
        }

        val settledIncome = filteredTx.filter { it.type == TransactionType.INCOME.name && !it.isOutstanding }.sumOf { it.amountCents }
        val settledExpense = filteredTx.filter { it.type == TransactionType.EXPENSE.name && !it.isOutstanding }.sumOf { it.amountCents }

        val expList = filteredTx.filter { it.type == TransactionType.EXPENSE.name && !it.isOutstanding }
        val incList = filteredTx.filter { it.type == TransactionType.INCOME.name && !it.isOutstanding }

        val catBreakdown = buildCategoryBreakdown(expList, categories)
        val incCatBreakdown = buildCategoryBreakdown(incList, categories)

        val payBreakdown = filteredTx
            .filter { it.type != TransactionType.TRANSFER.name && !it.isOutstanding }
            .groupBy { runCatching { PaymentMethod.valueOf(it.paymentMethod).label }.getOrDefault(it.paymentMethod) }
            .map { (k, v) -> k to v.sumOf { it.amountCents } }
            .sortedByDescending { it.second }

        val staffBreakdown = filteredTx
            .filter { it.type != TransactionType.TRANSFER.name && !it.isOutstanding }
            .groupBy { it.createdByStaffName.ifBlank { "Admin" } }
            .map { (name, list) ->
                val inc = list.filter { it.type == TransactionType.INCOME.name }.sumOf { it.amountCents }
                val exp = list.filter { it.type == TransactionType.EXPENSE.name }.sumOf { it.amountCents }
                Triple(name, inc, exp)
            }.sortedByDescending { it.second + it.third }

        val accountBalances = computeAccountBalances(allAccounts, allTransactions).associateBy { it.account.id }
        val accountBreakdown = scopedAccounts.filter { it.id in accountIds }.map { acc ->
            val netFlow = filteredTx.filter { !it.isOutstanding }.sumOf { tx ->
                when (tx.type) {
                    TransactionType.INCOME.name -> if (tx.accountId == acc.id) tx.amountCents else 0L
                    TransactionType.EXPENSE.name -> if (tx.accountId == acc.id) -tx.amountCents else 0L
                    TransactionType.TRANSFER.name -> when {
                        tx.accountId == acc.id -> -tx.amountCents
                        tx.toAccountId == acc.id -> tx.amountCents
                        else -> 0L
                    }
                    else -> 0L
                }
            }
            Triple(acc.name, netFlow, accountBalances[acc.id]?.balanceCents ?: acc.openingBalanceCents)
        }

        val partySource = if (reportType == ReportType.CUSTOMER) incList else expList
        val partyBreakdown = partySource
            .filter { it.partyName.isNotBlank() }
            .groupBy { it.partyName.trim() }
            .map { (party, list) -> Triple(party, list.sumOf { it.amountCents }, list.size) }
            .sortedByDescending { it.second }

        val periodLabel = when (period) {
            ReportPeriod.DAILY -> MoneyFormatter.formatDate(startMillis, datePattern)
            ReportPeriod.MONTHLY -> MoneyFormatter.formatMonthYear(MoneyFormatter.yearMonthFromMillis(startMillis))
            ReportPeriod.YEARLY -> Calendar.getInstance().apply { timeInMillis = startMillis }.get(Calendar.YEAR).toString()
            ReportPeriod.WEEKLY, ReportPeriod.CUSTOM ->
                "${MoneyFormatter.formatDate(startMillis, datePattern)} – ${MoneyFormatter.formatDate(endMillis, datePattern)}"
        }

        val title = "${reportType.label.uppercase()} (${effectiveScope.label})"
        return FinancialReportData(
            title = title,
            periodLabel = periodLabel,
            scopeFilter = effectiveScope,
            reportType = reportType,
            startMillis = startMillis,
            endMillis = endMillis,
            generatedAtMillis = System.currentTimeMillis(),
            openingBalanceCents = openingTotal,
            totalIncomeCents = settledIncome,
            totalExpenseCents = settledExpense,
            netSavingsCents = settledIncome - settledExpense,
            closingBalanceCents = openingTotal + settledIncome - settledExpense,
            categoryBreakdown = catBreakdown,
            incomeCategoryBreakdown = incCatBreakdown,
            paymentMethodBreakdown = payBreakdown,
            staffBreakdown = staffBreakdown,
            accountBreakdown = accountBreakdown,
            partyBreakdown = partyBreakdown,
            transactions = filteredTx
        )
    }

    fun computeInsights(
        scopeFilter: ScopeFilter,
        transactions: List<TransactionEntity>,
        categories: List<CategoryEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): FinancialInsights {
        val scoped = transactions.filter {
            scopeFilter.matches(runCatching { FinanceScope.valueOf(it.scope) }.getOrDefault(FinanceScope.PERSONAL)) &&
                it.type != TransactionType.TRANSFER.name && !it.isOutstanding
        }
        val currStart = MoneyFormatter.startOfMonth(nowMillis)
        val currEnd = MoneyFormatter.endOfMonth(nowMillis)
        val prevCal = Calendar.getInstance().apply { timeInMillis = currStart; add(Calendar.MONTH, -1) }
        val prevStart = MoneyFormatter.startOfMonth(prevCal.timeInMillis)
        val prevEnd = MoneyFormatter.endOfMonth(prevCal.timeInMillis)

        val currExpenses = scoped.filter { it.type == TransactionType.EXPENSE.name && it.dateEpochMillis in currStart..currEnd }
        val currIncome = scoped.filter { it.type == TransactionType.INCOME.name && it.dateEpochMillis in currStart..currEnd }
        val prevExpenses = scoped.filter { it.type == TransactionType.EXPENSE.name && it.dateEpochMillis in prevStart..prevEnd }

        val currExpSum = currExpenses.sumOf { it.amountCents }
        val currIncSum = currIncome.sumOf { it.amountCents }
        val prevExpSum = prevExpenses.sumOf { it.amountCents }

        val changePct = if (prevExpSum > 0L) {
            ((currExpSum - prevExpSum).toDouble() / prevExpSum.toDouble() * 100.0).toFloat()
        } else null

        val savingsRate = if (currIncSum > 0L) {
            ((currIncSum - currExpSum).toDouble() / currIncSum.toDouble() * 100.0).toFloat()
        } else null

        val catBreakdown = buildCategoryBreakdown(currExpenses, categories)
        val highestCat = catBreakdown.firstOrNull()

        // Unusual spending detection: expenses >= 2x average expense (minimum 3 entries)
        val allExpenses = scoped.filter { it.type == TransactionType.EXPENSE.name }
        val avgExpense = if (allExpenses.size >= 3) allExpenses.sumOf { it.amountCents } / allExpenses.size else Long.MAX_VALUE
        val unusual = if (allExpenses.size >= 3 && avgExpense > 0L) {
            allExpenses.filter { it.amountCents >= avgExpense * 2 && it.amountCents >= 10_000L }
                .sortedByDescending { it.amountCents }
                .take(5)
        } else emptyList()

        // Duplicate candidate detection: same amount, same type, within 24h, similar title or party
        val duplicates = mutableListOf<Pair<TransactionEntity, TransactionEntity>>()
        val sorted = scoped.sortedBy { it.dateEpochMillis }
        for (i in 0 until sorted.size) {
            for (j in i + 1 until sorted.size) {
                val a = sorted[i]
                val b = sorted[j]
                if (b.dateEpochMillis - a.dateEpochMillis > 24L * 60L * 60L * 1000L) break
                if (a.type == b.type && a.amountCents == b.amountCents && a.scope == b.scope &&
                    (a.title.equals(b.title, ignoreCase = true) ||
                        (a.partyName.isNotBlank() && a.partyName.equals(b.partyName, ignoreCase = true)))
                ) {
                    duplicates.add(a to b)
                }
            }
        }

        val recommendations = mutableListOf<String>()
        if (scoped.isEmpty()) {
            recommendations.add("Record your daily income and expenses to unlock data-driven insights and spending comparisons.")
        } else {
            if (highestCat != null && highestCat.percentage >= 35f) {
                recommendations.add("${highestCat.name} accounts for ${highestCat.percentage.toInt()}% of this month's spending. Consider setting a tighter monthly category cap.")
            }
            if (changePct != null && changePct > 15f) {
                recommendations.add("Spending is up ${changePct.toInt()}% compared to last month. Review your largest recent transactions.")
            } else if (changePct != null && changePct < -10f) {
                recommendations.add("Good momentum: spending is down ${abs(changePct).toInt()}% compared to last month.")
            }
            if (savingsRate != null && savingsRate < 10f) {
                recommendations.add("Your net savings rate this month is ${savingsRate.toInt()}%. Aim to transfer at least 10–20% into Savings after income arrives.")
            } else if (savingsRate != null && savingsRate >= 20f) {
                recommendations.add("Strong savings discipline: you're retaining ${savingsRate.toInt()}% of income this month.")
            }
            if (duplicates.isNotEmpty()) {
                recommendations.add("Detected ${duplicates.size} potential duplicate transaction pair(s) within 24 hours. Review before finalizing monthly reports.")
            }
            if (unusual.isNotEmpty()) {
                recommendations.add("Flagged ${unusual.size} unusually large expense(s) above 2× your average transaction amount.")
            }
            if (recommendations.isEmpty()) {
                recommendations.add("Spending patterns look balanced this month. Keep logging receipts consistently for accurate year-end statements.")
            }
        }

        return FinancialInsights(
            highestCategory = highestCat,
            currentMonthExpenseCents = currExpSum,
            previousMonthExpenseCents = prevExpSum,
            expenseChangePercent = changePct,
            currentMonthIncomeCents = currIncSum,
            savingsRatePercent = savingsRate,
            unusualTransactions = unusual,
            duplicateCandidates = duplicates.take(5),
            monthlyTrend = buildLast6MonthsSeries(scoped, nowMillis),
            recommendations = recommendations
        )
    }
}
