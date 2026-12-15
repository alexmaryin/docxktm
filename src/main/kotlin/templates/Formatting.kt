package io.github.alexmaryin.docxktm.templates

import io.github.alexmaryin.docxktm.values.CurrencyFormat
import java.math.BigDecimal
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Deterministic number/date/currency formatting helpers.
 *
 * Migration note: the default formatting locale is the fixed Russian locale
 * ([DEFAULT_LOCALE]) instead of the JVM default locale; callers can override it
 * through `DocxTemplateBuilder.locale` for number/date formatting.
 */
internal object Formatting {
    val DEFAULT_LOCALE: Locale = Locale.forLanguageTag("ru-RU")

    private fun symbols(locale: Locale): DecimalFormatSymbols =
        DecimalFormatSymbols(locale).apply {
            if (locale.language == "ru") {
                // Preserve the documented Russian human-readable space grouping.
                groupingSeparator = ' '
            }
        }

    fun formatNumberDefault(value: Number, locale: Locale): String =
        DecimalFormat("#,##0.###", symbols(locale)).format(value)

    fun formatNumber(value: Number, pattern: String, locale: Locale): String =
        DecimalFormat(pattern, symbols(locale)).format(value)

    fun formatDate(value: Any, pattern: String, locale: Locale): String {
        val formatter = DateTimeFormatter.ofPattern(pattern, locale)
        return when (value) {
            is LocalDate -> value.format(formatter)
            is LocalDateTime -> value.format(formatter)
            else -> value.toString()
        }
    }

    fun formatCurrency(value: Number, currency: CurrencyFormat): String {
        val symbols = DecimalFormatSymbols(currency.locale).apply {
            groupingSeparator = if (currency == CurrencyFormat.USD) ',' else ' '
        }
        val formatted = DecimalFormat("#,##0.00", symbols).format(value)
        return if (currency == CurrencyFormat.USD) "${currency.symbol}$formatted"
        else "$formatted ${currency.symbol}"
    }
}
