package io.github.alexmaryin.docxktm.extensions

import io.github.alexmaryin.docxktm.models.ParagraphStyle
import io.github.alexmaryin.docxktm.parts.Body
import io.github.alexmaryin.docxktm.parts.HeaderFooterKind
import io.github.alexmaryin.docxktm.parts.HeaderFooterManager
import io.github.alexmaryin.docxktm.parts.HeaderFooterScope
import org.docx4j.openpackaging.packages.WordprocessingMLPackage
import org.docx4j.wml.HdrFtrRef

/**
 * The main block for docx populating and editing.
 * Gets the document package as a context receiver.
 */
fun WordprocessingMLPackage.body(block: Body.() -> Unit) {
    val body = Body(this)
    block(body)
    body.finishBlock()
}

/**
 * The block for header editing. Repeated calls append to the same header part.
 *
 * @param style [ParagraphStyle] style for implicit direct-text content
 * @param name optional custom header part name; default uses/reuses the document's
 * default header part
 * @param type section header reference type
 */
fun WordprocessingMLPackage.header(
    style: ParagraphStyle = ParagraphStyle(),
    name: String? = null,
    type: HdrFtrRef = HdrFtrRef.DEFAULT,
    block: HeaderFooterScope.() -> Unit
) {
    val headerContent = HeaderFooterManager(this).contentList(HeaderFooterKind.HEADER, name, type)
    val scope = HeaderFooterScope(this, headerContent.part, headerContent.content, style)
    block(scope)
    scope.finishBlock()
}

/**
 * The block for footer editing. Repeated calls append to the same footer part.
 *
 * @param style [ParagraphStyle] style for implicit direct-text content
 * @param name optional custom footer part name; default uses/reuses the document's
 * default footer part
 * @param type section footer reference type
 */
fun WordprocessingMLPackage.footer(
    style: ParagraphStyle = ParagraphStyle(),
    name: String? = null,
    type: HdrFtrRef = HdrFtrRef.DEFAULT,
    block: HeaderFooterScope.() -> Unit
) {
    val footerContent = HeaderFooterManager(this).contentList(HeaderFooterKind.FOOTER, name, type)
    val scope = HeaderFooterScope(this, footerContent.part, footerContent.content, style)
    block(scope)
    scope.finishBlock()
}
