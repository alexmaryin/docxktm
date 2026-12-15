package io.github.alexmaryin.docxktm.parts

import io.github.alexmaryin.docxktm.docxFactory
import io.github.alexmaryin.docxktm.dsl.DocxDsl
import io.github.alexmaryin.docxktm.extensions.applyProperties
import io.github.alexmaryin.docxktm.models.*
import io.github.alexmaryin.docxktm.parts.tables.Table
import org.docx4j.openpackaging.packages.WordprocessingMLPackage
import org.docx4j.openpackaging.parts.Part
import org.docx4j.openpackaging.parts.WordprocessingML.BinaryPartAbstractImage
import org.docx4j.wml.STBrType
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.roundToLong

/**
 * Common content scope that can bind images from files into a document.
 *
 * Exposed only to DSL scopes inside this library; helper functions keep binding
 * available inside nested blocks such as `paragraph { }`.
 */
@DocxDsl
sealed interface ContentContext {
    /**
     * Reads and validates an image file and returns a [WordImage] ready to be
     * inserted with [imageFromFile]. The drawing identifier is allocated when the
     * image is actually inserted, not here.
     */
    fun bindImage(
        filename: String,
        description: String = "",
        width: Long? = null,
        height: Long? = null
    ): WordImage = ImageBinding.bind(filename, description, width, height)
}

/**
 * Scope for block-level content (body, header/footer, table cell): paragraphs and
 * tables. Paragraph-level content is intentionally not accepted here.
 */
@DocxDsl
sealed interface BlockContent : ContentContext

/**
 * Scope for paragraph-level content: text runs, images, page fields. Block
 * elements such as paragraphs and tables are intentionally not accepted here.
 */
@DocxDsl
sealed interface ParagraphContent : ContentContext {
    /**
     * Inserts a page-number field with an optional template. `#p` is replaced by
     * the current page number and `#t` by the total page count. A `null` template
     * inserts only the current page field.
     *
     * Migration note: non-null templates without either token now fail with an
     * explicit validation error instead of producing corrupted text.
     */
    fun pageNumber(template: String? = null, style: TextStyle = footerTextStyle) {
        PageNumberBuilder.append(this as MutableParagraphContent, template, style)
    }
}

/**
 * Scope for table rows: only cells are accepted.
 */
@DocxDsl
sealed interface RowContent

internal interface MutableBlockContent : BlockContent {
    val document: WordprocessingMLPackage?
    val sourcePart: Part? get() = document?.mainDocumentPart
    fun addBlockElement(element: Any)
    fun finishBlock() = Unit
}

internal interface MutableParagraphContent : ParagraphContent {
    val document: WordprocessingMLPackage?
    val sourcePart: Part? get() = document?.mainDocumentPart
    fun addParagraphElement(element: Any)
}

internal interface MutableRowContent : RowContent {
    val document: WordprocessingMLPackage?
    val sourcePart: Part? get() = document?.mainDocumentPart
    fun addRowElement(element: Any)
}

/**
 * Creates a paragraph inside a block scope.
 *
 * @param style optional paragraph properties; unset fields inherit defaults
 * @param block paragraph content builder
 */
fun BlockContent.paragraph(
    style: ParagraphStyle? = null,
    block: ParagraphContent.() -> Unit
) {
    val sink = this as MutableBlockContent
    val paragraph = Paragraph(style, sink.document, sink.sourcePart)
    block(paragraph)
    sink.addBlockElement(paragraph.getP())
}

/**
 * Adds a text run to the current paragraph content.
 */
fun ParagraphContent.text(text: String, style: TextStyle = normalTextStyle, breakLine: Boolean = false) {
    val sink = this as MutableParagraphContent
    val runBlock = docxFactory.createR()
    val textBlock = docxFactory.createText()
    textBlock.value = text
    runBlock.content.add(textBlock)
    runBlock.rPr = docxFactory.createRPr().applyProperties(style)
    if (breakLine) runBlock.content.add(docxFactory.createBr())
    sink.addParagraphElement(runBlock)
}

