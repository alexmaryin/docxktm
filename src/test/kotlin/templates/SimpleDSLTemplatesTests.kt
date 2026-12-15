package io.github.alexmaryin.docxktm.templates

import io.github.alexmaryin.docxktm.DocxOpen
import io.github.alexmaryin.docxktm.extensions.body
import io.github.alexmaryin.docxktm.extensions.text
import io.github.alexmaryin.docxktm.values.CurrencyFormat
import io.github.alexmaryin.docxktm.values.DateFormat
import io.github.alexmaryin.docxktm.values.NumberFormat
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class SimpleDSLTemplatesTests : TemplatesTestBase() {
    @Test
    fun `Rich template should return doc with merged fields`() {
        val output = workspace.path("merged_result2.docx")
        DocxTemplate(templateRich, output) {
            fromMap(richDict)
        }
        DocxOpen(output, autoSave = false) {
            body {
                assertTrue { getParagraphs().size == 5 }
                assertEquals(expected = "Second template test.", actual = getParagraphs()[0].text())
                assertEquals(expected = "Hello, my name is Alex and I’m 39.", actual = getParagraphs()[1].text())
                assertEquals(expected = "Today is 2023-01-01.", actual = getParagraphs()[2].text())
                assertEquals(expected = "User is Active.", actual = getParagraphs()[3].text())
                assertEquals(expected = "Paragraph with error: ", actual = getParagraphs()[4].text())
            }
        }
    }

    @Test
    fun `Create placeholders with DSL test`() {
        val today = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
        val output = workspace.path("outputDSL.docx")
        DocxTemplate(templateFilename = templateSimple, outputFilename = output) {
            "today" to today
            "name" to "Alex Maryin"
            "library" to "DocxKtm"
        }
        DocxOpen(output, autoSave = false) {
            body {
                assertTrue { getParagraphs().size == 2 }
                assertEquals(
                    expected = "This template is made by Alex Maryin for testing DocxKtm library.",
                    actual = getParagraphs().first().text()
                )
                assertEquals(expected = "Today is: $today.", actual = getParagraphs().last().text())
            }
        }
    }

    @Test
    fun `Create different formats for placeholders`() {
        val output = workspace.path("format_output.docx")
        val formatterLocale = Locale.forLanguageTag("ru-RU")
        DocxTemplate(templateFilename = templateFormat, outputFilename = output) {
            "str" to "simple string"
            "number" to 3.1432 with NumberFormat("#,##0.00")
            "numberDef" to 123.456
            "amount" to 3555.0 with CurrencyFormat.RUB
            "today" to LocalDateTime.now() with DateFormat("MMMM dd, yyyy")
        }
        DocxOpen(output, autoSave = false) {
            body {
                val date = LocalDateTime.now().format(
                    DateTimeFormatter.ofPattern("MMMM dd, yyyy", formatterLocale)
                )
                assertEquals(
                    expected = "Simple string simple string is simple string." +
                        "Now number value 3,14 with two digits after decimal separator." +
                        "Now number value 123,456 with default toString." +
                        "Then rubles amount 3 555,00 ₽ for the price." +
                        "Finally, today date is $date with format MMMM dd, yyyy.",
                    actual = getParagraphs().first().text()
                )
            }
        }
    }

    @Test
    fun `Create different formats for placeholders with default values`() {
        val output = workspace.path("default_filler_output.docx")
        DocxTemplate(templateFilename = templateDefaultFiller, outputFilename = output) {
            "name" to "Alex"
            "place" to "Moscow"
            "age" to 41
            "status" to "employed"
            "unknown" to "this filed should not be replaced"
        }
        DocxOpen(output, autoSave = false) {
            body {
                assertTrue { getParagraphs().size == 3 }
                assertEquals(expected = "Hello Alex, welcome to Moscow.", actual = getParagraphs()[0].text())
                assertEquals(expected = "Your age is 41 and status is employed.", actual = getParagraphs()[1].text())
                assertEquals(expected = "Missing field: .", actual = getParagraphs()[2].text())
            }
        }
    }

    @Test
    fun `Create custom data class placeholder with evaluation fields and filler`() {
        val testUser = User("Alex", 41, Gender.MALE)
        val output = workspace.path("klass_output.docx")
        DocxTemplate(templateFilename = templateKlass, outputFilename = output, filler = "no data") {
            "user" to testUser
            "simpleField" to "text"
        }
        DocxOpen(output, autoSave = false) {
            body {
                assertTrue { getParagraphs().size == 4 }
                assertEquals(expected = "Hello Alex, welcome to MVEL2.", actual = getParagraphs()[0].text())
                assertEquals(expected = "Your age is 41 and gender is male.", actual = getParagraphs()[1].text())
                assertEquals(expected = "Simple field: text.", actual = getParagraphs()[2].text())
                assertEquals(expected = "Missing field: no data.", actual = getParagraphs()[3].text())
            }
        }
    }
}
