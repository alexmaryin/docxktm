package io.github.alexmaryin.docxktm.models

import io.github.alexmaryin.docxktm.values.UnderlineStyle
import io.github.alexmaryin.docxktm.values.WordColor

/**
 * Defines text properties.
 *
 * There are some predefined values for simplicity:
 *
 * [normalTextStyle] - default style
 *
 * [headerRowStyle] - specifies only bold style for a header
 *
 * [footerTextStyle] - specifies only small font size for a footer
 *
 * Migration note: `color` defaults to `null`, meaning "inherit from paragraph/run
 * style", instead of forcing black. The previously ignored `align` property was
 * removed; use [ParagraphStyle.alignment] to align paragraphs.
 */
data class TextStyle(
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underlined: UnderlineStyle? = null,
    val capitalized: Boolean = false,
    val small: Boolean = false,
    val strike: Boolean = false,
    val doubleStrike: Boolean = false,
    val color: WordColor? = null,
    val size: Int? = null
)

val normalTextStyle = TextStyle()

val headerRowStyle = TextStyle(bold = true)

val footerTextStyle = TextStyle(size = 8)
