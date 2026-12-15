package io.github.alexmaryin.docxktm.templates

import io.github.alexmaryin.docxktm.DocxOpen
import io.github.alexmaryin.docxktm.extensions.body
import io.github.alexmaryin.docxktm.extensions.text
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class SimpleMergeTests : TemplatesTestBase() {
    @Test
    fun `Simple docx template should return doc with merged fields`() {
        val output = workspace.path("merged_result.docx")
        DocxOpen(templateBasic, output) {
            body { mergeTemplateStrMap(simpleDict) }
        }
        DocxOpen(output, autoSave = false) {
            body {
                assertTrue { getParagraphs().size == 3 }
                assertEquals(expected = "First template test.", actual = getParagraphs()[0].text())
                assertEquals(expected = "Hello, my name is Alex and I’m 39.", actual = getParagraphs()[1].text())
                assertEquals(expected = "Today is 01.01.2023.", actual = getParagraphs()[2].text())
            }
        }
    }
}
