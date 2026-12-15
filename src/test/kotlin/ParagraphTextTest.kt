package io.github.alexmaryin.docxktm

import io.github.alexmaryin.docxktm.extensions.text
import jakarta.xml.bind.JAXBElement
import org.docx4j.wml.R
import javax.xml.namespace.QName
import kotlin.test.Test
import kotlin.test.assertEquals

class ParagraphTextTest {

    @Test
    fun `Paragraph text concatenates multiple runs in order`() {
        val paragraph = docxFactory.createP().apply {
            content.add(docxFactory.createR().apply {
                content.add(docxFactory.createText().apply { value = "Hello " })
            })
            content.add(docxFactory.createR().apply {
                content.add(docxFactory.createText().apply { value = "world" })
            })
        }

        assertEquals("Hello world", paragraph.text())
    }

    @Test
    fun `Empty paragraph has empty text`() {
        assertEquals("", docxFactory.createP().text())
    }

    @Test
    fun `Paragraph text handles direct and JAXB wrapped text nodes`() {
        val paragraph = docxFactory.createP().apply {
            content.add(docxFactory.createR().apply {
                content.add(docxFactory.createText().apply { value = "direct " })
                content.add(docxFactory.createRT(docxFactory.createText().apply { value = "wrapped" }))
            })
        }

        assertEquals("direct wrapped", paragraph.text())
    }

    @Test
    fun `Paragraph text handles JAXB wrapped run elements`() {
        val wrappedRun = JAXBElement(
            QName("http://schemas.openxmlformats.org/wordprocessingml/2006/main", "r"),
            R::class.java,
            docxFactory.createR().apply {
                content.add(docxFactory.createText().apply { value = "wrapped run" })
            }
        )
        val paragraph = docxFactory.createP().apply {
            content.add(docxFactory.createR().apply {
                content.add(docxFactory.createText().apply { value = "direct run " })
            })
            content.add(wrappedRun)
        }

        assertEquals("direct run wrapped run", paragraph.text())
    }

    @Test
    fun `Paragraph text ignores non-text run content`() {
        val paragraph = docxFactory.createP().apply {
            content.add(docxFactory.createR().apply {
                content.add(docxFactory.createText().apply { value = "First" })
                content.add(docxFactory.createBr())
                content.add(R.Tab())
                content.add(docxFactory.createDrawing())
            })
            content.add(docxFactory.createR().apply {
                content.add(docxFactory.createText().apply { value = "Second" })
            })
        }

        assertEquals("FirstSecond", paragraph.text())
    }
}
