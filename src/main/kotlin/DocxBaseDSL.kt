package io.github.alexmaryin.docxktm

import io.github.alexmaryin.docxktm.extensions.getDocxElements
import io.github.alexmaryin.docxktm.parts.DEFAULT_FOOTER
import io.github.alexmaryin.docxktm.parts.DEFAULT_HEADER
import io.github.alexmaryin.docxktm.values.PageSize
import org.docx4j.jaxb.Context
import org.docx4j.model.structure.PageSizePaper
import org.docx4j.openpackaging.packages.WordprocessingMLPackage
import org.docx4j.openpackaging.parts.PartName
import org.docx4j.openpackaging.parts.WordprocessingML.FooterPart
import org.docx4j.openpackaging.parts.WordprocessingML.HeaderPart
import org.docx4j.wml.ObjectFactory
import org.docx4j.wml.P
import org.docx4j.wml.STPageOrientation
import java.io.File
import java.nio.file.Files

val docxFactory: ObjectFactory = Context.getWmlObjectFactory()

/**
 * Creates a new docx file from scratch.
 *
 * Missing parent directories are created when saving. If [autoSave] is false the
 * filesystem is not touched by this function.
 *
 * Migration note: save failures are now wrapped in [IllegalStateException] with
 * the destination path in the message and the original failure as cause.
 */
fun DocxNew(
    filename: String,
    autoSave: Boolean = true,
    pageSize: PageSizePaper = PageSizePaper.A4,
    landscape: Boolean = false,
    block: WordprocessingMLPackage.() -> Unit
) {
    with(WordprocessingMLPackage.createPackage(pageSize, landscape)) {
        block(this)
        if (autoSave) saveDocument(this, File(filename))
    }
}

/**
 * Opens an existing docx file.
 *
 * Migration note: missing paths and directory paths now throw a descriptive
 * [IllegalArgumentException] instead of an exception with message `kotlin.Unit`.
 */
fun DocxOpen(
    filename: String,
    newFilename: String? = null,
    autoSave: Boolean = true,
    block: WordprocessingMLPackage.() -> Unit
) {
    val file = File(filename)
    require(file.exists()) { "Document file '$filename' does not exist" }
    require(file.isFile) { "Document path '$filename' is not a file" }
    with(WordprocessingMLPackage.load(file)) {
        block(this)
        if (autoSave) saveDocument(this, File(newFilename ?: filename))
    }
}

private fun saveDocument(document: WordprocessingMLPackage, file: File) {
    try {
        file.absoluteFile.parentFile?.let { parent ->
            if (!parent.exists()) Files.createDirectories(parent.toPath())
        }
        document.save(file)
    } catch (e: Exception) {
        throw IllegalStateException(
            "Failed to save docx file '${file.path}': ${e.message ?: e::class.simpleName}",
            e
        )
    }
}

/**
 * @return document orientation portrait or landscape. Missing orientation
 * attributes default to [STPageOrientation.PORTRAIT] per OOXML.
 */
fun WordprocessingMLPackage.orientation(): STPageOrientation {
    val pgSz = mainDocumentPart.jaxbElement?.body?.sectPr?.pgSz
    return pgSz?.orient ?: STPageOrientation.PORTRAIT
}

/**
 * @return page size. Predefined paper sizes are recognized in portrait and
 * landscape orientation; missing metadata defaults to A4 portrait.
 */
fun WordprocessingMLPackage.pageSize(): PageSize {
    val size = mainDocumentPart.jaxbElement?.body?.sectPr?.pgSz
    val w = size?.w?.toInt() ?: return PageSize.A4
    val h = size.h.toInt()
    if (w <= 0 || h <= 0) return PageSize.A4
    val predefined = listOf(
        PageSize.A4, PageSize.A5, PageSize.A3, PageSize.Letter, PageSize.Legal, PageSize.B4JIS
    )
    return predefined.firstOrNull { it.isEqual(size) } ?: PageSize.Custom(w, h)
}

/**
 * @return header content as a list of paragraphs in document order
 */
fun WordprocessingMLPackage.getHeaderContent(name: String = DEFAULT_HEADER): List<P> {
    val header = parts[PartName(name)]
    return if (header is HeaderPart) header.content.getDocxElements()
    else emptyList()
}

/**
 * @return footer content as a list of paragraphs in document order
 */
fun WordprocessingMLPackage.getFooterContent(name: String = DEFAULT_FOOTER): List<P> {
    val footer = parts[PartName(name)]
    return if (footer is FooterPart) footer.content.getDocxElements()
    else emptyList()
}
