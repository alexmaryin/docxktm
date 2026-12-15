package io.github.alexmaryin.docxktm.extensions

/**
 * Returns the substring between two delimiters.
 *
 * If [firstDelimiter] is absent, extraction starts at the beginning of the string.
 * If [secondDelimiter] is absent after the start position, extraction continues to
 * the end of the string. A closing delimiter that appears before the opening
 * delimiter is treated as absent after the opening delimiter.
 *
 * Migration note: previously a missing first delimiter still advanced by its
 * length, dropping leading characters, and reordered delimiters could throw.
 */
fun String.substringBetween(firstDelimiter: String, secondDelimiter: String): String {
    val firstIndex = indexOf(firstDelimiter)
    val contentStart = if (firstIndex == -1) 0 else firstIndex + firstDelimiter.length
    val secondIndex = indexOf(secondDelimiter, startIndex = contentStart)
    val endIndex = if (secondIndex == -1) length else secondIndex
    return substring(contentStart, endIndex)
}
