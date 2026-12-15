package io.github.alexmaryin.docxktm.templates

import io.github.alexmaryin.docxktm.DocxOpen
import io.github.alexmaryin.docxktm.assertCellsEquals
import io.github.alexmaryin.docxktm.extensions.body
import io.github.alexmaryin.docxktm.extensions.getRows
import io.github.alexmaryin.docxktm.extensions.text
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class MVELTemplatesTest : TemplatesTestBase() {

    @Test
    fun `MVEL2 template with expressions and merged fields`() {
        val output = workspace.path("merged_result_MVEL2.docx")
        DocxTemplate(templateMvel2, output) {
            fromJsonString(sampleJson)
        }
        DocxOpen(output, autoSave = false) {
            body {
                assertTrue { getParagraphs().size == 8 }
                assertEquals(
                    expected = "Order No: ORD-2025-09-15-001 ordered at 2025-09-15T14:30:00Z",
                    actual = getParagraphs()[0].text()
                )
                assertEquals(
                    expected = "Customer: Alice Smith (30 years old) is VIP",
                    actual = getParagraphs()[1].text()
                )
                assertEquals(expected = "Items:", actual = getParagraphs()[2].text())
                assertEquals(
                    expected = "- KB-2025-B: Mechanical keyboard x1 @ 119.99 = 119.99",
                    actual = getParagraphs()[3].text()
                )
                assertEquals(
                    expected = "- MS-2025-X: Wireless mouse x2 @ 15.00 = 30.00",
                    actual = getParagraphs()[4].text()
                )
                assertEquals(
                    expected = "- WB-2021-11: Monitor FullHD x1 @ 150.00 = 150.00",
                    actual = getParagraphs()[5].text()
                )
                assertEquals(expected = "TOTAL: 299.99", actual = getParagraphs()[7].text())
            }
        }
    }

    @Test
    fun `MVEL2 template with expressions and merged fields with tables`() {
        val output = workspace.path("merged_result_MVEL2_table.docx")
        DocxTemplate(templateMvel2Table, output) {
            fromJsonString(sampleJson)
        }
        DocxOpen(output, autoSave = false) {
            body {
                assertEquals(
                    expected = "Order No: ORD-2025-09-15-001 ordered at 2025-09-15T14:30:00Z",
                    actual = getParagraphs()[0].text()
                )
                assertEquals(
                    expected = "Customer: Alice Smith (30 years old) is VIP",
                    actual = getParagraphs()[1].text()
                )
                assertEquals(expected = "Items:", actual = getParagraphs()[2].text())
                assertTrue { getTables().size == 1 }
                with(getTables().first()) {
                    assertTrue { getRows().size == 4 }
                    getRows()[0].assertCellsEquals("SKU", "Quantity", "Unit Price", "Amount")
                    getRows()[1].assertCellsEquals("KB-2025-B", "1", "119.99", "119.99")
                    getRows()[2].assertCellsEquals("MS-2025-X", "2", "15.00", "30.00")
                    getRows()[3].assertCellsEquals("WB-2021-11", "1", "150.00", "150.00")
                }
            }
        }
    }

    @Test
    fun `MVEL2 template with complicated statements`() {
        data class Order(val id: Int, val amount: Double)
        data class Customer(val name: String, val orders: List<Order>)

        val output = workspace.path("mvel2_eval_output.docx")
        DocxTemplate(templateMvel2Eval, output) {
            val customer = Customer(
                name = "John Doe",
                orders = listOf(Order(1, 120.50), Order(2, 75.00))
            )
            "customer" to customer
        }
        DocxOpen(output, autoSave = false) {
            body {
                assertTrue { getParagraphs().size == 2 }
                assertEquals(expected = "Customer: JOHN DOE", actual = getParagraphs()[0].text())
                assertEquals(
                    expected = "- Order #1 - Amount: 120.5- Order #2 - Amount: 75.0",
                    actual = getParagraphs()[1].text()
                )
            }
        }
    }
}
