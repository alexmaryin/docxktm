package io.github.alexmaryin.docxktm.extensions

import io.github.alexmaryin.docxktm.docxFactory
import io.github.alexmaryin.docxktm.models.TextStyle
import org.docx4j.wml.BooleanDefaultTrue
import org.docx4j.wml.Color
import org.docx4j.wml.R
import org.docx4j.wml.RPr
import java.math.BigInteger

/**
 * @return explicit font size in points for a run, or null when the run inherits
 * its size from a style/document default.
 */
fun R.fontSize(): Int? = rPr?.sz?.`val`?.toInt()?.div(2)

/**
 * Applies explicitly configured [TextStyle] properties to this run properties
 * object. Unset properties (for example a null [TextStyle.color]) are not emitted
 * so style inheritance is preserved.
 */
fun RPr.applyProperties(style: TextStyle) = apply {
    if (style.bold) b = BooleanDefaultTrue()
    if (style.italic) i = BooleanDefaultTrue()
    if (style.capitalized) caps = BooleanDefaultTrue()
    if (style.small) smallCaps = BooleanDefaultTrue()
    if (style.doubleStrike) dstrike = BooleanDefaultTrue()
    if (style.strike) strike = BooleanDefaultTrue()
    style.underlined?.let { u = docxFactory.createU().apply { `val` = it.value } }
    style.size?.let { sz = docxFactory.createHpsMeasure().apply { `val` = BigInteger.valueOf(it * 2L) } }
    style.color?.let { configuredColor ->
        color = Color().apply { `val` = configuredColor.name }
    }
}
