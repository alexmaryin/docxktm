package io.github.alexmaryin.docxktm.parts

import io.github.alexmaryin.docxktm.models.WordImage
import org.docx4j.XmlUtils
import org.docx4j.jaxb.Context
import org.docx4j.openpackaging.packages.WordprocessingMLPackage
import org.docx4j.openpackaging.parts.WordprocessingML.FooterPart
import org.docx4j.openpackaging.parts.WordprocessingML.HeaderPart
import java.io.File
import java.util.Collections
import java.util.WeakHashMap
import javax.imageio.ImageIO

/**
 * Validates image sources and creates [WordImage] values. Validation happens
 * eagerly so missing files, unsupported formats, or invalid dimensions fail with a
 * clear message before any document XML is modified.
 */
internal object ImageBinding {
    fun bind(
        filename: String,
        description: String = "",
        width: Long? = null,
        height: Long? = null
    ): WordImage {
        val file = File(filename)
        require(file.isFile) { "Image file does not exist or is not a file: $filename" }
        require(file.canRead()) { "Image file is not readable: $filename" }
        val bytes = try {
            file.readBytes()
        } catch (e: Exception) {
            throw IllegalArgumentException("Unable to read image file '$filename': ${e.message}", e)
        }
        validateSource(filename, bytes, width, height)
        return WordImage(
            filename = filename,
            description = description,
            id = 0L,
            width = width,
            height = height,
            bytes = bytes
        )
    }

    fun validateForInsertion(image: WordImage) {
        require(image.filename.isNotBlank()) { "Image filename must not be blank" }
        validateSource(image.filename, image.bytes, image.width, image.height)
    }

    private fun validateSource(filename: String, bytes: ByteArray, width: Long?, height: Long?) {
        require(bytes.isNotEmpty()) { "Image file is empty: $filename" }
        require(width == null || width > 0) { "Image width must be positive, but was $width for '$filename'" }
        require(height == null || height > 0) { "Image height must be positive, but was $height for '$filename'" }
        val info = try {
            ImageIO.read(bytes.inputStream())
        } catch (e: Exception) {
            throw IllegalArgumentException("Unable to read image '$filename': ${e.message}", e)
        } ?: throw IllegalArgumentException(
            "Unsupported or malformed image '$filename': expected a readable raster image"
        )
        require(info.width > 0 && info.height > 0) {
            "Image '$filename' has invalid dimensions ${info.width}x${info.height}"
        }
    }
}

/**
 * Document-wide drawing ID allocator. Word requires every `wp:docPr` id to be
 * unique across the package, including new/existing documents and headers/footers.
 */
internal object ImageIdAllocator {
    private val DRAWING_ID_PATTERN = Regex("""<wp:docPr\b[^>]*\bid="(\d+)"""")

    private val counters: MutableMap<WordprocessingMLPackage, Long> =
        Collections.synchronizedMap(WeakHashMap())

    fun nextId(document: WordprocessingMLPackage): Long = synchronized(counters) {
        val current = counters[document] ?: findMaxDrawingId(document)
        val next = current + 1
        counters[document] = next
        next
    }

    private fun findMaxDrawingId(document: WordprocessingMLPackage): Long {
        val roots = buildList {
            document.mainDocumentPart.jaxbElement?.let { add(it) }
            document.parts.parts.values.forEach { part ->
                when (part) {
                    is HeaderPart -> part.jaxbElement?.let { add(it) }
                    is FooterPart -> part.jaxbElement?.let { add(it) }
                }
            }
        }
        var max = 0L
        roots.forEach { root ->
            val xml = try {
                XmlUtils.marshaltoString(root, true, false, Context.jc)
            } catch (_: Exception) {
                return@forEach
            }
            DRAWING_ID_PATTERN.findAll(xml).forEach { match ->
                match.groupValues[1].toLongOrNull()?.let { id -> if (id > max) max = id }
            }
        }
        return max
    }
}
