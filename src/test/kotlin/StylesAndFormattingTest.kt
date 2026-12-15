package io.github.alexmaryin.docxktm

import io.github.alexmaryin.docxktm.extensions.*
import io.github.alexmaryin.docxktm.models.*
import io.github.alexmaryin.docxktm.parts.Paragraph
import io.github.alexmaryin.docxktm.parts.paragraph
import io.github.alexmaryin.docxktm.parts.table
import io.github.alexmaryin.docxktm.parts.text
import io.github.alexmaryin.docxktm.values.*
import jakarta.xml.bind.JAXBElement
import org.docx4j.XmlUtils
import org.docx4j.wml.CTSimpleField
import org.docx4j.wml.R
import org.docx4j.wml.STBorder
import org.docx4j.wml.STLineSpacingRule
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StylesAndFormattingTest {
    private val workspace = TestWorkspace()

    @AfterTest
    fun cleanup() = workspace.close()

    @Test
    fun `Default text style does not force color or paragraph overrides`() {
        val filename = workspace.path("defaults.docx")
        DocxNew(filename) {
            body {
                paragraph { text("plain") }
            }
        }
        DocxOpen(filename, autoSave = false) {
            body {
                val p = getParagraphs().first()
                assertNull(p.pPr)
                val run = p.runs().first()
                assertNull(run.rPr?.color, "Default style must inherit color")
            }
        }
    }

    @Test
    fun `Explicit text, paragraph, row, cell, and table properties are emitted`() {
        val filename = workspace.path("explicit-styles.docx")
        DocxNew(filename) {
            body {
                paragraph(
                    ParagraphStyle(
                        styleName = Styles.HEADING_1,
                        alignment = Alignment.CENTER,
                        spacing = ParagraphSpacing(before = 12, after = 6, between = 18)
                    )
                ) {
                    text(
                        "Styled",
                        TextStyle(bold = true, italic = true, size = 14, color = WordColor.Custom("ff0000"))
                    )
                }
                table(
                    TableStyle(
                        layoutType = TableLayout.FIXED,
                        width = TableWidth.Percent(75),
                        borders = TableBorder.All(BorderStyle(width = 2, color = WordColor.Blue))
                    )
                ) {
                    row(RowStyle(alignment = Alignment.CENTER, height = RowHeight.AtLeast(20), headerRow = true, padding = TableWidth.Fixed(5))) {
                        cell(CellStyle(width = TableWidth.Fixed(100), verticalAlign = VerticalAlign.CENTER, textDirection = CellTextDirection.TOP_RIGHT)) {
                            paragraph { text("cell") }
                        }
                    }
                }
            }
        }
        DocxOpen(filename, autoSave = false) {
            body {
                val p = getParagraphs().first()
                assertEquals("Heading 1", p.pPr.pStyle.`val`)
                assertEquals(Alignment.CENTER, p.alignment())
                assertEquals(12, p.spacing().before)
                assertEquals(6, p.spacing().after)
                assertEquals(18, p.spacing().between)
                assertEquals(STLineSpacingRule.EXACT, p.pPr.spacing.lineRule)
                val run = p.runs().first()
                assertNotNull(run.rPr.b)
                assertNotNull(run.rPr.i)
                assertEquals(14, run.fontSize())
                assertEquals("FF0000", run.rPr.color.`val`)
                val table = getTables().first()
                assertEquals("pct", table.tblPr.tblW.type)
                assertEquals(3750L, table.tblPr.tblW.w.toLong())
                assertEquals("fixed", table.tblPr.tblLayout.type.value())
                val row = table.getRows().first()
                assertEquals("center", row.trPr.cnfStyleOrDivIdOrGridBefore
                    .filterIsInstance<JAXBElement<*>>()
                    .map { it.value }
                    .filterIsInstance<org.docx4j.wml.Jc>()
                    .first().`val`.value())
                assertTrue(XmlUtils.marshaltoString(row, true, false).contains("tblHeader"))
                val cell = row.getCells().first()
                assertEquals("dxa", cell.tcPr.tcW.type)
                assertEquals(2000L, cell.tcPr.tcW.w.toLong())
                assertEquals("tbRl", cell.tcPr.textDirection.`val`)
                assertEquals("center", cell.tcPr.vAlign.`val`.value())
            }
        }
    }

    @Test
    fun `Default row and cell styles emit no override elements`() {
        val filename = workspace.path("default-table.docx")
        DocxNew(filename) {
            body {
                table {
                    row {
                        cell(CellStyle()) { paragraph { text("cell") } }
                    }
                }
            }
        }
        DocxOpen(filename, autoSave = false) {
            body {
                val row = getTables().first().getRows().first()
                assertNull(row.trPr)
                assertNull(row.getCells().first().tcPr)
            }
        }
    }

    @Test
    fun `TableBorder None emits explicit nil borders for all edges`() {
        val filename = workspace.path("none-borders.docx")
        DocxNew(filename) {
            body {
                table(TableStyle(borders = TableBorder.None)) {
                    row { listInCells(listOf("a")) }
                }
            }
        }
        DocxOpen(filename, autoSave = false) {
            body {
                val borders = getTables().first().tblPr.tblBorders
                assertEquals(STBorder.NIL, borders.top.`val`)
                assertEquals(STBorder.NIL, borders.bottom.`val`)
                assertEquals(STBorder.NIL, borders.left.`val`)
                assertEquals(STBorder.NIL, borders.right.`val`)
                assertEquals(STBorder.NIL, borders.insideH.`val`)
                assertEquals(STBorder.NIL, borders.insideV.`val`)
            }
        }
    }

    @Test
    fun `Table widths, border widths, and colors are validated`() {
        assertFailsWith<IllegalArgumentException> { TableWidth.Percent(-1) }
        assertFailsWith<IllegalArgumentException> { TableWidth.Percent(101) }
        assertFailsWith<IllegalArgumentException> { TableWidth.Fixed(0) }
        assertFailsWith<IllegalArgumentException> { TableWidth.Fixed(-5) }
        assertFailsWith<IllegalArgumentException> { BorderStyle(width = 0) }
        assertFailsWith<IllegalArgumentException> { BorderStyle(width = -1) }
        assertFailsWith<IllegalArgumentException> { WordColor.Custom("12345") }
        assertFailsWith<IllegalArgumentException> { WordColor.Custom("GGGGGG") }
        assertEquals("ABCDEF", WordColor.Custom("#abcdef").name)
        assertEquals(0L, TableWidth.Percent(0).value)
        assertEquals(5000L, TableWidth.Percent(100).value)
    }

    @Test
    fun `Helpers are null-safe and handle inherited font size and alignment fallback`() {
        val p = docxFactory.createP()
        assertEquals(ParagraphSpacing(), p.spacing())
        assertEquals(Alignment.LEFT, p.alignment())
        val run = docxFactory.createR()
        assertNull(run.fontSize())

        p.pPr = docxFactory.createPPr().apply {
            jc = docxFactory.createJc().apply { `val` = org.docx4j.wml.JcEnumeration.THAI_DISTRIBUTE }
        }
        assertEquals(Alignment.THAI_DISTRIBUTE, p.alignment())
        p.pPr.jc.`val` = org.docx4j.wml.JcEnumeration.BOTH
        assertEquals(Alignment.JUSTIFIED, p.alignment())
    }

    @Test
    fun `All alignment values are extracted without throwing`() {
        Alignment.entries.forEach { alignment ->
            val p = docxFactory.createP().apply {
                pPr = docxFactory.createPPr().apply {
                    jc = docxFactory.createJc().apply { `val` = alignment.value }
                }
            }
            assertEquals(alignment, p.alignment())
        }
    }

    @Test
    fun `Page number templates support tokens in any order and style field runs`() {
        val filename = workspace.path("page-number.docx")
        DocxNew(filename) {
            body { paragraph { text("body") } }
            footer(ParagraphStyle(alignment = Alignment.CENTER)) {
                pageNumber("page #p of #t", TextStyle(size = 16, bold = true))
            }
        }
        DocxOpen(filename, autoSave = false) {
            val paragraph = getFooterContent().first()
            assertEquals("page  of ", paragraph.text())
            val fields = paragraph.content.filterIsInstance<JAXBElement<*>>()
                .map { it.value as CTSimpleField }
            assertEquals(listOf("PAGE \\* MERGEFORMAT", "NUMPAGES \\* MERGEFORMAT"), fields.map { it.instr })
            fields.forEach { field ->
                val run = field.content.filterIsInstance<R>().first()
                assertEquals(32, run.rPr.sz.`val`.toInt())
                assertNotNull(run.rPr.b)
            }
        }
    }

    @Test
    fun `Page number single token templates do not duplicate text`() {
        val onlyPageFile = workspace.path("only-page.docx")
        DocxNew(onlyPageFile) {
            footer { pageNumber("Page #p!") }
        }
        DocxOpen(onlyPageFile, autoSave = false) {
            val paragraph = getFooterContent().first()
            assertEquals("Page !", paragraph.text())
            val fields = paragraph.content.filterIsInstance<JAXBElement<*>>().map { it.value as CTSimpleField }
            assertEquals(listOf("PAGE \\* MERGEFORMAT"), fields.map { it.instr })
        }

        val onlyTotalFile = workspace.path("only-total.docx")
        DocxNew(onlyTotalFile) {
            footer { pageNumber("Total #t") }
        }
        DocxOpen(onlyTotalFile, autoSave = false) {
            val paragraph = getFooterContent().first()
            assertEquals("Total ", paragraph.text())
            val fields = paragraph.content.filterIsInstance<JAXBElement<*>>().map { it.value as CTSimpleField }
            assertEquals(listOf("NUMPAGES \\* MERGEFORMAT"), fields.map { it.instr })
        }

        val reorderedFile = workspace.path("reordered.docx")
        DocxNew(reorderedFile) {
            footer { pageNumber("#t/#p/#p") }
        }
        DocxOpen(reorderedFile, autoSave = false) {
            val paragraph = getFooterContent().first()
            val fields = paragraph.content.filterIsInstance<JAXBElement<*>>().map { it.value as CTSimpleField }
            assertEquals(
                listOf("NUMPAGES \\* MERGEFORMAT", "PAGE \\* MERGEFORMAT", "PAGE \\* MERGEFORMAT"),
                fields.map { it.instr }
            )
        }
    }

    @Test
    fun `Page number null template inserts current page and tokenless template fails`() {
        val filename = workspace.path("null-template.docx")
        DocxNew(filename) {
            footer { pageNumber(null) }
        }
        DocxOpen(filename, autoSave = false) {
            val paragraph = getFooterContent().first()
            val fields = paragraph.content.filterIsInstance<JAXBElement<*>>().map { it.value as CTSimpleField }
            assertEquals(listOf("PAGE \\* MERGEFORMAT"), fields.map { it.instr })
        }

        val paragraph = Paragraph(ParagraphStyle())
        assertFailsWith<IllegalArgumentException> {
            paragraph.pageNumber("no tokens")
        }
        assertTrue(paragraph.getP().content.isEmpty())
    }

    @Test
    fun `Substring between handles missing and reordered delimiters`() {
        assertEquals("abc", "abc".substringBetween("#p", "#t"))
        assertEquals("abc", "abc#t".substringBetween("#p", "#t"))
        assertEquals("value", "key#pvalue".substringBetween("#p", "#t"))
        assertEquals("value", "key#pvalue".substringBetween("#p", "#q"))
        assertEquals("def", "abc#t#pdef".substringBetween("#p", "#t"))
    }
}
