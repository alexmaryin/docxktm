package io.github.alexmaryin.docxktm.extensions

import io.github.alexmaryin.docxktm.values.Alignment
import io.github.alexmaryin.docxktm.values.ParagraphSpacing
import org.docx4j.wml.P
import org.docx4j.wml.R
import org.docx4j.wml.STLineSpacingRule
import org.docx4j.wml.Text

/**
 * @return a list of all direct runs in the paragraph, including JAXB-wrapped run elements
 */
fun P.runs(): List<R> = content.getDocxElements()

/**
 * Concatenates the text of all direct runs in document order. Text inside
 * hyperlinks, fields, content controls, tracked changes, or text boxes is not
 * included; use a richer text extraction API for those cases.
 */
fun P.text(): String = runs().joinToString("") { run ->
    run.content.getDocxElements<Text>().joinToString("") { it.value ?: "" }
}

/**
 * @return alignment of the paragraph, or [Alignment.LEFT] when not explicitly set.
 * Unknown OOXML justification values also fall back to [Alignment.LEFT].
 */
fun P.alignment(): Alignment = pPr?.jc?.`val`?.let { jc ->
    Alignment.entries.firstOrNull { it.value == jc } ?: Alignment.LEFT
} ?: Alignment.LEFT

/**
 * @return [ParagraphSpacing] in points for explicitly set spacing properties.
 * Missing paragraph properties or spacing fields return null values. Line spacing
 * (`between`) is only reported for explicit line rules (EXACT/AT_LEAST); AUTO line
 * values are ambiguous and reported as null.
 */
fun P.spacing(): ParagraphSpacing {
    val spacing = pPr?.spacing ?: return ParagraphSpacing()
    val between = if (
        spacing.lineRule == STLineSpacingRule.EXACT ||
        spacing.lineRule == STLineSpacingRule.AT_LEAST
    ) {
        spacing.line?.toInt()?.div(20)
    } else {
        null
    }
    return ParagraphSpacing(
        after = spacing.after?.toInt()?.div(20),
        before = spacing.before?.toInt()?.div(20),
        between = between
    )
}
