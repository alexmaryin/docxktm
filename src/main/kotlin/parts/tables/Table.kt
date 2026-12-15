package io.github.alexmaryin.docxktm.parts.tables

import io.github.alexmaryin.docxktm.docxFactory
import io.github.alexmaryin.docxktm.dsl.DocxDsl
import io.github.alexmaryin.docxktm.models.*
import org.docx4j.openpackaging.packages.WordprocessingMLPackage
import org.docx4j.openpackaging.parts.Part
import org.docx4j.wml.Tbl
import java.math.BigInteger

@DocxDsl
class Table(
    style: TableStyle?,
    internal val document: WordprocessingMLPackage? = null,
    internal val sourcePart: Part? = document?.mainDocumentPart
) {
    private val table: Tbl = docxFactory.createTbl()

    init {
        style?.let { tableStyle ->
            val tableProperties = docxFactory.createTblPr()
            var hasProperties = false

            tableStyle.borders?.let { borders ->
                tableProperties.tblBorders = docxFactory.createTblBorders().apply {
                    if (borders == TableBorder.None) {
                        top = disabledCTBorder()
                        bottom = disabledCTBorder()
                        left = disabledCTBorder()
                        right = disabledCTBorder()
                        insideH = disabledCTBorder()
                        insideV = disabledCTBorder()
                    } else {
                        borders.bottom?.let { bottom = it.toCTBorder() }
                        borders.top?.let { top = it.toCTBorder() }
                        borders.left?.let { left = it.toCTBorder() }
                        borders.right?.let { right = it.toCTBorder() }
                        borders.horizontalEdges?.let { insideH = it.toCTBorder() }
                        borders.verticalEdges?.let { insideV = it.toCTBorder() }
                    }
                }
                hasProperties = true
            }
            tableStyle.layoutType?.let { layoutType ->
                tableProperties.tblLayout = docxFactory.createCTTblLayoutType().apply {
                    type = layoutType.value
                }
                hasProperties = true
            }
            tableStyle.width?.let { width ->
                tableProperties.tblW = docxFactory.createTblWidth().apply {
                    type = width.type
                    w = BigInteger.valueOf(width.value)
                }
                hasProperties = true
            }
            if (hasProperties) table.tblPr = tableProperties
        }
    }

    fun row(
        style: RowStyle = RowStyle(),
        block: Row.() -> Unit
    ) {
        val row = Row(style, document, sourcePart)
        block(row)
        table.content.add(row.getTr())
    }

    fun getTbl() = table
}
