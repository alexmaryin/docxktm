package io.github.alexmaryin.docxktm.templates

import io.github.alexmaryin.docxktm.DocxNew
import io.github.alexmaryin.docxktm.DocxOpen
import io.github.alexmaryin.docxktm.docxFactory
import io.github.alexmaryin.docxktm.getHeaderContent
import io.github.alexmaryin.docxktm.getFooterContent
import io.github.alexmaryin.docxktm.TestWorkspace
import io.github.alexmaryin.docxktm.assertCellsEquals
import io.github.alexmaryin.docxktm.extensions.*
import io.github.alexmaryin.docxktm.parts.*
import io.github.alexmaryin.docxktm.parts.MutableBlockContent
import io.github.alexmaryin.docxktm.values.DateFormat
import io.github.alexmaryin.docxktm.values.NumberFormat
import kotlinx.serialization.json.Json
import org.docx4j.XmlUtils
import org.docx4j.wml.SdtBlock
import java.time.LocalDate
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TemplatingEdgeCasesTest {
    private val workspace = TestWorkspace()

    @AfterTest
    fun cleanup() = workspace.close()

    private fun templateWithText(name: String, text: String): String {
        val path = workspace.path(name)
        DocxNew(path) { body { paragraph { text(text) } } }
        return path
    }

    private fun runTemplate(template: String, outputName: String, filler: String = "", block: DocxTemplateBuilder.() -> Unit): String {
        val output = workspace.path(outputName)
        DocxTemplate(template, output, filler, block)
        return output
    }

    private fun outputText(path: String): List<String> =
        mutableListOf<String>().also { texts ->
            DocxOpen(path, autoSave = false) {
                body { texts.addAll(getParagraphs().map { it.text() }) }
            }
        }

    @Test
    fun `Replacement values are escaped literal text and not re-evaluated`() {
        val value = """A & B <C> "Q" ${'$'}{other} @foreach{x : y}"""
        val template = templateWithText("escape-template.docx", "\${value}")
        val output = runTemplate(template, "escape-output.docx", filler = "n/a") {
            "value" to value
        }
        assertEquals(listOf(value), outputText(output))

        val simpleTemplate = templateWithText("escape-simple.docx", "\${value} and \${missing}")
        val simpleOutput = workspace.path("escape-simple-output.docx")
        DocxOpen(simpleTemplate, simpleOutput) {
            body {
                mergeTemplateStrMap(mapOf("value" to "A & B <C>"), filler = "EMPTY")
            }
        }
        assertEquals(listOf("A & B <C> and EMPTY"), outputText(simpleOutput))
    }

    @Test
    fun `Templating processes headers footers nested tables and preserves parts`() {
        val template = workspace.path("parts-template.docx")
        DocxNew(template) {
            header { text("Header \${title}") }
            body {
                paragraph { text("Body \${title}") }
                table {
                    row {
                        cell {
                            table { row { textInCell("Nested \${title}") } }
                        }
                    }
                }
            }
            footer { text("Footer \${title}") }
        }
        val output = runTemplate(template, "parts-output.docx") {
            "title" to "Report"
        }
        DocxOpen(output, autoSave = false) {
            assertEquals("Header Report", getHeaderContent().first().text())
            assertEquals("Footer Report", getFooterContent().first().text())
            body {
                assertEquals("Body Report", getParagraphs().first().text())
                val nested = getTables().first().getRows().first().getCells().first().getNestedTables().first()
                assertEquals("Nested Report", nested.getRows().first().getCells().first().getParagraphs().first().text())
            }
        }
    }

    @Test
    fun `Table row loop expands in place with parent context`() {
        val template = workspace.path("loop-template.docx")
        DocxNew(template) {
            body {
                table {
                    row { listInCells(listOf("Name", "Currency")) }
                    row {
                        textInCell("@foreach{item : items}\${item.name}")
                        textInCell("\${currency}")
                    }
                    row { listInCells(listOf("TOTAL", "")) }
                }
            }
        }
        val output = runTemplate(template, "loop-output.docx") {
            "currency" to "USD"
            "items" to listOf(Pair("name", "A"), Pair("name", "B")).map { mapOf(it) }
        }
        DocxOpen(output, autoSave = false) {
            body {
                val rows = getTables().first().getRows()
                assertEquals(4, rows.size)
                rows[0].assertCellsEquals("Name", "Currency")
                rows[1].assertCellsEquals("A", "USD")
                rows[2].assertCellsEquals("B", "USD")
                rows[3].assertCellsEquals("TOTAL", "")
            }
        }
    }

    @Test
    fun `Empty loop collection removes row and missing or malformed loops fail clearly`() {
        val template = workspace.path("loop-errors.docx")
        DocxNew(template) {
            body {
                table {
                    row { listInCells(listOf("Header")) }
                    row { textInCell("@foreach{item : items}\${item}") }
                    row { listInCells(listOf("Footer")) }
                }
            }
        }
        val emptyOutput = runTemplate(template, "loop-empty.docx") {
            "items" to emptyList<Any>()
        }
        DocxOpen(emptyOutput, autoSave = false) {
            body {
                val rows = getTables().first().getRows()
                assertEquals(2, rows.size)
                rows[0].assertCellsEquals("Header")
                rows[1].assertCellsEquals("Footer")
            }
        }

        val missing = assertFailsWith<IllegalArgumentException> {
            runTemplate(template, "loop-missing.docx") { }
        }
        assertTrue(missing.message!!.contains("items"))

        val malformedTemplate = workspace.path("loop-malformed.docx")
        DocxNew(malformedTemplate) {
            body {
                table { row { textInCell("@foreach{bad} \${item}") } }
            }
        }
        val malformed = assertFailsWith<IllegalArgumentException> {
            runTemplate(malformedTemplate, "loop-malformed-output.docx") { "bad" to listOf("x") }
        }
        assertTrue(malformed.message!!.contains("@foreach"))
    }

    @Test
    fun `Multiple independent loop rows and nested loops are supported`() {
        val multiple = workspace.path("multiple-loops.docx")
        DocxNew(multiple) {
            body {
                table {
                    row { listInCells(listOf("First")) }
                    row { textInCell("@foreach{a : first}\${a}") }
                    row { listInCells(listOf("Second")) }
                    row { textInCell("@foreach{b : second}\${b}") }
                }
            }
        }
        val multipleOutput = runTemplate(multiple, "multiple-output.docx") {
            "first" to listOf("one", "two")
            "second" to listOf("three")
        }
        DocxOpen(multipleOutput, autoSave = false) {
            body {
                val rows = getTables().first().getRows()
                assertEquals(5, rows.size)
                rows[0].assertCellsEquals("First")
                rows[1].assertCellsEquals("one")
                rows[2].assertCellsEquals("two")
                rows[3].assertCellsEquals("Second")
                rows[4].assertCellsEquals("three")
            }
        }

        data class Child(val name: String)
        data class Parent(val name: String, val children: List<Child>)

        val nested = workspace.path("nested-loop.docx")
        DocxNew(nested) {
            body {
                table {
                    row {
                        cell {
                            paragraph { text("@foreach{parent : parents}\${parent.name}") }
                            table {
                                row { textInCell("@foreach{child : parent.children}\${child.name}") }
                            }
                        }
                    }
                }
            }
        }
        val nestedOutput = runTemplate(nested, "nested-output.docx") {
            "parents" to listOf(
                Parent("P1", listOf(Child("C1"), Child("C2"))),
                Parent("P2", listOf(Child("C3")))
            )
        }
        DocxOpen(nestedOutput, autoSave = false) {
            body {
                val outerRows = getTables().first().getRows()
                assertEquals(2, outerRows.size)
                assertEquals("P1", outerRows[0].getCells().first().getParagraphs().first().text())
                assertEquals("P2", outerRows[1].getCells().first().getParagraphs().first().text())
                assertEquals(
                    listOf("C1", "C2"),
                    outerRows[0].getCells().first().getNestedTables().first().getRows()
                        .map { it.getCells().first().getParagraphs().first().text() }
                )
                assertEquals(
                    listOf("C3"),
                    outerRows[1].getCells().first().getNestedTables().first().getRows()
                        .map { it.getCells().first().getParagraphs().first().text() }
                )
            }
        }
    }

    @Test
    fun `Loop rows in headers and footers expand`() {
        val template = workspace.path("header-loop-template.docx")
        DocxNew(template) {
            header {
                table {
                    row { textInCell("@foreach{item : items}\${item}") }
                }
            }
            body { paragraph { text("body") } }
        }
        val output = runTemplate(template, "header-loop-output.docx") {
            "items" to listOf("A", "B")
        }
        DocxOpen(output, autoSave = false) {
            val headerPart = parts[org.docx4j.openpackaging.parts.PartName(DEFAULT_HEADER)] as org.docx4j.openpackaging.parts.WordprocessingML.HeaderPart
            val table = headerPart.content.map { XmlUtils.unwrap(it) }.filterIsInstance<org.docx4j.wml.Tbl>().first()
            val rows = table.getRows()
            assertEquals(2, rows.size)
            assertEquals("A", rows[0].getCells().first().getParagraphs().first().text())
            assertEquals("B", rows[1].getCells().first().getParagraphs().first().text())
        }
    }

    @Test
    fun `Markers split across runs are recognized`() {
        val splitSimple = workspace.path("split-simple.docx")
        DocxNew(splitSimple) {
            body {
                paragraph {
                    text("Hello \${na")
                    text("me}!")
                }
            }
        }
        val splitOutput = workspace.path("split-simple-output.docx")
        DocxOpen(splitSimple, splitOutput) {
            body { mergeTemplateStrMap(mapOf("name" to "Alex")) }
        }
        assertEquals(listOf("Hello Alex!"), outputText(splitOutput))

        val splitMvel = workspace.path("split-mvel.docx")
        DocxNew(splitMvel) {
            body {
                paragraph {
                    text("Hi \${user.na")
                    text("me}!")
                }
            }
        }
        val splitMvelOutput = runTemplate(splitMvel, "split-mvel-output.docx") {
            "user" to mapOf(Pair("name", "Sam"))
        }
        assertEquals(listOf("Hi Sam!"), outputText(splitMvelOutput))

        val splitLoop = workspace.path("split-loop.docx")
        DocxNew(splitLoop) {
            body {
                table {
                    row {
                        cell {
                            paragraph {
                                text("@fore")
                                text("ach{item : items}\${item}")
                            }
                        }
                    }
                }
            }
        }
        val splitLoopOutput = runTemplate(splitLoop, "split-loop-output.docx") {
            "items" to listOf("one", "two")
        }
        DocxOpen(splitLoopOutput, autoSave = false) {
            body {
                assertEquals(
                    listOf("one", "two"),
                    getTables().first().getRows().map { it.getCells().first().getParagraphs().first().text() }
                )
            }
        }
    }

    @Test
    fun `Template preparation preserves bookmarks and content controls`() {
        val template = workspace.path("preserve-template.docx")
        DocxNew(template) {
            body {
                val bodySink = this as MutableBlockContent
                val bmParagraph = docxFactory.createP().apply { rsidR = "00112233" }
                bmParagraph.content.add(
                    docxFactory.createPBookmarkStart(docxFactory.createCTBookmark().apply {
                        id = java.math.BigInteger.ONE
                        this.name = "bm"
                    })
                )
                val run = docxFactory.createR()
                run.content.add(docxFactory.createText().apply { value = "Value \${value}" })
                bmParagraph.content.add(run)
                bmParagraph.content.add(
                    docxFactory.createPBookmarkEnd(docxFactory.createCTMarkupRange().apply {
                        id = java.math.BigInteger.ONE
                    })
                )
                bodySink.addBlockElement(bmParagraph)
                bodySink.addBlockElement(SdtBlock())
            }
        }
        val output = runTemplate(template, "preserve-output.docx") {
            "value" to "kept"
        }
        DocxOpen(output, autoSave = false) {
            assertTrue(mainDocumentPart.content.any { XmlUtils.unwrap(it) is SdtBlock })
            body {
                val p = getParagraphs().first()
                assertTrue(p.content.any { XmlUtils.unwrap(it) is org.docx4j.wml.CTBookmark })
                assertTrue(p.content.any { XmlUtils.unwrap(it) is org.docx4j.wml.CTMarkupRange })
                assertEquals("00112233", p.rsidR)
                assertEquals("Value kept", p.text())
            }
        }
    }

    @Test
    fun `JSON preserves integer and decimal precision and uses filler for nulls`() {
        val template = templateWithText("json-template.docx", "\${intVal}|\${decVal}|\${bigVal}|\${nullVal}|\${missing}")
        val output = runTemplate(template, "json-output.docx", filler = "EMPTY") {
            fromJsonString("""{"intVal":30,"decVal":119.99,"bigVal":9007199254740993,"nullVal":null}""")
        }
        assertEquals(listOf("30|119.99|9007199254740993|EMPTY|EMPTY"), outputText(output))
    }

    @Test
    fun `Invalid JSON and non-object JSON fail immediately`() {
        val template = templateWithText("json-error-template.docx", "\${value}")
        val invalid = assertFailsWith<IllegalArgumentException> {
            DocxNew(workspace.path("json-error.docx"), autoSave = false) {
                body {
                    val builder = DocxTemplateBuilder().apply { fromJsonString("{not json") }
                    assertTrue(builder.replacements.isEmpty())
                }
            }
        }
        assertTrue(invalid.message!!.contains("Invalid JSON"))

        assertFailsWith<IllegalArgumentException> {
            DocxNew(workspace.path("json-array.docx"), autoSave = false) {
                body {
                    DocxTemplateBuilder().apply { fromJson(Json.parseToJsonElement("[1,2]")) }
                }
            }
        }
        assertFailsWith<IllegalArgumentException> {
            DocxNew(workspace.path("json-null.docx"), autoSave = false) {
                body {
                    DocxTemplateBuilder().apply { fromJson(Json.parseToJsonElement("null")) }
                }
            }
        }
        assertNotNull(template)
    }

    @Test
    fun `Builder assignments follow call order and later values win`() {
        val template = templateWithText("ordering-template.docx", "\${key}|\${formatted}")
        val output = runTemplate(template, "ordering-output.docx") {
            "key" to 5
            "key" to "five"
            "formatted" to 12.5 with NumberFormat("0.00")
            "formatted" to "override"
        }
        assertEquals(listOf("five|override"), outputText(output))

        val mapOverrideOutput = runTemplate(template, "ordering-map-output.docx") {
            "key" to 7
            "key" to "map"
            "formatted" to 1 with NumberFormat("0.00")
            "formatted" to "formatted-value"
            fromMap(mapOf(Pair("key", "from-map")))
        }
        assertEquals(listOf("from-map|formatted-value"), outputText(mapOverrideOutput))
    }

    @Test
    fun `Formatting is deterministic across JVM locales and configurable`() {
        val template = templateWithText("locale-template.docx", "\${number}|\${date}")
        val original = Locale.getDefault()
        try {
            Locale.setDefault(Locale.US)
            val outputUs = runTemplate(template, "locale-us.docx") {
                "number" to 1234.5 with NumberFormat("#,##0.00")
                "date" to LocalDate.of(2024, 12, 31) with DateFormat("MMMM dd, yyyy")
            }
            Locale.setDefault(Locale.GERMANY)
            val outputGermany = runTemplate(template, "locale-de.docx") {
                "number" to 1234.5 with NumberFormat("#,##0.00")
                "date" to LocalDate.of(2024, 12, 31) with DateFormat("MMMM dd, yyyy")
            }
            val defaultOutput = outputText(outputUs).single()
            assertEquals(defaultOutput, outputText(outputGermany).single())

            val englishOutput = runTemplate(template, "locale-en.docx") {
                locale = Locale.US
                "number" to 1234.5 with NumberFormat("#,##0.00")
                "date" to LocalDate.of(2024, 12, 31) with DateFormat("MMMM dd, yyyy")
            }
            assertEquals("1,234.50|December 31, 2024", outputText(englishOutput).single())
            assertTrue(defaultOutput != outputText(englishOutput).single())
        } finally {
            Locale.setDefault(original)
        }
    }

    @Test
    fun `Path resolution supports maps data classes and missing paths`() {
        data class Item(val name: String)
        data class Order(val items: List<Item>)
        val order = Order(listOf(Item("A"), Item("B")))
        val map: Map<String, Any?> = mapOf(
            "order" to order,
            "nested" to mapOf("items" to listOf(1, 2))
        )
        assertEquals(listOf("A", "B"), map.listAtPath("order.items")?.map { (it as Item).name })
        assertEquals(listOf(1, 2), map.listAtPath("nested.items"))
        assertNull(map.listAtPath("order.missing"))
        assertNull(map.listAtPath("missing.items"))
    }
}
