package io.github.alexmaryin.docxktm

import io.github.alexmaryin.docxktm.templates.DocxTemplateBuilder
import io.github.alexmaryin.docxktm.values.PageSize
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import org.docx4j.model.structure.PageSizePaper
import org.docx4j.wml.STPageOrientation
import java.io.File
import java.math.BigInteger
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DocxBaseDSLTest {
    private val workspace = TestWorkspace()

    @AfterTest
    fun cleanup() = workspace.close()

    @Test
    fun `Create and save blank docx creates missing parent directories`() {
        val filename = workspace.path("nested/deeper/test.docx")
        DocxNew(filename) {}
        val file = File(filename)
        assertTrue(file.isFile)
        assertTrue(workspace.file("nested").isDirectory)
    }

    @Test
    fun `Create docx with autoSave disabled leaves filesystem untouched`() {
        val filename = workspace.path("not-saved.docx")
        DocxNew(filename, autoSave = false) {}
        assertFalse(File(filename).exists())
        assertFalse(workspace.file("nested").exists())
    }

    @Test
    fun `Save failure reports destination path and preserves cause`() {
        val destination = workspace.file("directory-not-file.docx").apply { mkdirs() }
        val failure = assertFailsWith<IllegalStateException> {
            DocxNew(destination.path) {}
        }
        assertTrue(failure.message!!.contains(destination.path))
        assertTrue(failure.cause != null)
    }

    @Test
    fun `Open missing document fails with meaningful error`() {
        val missing = workspace.path("missing.docx")
        val failure = assertFailsWith<IllegalArgumentException> {
            DocxOpen(missing, autoSave = false) {}
        }
        assertTrue(failure.message!!.contains(missing))
        assertTrue(failure.message!!.contains("does not exist"))
        assertFalse(failure.message!!.contains("kotlin.Unit"))
    }

    @Test
    fun `Open directory fails with meaningful error`() {
        val directory = workspace.file("a-directory").apply { mkdirs() }
        val failure = assertFailsWith<IllegalArgumentException> {
            DocxOpen(directory.path, autoSave = false) {}
        }
        assertTrue(failure.message!!.contains(directory.path))
        assertTrue(failure.message!!.contains("not a file"))
    }

    @Test
    fun `Open existing document and save to new file`() {
        val source = workspace.path("test.docx")
        val target = workspace.path("newfile.docx")
        DocxNew(source) {}
        DocxOpen(source, target) {}
        assertTrue(File(target).isFile)
    }

    @Test
    fun `Default document is A4 portrait and landscape Letter is recognized`() {
        val portraitFile = workspace.path("portrait.docx")
        DocxNew(portraitFile) {
            assertTrue { pageSize() == PageSize.A4 }
            assertTrue { orientation() == STPageOrientation.PORTRAIT }
        }
        val landscapeFile = workspace.path("landscape.docx")
        DocxNew(landscapeFile, pageSize = PageSizePaper.LETTER, landscape = true) {}
        DocxOpen(landscapeFile, autoSave = false) {
            assertEquals(PageSize.Letter, pageSize())
            assertEquals(STPageOrientation.LANDSCAPE, orientation())
        }
    }

    @Test
    fun `Predefined page sizes are recognized in portrait and landscape`() {
        val expected = mapOf(
            PageSizePaper.A4 to PageSize.A4,
            PageSizePaper.A5 to PageSize.A5,
            PageSizePaper.A3 to PageSize.A3,
            PageSizePaper.LETTER to PageSize.Letter,
            PageSizePaper.LEGAL to PageSize.Legal,
            PageSizePaper.B4JIS to PageSize.B4JIS
        )
        expected.forEach { (paper, expectedSize) ->
            for (landscape in listOf(false, true)) {
                DocxNew(workspace.path("${paper.name}-$landscape.docx"), autoSave = false, pageSize = paper, landscape = landscape) {
                    assertEquals(expectedSize, pageSize(), "$paper landscape=$landscape")
                    assertEquals(
                        if (landscape) STPageOrientation.LANDSCAPE else STPageOrientation.PORTRAIT,
                        orientation()
                    )
                }
            }
        }
    }

    @Test
    fun `Custom page size is preserved and validated`() {
        DocxNew(workspace.path("custom.docx"), autoSave = false) {
            val pgSz = mainDocumentPart.jaxbElement.body.sectPr.pgSz
            pgSz.w = BigInteger.valueOf(10000)
            pgSz.h = BigInteger.valueOf(15000)
            assertEquals(PageSize.Custom(10000, 15000), pageSize())
        }
        assertFailsWith<IllegalArgumentException> { PageSize.Custom(0, 100) }
        assertFailsWith<IllegalArgumentException> { PageSize.Custom(-1, 100) }
    }

    @Test
    fun `Missing page metadata defaults to A4 portrait`() {
        DocxNew(workspace.path("no-pgSz.docx"), autoSave = false) {
            mainDocumentPart.jaxbElement.body.sectPr.pgSz = null
            assertEquals(PageSize.A4, pageSize())
            assertEquals(STPageOrientation.PORTRAIT, orientation())
        }
        DocxNew(workspace.path("no-sectPr.docx"), autoSave = false) {
            mainDocumentPart.jaxbElement.body.sectPr = null
            assertEquals(PageSize.A4, pageSize())
            assertEquals(STPageOrientation.PORTRAIT, orientation())
        }
    }

    @Test
    fun `Library use creates no temp or docxOut directories`() {
        val filename = workspace.path("isolated/report.docx")
        DocxNew(filename) {}
        val entries = Files.walk(workspace.dir).use { stream ->
            stream.map { workspace.dir.relativize(it).toString() }.toList()
        }
        assertFalse(entries.any { it.startsWith("temp") || it.startsWith("docxOut") })
    }

    @Test
    fun `Public JSON API types are available to consumers`() {
        val element: JsonElement = Json.parseToJsonElement("{}")
        val builder = DocxTemplateBuilder().apply {
            fromJson(element)
            fromJsonString("""{"a": 1}""")
        }
        assertTrue(builder.replacements.isNotEmpty())
    }
}
