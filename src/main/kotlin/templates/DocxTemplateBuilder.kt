package io.github.alexmaryin.docxktm.templates

import io.github.alexmaryin.docxktm.dsl.DocxDsl
import io.github.alexmaryin.docxktm.values.CurrencyFormat
import io.github.alexmaryin.docxktm.values.DateFormat
import io.github.alexmaryin.docxktm.values.NumberFormat
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale

/**
 * DSL builder for template replacement values.
 *
 * Assignments are applied immediately in call order, so the last assignment for
 * a key wins across direct values, formatted values, maps, and JSON input.
 *
 * Number and date formatting use [locale], which defaults to a fixed Russian
 * locale for deterministic output across machines. Set `locale = Locale.US` (or
 * any other locale) inside the builder block to change separators/month names.
 */
@DocxDsl
class DocxTemplateBuilder {
    internal val replacements = mutableMapOf<String, Any>()
    internal var filler: String = ""

    /**
     * Locale used for number and date formatting. Defaults to `ru-RU`.
     */
    var locale: Locale = Formatting.DEFAULT_LOCALE

    infix fun <T : Any> String.to(value: T) {
        replacements[this] = value
    }

    infix fun String.to(value: Number): PendingNumber {
        replacements[this] = Formatting.formatNumberDefault(value, locale)
        return PendingNumber(this, value, this@DocxTemplateBuilder)
    }

    infix fun String.to(value: LocalDate): PendingDate {
        replacements[this] = Formatting.formatDate(value, "dd.MM.yyyy", locale)
        return PendingDate(this, value, this@DocxTemplateBuilder)
    }

    infix fun String.to(value: LocalDateTime): PendingDate {
        replacements[this] = Formatting.formatDate(value, "dd.MM.yyyy HH:mm", locale)
        return PendingDate(this, value, this@DocxTemplateBuilder)
    }

    infix fun PendingNumber.with(format: NumberFormat) {
        this@DocxTemplateBuilder.replacements[key] =
            Formatting.formatNumber(value, format.pattern, this@DocxTemplateBuilder.locale)
    }

    infix fun PendingNumber.with(currency: CurrencyFormat) {
        this@DocxTemplateBuilder.replacements[key] = Formatting.formatCurrency(value, currency)
    }

    infix fun PendingDate.with(format: DateFormat) {
        this@DocxTemplateBuilder.replacements[key] =
            Formatting.formatDate(value, format.pattern, this@DocxTemplateBuilder.locale)
    }

    /**
     * Adds values from a JSON object. Invalid JSON shapes are rejected with a
     * clear error; JSON null values use the configured filler.
     *
     * Migration note: JSON integers remain integers (no trailing `.0`) and JSON
     * null/missing values use the filler consistently.
     */
    fun fromJson(json: JsonElement) {
        replacements.putAll(json.toPlainMap(filler))
    }

    /**
     * Parses and adds values from a JSON string. Malformed JSON fails immediately
     * with a descriptive [IllegalArgumentException] instead of silently becoming
     * null.
     */
    fun fromJsonString(json: String) {
        val element = try {
            Json.parseToJsonElement(json)
        } catch (e: Exception) {
            throw IllegalArgumentException("Invalid JSON template input: ${e.message}", e)
        }
        fromJson(element)
    }

    /**
     * Adds values from a map. Null values are replaced with the configured filler.
     */
    fun fromMap(map: Map<String, Any?>) {
        map.forEach { (key, value) -> replacements[key] = value ?: filler }
    }

    /**
     * Kept for source compatibility; assignments are already committed when set.
     */
    @Deprecated("Assignments are applied immediately; this method is now a no-op.")
    internal fun commitPending() = Unit
}
