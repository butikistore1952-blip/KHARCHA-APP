package com.example.data.model

enum class FinanceScope(val label: String) {
    PERSONAL("Personal"),
    BUSINESS("Business")
}

enum class ScopeFilter(val label: String) {
    ALL("Combined"),
    PERSONAL("Personal"),
    BUSINESS("Business");

    fun matches(scope: FinanceScope): Boolean = when (this) {
        ALL -> true
        PERSONAL -> scope == FinanceScope.PERSONAL
        BUSINESS -> scope == FinanceScope.BUSINESS
    }
}

enum class CategoryScope(val label: String) {
    PERSONAL("Personal"),
    BUSINESS("Business"),
    BOTH("Both")
}

enum class TransactionType(val label: String) {
    EXPENSE("Expense"),
    INCOME("Income"),
    TRANSFER("Transfer")
}

enum class AccountType(val label: String) {
    CASH("Cash Wallet"),
    BANK("Bank Account"),
    SAVINGS("Savings Account"),
    CREDIT_CARD("Credit Card"),
    WALLET("Digital Wallet")
}

enum class PaymentMethod(val label: String) {
    CASH("Cash"),
    BANK_TRANSFER("Bank Transfer"),
    DEBIT_CARD("Debit Card"),
    CREDIT_CARD("Credit Card"),
    EFT("EFT"),
    OTHER("Other")
}

enum class StaffRole(val label: String) {
    ADMIN("Administrator"),
    STAFF("Staff Member")
}

enum class RecurrenceFrequency(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
    YEARLY("Yearly")
}

enum class CurrencyOption(
    val code: String,
    val symbol: String,
    val displayName: String
) {
    ZAR("ZAR", "R", "South African Rand (R)"),
    USD("USD", "$", "US Dollar ($)"),
    EUR("EUR", "€", "Euro (€)"),
    GBP("GBP", "£", "British Pound (£)"),
    AED("AED", "AED ", "UAE Dirham (AED)"),
    PKR("PKR", "Rs ", "Pakistani Rupee (Rs)"),
    INR("INR", "₹", "Indian Rupee (₹)");

    companion object {
        fun fromCode(code: String): CurrencyOption =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ZAR
    }
}

enum class DateFormatOption(val pattern: String, val example: String) {
    SA_LONG("dd MMM yyyy", "29 Dec 2026"),
    SA_SHORT("dd/MM/yyyy", "29/12/2026"),
    ISO("yyyy-MM-dd", "2026-12-29");

    companion object {
        fun fromPattern(pattern: String): DateFormatOption =
            entries.firstOrNull { it.pattern == pattern } ?: SA_LONG
    }
}

enum class ReportPeriod(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
    YEARLY("Yearly"),
    CUSTOM("Custom Range")
}

enum class ReportType(val label: String) {
    EXPENSE("Expense Report"),
    INCOME("Income Report"),
    CASH_FLOW("Cash Flow"),
    CATEGORY("Category Breakdown"),
    PERSONAL("Personal Finance"),
    BUSINESS("Business Finance"),
    ACCOUNT("Account Summary"),
    PAYMENT_METHOD("Payment Methods"),
    STAFF("Staff Activity"),
    SUPPLIER("Supplier Report"),
    CUSTOMER("Customer Report"),
    SAVINGS("Savings Report")
}

enum class TransactionSort(val label: String) {
    DATE_DESC("Newest first"),
    DATE_ASC("Oldest first"),
    AMOUNT_DESC("Highest amount"),
    AMOUNT_ASC("Lowest amount"),
    TITLE_ASC("Title A–Z")
}
