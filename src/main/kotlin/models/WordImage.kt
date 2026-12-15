package io.github.alexmaryin.docxktm.models

/**
 * Source image which should be saved inside the docx container.
 * [width] and [height] should be defined in EMU (English metric units) units
 * or converted by:
 *
 * [fromPxToEMU] - from pixels to EMU
 *
 * [fromCmToEMU] - from centimeters to EMU (1/360000 of 1 cm)
 *
 * [fromCmToTWIP] - from centimeters to twentieth of a point (1/1440 of an inch)
 *
 * There are 635 EMUs per twip, 6,350 EMUs per half-point,
 * 12,700 EMUs per point, and 914,400 EMUs per inch.
 *
 * Migration note: [id] is retained for source compatibility only. Drawing
 * identifiers are allocated document-wide when the image is inserted, so callers
 * should not rely on [id] being the final OOXML drawing id.
 */
data class WordImage(
    val filename: String,
    val description: String = "",
    val id: Long = 0L,
    val width: Long? = null,
    val height: Long? = null,
    val bytes: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is WordImage) return false
        return filename == other.filename &&
            description == other.description &&
            id == other.id &&
            width == other.width &&
            height == other.height &&
            bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int {
        var result = filename.hashCode()
        result = 31 * result + description.hashCode()
        result = 31 * result + id.hashCode()
        result = 31 * result + (width?.hashCode() ?: 0)
        result = 31 * result + (height?.hashCode() ?: 0)
        result = 31 * result + bytes.contentHashCode()
        return result
    }
}

fun Number.fromCmToEMU() = (this.toFloat() * 360000).toLong()

fun Number.fromCmToTWIP() = (this.toFloat() * 567).toLong()

fun Number.fromPxToEMU() = (this.toFloat() * 9525L).toLong()
