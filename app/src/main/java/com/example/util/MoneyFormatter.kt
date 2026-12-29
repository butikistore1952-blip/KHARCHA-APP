package com.example.util

import com.example.data.model.CurrencyOption
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object MoneyFormatter {

    /**
     * Parses a user-entered money string like "1250.50", "1 250,50", or "R1,250.00"
     * into exact integer cents (Long) without floating-point inaccuracy.
     */
    fun parseToCents(input: String): Long? {
        val cleaned = input.trim()
            .replace(Regex("[^0-9.,-]"), "")
            .replace(" ", "")
        if (cleaned.isEmpty() || cleaned == "-" || cleaned == ".") return null

        val normalized = when {
            cleaned.contains(',') && cleaned.contains('.') -> {
                if (cleaned.lastIndexOf(',') > cleaned.lastIndexOf('.')) {
                    cleaned.replace(".", "").replace(',', '.')
                } else {
                    cleaned.replace(",", "")
                }
            }
            cleaned.contains(',') -> {
                val afterComma = cleaned.substringAfterLast(',')
                if (afterComma.length == 2) cleaned.replace(',', '.')
                else cleaned.replace(",", "")
            }
            else -> cleaned
        }

        return try {
            BigDecimal(normalized)
                .setScale(2, RoundingMode.HALF_UP)
                .movePointRight(2)
                .longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    fun formatCents(
        cents: Long,
        currency: CurrencyOption = CurrencyOption.ZAR,
        showSign: Boolean = false
    ): String {
        val isNegative = cents < 0
        val absBig = BigDecimal.valueOf(kotlin.math.abs(cents)).movePointLeft(2)
        val symbols = DecimalFormatSymbols(Locale.ENGLISH).apply {
            groupingSeparator = ' '
            decimalSeparator = '.'
        }
        val df = DecimalFormat("#,##0.00", symbols)
        val formatted = df.format(absBig)
        val sign = when {
            isNegative -> "-"
            showSign && cents > 0 -> "+"
            else -> ""
        }
        return "$sign${currency.symbol}$formatted"
    }

    fun formatCentsCompact(
        cents: Long,
        currency: CurrencyOption = CurrencyOption.ZAR
    ): String {
        val abs = kotlin.math.abs(cents)
        val sign = if (cents < 0) "-" else ""
        return when {
            abs >= 100_000_000L -> {
                val millions = BigDecimal.valueOf(abs).divide(BigDecimal.valueOf(100_000_000L), 1, RoundingMode.HALF_UP)
                "$sign${currency.symbol}${millions.stripTrailingZeros().toPlainString()}M"
            }
            abs >= 1_000_000L -> {
                val thousands = BigDecimal.valueOf(abs).divide(BigDecimal.valueOf(100_000L), 1, RoundingMode.HALF_UP)
                "$sign${currency.symbol}${thousands.stripTrailingZeros().toPlainString()}k"
            }
            else -> formatCents(cents, currency)
        }
    }

    fun centsToInputString(cents: Long): String {
        if (cents == 0L) return ""
        return BigDecimal.valueOf(cents).movePointLeft(2).setScale(2, RoundingMode.HALF_UP).toPlainString()
    }

    fun centsToPlainDecimal(cents: Long): String =
        BigDecimal.valueOf(cents).movePointLeft(2).setScale(2, RoundingMode.HALF_UP).toPlainString()

    fun formatDate(epochMillis: Long, pattern: String = "dd MMM yyyy"): String {
        val sdf = SimpleDateFormat(pattern, Locale.ENGLISH)
        return sdf.format(Date(epochMillis))
    }

    fun formatTime(epochMillis: Long, use24Hour: Boolean = true): String {
        val pattern = if (use24Hour) "HH:mm" else "hh:mm a"
        return SimpleDateFormat(pattern, Locale.ENGLISH).format(Date(epochMillis))
    }

    fun formatDateTime(
        epochMillis: Long,
        datePattern: String = "dd MMM yyyy",
        use24Hour: Boolean = true
    ): String = "${formatDate(epochMillis, datePattern)} • ${formatTime(epochMillis, use24Hour)}"

    fun formatMonthYear(yearMonth: String): String {
        return try {
            val parts = yearMonth.split("-")
            val cal = Calendar.getInstance().apply {
                set(Calendar.YEAR, parts[0].toInt())
                set(Calendar.MONTH, parts[1].toInt() - 1)
                set(Calendar.DAY_OF_MONTH, 1)
            }
            SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).format(cal.time)
        } catch (_: Exception) {
            yearMonth
        }
    }

    fun yearMonthFromMillis(millis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return String.format(Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun startOfDay(millis: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun endOfDay(millis: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
    }

    fun startOfWeek(millis: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = millis
            firstDayOfWeek = Calendar.MONDAY
            set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun endOfWeek(millis: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = startOfWeek(millis)
            add(Calendar.DAY_OF_YEAR, 6)
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
    }

    fun startOfMonth(millis: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun endOfMonth(millis: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
    }

    fun startOfYear(millis: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.MONTH, Calendar.JANUARY)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun endOfYear(millis: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.MONTH, Calendar.DECEMBER)
            set(Calendar.DAY_OF_MONTH, 31)
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
    }
}
