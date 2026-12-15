package io.github.alexmaryin.docxktm.values

import org.docx4j.wml.SectPr.PgSz

/**
 * Defines a page size with [width] and [height] in twips.
 *
 * Predefined sizes use canonical portrait dimensions. Comparison with a document's
 * `w:pgSz` is orientation-independent because Word swaps width and height for
 * landscape pages while keeping the same paper size.
 *
 * Migration note: [Legal] and [B4JIS] are new sealed subclasses. Exhaustive `when`
 * expressions over [PageSize] in client code need branches for them.
 */
sealed class PageSize(open val width: Int, open val height: Int) {
    data object Letter : PageSize(12240, 15840)
    data object A5 : PageSize(8391, 11907)
    data object A4 : PageSize(11907, 16839)
    data object A3 : PageSize(16839, 23814)
    data object Legal : PageSize(12240, 20160)
    data object B4JIS : PageSize(14572, 20639)

    data class Custom(override val width: Int, override val height: Int) : PageSize(width, height) {
        init {
            require(width > 0 && height > 0) {
                "Custom page size dimensions must be positive, but were ${width}x$height twips"
            }
        }
    }

    /**
     * Returns true when [size] matches this paper size in portrait or landscape.
     */
    fun isEqual(size: PgSz): Boolean {
        val w = size.w?.toInt() ?: return false
        val h = size.h?.toInt() ?: return false
        if (w <= 0 || h <= 0) return false
        return minOf(w, h) == minOf(width, height) && maxOf(w, h) == maxOf(width, height)
    }
}
