package io.github.alexmaryin.docxktm

import io.github.alexmaryin.docxktm.extensions.*
import io.github.alexmaryin.docxktm.models.*
import io.github.alexmaryin.docxktm.parts.paragraph
import io.github.alexmaryin.docxktm.parts.table
import io.github.alexmaryin.docxktm.parts.text
import io.github.alexmaryin.docxktm.values.*
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class TableTest {
    private val workspace = TestWorkspace()

    @AfterTest
    fun cleanup() = workspace.close()

    @Test
    fun `Create simple 3x3 table in docx`() {
        val filename = workspace.path("simple_table.docx")
        DocxNew(filename) {
            body {
                table(TableStyle(borders = TableBorder.All(BorderStyle(width = 1)))) {
                    row {
                        listInCells(
                            List(3) { "caption ${it + 1}" },
                            normalTextStyle.copy(bold = true),
                            ParagraphStyle(alignment = Alignment.CENTER)
                        )
                    }
                    repeat(3) { row ->
                        row {
                            listInCells(List(3) { "row ${row + 2} cell ${it + 1}" })
                        }
                    }
                }
            }
        }

        DocxOpen(filename, autoSave = false) {
            body {
                val tables = getTables()
                assertTrue { tables.size == 1 }
                val rows = tables.first().getRows()
                assertTrue { rows.size == 4 }
                val firstRow = rows.first()
                val cells = firstRow.getCells()
                assertTrue { cells.size == 3 }
                firstRow.assertCellsEquals(List(3) { "caption ${it + 1}" })
                for ((idx, row) in rows.drop(1).withIndex()) {
                    row.assertCellsEquals(List(3) { "row ${idx + 2} cell ${it + 1}" })
                }
            }
        }
    }

    @Test
    fun `Create nested table inside cell`() {
        val filename = workspace.path("nested_table.docx")
        DocxNew(filename) {
            body {
                paragraph {
                    text("Nested table example", normalTextStyle.copy(size = 28))
                }
                table(TableStyle(borders = TableBorder.OnlyMargin(BorderStyle(width = 1)))) {
                    row {
                        listInCells(listOf("Simple cell", "with second paragraph"))
                        cell {
                            paragraph { text("Nested table:") }
                            table(
                                TableStyle(
                                    layoutType = TableLayout.FIXED,
                                    width = TableWidth.Percent(75),
                                    borders = TableBorder.All(
                                        BorderStyle(
                                            type = TableBorderType.DOT_DASH,
                                            width = 2,
                                            color = WordColor.Blue
                                        )
                                    )
                                )
                            ) {
                                row {
                                    listInCells(listOf("First nested cell", "Second nested cell"))
                                }
                            }
                        }
                    }
                    row {
                        listInCells(listOf("Continue first table", "Continue second column"))
                    }
                }
            }
        }

        DocxOpen(filename, autoSave = false) {
            body {
                val tables = getTables()
                assertTrue { tables.size == 1 }
                val nestedTable = tables.first().getRows().first().getCells().last().getNestedTables().firstOrNull()
                assertNotNull(nestedTable)
                val rows = nestedTable.getRows()
                assertTrue { rows.size == 1 }
                rows.first().assertCellsEquals("First nested cell", "Second nested cell")
            }
        }
    }

    @Test
    fun `Test row styles`() {
        val filename = workspace.path("table_rows.docx")
        DocxNew(filename) {
            body {
                table {
                    row(RowStyle(headerRow = true, height = RowHeight.AtLeast(50))) {
                        repeat(3) {
                            cell(CellStyle(width = TableWidth.Fixed(500 - 100 * it))) {
                                paragraph(ParagraphStyle(alignment = Alignment.CENTER)) {
                                    text("caption ${it + 1}")
                                }
                            }
                        }
                    }
                    row {
                        repeat(3) { cell { paragraph { text("normal text ${it + 1}") } } }
                    }
                }
            }
        }
        DocxOpen(filename, autoSave = false) {
            body {
                val rows = getTables().first().getRows()
                assertEquals(2, rows.size)
                assertNotNull(rows.first().trPr)
                assertTrue(org.docx4j.XmlUtils.marshaltoString(rows.first(), true, false).contains("tblHeader"))
            }
        }
    }

    @Test
    fun `Create table with ampersand in cells and verify it`() {
        val filename = workspace.path("ampersand_table.docx")
        DocxNew(filename) {
            body {
                table(TableStyle(borders = TableBorder.All(BorderStyle(width = 1)))) {
                    row { listInCells(listOf("A & B", "C & D")) }
                    row { listInCells(listOf("E & F", "G & H")) }
                }
            }
        }
        DocxOpen(filename, autoSave = false) {
            body {
                val tables = getTables()
                assertTrue { tables.size == 1 }
                val rows = tables.first().getRows()
                assertTrue { rows.size == 2 }
                rows[0].assertCellsEquals("A & B", "C & D")
                rows[1].assertCellsEquals("E & F", "G & H")
            }
        }
    }

    @Test
    fun `Test cell styles`() {
        val filename = workspace.path("table_cells.docx")
        DocxNew(filename) {
            body {
                table {
                    row { repeat(3) { cell { paragraph { text("cell ${it + 1}") } } } }
                    row {
                        cell(CellStyle(spannedCells = 2, verticalAlign = VerticalAlign.CENTER)) {
                            paragraph { text("Spanned 2 cells") }
                        }
                        cell { paragraph { text("Last cell") } }
                    }
                    row {
                        cell { paragraph { text("First cell") } }
                        cell(CellStyle(spannedCells = 2, verticalAlign = VerticalAlign.BOTTOM)) {
                            paragraph { text("Spanned 2 cells") }
                        }
                    }
                }
            }
        }
        DocxOpen(filename, autoSave = false) {
            body {
                val rows = getTables().first().getRows()
                assertEquals(2L, rows[1].getCells()[0].tcPr.gridSpan.`val`.toLong())
                assertEquals("center", rows[1].getCells()[0].tcPr.vAlign.`val`.value())
                assertEquals(2L, rows[2].getCells()[1].tcPr.gridSpan.`val`.toLong())
            }
        }
    }
}
