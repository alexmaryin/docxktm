package io.github.alexmaryin.docxktm.templates

import io.github.alexmaryin.docxktm.DocxNew
import io.github.alexmaryin.docxktm.TestWorkspace
import io.github.alexmaryin.docxktm.extensions.body
import io.github.alexmaryin.docxktm.models.RowStyle
import io.github.alexmaryin.docxktm.models.TextStyle
import io.github.alexmaryin.docxktm.parts.paragraph
import io.github.alexmaryin.docxktm.parts.table
import io.github.alexmaryin.docxktm.parts.text
import io.github.alexmaryin.docxktm.values.Alignment
import java.time.LocalDate
import kotlin.test.AfterTest
import kotlin.test.BeforeTest

internal open class TemplatesTestBase {
    protected lateinit var workspace: TestWorkspace

    protected val simpleDict = mapOf(
        "name" to "Alex",
        "age" to "39",
        "date" to "01.01.2023",
        "undefined" to "undefined"
    )

    data class User(
        val name: String,
        val age: Int,
        val gender: Gender = Gender.UNSPECIFIED
    )

    enum class Gender { MALE, FEMALE, UNSPECIFIED }

    protected val richDict = mapOf(
        "user" to User("Alex", 39),
        "date" to LocalDate.of(2023, 1, 1),
        "active" to true
    )

    protected val sampleJson = """
        {
          "orderId": "ORD-2025-09-15-001",
          "total": 299.99,
          "orderedAt": "2025-09-15T14:30:00Z",
          "customer": {
            "name": "Alice Smith",
            "age": 30,
            "vip": true
          },
          "items": [
            {
              "sku": "KB-2025-B",
              "desc": "Mechanical keyboard",
              "qty": 1,
              "unitPrice": 119.99
            },
            {
              "sku": "MS-2025-X",
              "desc": "Wireless mouse",
              "qty": 2,
              "unitPrice": 15.00
            },
            {
              "sku": "WB-2021-11",
              "desc": "Monitor FullHD",
              "qty": 1,
              "unitPrice": 150.00
            }
          ]
        }
    """.trimIndent()

    protected lateinit var templateRich: String
    protected lateinit var templateMvel2: String
    protected lateinit var templateMvel2Table: String
    protected lateinit var templateSimple: String
    protected lateinit var templateDefaultFiller: String
    protected lateinit var templateKlass: String
    protected lateinit var templateMvel2Eval: String
    protected lateinit var templateFormat: String
    protected lateinit var templateBasic: String
    protected lateinit var templatePayment: String
    protected lateinit var performanceTemplate: String

    @BeforeTest
    fun setup() {
        workspace = TestWorkspace()
        templateRich = workspace.path("template_rich.docx")
        templateMvel2 = workspace.path("template_MVEL2.docx")
        templateMvel2Table = workspace.path("template_MVEL2_table.docx")
        templateSimple = workspace.path("template.docx")
        templateDefaultFiller = workspace.path("default_filler_template.docx")
        templateKlass = workspace.path("klass_template.docx")
        templateMvel2Eval = workspace.path("mvel2_eval_template.docx")
        templateFormat = workspace.path("format_template.docx")
        templateBasic = workspace.path("basic_template.docx")
        templatePayment = workspace.path("paymentOrder.docx")
        performanceTemplate = workspace.path("performance_template.docx")
        createTemplates()
    }

    @AfterTest
    fun tearDown() {
        workspace.close()
    }

