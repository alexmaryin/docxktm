package io.github.alexmaryin.docxktm.values

/**
 * Defines values for main colors or a [Custom] variant with a hexadecimal code.
 *
 * `Auto` lets Word choose the color; `Default` is kept for compatibility and maps
 * to explicit black (`000000`). Prefer `null` on style models to inherit a color
 * from the paragraph/run style.
 */
sealed class WordColor(val name: String) {
    data object Auto : WordColor("auto")
    data object Default : WordColor("000000")
    data object Black : WordColor("000000")
    data object Red : WordColor("FF0000")
    data object Blue : WordColor("0000FF")

    /**
     * A custom six-digit hexadecimal color. A leading `#` is accepted and the
     * stored OOXML value is normalized to upper-case without `#`.
     */
    data class Custom(val hexCode: String) : WordColor(normalizeHex(hexCode))

    private companion object {
        private val HEX_PATTERN = Regex("^[0-9a-fA-F]{6}$")

        fun normalizeHex(raw: String): String {
            val normalized = raw.removePrefix("#")
            require(HEX_PATTERN.matches(normalized)) {
                "Custom color must be a six-digit hexadecimal value, but was '$raw'"
            }
            return normalized.uppercase()
        }
    }
}
