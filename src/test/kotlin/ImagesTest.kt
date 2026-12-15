package io.github.alexmaryin.docxktm

import io.github.alexmaryin.docxktm.extensions.body
import io.github.alexmaryin.docxktm.extensions.footer
import io.github.alexmaryin.docxktm.extensions.header
import io.github.alexmaryin.docxktm.extensions.text
import io.github.alexmaryin.docxktm.models.WordImage
import io.github.alexmaryin.docxktm.models.fromCmToEMU
import io.github.alexmaryin.docxktm.parts.imageFromFile
import io.github.alexmaryin.docxktm.parts.paragraph
import io.github.alexmaryin.docxktm.parts.text
import org.docx4j.XmlUtils
import org.docx4j.dml.CTNonVisualDrawingProps
import org.docx4j.openpackaging.parts.WordprocessingML.FooterPart
import org.docx4j.openpackaging.parts.WordprocessingML.HeaderPart
import java.io.File
import java.util.zip.ZipFile
import javax.imageio.ImageIO
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ImagesTest {
    private val workspace = TestWorkspace()

    @AfterTest
    fun cleanup() = workspace.close()

    private val extentRegex = Regex("""<wp:extent\s+cx="(\d+)"\s+cy="(\d+)"\s*/>""")
    private val drawingIdRegex = Regex("""<wp:docPr\b[^>]*\bid="(\d+)"""")

    private fun imagePath(): String = workspace.copyResource("test.png")

    private fun extents(xml: String): List<Pair<Long, Long>> =
        extentRegex.findAll(xml).map { it.groupValues[1].toLong() to it.groupValues[2].toLong() }.toList()

    private fun drawingIds(document: org.docx4j.openpackaging.packages.WordprocessingMLPackage): List<String> {
        val xml = XmlUtils.marshaltoString(document.mainDocumentPart.jaxbElement, true, false)
        return drawingIdRegex.findAll(xml).map { it.groupValues[1] }.toList()
    }

    @Test
    fun `Create docx with simple image from file`() {
        val filename = workspace.path("image_single.docx")
        DocxNew(filename) {
            body { paragraph { imageFromFile(bindImage(imagePath())) } }
        }
        DocxOpen(filename, autoSave = false) {
            val xml = XmlUtils.marshaltoString(mainDocumentPart.jaxbElement, true, false)
            val info = ImageIO.read(workspace.file("test.png"))
            assertEquals(listOf(info.width.toLong() * 9525L to info.height.toLong() * 9525L), extents(xml))
        }
    }

    @Test
    fun `Create docx with explicit width and height`() {
        val filename = workspace.path("image_both_size.docx")
        DocxNew(filename) {
            body {
                paragraph {
                    imageFromFile(bindImage(imagePath(), "maven", 5.fromCmToEMU(), 3.fromCmToEMU()))
                }
            }
        }
        DocxOpen(filename, autoSave = false) {
            val xml = XmlUtils.marshaltoString(mainDocumentPart.jaxbElement, true, false)
            assertEquals(listOf(5.fromCmToEMU() to 3.fromCmToEMU()), extents(xml))
        }
    }

    @Test
    fun `Width-only and height-only sizing preserve aspect ratio`() {
        val widthFile = workspace.path("image_width.docx")
        DocxNew(widthFile) {
            body { paragraph { imageFromFile(bindImage(imagePath(), "maven", 3.fromCmToEMU())) } }
        }
        val info = ImageIO.read(workspace.file("test.png"))
        val expectedWidth = 3.fromCmToEMU()
        val expectedHeight = Math.round(expectedWidth.toDouble() * info.height / info.width)
        DocxOpen(widthFile, autoSave = false) {
            val xml = XmlUtils.marshaltoString(mainDocumentPart.jaxbElement, true, false)
            assertEquals(listOf(expectedWidth to expectedHeight), extents(xml))
        }

        val heightFile = workspace.path("image_height.docx")
        DocxNew(heightFile) {
            body { paragraph { imageFromFile(bindImage(imagePath(), "maven", height = 3.fromCmToEMU())) } }
        }
        val expectedHeightOnly = 3.fromCmToEMU()
        val expectedWidthOnly = Math.round(expectedHeightOnly.toDouble() * info.width / info.height)
        DocxOpen(heightFile, autoSave = false) {
            val xml = XmlUtils.marshaltoString(mainDocumentPart.jaxbElement, true, false)
            assertEquals(listOf(expectedWidthOnly to expectedHeightOnly), extents(xml))
        }
    }

    @Test
    fun `Multiple images have unique document-wide IDs`() {
        val image = imagePath()
        val filename = workspace.path("unique-ids.docx")
        DocxNew(filename) {
            body {
                paragraph {
                    imageFromFile(bindImage(image, "one"))
                    imageFromFile(bindImage(image, "two"))
                }
            }
            body {
                val reused = bindImage(image, "reused")
                paragraph {
                    imageFromFile(reused)
                    imageFromFile(reused)
                }
            }
            header { imageFromFile(bindImage(image, "header")) }
            footer { imageFromFile(bindImage(image, "footer")) }
        }
        DocxOpen(filename, autoSave = false) {
            val document = this
            val ids = buildList {
                addAll(drawingIds(document))
                parts.parts.values.forEach { part ->
                    if (part is org.docx4j.openpackaging.parts.WordprocessingML.HeaderPart ||
                        part is org.docx4j.openpackaging.parts.WordprocessingML.FooterPart
                    ) {
                        val element = when (part) {
                            is org.docx4j.openpackaging.parts.WordprocessingML.HeaderPart -> part.jaxbElement
                            is org.docx4j.openpackaging.parts.WordprocessingML.FooterPart -> part.jaxbElement
                            else -> null
                        }
                        if (element != null) {
                            val xml = XmlUtils.marshaltoString(element, true, false)
                            addAll(drawingIdRegex.findAll(xml).map { it.groupValues[1] })
                        }
                    }
                }
            }
            assertEquals(6, ids.size)
            assertEquals(6, ids.distinct().size)
        }
    }

    @Test
    fun `Invalid image inputs fail with explicit errors`() {
        val missing = workspace.path("missing.png")
        val missingFailure = assertFailsWith<IllegalArgumentException> {
            DocxNew(workspace.path("unused.docx"), autoSave = false) {
                body {
                    paragraph { bindImage(missing) }
                }
            }
        }
        assertTrue(missingFailure.message!!.contains(missing))

        val existing = imagePath()
        val nonPositiveFailure = assertFailsWith<IllegalArgumentException> {
            DocxNew(workspace.path("unused2.docx"), autoSave = false) {
                body { paragraph { bindImage(existing, width = 0) } }
            }
        }
        assertTrue(nonPositiveFailure.message!!.contains(existing))

        val malformed = WordImage("broken.png", bytes = "not an image".toByteArray())
        val malformedFailure = assertFailsWith<IllegalArgumentException> {
            DocxNew(workspace.path("unused3.docx"), autoSave = false) {
                body { paragraph { imageFromFile(malformed) } }
            }
        }
        assertTrue(malformedFailure.message!!.contains("broken.png"))

        val empty = WordImage("empty.png", bytes = ByteArray(0))
        val emptyFailure = assertFailsWith<IllegalArgumentException> {
            DocxNew(workspace.path("unused4.docx"), autoSave = false) {
                body { paragraph { imageFromFile(empty) } }
            }
        }
        assertTrue(emptyFailure.message!!.contains("empty.png"))

        val invalidSize = WordImage("bad-size.png", height = -1, bytes = workspace.file("test.png").readBytes())
        assertFailsWith<IllegalArgumentException> {
            DocxNew(workspace.path("unused5.docx"), autoSave = false) {
                body { paragraph { imageFromFile(invalidSize) } }
            }
        }
    }

    @Test
    fun `WordImage equality uses byte content and metadata is escaped`() {
        workspace.copyResource("test.png")
        val bytes = workspace.file("test.png").readBytes()
        val first = WordImage("image&<>.png", "A & B <C> \"Q\"", 0, null, null, bytes)
        val second = WordImage("image&<>.png", "A & B <C> \"Q\"", 0, null, null, bytes.copyOf())
        assertEquals(first, second)
        assertEquals(first.hashCode(), second.hashCode())
        assertNotEquals(first, second.copy(bytes = bytes.copyOf(bytes.size - 1)))

        val specialName = "image&<>'.png"
        val specialPath = workspace.copyResource("test.png", specialName)
        val filename = workspace.path("special-image.docx")
        DocxNew(filename) {
            body {
                paragraph {
                    imageFromFile(bindImage(specialPath, "A & B <C> \"Q\""))
                }
            }
        }
        DocxOpen(filename, autoSave = false) {
            val xml = XmlUtils.marshaltoString(mainDocumentPart.jaxbElement, true, false)
            assertFalse(xml.contains("descr=\"A & B"))
            val nodes = mainDocumentPart.getJAXBNodesViaXPath("//wp:docPr", true)
            val props = XmlUtils.unwrap(nodes.first()) as CTNonVisualDrawingProps
            assertEquals("A & B <C> \"Q\"", props.descr)
            assertTrue(props.name.isNotEmpty())
        }
    }

    @Test
    fun `Opening an existing document continues the image ID sequence`() {
        val first = workspace.path("existing-image.docx")
        val image = imagePath()
        DocxNew(first) {
            body { paragraph { imageFromFile(bindImage(image, "first")) } }
        }
        val second = workspace.path("existing-image-plus.docx")
        DocxOpen(first, second) {
            body { paragraph { imageFromFile(bindImage(image, "second")) } }
        }
        DocxOpen(second, autoSave = false) {
            val ids = drawingIds(this)
            assertEquals(2, ids.size)
            assertEquals(2, ids.distinct().size)
        }
    }

    @Test
    fun `Unreadable image file fails clearly when permissions deny read`() {
        val path = imagePath()
        val file = File(path)
        file.setReadable(false, false)
        try {
            if (!file.canRead()) {
                val failure = assertFailsWith<IllegalArgumentException> {
                    DocxNew(workspace.path("unreadable.docx"), autoSave = false) {
                        body { paragraph { bindImage(path) } }
                    }
                }
                assertTrue(failure.message!!.contains(path))
            }
        } finally {
            file.setReadable(true, false)
        }
    }

    @Test
    fun `Header and footer images use their own part relationships`() {
        val image = imagePath()
        val filename = workspace.path("header-footer-image-rels.docx")
        DocxNew(filename) {
            header { imageFromFile(bindImage(image, "header")) }
            body { paragraph { imageFromFile(bindImage(image, "body")) } }
            footer { imageFromFile(bindImage(image, "footer")) }
        }

        ZipFile(filename).use { zip ->
            assertNotNull(zip.getEntry("word/_rels/header.xml.rels"))
            assertNotNull(zip.getEntry("word/_rels/footer.xml.rels"))
        }

        DocxOpen(filename, autoSave = false) {
            val imageRelType = "http://schemas.openxmlformats.org/officeDocument/2006/relationships/image"
            val headerPart = parts.parts.values.filterIsInstance<HeaderPart>().single()
            val footerPart = parts.parts.values.filterIsInstance<FooterPart>().single()
            val headerRels = headerPart.relationshipsPart.getRelationshipsByType(imageRelType)
            val footerRels = footerPart.relationshipsPart.getRelationshipsByType(imageRelType)
            val bodyRels = mainDocumentPart.relationshipsPart.getRelationshipsByType(imageRelType)
            assertEquals(1, headerRels.size)
            assertEquals(1, footerRels.size)
            assertEquals(1, bodyRels.size)
            assertNotNull(headerPart.relationshipsPart.getPart(headerRels.single()))
            assertNotNull(footerPart.relationshipsPart.getPart(footerRels.single()))
            assertNotNull(mainDocumentPart.relationshipsPart.getPart(bodyRels.single()))
        }
    }

    @Test
    fun `Failed image validation leaves paragraph without drawing`() {
        val malformed = WordImage("broken.png", bytes = "not an image".toByteArray())
        DocxNew(workspace.path("no-drawing.docx"), autoSave = false) {
            body {
                paragraph {
                    assertFailsWith<IllegalArgumentException> { imageFromFile(malformed) }
                    text("still valid")
                }
            }
        }
    }
}
