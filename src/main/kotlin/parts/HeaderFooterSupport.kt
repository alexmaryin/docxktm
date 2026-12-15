package io.github.alexmaryin.docxktm.parts

import io.github.alexmaryin.docxktm.docxFactory
import io.github.alexmaryin.docxktm.dsl.DocxDsl
import io.github.alexmaryin.docxktm.models.ParagraphStyle
import org.docx4j.openpackaging.packages.WordprocessingMLPackage
import org.docx4j.openpackaging.parts.Part
import org.docx4j.openpackaging.parts.PartName
import org.docx4j.openpackaging.parts.WordprocessingML.FooterPart
import org.docx4j.openpackaging.parts.WordprocessingML.HeaderPart
import org.docx4j.wml.FooterReference
import org.docx4j.wml.HeaderReference
import org.docx4j.wml.HdrFtrRef
import org.docx4j.wml.SectPr

internal enum class HeaderFooterKind(
    val defaultPartName: String,
    val partNamePrefix: String
) {
    HEADER(DEFAULT_HEADER, "/word/header"),
    FOOTER(DEFAULT_FOOTER, "/word/footer")
}

/**
 * Shared lifecycle manager for header/footer parts and section references.
 *
 * Responsibilities are deliberately isolated here:
 * - find an existing part/relationship for the requested type or name,
 * - create a new part only when none exists,
 * - ensure a section properties element is attached to the document body,
 * - avoid duplicate references for the same part and type.
 */
internal data class HeaderFooterContent(
    val part: Part,
    val content: MutableList<Any>
)

internal class HeaderFooterManager(private val document: WordprocessingMLPackage) {

    fun contentList(kind: HeaderFooterKind, name: String? = null, type: HdrFtrRef = HdrFtrRef.DEFAULT): HeaderFooterContent {
        val existingPart = when {
            name != null -> findByName(kind, name)
            else -> findByReference(kind, type) ?: findByName(kind, kind.defaultPartName)
        }
        if (existingPart != null) return HeaderFooterContent(existingPart, existingContent(kind, existingPart))

        val partName = name ?: uniqueDefaultPartName(kind)
        val part = createPart(kind, partName)
        val section = ensureSectionSectPr()
        val relation = document.mainDocumentPart.addTargetPart(part)
        addReference(section, kind, type, relation.id, partName)
        return HeaderFooterContent(part, existingContent(kind, part))
    }

    private fun findByName(kind: HeaderFooterKind, name: String): Part? {
        val part = document.parts[PartName(name)] ?: return null
        val matches = when (kind) {
            HeaderFooterKind.HEADER -> part is HeaderPart
            HeaderFooterKind.FOOTER -> part is FooterPart
        }
        require(matches) {
            "Part '$name' already exists but is not a ${kind.name.lowercase()} part"
        }
        return part
    }

    private fun findByReference(kind: HeaderFooterKind, type: HdrFtrRef): Part? {
        val section = document.mainDocumentPart.jaxbElement?.body?.sectPr ?: return null
        val relId = section.egHdrFtrReferences.firstOrNull { ref ->
            when (kind) {
                HeaderFooterKind.HEADER -> ref is HeaderReference && ref.type == type
                HeaderFooterKind.FOOTER -> ref is FooterReference && ref.type == type
            }
        }?.id ?: return null
        val part = document.mainDocumentPart.relationshipsPart.getPart(relId)
        return when (kind) {
            HeaderFooterKind.HEADER -> (part as? HeaderPart)
            HeaderFooterKind.FOOTER -> (part as? FooterPart)
        }
    }

    private fun uniqueDefaultPartName(kind: HeaderFooterKind): String {
        if (document.parts[PartName(kind.defaultPartName)] == null) return kind.defaultPartName
        var index = 1
        while (true) {
            val candidate = "${kind.partNamePrefix}${index}.xml"
            if (document.parts[PartName(candidate)] == null) return candidate
            index++
        }
    }

