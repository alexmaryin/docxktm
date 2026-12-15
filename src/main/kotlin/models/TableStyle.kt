package io.github.alexmaryin.docxktm.models

import io.github.alexmaryin.docxktm.docxFactory
import io.github.alexmaryin.docxktm.values.TableBorderType
import io.github.alexmaryin.docxktm.values.TableLayout
import io.github.alexmaryin.docxktm.values.WordColor
import io.github.alexmaryin.docxktm.values.ptToTwips
import org.docx4j.wml.CTBorder
import org.docx4j.wml.STBorder
import org.docx4j.wml.TblWidth
import java.math.BigInteger

/**
 * Defines table properties.
 *
 * Migration note: properties are nullable so unset properties inherit table/theme
 * defaults instead of emitting overrides. Pass explicit values for the properties
 * you want to change.
 */
data class TableStyle(
    val layoutType: TableLayout? = null,
    val width: TableWidth? = null,
    val borders: TableBorder? = null
)

/**
 * Table width value in OOXML units.
 *
 * `Fixed` uses points (converted to twips); `Percent` uses 0..100 percent
 * (converted to fiftieths of a percent); `PageFit` is 100 percent.
 */
sealed class TableWidth(
    val value: Long,
    val type: String
) {
    data object PageFit : TableWidth(100 * 50L, "pct")
    data object Auto : TableWidth(0L, "auto")

    data class Fixed(val pt: Int) : TableWidth(pt.ptToTwips(), "dxa") {
        init {
            require(pt > 0) { "Fixed table width must be positive, but was $pt pt" }
        }
    }

    data class Percent(val pct: Int) : TableWidth(pct * 50L, "pct") {
        init {
            require(pct in 0..100) { "Percentage table width must be between 0 and 100, but was $pct" }
        }
    }
}

fun TableWidth.toTblWidth(): TblWidth = docxFactory.createTblWidth().apply {
    w = BigInteger.valueOf(value)
    type = this@toTblWidth.type
}

sealed class TableBorder(
    open val bottom: BorderStyle? = null,
    open val top: BorderStyle? = null,
    open val left: BorderStyle? = null,
    open val right: BorderStyle? = null,
    open val horizontalEdges: BorderStyle? = null,
    open val verticalEdges: BorderStyle? = null
) {
    data object None : TableBorder()
    data class OnlyMargin(val border: BorderStyle) : TableBorder(
        bottom = border, top = border, left = border, right = border
    )

    data class All(val border: BorderStyle) : TableBorder(
        bottom = border, top = border, left = border, right = border, horizontalEdges = border, verticalEdges = border
    )

    data class Custom(
        override val bottom: BorderStyle? = null,
        override val top: BorderStyle? = null,
        override val left: BorderStyle? = null,
        override val right: BorderStyle? = null,
        override val horizontalEdges: BorderStyle? = null,
        override val verticalEdges: BorderStyle? = null
    ) : TableBorder(bottom, top, left, right, horizontalEdges, verticalEdges)
}

/**
 * Border definition for table edges. [width] is in points and must be positive.
 */
data class BorderStyle(
    val type: TableBorderType = TableBorderType.SINGLE,
    val width: Int = 1,
    val color: WordColor = WordColor.Auto
) {
    init {
        require(width > 0) { "Border width must be positive, but was $width pt" }
    }
}

fun BorderStyle.toCTBorder(): CTBorder = docxFactory.createCTBorder().apply {
    color = this@toCTBorder.color.name
    sz = BigInteger.valueOf(width * 8L)
    `val` = type.value
}

/** Explicit border with OOXML `nil` value, used by [TableBorder.None]. */
internal fun disabledCTBorder(): CTBorder = docxFactory.createCTBorder().apply {
    `val` = STBorder.NIL
}

fun singleBorder(color: WordColor = WordColor.Auto): TableBorder = TableBorder.All(BorderStyle(color = color))
