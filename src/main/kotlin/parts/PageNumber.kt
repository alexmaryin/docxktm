package io.github.alexmaryin.docxktm.parts

import io.github.alexmaryin.docxktm.docxFactory
import io.github.alexmaryin.docxktm.extensions.applyProperties
import io.github.alexmaryin.docxktm.models.TextStyle
import org.docx4j.wml.CTSimpleField

internal sealed interface PageNumberToken {
    data class Literal(val value: String) : PageNumberToken
    data object Page : PageNumberToken
    data object TotalPages : PageNumberToken
}

/**
 * Parses a page-number template into literal/field tokens.
 *
 * `#p` is the current page and `#t` is the total page count. Tokens may appear in
 * any order and more than once. A non-null template without either token is
 * rejected with an explicit error.
 *
 * Migration note: previously a template without `#p`/`#t` silently inserted a page
 * field plus duplicated literal text; it now throws [IllegalArgumentException].
 */
internal fun parsePageNumberTemplate(template: String?): List<PageNumberToken> {
    if (template == null) return listOf(PageNumberToken.Page)
    val tokens = mutableListOf<PageNumberToken>()
    val literal = StringBuilder()
    var hasField = false
    var index = 0
    while (index < template.length) {
        when {
            template.startsWith("#p", index) -> {
                if (literal.isNotEmpty()) {
                    tokens += PageNumberToken.Literal(literal.toString())
                    literal.clear()
                }
                tokens += PageNumberToken.Page
                hasField = true
                index += 2
            }

            template.startsWith("#t", index) -> {
                if (literal.isNotEmpty()) {
                    tokens += PageNumberToken.Literal(literal.toString())
                    literal.clear()
                }
                tokens += PageNumberToken.TotalPages
                hasField = true
                index += 2
            }

            else -> {
                literal.append(template[index])
                index++
            }
        }
    }
    if (literal.isNotEmpty()) tokens += PageNumberToken.Literal(literal.toString())
    require(hasField) {
        "Page number template must contain '#p' (current page) and/or '#t' (total pages), but was '$template'"
    }
    return tokens
}

internal object PageNumberBuilder {
    fun append(sink: MutableParagraphContent, template: String?, style: TextStyle) {
        parsePageNumberTemplate(template).forEach { token ->
            when (token) {
                is PageNumberToken.Literal -> addTextRun(sink, token.value, style)
                PageNumberToken.Page -> addField(sink, "PAGE \\* MERGEFORMAT", style)
                PageNumberToken.TotalPages -> addField(sink, "NUMPAGES \\* MERGEFORMAT", style)
            }
        }
    }

    private fun addTextRun(sink: MutableParagraphContent, value: String, style: TextStyle) {
        val run = docxFactory.createR()
        run.content.add(docxFactory.createText().apply { this.value = value })
        run.rPr = docxFactory.createRPr().applyProperties(style)
        sink.addParagraphElement(run)
    }

    private fun addField(sink: MutableParagraphContent, instruction: String, style: TextStyle) {
        val field = CTSimpleField().apply {
            instr = instruction
            content.add(docxFactory.createR().apply {
                rPr = docxFactory.createRPr().applyProperties(style)
            })
        }
        sink.addParagraphElement(docxFactory.createPFldSimple(field))
    }
}
