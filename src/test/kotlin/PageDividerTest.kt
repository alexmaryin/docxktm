package io.github.alexmaryin.docxktm

import io.github.alexmaryin.docxktm.extensions.body
import io.github.alexmaryin.docxktm.parts.pageDivider
import io.github.alexmaryin.docxktm.parts.paragraph
import io.github.alexmaryin.docxktm.parts.text
import org.docx4j.wml.Br
import org.docx4j.wml.STBrType
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PageDividerTest {
    private val workspace = TestWorkspace()

    @AfterTest
    fun cleanup() = workspace.close()

    @Test
    fun `pageDivider should add divider and new page into the document`() {
        val filename = workspace.path("page_divider.docx")
        DocxNew(filename) {
            body {
                paragraph { text("First page") }
                pageDivider()
                paragraph { text("Second page") }
            }
        }
        DocxOpen(filename, autoSave = false) {
            body {
                val breaks = document.mainDocumentPart.getJAXBNodesViaXPath("//w:br", true)
                assertFalse { breaks.isEmpty() }
                assertTrue { (breaks.first() as Br).type == STBrType.PAGE }
            }
        }
    }
}