    private fun createPart(kind: HeaderFooterKind, partName: String): Part {
        val part: Part = when (kind) {
            HeaderFooterKind.HEADER -> HeaderPart(PartName(partName)).also { it.jaxbElement = docxFactory.createHdr() }
            HeaderFooterKind.FOOTER -> FooterPart(PartName(partName)).also { it.jaxbElement = docxFactory.createFtr() }
        }
        part.setPackage(document)
        document.parts.put(part)
        return part
    }

    private fun existingContent(kind: HeaderFooterKind, part: Part): MutableList<Any> {
        return when (kind) {
            HeaderFooterKind.HEADER -> {
                val header = part as HeaderPart
                header.jaxbElement ?: docxFactory.createHdr().also { header.jaxbElement = it }
                header.content
            }

            HeaderFooterKind.FOOTER -> {
                val footer = part as FooterPart
                footer.jaxbElement ?: docxFactory.createFtr().also { footer.jaxbElement = it }
                footer.content
            }
        }
    }

    private fun ensureSectionSectPr(): SectPr {
        val body = document.mainDocumentPart.jaxbElement.body
        return document.documentModel.sections.lastOrNull()?.sectPr
            ?: body.sectPr
            ?: docxFactory.createSectPr().also { body.sectPr = it }
    }

    private fun addReference(
        section: SectPr,
        kind: HeaderFooterKind,
        requestedType: HdrFtrRef,
        relationshipId: String,
        partName: String
    ) {
        val existingRefs = section.egHdrFtrReferences
        val matchingPartRef = existingRefs.firstOrNull { ref ->
            ref.id == relationshipId && isKind(kind, ref)
        }
        if (matchingPartRef != null) return

        val usedTypes = existingRefs.filter { isKind(kind, it) }.mapNotNull { refType(kind, it) }.toSet()
        val type = if (requestedType !in usedTypes) requestedType
        else HdrFtrRef.entries.firstOrNull { it !in usedTypes }
            ?: throw IllegalArgumentException(
                "All ${kind.name.lowercase()} reference types are already used; cannot attach '$partName'"
            )

        when (kind) {
            HeaderFooterKind.HEADER -> existingRefs.add(docxFactory.createHeaderReference().apply {
                id = relationshipId
                this.type = type
            })

            HeaderFooterKind.FOOTER -> existingRefs.add(docxFactory.createFooterReference().apply {
                id = relationshipId
                this.type = type
            })
        }
    }

    private fun isKind(kind: HeaderFooterKind, ref: Any): Boolean = when (kind) {
        HeaderFooterKind.HEADER -> ref is HeaderReference
        HeaderFooterKind.FOOTER -> ref is FooterReference
    }

    private fun refType(kind: HeaderFooterKind, ref: Any): HdrFtrRef? = when (kind) {
        HeaderFooterKind.HEADER -> (ref as? HeaderReference)?.type
        HeaderFooterKind.FOOTER -> (ref as? FooterReference)?.type
    }
}

/**
 * Header/footer content scope supporting both the legacy direct `text`/`pageNumber`
 * calls and the block builders `paragraph {}` and `table {}`. Legacy direct calls
 * are placed in an implicit paragraph created lazily.
 */
@DocxDsl
class HeaderFooterScope internal constructor(
    override val document: WordprocessingMLPackage,
    override val sourcePart: Part,
    private val content: MutableList<Any>,
    private val defaultParagraphStyle: ParagraphStyle?
) : MutableBlockContent, MutableParagraphContent {
    private var implicitParagraph: Paragraph? = null

    override fun addBlockElement(element: Any) {
        flushImplicitParagraph()
        content.add(element)
    }

    override fun addParagraphElement(element: Any) {
        ensureImplicitParagraph().addParagraphElement(element)
    }

    override fun finishBlock() {
        flushImplicitParagraph()
    }

    private fun ensureImplicitParagraph(): Paragraph =
        implicitParagraph ?: Paragraph(defaultParagraphStyle, document, sourcePart).also { implicitParagraph = it }

    private fun flushImplicitParagraph() {
        implicitParagraph?.let {
            content.add(it.getP())
            implicitParagraph = null
        }
    }
}
