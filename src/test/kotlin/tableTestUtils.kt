package io.github.alexmaryin.docxktm

import io.github.alexmaryin.docxktm.extensions.getCells
import io.github.alexmaryin.docxktm.extensions.getParagraphs
import io.github.alexmaryin.docxktm.extensions.text
import org.docx4j.wml.Tr
import kotlin.test.assertEquals

internal fun Tr.assertCellsEquals(vararg expected: String) {
    val actual = getCells()
    assertEquals(expected.size, actual.size, "Unexpected cell count")
    for (i in expected.indices) {
        val text = actual[i].getParagraphs().joinToString("") { it.text() }
        assertEquals(expected[i], text, "Cell $i text mismatch")
    }
}

internal fun Tr.assertCellsEquals(expected: List<String>) =
    assertCellsEquals(*expected.toTypedArray())
