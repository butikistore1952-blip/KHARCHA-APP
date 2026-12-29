package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.CurrencyOption
import com.example.data.model.DateFormatOption
import com.example.data.model.ScopeFilter
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "smart_expense_prefs")

data class AppPreferences(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val currencyCode: String = CurrencyOption.ZAR.code,
    val dateFormatPattern: String = DateFormatOption.SA_LONG.pattern,
    val use24HourTime: Boolean = true,
    val languageLabel: String = "English (South Africa)",
    val businessName: String = "My Business",
    val businessAddress: String = "",
    val businessPhone: String = "",
    val businessEmail: String = "",
    val businessTaxNumber: String = "",
    val defaultEmailRecipients: String = "",
    val whatsappSignature: String = "Sent from Smart Expense Pro",
    val reportFooterNote: String = "Generated accurately from verified ledger records.",
    val showChartInPdf: Boolean = true,
    val pdfLandscape: Boolean = false,
    val biometricEnabled: Boolean = false,
    val pinLockEnabled: Boolean = true,
    val autoLockTimeoutMinutes: Int = 5,
    val lastBackupMillis: Long = 0L,
    val backupReminderDays: Int = 7,
    val activeScopeFilter: ScopeFilter = ScopeFilter.ALL,
    val showRecentCard: Boolean = true,
    val showAnalyticsCard: Boolean = true,
    val showCategoryCard: Boolean = true,
    val defaultPrinterName: String = "System Print Service",
    val notificationsEnabled: Boolean = true
) {
    val currency: CurrencyOption get() = CurrencyOption.fromCode(currencyCode)
    val dateFormat: DateFormatOption get() = DateFormatOption.fromPattern(dateFormatPattern)
}

