package io.github.alexmaryin.docxktm.templates

import io.github.alexmaryin.docxktm.parts.Body
import kotlinx.serialization.json.JsonElement

/**
 * Populates a docx template from a string dictionary.
 *
 * Placeholders use `${field_name}` syntax. Substituted values are treated as
 * literal text and XML-escaped; headers, footers, nested tables, and body content
 * are processed. Missing keys use [filler].
 *
 * Migration note: values containing `&`, `<`, `>`, quotes, `${...}`, or markup are
 * now literal text instead of being inserted as raw XML/template syntax.
 */
fun Body.mergeTemplateStrMap(dict: Map<String, String>, filler: String = "") {
    TemplateProcessor(document, emptyMap(), filler).processSimpleMap(dict)
}

/**
 * Populates a docx template from a JSON element. JSON must be a top-level object;
 * null/missing values use [filler].
 */
internal fun Body.mergeTemplateJSON(jsonElement: JsonElement, filler: String = "") =
    mergeTemplateMap(jsonElement.toPlainMap(filler), filler)

/**
 * Populates a docx template with fields from a dictionary of any types including
 * data classes, Java objects, and collections. Templates may contain MVEL2
 * expressions, conditionals, and loops.
 *
 * Values are XML-escaped literal text and are never re-evaluated as template
 * expressions or markup. Missing keys use [filler].
 */
internal fun Body.mergeTemplateMap(dict: Map<String, Any?>, filler: String = "") {
    TemplateProcessor(document, dict, filler).processAdvanced()
}
