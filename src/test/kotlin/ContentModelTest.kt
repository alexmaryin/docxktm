package io.github.alexmaryin.docxktm

import io.github.alexmaryin.docxktm.extensions.*
import io.github.alexmaryin.docxktm.parts.DEFAULT_HEADER
import io.github.alexmaryin.docxktm.parts.paragraph
import io.github.alexmaryin.docxktm.parts.table
import io.github.alexmaryin.docxktm.parts.text
import jakarta.xml.bind.JAXBElement
import org.docx4j.openpackaging.parts.PartName
import org.docx4j.openpackaging.parts.WordprocessingML.HeaderPart
import org.docx4j.wml.P
import org.docx4j.wml.Tbl
import javax.xml.namespace.QName
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ContentModelTest {
    private val workspace = TestWorkspace()

    @AfterTest
    fun cleanup() = workspace.close()

    private val wNs = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"

    @Test
    fun `Table at end of body gets one trailing paragraph but followed by paragraph gets none`() {
        val bodyEndFile = workspace.path("table-at-body-end.docx")
        DocxNew(bodyEndFile) {
            body {
                paragraph { text("before") }
                table { row { textInCell("cell") } }
            }
        }
        DocxOpen(bodyEndFile, autoSave = false) {
            body {
                assertEquals(2, getParagraphs().size)
                assertEquals("", getParagraphs().last().text())
                assertEquals(1, getTables().size)
            }
        }

        val followedFile = workspace.path("table-followed.docx")
        DocxNew(followedFile) {
            body {
                paragraph { text("before") }
                table { row { textInCell("cell") } }
                paragraph { text("after") }
            }
        }
        DocxOpen(followedFile, autoSave = false) {
            body {
                assertEquals(listOf("before", "after"), getParagraphs().map { it.text() })
            }
        }
    }

    @Test
    fun `Nested table in cell gets trailing paragraph only when last`() {
        val filename = workspace.path("cell-tables.docx")
        DocxNew(filename) {
            body {
                table {
                    row {
                        cell {
                            table { row { textInCell("nested") } }
                        }
                        cell {
                            table { row { textInCell("nested") } }
                            paragraph { text("after nested") }
                        }
                    }
                }
            }
        }
        DocxOpen(filename, autoSave = false) {
            body {
                val cells = getTables().first().getRows().first().getCells()
                val firstCellParagraphs = cells[0].getParagraphs()
                assertEquals(1, firstCellParagraphs.size)
                assertEquals("", firstCellParagraphs.first().text())
                val secondCellParagraphs = cells[1].getParagraphs()
                assertEquals(listOf("after nested"), secondCellParagraphs.map { it.text() })
                assertEquals(1, cells[0].getNestedTables().size)
                assertEquals(1, cells[1].getNestedTables().size)
            }
        }
    }

    @Test
    fun `Body and header content extraction handles mixed direct and wrapped elements`() {
        val filename = workspace.path("wrapped-content.docx")
        DocxNew(filename) {
            body {
                paragraph { text("direct paragraph") }
            }
            header {
                paragraph { text("header paragraph") }
            }
        }
        DocxOpen(filename, autoSave = false) {
            val wrappedParagraph = docxFactory.createP().apply {
                content.add(docxFactory.createR().apply {
                    content.add(docxFactory.createText().apply { value = "wrapped paragraph" })
                })
            }
            mainDocumentPart.content.add(
                JAXBElement(QName(wNs, "p"), P::class.java, wrappedParagraph)
            )
            val wrappedTable = docxFactory.createTbl().apply {
                content.add(docxFactory.createTr().apply {
                    content.add(docxFactory.createTc().apply {
                        content.add(docxFactory.createP().apply {
                            content.add(docxFactory.createR().apply {
                                content.add(docxFactory.createText().apply { value = "wrapped table" })
                            })
                        })
                    })
                })
            }
            mainDocumentPart.content.add(
                JAXBElement(QName(wNs, "tbl"), Tbl::class.java, wrappedTable)
            )
            body {
                val paragraphs = getParagraphs()
                assertEquals(listOf("direct paragraph", "wrapped paragraph"), paragraphs.map { it.text() })
                assertEquals(1, getTables().size)
            }

            val headerPart = parts[PartName(DEFAULT_HEADER)] as HeaderPart
            val wrappedHeaderParagraph = docxFactory.createP().apply {
                content.add(docxFactory.createR().apply {
                    content.add(docxFactory.createText().apply { value = "wrapped header" })
                })
            }
            headerPart.content.add(JAXBElement(QName(wNs, "p"), P::class.java, wrappedHeaderParagraph))
            assertEquals(listOf("header paragraph", "wrapped header"), getHeaderContent().map { it.text() })
            assertTrue(getHeaderContent("/word/missing-header.xml").isEmpty())
            assertTrue(getFooterContent("/word/missing-footer.xml").isEmpty())
        }
    }

    @Test
    fun `Empty document returns empty content lists`() {
        DocxNew(workspace.path("empty.docx"), autoSave = false) {
            body {
                assertTrue(getParagraphs().isEmpty())
                assertTrue(getTables().isEmpty())
            }
            assertTrue(getHeaderContent().isEmpty())
            assertTrue(getFooterContent().isEmpty())
        }
    }
}