    private fun createTemplates() {
        DocxNew(templateBasic) {
            body {
                paragraph { text("First template test.") }
                paragraph { text($$"Hello, my name is ${name} and I’m ${age}.") }
                paragraph { text($$"Today is ${date}.") }
            }
        }

        DocxNew(templateRich) {
            body {
                paragraph { text("Second template test.") }
                paragraph { text($$"Hello, my name is ${user.name} and I’m ${user.age}.") }
                paragraph { text($$"Today is ${date}.") }
                paragraph { text($$"User is ${active == true ? 'Active' : 'Inactive'}.") }
                paragraph { text($$"Paragraph with error: ${undefined}") }
            }
        }

        DocxNew(templateMvel2) {
            body {
                paragraph {
                    text("Order No: ")
                    text($$"${orderId}", TextStyle(bold = true))
                    text(" ordered at ")
                    text($$"${orderedAt}", TextStyle(italic = true))
                }
                paragraph {
                    text($$"Customer: ${customer.name} (${customer.age} years old) ${customer.vip == true ? 'is VIP' : 'is regular'}")
                }
                paragraph { text("Items:", TextStyle(italic = true, size = 14)) }
                paragraph { text("@foreach{item : items}") }
                paragraph {
                    text($$"- ${item.sku}: ${item.desc} x${item.qty} @ ${item.unitPrice} = ${item.qty * item.unitPrice}")
                }
                paragraph { text("@end{}") }
                paragraph {}
                paragraph { text($$"TOTAL: ${total}", TextStyle(bold = true, size = 18)) }
            }
        }

        DocxNew(templateMvel2Table) {
            body {
                paragraph {
                    text("Order No: ")
                    text($$"${orderId}", TextStyle(bold = true))
                    text(" ordered at ")
                    text($$"${orderedAt}", TextStyle(italic = true))
                }
                paragraph {
                    text($$"Customer: ${customer.name} (${customer.age} years old) ${customer.vip == true ? 'is VIP' : 'is regular'}")
                }
                paragraph { text("Items:", TextStyle(italic = true, size = 14)) }
                table {
                    row(RowStyle(alignment = Alignment.CENTER, headerRow = true)) {
                        textInCell("SKU")
                        textInCell("Quantity")
                        textInCell("Unit Price")
                        textInCell("Amount")
                    }
                    row {
                        textInCell($$"@foreach{item : items}${item.sku}")
                        textInCell($$"${item.qty}")
                        textInCell($$"${item.unitPrice}")
                        textInCell($$"${item.qty * item.unitPrice}")
                    }
                }
                paragraph {}
                paragraph { text($$"TOTAL: ${total}", TextStyle(bold = true, size = 18)) }
            }
        }

        DocxNew(templateSimple) {
            body {
                paragraph { text($$"This template is made by ${name} for testing ${library} library.") }
                paragraph { text($$"Today is: ${today}.") }
            }
        }

        DocxNew(templateDefaultFiller) {
            body {
                paragraph { text($$"Hello ${name}, welcome to ${place}.") }
                paragraph { text($$"Your age is ${age} and status is ${status}.") }
                paragraph { text($$"Missing field: ${missing}.") }
            }
        }

        DocxNew(templateKlass) {
            body {
                paragraph { text($$"Hello ${user.name}, welcome to MVEL2.") }
                paragraph { text($$"Your age is ${user.age} and gender is ${user.gender.name() == 'MALE' ? 'male' : 'female'}.") }
                paragraph { text($$"Simple field: ${simpleField}.") }
                paragraph { text($$"Missing field: ${missing}.") }
            }
        }

        DocxNew(templateMvel2Eval) {
            body {
                paragraph { text($$"Customer: ${customer.name.toUpperCase()}") }
                paragraph {
                    text("@if{customer.orders != empty}")
                    text("@foreach{order : customer.orders}")
                    text($$"- Order #${order.id} - Amount: ${order.amount}", breakLine = true)
                    text("@end{}")
                    text("@else{}")
                    text("No recent orders.")
                    text("@end{}")
                }
            }
        }

        DocxNew(templateFormat) {
            body {
                paragraph {
                    text($$"Simple string ${str} is ${str}.")
                    text($$"Now number value ${number} with two digits after decimal separator.")
                    text($$"Now number value ${numberDef} with default toString.")
                    text($$"Then rubles amount ${amount} for the price.")
                    text($$"Finally, today date is ${today} with format MMMM dd, yyyy.")
                }
            }
        }

        DocxNew(templatePayment) {
            body {
                paragraph { text($$"Order ${orderNo}") }
                paragraph { text($$"Date: ${date}") }
                paragraph { text($$"Amount: ${amount}") }
                paragraph { text($$"Words: ${amountWords}") }
                paragraph { text($$"Payer: ${payer}") }
                paragraph { text($$"Bank: ${payerBank}") }
                paragraph { text($$"Payment: ${paymentName}") }
            }
        }
    }
}
