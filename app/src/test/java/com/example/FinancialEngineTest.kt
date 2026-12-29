package com.example

import com.example.data.db.BudgetEntity
import com.example.data.db.CategoryEntity
import com.example.data.db.FinancialAccountEntity
import com.example.data.db.TransactionEntity
import com.example.data.model.AccountType
import com.example.data.model.CurrencyOption
import com.example.data.model.FinanceScope
import com.example.data.model.PaymentMethod
import com.example.data.model.ReportPeriod
import com.example.data.model.ReportType
import com.example.data.model.ScopeFilter
import com.example.data.model.TransactionType
import com.example.data.repo.FinancialEngine
import com.example.util.MoneyFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FinancialEngineTest {

    @Test
    fun parseToCentsHandlesExactDecimalsAndRandFormatting() {
        assertEquals(125050L, MoneyFormatter.parseToCents("R1,250.50"))
        assertEquals(125050L, MoneyFormatter.parseToCents("1 250,50"))
        assertEquals(10L, MoneyFormatter.parseToCents("0.10"))
        assertEquals(30L, (MoneyFormatter.parseToCents("0.10")!! + MoneyFormatter.parseToCents("0.20")!!))
        assertEquals("R1 250.50", MoneyFormatter.formatCents(125050L, CurrencyOption.ZAR))
    }

    @Test
    fun transfersUpdateBalancesWithoutCountingAsIncomeOrExpense() {
        val now = System.currentTimeMillis()
        val cash = FinancialAccountEntity(id = 1, name = "Cash", accountType = AccountType.CASH.name, scope = FinanceScope.PERSONAL.name, openingBalanceCents = 500_000L)
        val bank = FinancialAccountEntity(id = 2, name = "Bank", accountType = AccountType.BANK.name, scope = FinanceScope.PERSONAL.name, openingBalanceCents = 1_000_000L)
        val txs = listOf(
            TransactionEntity(
                id = 1, type = TransactionType.TRANSFER.name, scope = FinanceScope.PERSONAL.name,
                title = "Cash Deposit", amountCents = 100_000L, accountId = 1, toAccountId = 2,
                dateEpochMillis = now, paymentMethod = PaymentMethod.CASH.name
            ),
            TransactionEntity(
                id = 2, type = TransactionType.EXPENSE.name, scope = FinanceScope.PERSONAL.name,
                title = "Groceries", amountCents = 50_000L, accountId = 1,
                dateEpochMillis = now, paymentMethod = PaymentMethod.CASH.name
            ),
            TransactionEntity(
                id = 3, type = TransactionType.INCOME.name, scope = FinanceScope.PERSONAL.name,
                title = "Salary", amountCents = 2_500_000L, accountId = 2,
                dateEpochMillis = now, paymentMethod = PaymentMethod.EFT.name
            )
        )

        val balances = FinancialEngine.computeAccountBalances(listOf(cash, bank), txs).associateBy { it.account.id }
        assertEquals(350_000L, balances[1L]?.balanceCents) // 5000 - 1000 - 500 = 3500
        assertEquals(3_600_000L, balances[2L]?.balanceCents) // 10000 + 1000 + 25000 = 36000

        val dash = FinancialEngine.computeDashboard(ScopeFilter.PERSONAL, listOf(cash, bank), txs, emptyList(), emptyList(), now)
        assertEquals(2_500_000L, dash.monthIncomeCents)
        assertEquals(50_000L, dash.monthExpenseCents)
        assertEquals(3_950_000L, dash.totalAvailableBalanceCents)
    }

    @Test
    fun budgetAlertsTriggerAt75_90_100Percent() {
        val now = System.currentTimeMillis()
        val ym = MoneyFormatter.yearMonthFromMillis(now)
        val cat = CategoryEntity(id = 10, name = "Food", scope = "PERSONAL", type = "EXPENSE")
        val budget = BudgetEntity(id = 1, scope = FinanceScope.PERSONAL.name, categoryId = 10, yearMonth = ym, limitCents = 100_000L)
        val tx75 = TransactionEntity(id = 1, type = "EXPENSE", scope = "PERSONAL", title = "Shop", amountCents = 76_000L, categoryId = 10, accountId = 1, dateEpochMillis = now, paymentMethod = "CASH")
        val tx100 = tx75.copy(amountCents = 105_000L)

        val s75 = FinancialEngine.computeBudgetStatuses(listOf(budget), listOf(tx75), listOf(cat), ym).first()
        assertEquals(75, s75.alertLevel)
        val s100 = FinancialEngine.computeBudgetStatuses(listOf(budget), listOf(tx100), listOf(cat), ym).first()
        assertEquals(100, s100.alertLevel)
        assertEquals(-5_000L, s100.remainingCents)
    }

    @Test
    fun reportSeparatesPersonalAndBusinessProperly() {
        val now = System.currentTimeMillis()
        val pAcc = FinancialAccountEntity(id = 1, name = "Personal Bank", accountType = "BANK", scope = "PERSONAL", openingBalanceCents = 100_000L)
        val bAcc = FinancialAccountEntity(id = 2, name = "Business Bank", accountType = "BANK", scope = "BUSINESS", openingBalanceCents = 200_000L)
        val txs = listOf(
            TransactionEntity(id = 1, type = "EXPENSE", scope = "PERSONAL", title = "Home", amountCents = 25_000L, accountId = 1, dateEpochMillis = now, paymentMethod = "EFT"),
            TransactionEntity(id = 2, type = "EXPENSE", scope = "BUSINESS", title = "Supplier", amountCents = 80_000L, accountId = 2, dateEpochMillis = now, paymentMethod = "EFT")
        )
        val (s, e) = FinancialEngine.periodBounds(ReportPeriod.MONTHLY, now, null, null)
        val personalRep = FinancialEngine.buildReport(ReportType.PERSONAL, ReportPeriod.MONTHLY, ScopeFilter.ALL, s, e, listOf(pAcc, bAcc), txs, emptyList())
        val businessRep = FinancialEngine.buildReport(ReportType.BUSINESS, ReportPeriod.MONTHLY, ScopeFilter.ALL, s, e, listOf(pAcc, bAcc), txs, emptyList())

        assertEquals(25_000L, personalRep.totalExpenseCents)
        assertEquals(75_000L, personalRep.closingBalanceCents)
        assertEquals(80_000L, businessRep.totalExpenseCents)
        assertEquals(120_000L, businessRep.closingBalanceCents)
    }

    @Test
    fun insightsDetectDuplicatesAndHighestCategory() {
        val now = System.currentTimeMillis()
        val cat = CategoryEntity(id = 5, name = "Fuel", scope = "BOTH", type = "EXPENSE")
        val txs = listOf(
            TransactionEntity(id = 1, type = "EXPENSE", scope = "PERSONAL", title = "Fuel Station", amountCents = 50_000L, categoryId = 5, accountId = 1, dateEpochMillis = now, paymentMethod = "DEBIT_CARD"),
            TransactionEntity(id = 2, type = "EXPENSE", scope = "PERSONAL", title = "Fuel Station", amountCents = 50_000L, categoryId = 5, accountId = 1, dateEpochMillis = now + 60_000L, paymentMethod = "DEBIT_CARD")
        )
        val insights = FinancialEngine.computeInsights(ScopeFilter.PERSONAL, txs, listOf(cat), now)
        assertNotNull(insights.highestCategory)
        assertEquals("Fuel", insights.highestCategory?.name)
        assertTrue(insights.duplicateCandidates.isNotEmpty())
    }
}
