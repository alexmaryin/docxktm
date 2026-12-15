package io.github.alexmaryin.docxktm.parts.tables

import io.github.alexmaryin.docxktm.docxFactory
import io.github.alexmaryin.docxktm.dsl.DocxDsl
import io.github.alexmaryin.docxktm.extensions.lastIsTable
import io.github.alexmaryin.docxktm.models.CellStyle
import io.github.alexmaryin.docxktm.models.TableBorder
import io.github.alexmaryin.docxktm.models.disabledCTBorder
import io.github.alexmaryin.docxktm.models.toCTBorder
import io.github.alexmaryin.docxktm.models.toTblWidth
import io.github.alexmaryin.docxktm.parts.MutableBlockContent
import org.docx4j.openpackaging.packages.WordprocessingMLPackage
import org.docx4j.openpackaging.parts.Part
import org.docx4j.wml.Tc
import java.math.BigInteger

@DocxDsl
internal class Cell(
    style: CellStyle?,
    override val document: WordprocessingMLPackage?,
    override val sourcePart: Part? = document?.mainDocumentPart
) : MutableBlockContent {

    private val cell = docxFactory.createTc()

    override fun addBlockElement(element: Any) {
        cell.content.add(element)
    }

    override fun finishBlock() {
        if (cell.content.lastIsTable()) {
            cell.content.add(docxFactory.createP())
        }
    }

    init {
        style?.let { cellStyle ->
            val tcPr = docxFactory.createTcPr()
            var hasProperties = false

            cellStyle.spannedCells?.let {
                tcPr.gridSpan = docxFactory.createTcPrInnerGridSpan().apply {
                    `val` = BigInteger.valueOf(it.toLong())
                }
                hasProperties = true
            }
            if (cellStyle.noWrap) {
                tcPr.noWrap = docxFactory.createBooleanDefaultTrue()
                hasProperties = true
            }
            cellStyle.borderStyle?.let { borderStyle ->
                tcPr.tcBorders = docxFactory.createTcPrInnerTcBorders().apply {
                    if (borderStyle == TableBorder.None) {
                        top = disabledCTBorder()
                        bottom = disabledCTBorder()
                        left = disabledCTBorder()
                        right = disabledCTBorder()
                    } else {
                        borderStyle.top?.let { top = it.toCTBorder() }
                        borderStyle.bottom?.let { bottom = it.toCTBorder() }
                        borderStyle.left?.let { left = it.toCTBorder() }
                        borderStyle.right?.let { right = it.toCTBorder() }
                    }
                }
                hasProperties = true
            }
            cellStyle.padding?.let { padding ->
                tcPr.tcMar = docxFactory.createTcMar().apply {
                    top = padding.top.toTblWidth()
                    bottom = padding.bottom.toTblWidth()
                    left = padding.left.toTblWidth()
                    right = padding.right.toTblWidth()
                }
                hasProperties = true
            }
            cellStyle.width?.let { width ->
                tcPr.tcW = width.toTblWidth()
                hasProperties = true
            }
            cellStyle.textDirection?.let { direction ->
                tcPr.textDirection = docxFactory.createTextDirection().apply { `val` = direction.xml }
                hasProperties = true
            }
            cellStyle.verticalAlign?.let { verticalAlign ->
                tcPr.vAlign = docxFactory.createCTVerticalJc().apply { `val` = verticalAlign.value }
                hasProperties = true
            }
            if (hasProperties) cell.tcPr = tcPr
        }
    }

    fun getTc(): Tc = cell
}
