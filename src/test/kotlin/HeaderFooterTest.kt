package io.github.alexmaryin.docxktm

import io.github.alexmaryin.docxktm.extensions.body
import io.github.alexmaryin.docxktm.extensions.footer
import io.github.alexmaryin.docxktm.extensions.header
import io.github.alexmaryin.docxktm.extensions.text
import io.github.alexmaryin.docxktm.models.ParagraphStyle
import io.github.alexmaryin.docxktm.models.TextStyle
import io.github.alexmaryin.docxktm.models.normalTextStyle
import io.github.alexmaryin.docxktm.parts.DEFAULT_FOOTER
import io.github.alexmaryin.docxktm.parts.DEFAULT_HEADER
import io.github.alexmaryin.docxktm.parts.imageFromFile
import io.github.alexmaryin.docxktm.parts.paragraph
import io.github.alexmaryin.docxktm.parts.text
import io.github.alexmaryin.docxktm.parts.table
import io.github.alexmaryin.docxktm.values.Alignment
import io.github.alexmaryin.docxktm.values.UnderlineStyle
import org.docx4j.XmlUtils
import org.docx4j.openpackaging.parts.PartName
import org.docx4j.openpackaging.parts.WordprocessingML.FooterPart
import org.docx4j.openpackaging.parts.WordprocessingML.HeaderPart
import org.docx4j.wml.FooterReference
import org.docx4j.wml.HeaderReference
import org.docx4j.wml.Tbl
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class HeaderFooterTest {
    private val workspace = TestWorkspace()

    @AfterTest
    fun cleanup() = workspace.close()

    @Test
    fun `Create simplest doc with header and footer`() {
        val filename = workspace.path("main_parts.docx")
        DocxNew(filename) {
            header { text("Header of document") }
            body { paragraph { text("First block of main text.") } }
            footer {
                text("Footer of document")
                pageNumber()
            }
        }
        assertTrue(workspace.file("main_parts.docx").isFile)
    }

    @Test
    fun `Create docx with header and footer`() {
        val filename = workspace.path("header.docx")
        DocxNew(filename) {
            header(ParagraphStyle(alignment = Alignment.CENTER)) {
                text("Header of document", style = normalTextStyle.copy(italic = true))
            }
            body { paragraph { text("First block of main text.") } }
            footer(ParagraphStyle(alignment = Alignment.RIGHT)) {
                text("Footer of document", style = normalTextStyle.copy(underlined = UnderlineStyle.DASH))
                pageNumber()
            }
        }
        DocxOpen(filename, autoSave = false) {
            val header = getHeaderContent(DEFAULT_HEADER)
            assertEquals(expected = "Header of document", actual = header.first().text())
            val footer = getFooterContent(DEFAULT_FOOTER)
            assertEquals(expected = "Footer of document", actual = footer.first().text())
        }
    }

    @Test
    fun `Create docx with footer and page number`() {
        val filename = workspace.path("page_number.docx")
        DocxNew(filename) {
            body { paragraph { text("Simple text in the document.") } }
            footer(ParagraphStyle(alignment = Alignment.CENTER)) {
                pageNumber("page #p of #t")
            }
        }
        DocxOpen(filename, autoSave = false) {
            val footer = getFooterContent(DEFAULT_FOOTER)
            assertEquals(expected = "page  of ", actual = footer.first().text())
        }
    }

    @Test
    fun `Repeated header and footer blocks append content and keep one reference`() {
        val filename = workspace.path("repeated.docx")
        DocxNew(filename) {
            header { text("Header one") }
            header { text("Header two") }
            body { paragraph { text("body") } }
            footer { text("Footer one") }
            footer { text("Footer two") }
        }
        DocxOpen(filename, autoSave = false) {
            assertEquals(listOf("Header one", "Header two"), getHeaderContent().map { it.text() })
            assertEquals(listOf("Footer one", "Footer two"), getFooterContent().map { it.text() })
            val refs = mainDocumentPart.jaxbElement.body.sectPr.egHdrFtrReferences
            assertEquals(1, refs.filterIsInstance<HeaderReference>().count { it.type.value() == "default" })
            assertEquals(1, refs.filterIsInstance<FooterReference>().count { it.type.value() == "default" })
        }
    }

    @Test
    fun `Editing existing document reuses header and footer parts`() {
        val source = workspace.path("existing.docx")
        DocxNew(source) {
            header { text("Existing header") }
            footer { text("Existing footer") }
            body { paragraph { text("body") } }
        }
        var headerPartNameBefore = ""
        var footerPartNameBefore = ""
        DocxOpen(source, autoSave = false) {
            headerPartNameBefore = parts.parts.values.filterIsInstance<HeaderPart>().single().partName.name
            footerPartNameBefore = parts.parts.values.filterIsInstance<FooterPart>().single().partName.name
        }

        val updated = workspace.path("updated.docx")
        DocxOpen(source, updated) {
            header { text("Appended header") }
            footer { text("Appended footer") }
        }
        DocxOpen(updated, autoSave = false) {
            assertEquals(listOf("Existing header", "Appended header"), getHeaderContent(headerPartNameBefore).map { it.text() })
            assertEquals(listOf("Existing footer", "Appended footer"), getFooterContent(footerPartNameBefore).map { it.text() })
            assertEquals(1, parts.parts.values.filterIsInstance<HeaderPart>().size)
            assertEquals(1, parts.parts.values.filterIsInstance<FooterPart>().size)
            val refs = mainDocumentPart.jaxbElement.body.sectPr.egHdrFtrReferences
            assertEquals(1, refs.filterIsInstance<HeaderReference>().size)
            assertEquals(1, refs.filterIsInstance<FooterReference>().size)
        }
    }

    @Test
    fun `Header and footer creation attaches missing section properties`() {
        val filename = workspace.path("no-sectPr.docx")
        DocxNew(filename) {
            mainDocumentPart.jaxbElement.body.sectPr = null
            header { text("Header") }
            footer { text("Footer") }
        }
        DocxOpen(filename, autoSave = false) {
            val sectPr = mainDocumentPart.jaxbElement.body.sectPr
            assertNotNull(sectPr)
            assertTrue(sectPr.egHdrFtrReferences.isNotEmpty())
            assertEquals("Header", getHeaderContent().first().text())
            assertEquals("Footer", getFooterContent().first().text())
        }
    }

    @Test
    fun `Named header parts do not overwrite default header`() {
        val filename = workspace.path("named.docx")
        val customName = "/word/header_custom.xml"
        DocxNew(filename) {
            header { text("Default") }
            header(name = customName) { text("Custom") }
            body { paragraph { text("body") } }
        }
        DocxOpen(filename, autoSave = false) {
            assertEquals("Default", getHeaderContent(DEFAULT_HEADER).first().text())
            assertEquals("Custom", getHeaderContent(customName).first().text())
            assertNotNull(parts[PartName(customName)] as? HeaderPart)
            assertEquals(2, parts.parts.values.filterIsInstance<HeaderPart>().size)
        }
    }

    @Test
    fun `Header supports multiple paragraphs and a table`() {
        val filename = workspace.path("rich-header.docx")
        DocxNew(filename) {
            header {
                paragraph { text("First") }
                paragraph { text("Second") }
                table { row { textInCell("Cell") } }
            }
            body { paragraph { text("body") } }
        }
        DocxOpen(filename, autoSave = false) {
            assertEquals(listOf("First", "Second"), getHeaderContent().map { it.text() })
            val headerPart = parts[PartName(DEFAULT_HEADER)] as HeaderPart
            val tables = headerPart.content.map { XmlUtils.unwrap(it) }.filterIsInstance<Tbl>()
            assertEquals(1, tables.size)
            assertTrue(XmlUtils.marshaltoString(tables.first(), true, false).contains("Cell"))
        }
    }

    @Test
    fun `Footer supports page numbers and images with unique document IDs`() {
        val filename = workspace.path("footer-rich.docx")
        val imagePath = workspace.copyResource("test.png")
        DocxNew(filename) {
            body { paragraph { imageFromFile(bindImage(imagePath)) } }
            footer {
                text("Footer")
                pageNumber("Page #p of #t", TextStyle(size = 10))
                imageFromFile(bindImage(imagePath, "footer-image"))
            }
        }
        DocxOpen(filename, autoSave = false) {
            val footerPart = parts.parts.values.filterIsInstance<FooterPart>().single()
            val bodyXml = XmlUtils.marshaltoString(mainDocumentPart.jaxbElement, true, false)
            val footerXml = XmlUtils.marshaltoString(footerPart.jaxbElement, true, false)
            val idRegex = Regex("""<wp:docPr\b[^>]*\bid="(\d+)"""")
            val ids = (idRegex.findAll(bodyXml) + idRegex.findAll(footerXml))
                .map { it.groupValues[1] }
                .toList()
            assertEquals(2, ids.size)
            assertEquals(2, ids.distinct().size)
            assertTrue(getFooterContent().first().text().contains("Footer"))
        }
    }
}
