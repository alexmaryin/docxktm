package io.github.alexmaryin.docxktm.models

import io.github.alexmaryin.docxktm.values.CellTextDirection
import io.github.alexmaryin.docxktm.values.Margins
import io.github.alexmaryin.docxktm.values.VerticalAlign

/**
 * Defines cell properties.
 *
 * Migration note: properties are nullable and default to inherited table
 * defaults. Set only the properties you want to override.
 */
data class CellStyle(
    val spannedCells: Int? = null,
    val noWrap: Boolean = false,
    val borderStyle: TableBorder? = null,
    val padding: Margins? = null,
    val width: TableWidth? = null,
    val textDirection: CellTextDirection? = null,
    val verticalAlign: VerticalAlign? = null
) {
    init {
        spannedCells?.let { require(it > 0) { "Spanned cell count must be positive, but was $it" } }
    }
}
