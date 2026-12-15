package io.github.alexmaryin.docxktm.templates

import io.github.alexmaryin.docxktm.dsl.DocxDsl
import java.time.LocalDate
import java.time.LocalDateTime

@DocxDsl
sealed class PendingReplacement<T>(val key: String, val value: T) {
    @Deprecated("Assignments are applied immediately now; this method is a no-op.")
    open fun commitDefault() = Unit
}

/**
 * Pending numeric assignment returned by `"key" to number` so a fluent
 * `.with(NumberFormat)` / `.with(CurrencyFormat)` can overwrite the default
 * formatting immediately.
 */
@DocxDsl
class PendingNumber(
    key: String,
    value: Number,
    @Suppress("unused") private val builder: DocxTemplateBuilder
) : PendingReplacement<Number>(key, value)

/**
 * Pending date/date-time assignment returned by `"key" to date` so a fluent
 * `.with(DateFormat)` can overwrite the default formatting immediately.
 */
@DocxDsl
class PendingDate(
    key: String,
    value: Any,
    @Suppress("unused") private val builder: DocxTemplateBuilder
) : PendingReplacement<Any>(key, value) {
    init {
        require(value is LocalDate || value is LocalDateTime) {
            "PendingDate requires a LocalDate or LocalDateTime, but was ${value::class.simpleName}"
        }
    }
}