/**
 * Creates a table inside a block scope.
 *
 * A single trailing empty paragraph is added during block finalization only when
 * the table is the last block in the body or a table cell.
 */
fun BlockContent.table(
    style: TableStyle? = null,
    block: Table.() -> Unit
) {
    val sink = this as MutableBlockContent
    val table = Table(style, sink.document, sink.sourcePart)
    block(table)
    sink.addBlockElement(table.getTbl())
}

/**
 * Inserts an image into a paragraph. The image must be validated/bound first via
 * [ContentContext.bindImage] or constructed with validated bytes/dimensions.
 *
 * Migration note: this function no longer requires a `Body` context receiver, so
 * images can also be inserted in headers/footers and cells. The drawing ID is
 * allocated document-wide at insertion time.
 */
fun ParagraphContent.imageFromFile(file: WordImage) {
    val sink = this as MutableParagraphContent
    val document = sink.document ?: throw IllegalStateException(
        "Image insertion requires a document context; add images inside a document body/header/footer block"
    )
    ImageBinding.validateForInsertion(file)
    val info = ImageIO.read(file.bytes.inputStream()) ?: throw IllegalArgumentException(
        "Unsupported or malformed image '${file.filename}': unable to read image dimensions"
    )
    val originWidth = info.width.toLong()
    val originHeight = info.height.toLong()
    require(originWidth > 0 && originHeight > 0) {
        "Image '${file.filename}' has invalid dimensions ${originWidth}x$originHeight"
    }

    val cx: Long
    val cy: Long
    when {
        file.width != null && file.height != null -> {
            cx = file.width
            cy = file.height
        }

        file.width != null -> {
            cx = file.width
            cy = scaleDimension(file.width, originHeight, originWidth, file.filename)
        }

        file.height != null -> {
            cy = file.height
            cx = scaleDimension(file.height, originWidth, originHeight, file.filename)
        }

        else -> {
            cx = originWidth.fromPxToEmu()
            cy = originHeight.fromPxToEmu()
        }
    }
    require(cx > 0 && cy > 0) { "Image '${file.filename}' resolved to invalid size ${cx}x$cy EMU" }

    val sourcePart = sink.sourcePart ?: document.mainDocumentPart
    val imagePart = BinaryPartAbstractImage.createImagePart(document, sourcePart, file.bytes)
    val drawingId = ImageIdAllocator.nextId(document)
    // Use the base filename for the drawing name instead of exposing a full
    // local path, and let docx4j escape it for XML template substitution.
    val imageName = File(file.filename).name.ifBlank { "image" }
    val inline = imagePart.createImageInline(
        imageName,
        file.description,
        drawingId,
        drawingId.toInt(),
        cx,
        cy,
        false
    )

    val runBlock = docxFactory.createR()
    val drawing = docxFactory.createDrawing()
    drawing.anchorOrInline.add(inline)
    runBlock.content.add(drawing)
    sink.addParagraphElement(runBlock)
}

private fun scaleDimension(known: Long, numerator: Long, denominator: Long, filename: String): Long {
    val scaled = (known.toDouble() * numerator.toDouble() / denominator.toDouble()).roundToLong()
    require(scaled > 0) { "Image '$filename' scaled to a non-positive dimension" }
    return scaled
}

private fun Long.fromPxToEmu(): Long = this * 9525L

/**
 * Adds a page break paragraph to a block scope.
 */
fun BlockContent.pageDivider() {
    paragraph {
        val runBlock = docxFactory.createR()
        runBlock.content.add(docxFactory.createBr().apply {
            type = STBrType.PAGE
        })
        (this as MutableParagraphContent).addParagraphElement(runBlock)
    }
}

/**
 * Legacy name kept as a source-compatible alias for [BlockContent].
 */
@Deprecated("Use BlockContent", ReplaceWith("BlockContent"))
typealias ContentProvider = BlockContent
