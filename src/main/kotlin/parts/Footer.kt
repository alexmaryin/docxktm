package io.github.alexmaryin.docxktm.parts

import org.docx4j.openpackaging.packages.WordprocessingMLPackage
import org.docx4j.wml.HdrFtrRef
import org.docx4j.wml.P

const val DEFAULT_FOOTER = "/word/footer.xml"

/**
 * Backward-compatible facade for adding footer content directly.
 * New code should prefer the `footer {}` DSL extension, which shares the same
 * part-reuse/lifecycle behavior through [HeaderFooterManager].
 */
class Footer(
    document: WordprocessingMLPackage,
    name: String? = null,
    type: HdrFtrRef = HdrFtrRef.DEFAULT
) {
    private val content = HeaderFooterManager(document).contentList(HeaderFooterKind.FOOTER, name, type).content

    fun putContent(paragraph: P) {
        content.add(paragraph)
    }
}
