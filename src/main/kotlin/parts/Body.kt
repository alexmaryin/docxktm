package io.github.alexmaryin.docxktm.parts

import io.github.alexmaryin.docxktm.docxFactory
import io.github.alexmaryin.docxktm.dsl.DocxDsl
import io.github.alexmaryin.docxktm.extensions.getDocxElements
import io.github.alexmaryin.docxktm.extensions.lastIsTable
import org.docx4j.openpackaging.packages.WordprocessingMLPackage
import org.docx4j.wml.P
import org.docx4j.wml.Tbl

@DocxDsl
class Body(override val document: WordprocessingMLPackage) : MutableBlockContent {

    override fun addBlockElement(element: Any) {
        document.mainDocumentPart.content.add(element)
    }

    override fun finishBlock() {
        if (document.mainDocumentPart.content.lastIsTable()) {
            document.mainDocumentPart.content.add(docxFactory.createP())
        }
    }

    /**
     * returns a list of paragraphs from document in document order, including
     * JAXB-wrapped paragraph elements
     */
    fun getParagraphs(): List<P> = document.mainDocumentPart.content.getDocxElements()

    /**
     * returns a list of tables from document in document order, including
     * direct and JAXB-wrapped table elements
     */
    fun getTables(): List<Tbl> = document.mainDocumentPart.content.getDocxElements()
}
