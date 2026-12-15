package io.github.alexmaryin.docxktm.templates

import io.github.alexmaryin.docxktm.DocxOpen
import io.github.alexmaryin.docxktm.extensions.body

/**
 * Open docx template file, process replacements map from the block and save result
 * into output docx file.
 *
 * Values are treated as literal text and XML-escaped; headers, footers, nested
 * tables, and body content are all processed. The [filler] value is used for
 * missing keys in map, MVEL, and JSON templates.
 */
fun DocxTemplate(
    templateFilename: String,
    outputFilename: String,
    filler: String = "",
    block: DocxTemplateBuilder.() -> Unit
) {
    DocxOpen(templateFilename, outputFilename, autoSave = true) {
        val builder = DocxTemplateBuilder().apply { this.filler = filler }
        builder.block()
        body {
            mergeTemplateMap(builder.replacements, filler)
        }
    }
}
