package io.github.alexmaryin.docxktm.parts.tables

import io.github.alexmaryin.docxktm.docxFactory
import io.github.alexmaryin.docxktm.dsl.DocxDsl
import io.github.alexmaryin.docxktm.models.CellStyle
import io.github.alexmaryin.docxktm.models.ParagraphStyle
import io.github.alexmaryin.docxktm.models.RowHeight
import io.github.alexmaryin.docxktm.models.RowStyle
import io.github.alexmaryin.docxktm.models.TextStyle
import io.github.alexmaryin.docxktm.models.normalTextStyle
import io.github.alexmaryin.docxktm.parts.BlockContent
import io.github.alexmaryin.docxktm.parts.MutableRowContent
import io.github.alexmaryin.docxktm.parts.paragraph
import io.github.alexmaryin.docxktm.parts.text
import org.docx4j.openpackaging.packages.WordprocessingMLPackage
import org.docx4j.openpackaging.parts.Part
import org.docx4j.wml.Tr
import java.math.BigInteger

@DocxDsl
class Row(
    style: RowStyle?,
    override val document: WordprocessingMLPackage?,
    override val sourcePart: Part? = document?.mainDocumentPart
) : MutableRowContent {
    private val row = docxFactory.createTr()

    override fun addRowElement(element: Any) {
        row.content.add(element)
    }

    init {
        style?.let { rowStyle ->
            val rowProperties = docxFactory.createTrPr()
            var hasProperties = false
            with(rowProperties.cnfStyleOrDivIdOrGridBefore) {
                rowStyle.height?.takeUnless { it == RowHeight.Auto }?.let { height ->
                    add(
                        docxFactory.createCTTrPrBaseTrHeight(docxFactory.createCTHeight().apply {
                            hRule = height.type.value
                            `val` = BigInteger.valueOf(height.value)
                        })
                    )
                    hasProperties = true
                }
                rowStyle.alignment?.let { alignment ->
                    add(docxFactory.createCTTrPrBaseJc(docxFactory.createJc().apply { `val` = alignment.value }))
                    hasProperties = true
                }
                rowStyle.padding?.let { padding ->
                    add(
                        docxFactory.createCTTrPrBaseTblCellSpacing(docxFactory.createTblWidth().apply {
                            type = padding.type
                            w = BigInteger.valueOf(padding.value)
                        })
                    )
                    hasProperties = true
                }
                if (rowStyle.headerRow) {
                    add(docxFactory.createCTTrPrBaseTblHeader(docxFactory.createBooleanDefaultTrue()))
                    hasProperties = true
                }
            }
            if (hasProperties) row.trPr = rowProperties
        }
    }

    /**
     * Adds a cell to this row using the typed block content scope.
     */
    fun cell(
        style: CellStyle? = null,
        block: BlockContent.() -> Unit
    ) {
        val cell = Cell(style, document, sourcePart)
        block(cell)
        cell.finishBlock()
        addRowElement(cell.getTc())
    }

    fun listInCells(
        values: List<Any>,
        textStyle: TextStyle? = null,
        paragraphStyle: ParagraphStyle? = null
    ) {
        values.forEach { value ->
            cell {
                paragraph(paragraphStyle) {
                    text(value.toString(), textStyle ?: normalTextStyle)
                }
            }
        }
    }

    fun textInCell(
        text: String,
        textStyle: TextStyle? = null,
        paragraphStyle: ParagraphStyle? = null
    ) {
        cell {
            paragraph(paragraphStyle) {
                text(text, textStyle ?: normalTextStyle)
            }
        }
    }

    fun getTr(): Tr = row
}