class FinancePreferences(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val CURRENCY_CODE = stringPreferencesKey("currency_code")
        val DATE_FORMAT = stringPreferencesKey("date_format")
        val USE_24H = booleanPreferencesKey("use_24h")
        val LANGUAGE = stringPreferencesKey("language_label")
        val BUSINESS_NAME = stringPreferencesKey("business_name")
        val BUSINESS_ADDRESS = stringPreferencesKey("business_address")
        val BUSINESS_PHONE = stringPreferencesKey("business_phone")
        val BUSINESS_EMAIL = stringPreferencesKey("business_email")
        val BUSINESS_TAX = stringPreferencesKey("business_tax")
        val DEFAULT_EMAIL_RECIPIENTS = stringPreferencesKey("default_email_recipients")
        val WHATSAPP_SIG = stringPreferencesKey("whatsapp_signature")
        val REPORT_FOOTER = stringPreferencesKey("report_footer")
        val SHOW_CHART_PDF = booleanPreferencesKey("show_chart_pdf")
        val PDF_LANDSCAPE = booleanPreferencesKey("pdf_landscape")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val PIN_LOCK_ENABLED = booleanPreferencesKey("pin_lock_enabled")
        val AUTO_LOCK_MIN = intPreferencesKey("auto_lock_min")
        val LAST_BACKUP = longPreferencesKey("last_backup_millis")
        val BACKUP_REMINDER_DAYS = intPreferencesKey("backup_reminder_days")
        val ACTIVE_SCOPE_FILTER = stringPreferencesKey("active_scope_filter")
        val SHOW_RECENT = booleanPreferencesKey("show_recent")
        val SHOW_ANALYTICS = booleanPreferencesKey("show_analytics")
        val SHOW_CATEGORIES = booleanPreferencesKey("show_categories")
        val DEFAULT_PRINTER = stringPreferencesKey("default_printer")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
    }

    val preferences: Flow<AppPreferences> = context.dataStore.data.map { p ->
        AppPreferences(
            themeMode = runCatching { ThemeMode.valueOf(p[Keys.THEME_MODE] ?: "LIGHT") }.getOrDefault(ThemeMode.LIGHT),
            currencyCode = p[Keys.CURRENCY_CODE] ?: CurrencyOption.ZAR.code,
            dateFormatPattern = p[Keys.DATE_FORMAT] ?: DateFormatOption.SA_LONG.pattern,
            use24HourTime = p[Keys.USE_24H] ?: true,
            languageLabel = p[Keys.LANGUAGE] ?: "English (South Africa)",
            businessName = p[Keys.BUSINESS_NAME] ?: "My Business",
            businessAddress = p[Keys.BUSINESS_ADDRESS] ?: "",
            businessPhone = p[Keys.BUSINESS_PHONE] ?: "",
            businessEmail = p[Keys.BUSINESS_EMAIL] ?: "",
            businessTaxNumber = p[Keys.BUSINESS_TAX] ?: "",
            defaultEmailRecipients = p[Keys.DEFAULT_EMAIL_RECIPIENTS] ?: "",
            whatsappSignature = p[Keys.WHATSAPP_SIG] ?: "Sent from Smart Expense Pro",
            reportFooterNote = p[Keys.REPORT_FOOTER] ?: "Generated accurately from verified ledger records.",
            showChartInPdf = p[Keys.SHOW_CHART_PDF] ?: true,
            pdfLandscape = p[Keys.PDF_LANDSCAPE] ?: false,
            biometricEnabled = p[Keys.BIOMETRIC_ENABLED] ?: false,
            pinLockEnabled = p[Keys.PIN_LOCK_ENABLED] ?: true,
            autoLockTimeoutMinutes = p[Keys.AUTO_LOCK_MIN] ?: 5,
            lastBackupMillis = p[Keys.LAST_BACKUP] ?: 0L,
            backupReminderDays = p[Keys.BACKUP_REMINDER_DAYS] ?: 7,
            activeScopeFilter = runCatching { ScopeFilter.valueOf(p[Keys.ACTIVE_SCOPE_FILTER] ?: "ALL") }.getOrDefault(ScopeFilter.ALL),
            showRecentCard = p[Keys.SHOW_RECENT] ?: true,
            showAnalyticsCard = p[Keys.SHOW_ANALYTICS] ?: true,
            showCategoryCard = p[Keys.SHOW_CATEGORIES] ?: true,
            defaultPrinterName = p[Keys.DEFAULT_PRINTER] ?: "System Print Service",
            notificationsEnabled = p[Keys.NOTIFICATIONS_ENABLED] ?: true
        )
    }

    suspend fun update(transform: (AppPreferences) -> AppPreferences) {
        context.dataStore.edit { p ->
            val current = AppPreferences(
                themeMode = runCatching { ThemeMode.valueOf(p[Keys.THEME_MODE] ?: "LIGHT") }.getOrDefault(ThemeMode.LIGHT),
                currencyCode = p[Keys.CURRENCY_CODE] ?: CurrencyOption.ZAR.code,
                dateFormatPattern = p[Keys.DATE_FORMAT] ?: DateFormatOption.SA_LONG.pattern,
                use24HourTime = p[Keys.USE_24H] ?: true,
                languageLabel = p[Keys.LANGUAGE] ?: "English (South Africa)",
                businessName = p[Keys.BUSINESS_NAME] ?: "My Business",
                businessAddress = p[Keys.BUSINESS_ADDRESS] ?: "",
                businessPhone = p[Keys.BUSINESS_PHONE] ?: "",
                businessEmail = p[Keys.BUSINESS_EMAIL] ?: "",
                businessTaxNumber = p[Keys.BUSINESS_TAX] ?: "",
                defaultEmailRecipients = p[Keys.DEFAULT_EMAIL_RECIPIENTS] ?: "",
                whatsappSignature = p[Keys.WHATSAPP_SIG] ?: "Sent from Smart Expense Pro",
                reportFooterNote = p[Keys.REPORT_FOOTER] ?: "Generated accurately from verified ledger records.",
                showChartInPdf = p[Keys.SHOW_CHART_PDF] ?: true,
                pdfLandscape = p[Keys.PDF_LANDSCAPE] ?: false,
                biometricEnabled = p[Keys.BIOMETRIC_ENABLED] ?: false,
                pinLockEnabled = p[Keys.PIN_LOCK_ENABLED] ?: true,
                autoLockTimeoutMinutes = p[Keys.AUTO_LOCK_MIN] ?: 5,
                lastBackupMillis = p[Keys.LAST_BACKUP] ?: 0L,
                backupReminderDays = p[Keys.BACKUP_REMINDER_DAYS] ?: 7,
                activeScopeFilter = runCatching { ScopeFilter.valueOf(p[Keys.ACTIVE_SCOPE_FILTER] ?: "ALL") }.getOrDefault(ScopeFilter.ALL),
                showRecentCard = p[Keys.SHOW_RECENT] ?: true,
                showAnalyticsCard = p[Keys.SHOW_ANALYTICS] ?: true,
                showCategoryCard = p[Keys.SHOW_CATEGORIES] ?: true,
                defaultPrinterName = p[Keys.DEFAULT_PRINTER] ?: "System Print Service",
                notificationsEnabled = p[Keys.NOTIFICATIONS_ENABLED] ?: true
            )
            val next = transform(current)
            p[Keys.THEME_MODE] = next.themeMode.name
            p[Keys.CURRENCY_CODE] = next.currencyCode
            p[Keys.DATE_FORMAT] = next.dateFormatPattern
            p[Keys.USE_24H] = next.use24HourTime
            p[Keys.LANGUAGE] = next.languageLabel
            p[Keys.BUSINESS_NAME] = next.businessName
            p[Keys.BUSINESS_ADDRESS] = next.businessAddress
            p[Keys.BUSINESS_PHONE] = next.businessPhone
            p[Keys.BUSINESS_EMAIL] = next.businessEmail
            p[Keys.BUSINESS_TAX] = next.businessTaxNumber
            p[Keys.DEFAULT_EMAIL_RECIPIENTS] = next.defaultEmailRecipients
            p[Keys.WHATSAPP_SIG] = next.whatsappSignature
            p[Keys.REPORT_FOOTER] = next.reportFooterNote
            p[Keys.SHOW_CHART_PDF] = next.showChartInPdf
            p[Keys.PDF_LANDSCAPE] = next.pdfLandscape
            p[Keys.BIOMETRIC_ENABLED] = next.biometricEnabled
            p[Keys.PIN_LOCK_ENABLED] = next.pinLockEnabled
            p[Keys.AUTO_LOCK_MIN] = next.autoLockTimeoutMinutes
            p[Keys.LAST_BACKUP] = next.lastBackupMillis
            p[Keys.BACKUP_REMINDER_DAYS] = next.backupReminderDays
            p[Keys.ACTIVE_SCOPE_FILTER] = next.activeScopeFilter.name
            p[Keys.SHOW_RECENT] = next.showRecentCard
            p[Keys.SHOW_ANALYTICS] = next.showAnalyticsCard
            p[Keys.SHOW_CATEGORIES] = next.showCategoryCard
            p[Keys.DEFAULT_PRINTER] = next.defaultPrinterName
            p[Keys.NOTIFICATIONS_ENABLED] = next.notificationsEnabled
        }
    }

    suspend fun setScopeFilter(filter: ScopeFilter) = update { it.copy(activeScopeFilter = filter) }
    suspend fun setLastBackup(millis: Long) = update { it.copy(lastBackupMillis = millis) }
}
