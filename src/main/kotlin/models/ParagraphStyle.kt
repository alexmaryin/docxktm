package io.github.alexmaryin.docxktm.models

import io.github.alexmaryin.docxktm.values.Alignment
import io.github.alexmaryin.docxktm.values.ParagraphSpacing
import io.github.alexmaryin.docxktm.values.defaultSpacing

/**
 * Defines paragraph properties.
 *
 * Migration note: [styleName] and [alignment] are nullable. Leave them `null`
 * (or leave [spacing] fields `null`) to inherit document defaults instead of
 * emitting explicit overrides.
 */
data class ParagraphStyle(
    val styleName: String? = null,
    val alignment: Alignment? = null,
    val spacing: ParagraphSpacing = defaultSpacing
)
