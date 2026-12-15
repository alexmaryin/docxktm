package io.github.alexmaryin.docxktm.models

import io.github.alexmaryin.docxktm.values.Alignment
import io.github.alexmaryin.docxktm.values.RowHeightRule
import io.github.alexmaryin.docxktm.values.ptToTwips

/**
 * Defines row table properties.
 *
 * Migration note: properties are nullable and default to inherited table
 * defaults. Set only the properties you want to override.
 */
data class RowStyle(
    val alignment: Alignment? = null,
    val padding: TableWidth? = null,
    val headerRow: Boolean = false,
    val height: RowHeight? = null,
)

sealed class RowHeight(
    val value: Long,
    val type: RowHeightRule
) {
    data object Auto : RowHeight(0, RowHeightRule.AUTO)

    data class AtLeast(val height: Int) : RowHeight(height.ptToTwips(), RowHeightRule.AT_LEAST) {
        init {
            require(height > 0) { "AtLeast row height must be positive, but was $height pt" }
        }
    }

    data class Exact(val height: Int) : RowHeight(height.ptToTwips(), RowHeightRule.EXACT) {
        init {
            require(height > 0) { "Exact row height must be positive, but was $height pt" }
        }
    }
}
