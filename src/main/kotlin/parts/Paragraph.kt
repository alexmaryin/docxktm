package io.github.alexmaryin.docxktm.parts

import io.github.alexmaryin.docxktm.docxFactory
import io.github.alexmaryin.docxktm.dsl.DocxDsl
import io.github.alexmaryin.docxktm.models.ParagraphStyle
import io.github.alexmaryin.docxktm.values.ptToTwips
import org.docx4j.openpackaging.packages.WordprocessingMLPackage
import org.docx4j.openpackaging.parts.Part
import org.docx4j.wml.P
import org.docx4j.wml.STLineSpacingRule
import java.math.BigInteger

@DocxDsl
class Paragraph(
    style: ParagraphStyle?,
    override val document: WordprocessingMLPackage? = null,
    override val sourcePart: Part? = document?.mainDocumentPart
) : MutableParagraphContent {
    private val paragraph = docxFactory.createP()

    override fun addParagraphElement(element: Any) {
        paragraph.content.add(element)
    }

    fun getP(): P = paragraph

    init {
        style?.let { paragraphStyle ->
            val pPr = docxFactory.createPPr()
            var hasProperties = false

            paragraphStyle.styleName?.let { styleName ->
                pPr.pStyle = docxFactory.createPPrBasePStyle().apply { `val` = styleName }
                hasProperties = true
            }
            paragraphStyle.alignment?.let { alignment ->
                pPr.jc = docxFactory.createJc().apply { `val` = alignment.value }
                hasProperties = true
            }
            val spacing = paragraphStyle.spacing
            if (spacing.after != null || spacing.before != null || spacing.between != null) {
                pPr.spacing = docxFactory.createPPrBaseSpacing().apply {
                    spacing.after?.let { after = BigInteger.valueOf(it.ptToTwips()) }
                    spacing.before?.let { before = BigInteger.valueOf(it.ptToTwips()) }
                    spacing.between?.let {
                        line = BigInteger.valueOf(it.ptToTwips())
                        lineRule = STLineSpacingRule.EXACT
                    }
                }
                hasProperties = true
            }
            if (hasProperties) paragraph.pPr = pPr
        }
    }
}
