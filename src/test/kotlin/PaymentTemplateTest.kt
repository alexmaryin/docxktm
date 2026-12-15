package io.github.alexmaryin.docxktm

import io.github.alexmaryin.docxktm.extensions.body
import io.github.alexmaryin.docxktm.extensions.text
import io.github.alexmaryin.docxktm.templates.DocxTemplate
import io.github.alexmaryin.docxktm.templates.TemplatesTestBase
import io.github.alexmaryin.docxktm.values.CurrencyFormat
import io.github.alexmaryin.docxktm.values.DateFormat
import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals

internal class PaymentTemplateTest : TemplatesTestBase() {

    @Test
    fun `Open and populate payment order`() {
        val output = workspace.path("payment1.docx")
        val date = LocalDateTime.of(2025, 3, 30, 12, 0)
        DocxTemplate(
            templateFilename = templatePayment,
            outputFilename = output
        ) {
            "orderNo" to 123
            "date" to date with DateFormat("dd.MM.yyyy")
            "amount" to 10000.0 with CurrencyFormat.RUB
            "amountWords" to "Десять тысяч рублей 00 копеек"
            "payer" to "ООО \"ПЕРДИЩЕВО\""
            "payerVAT" to "12345678912"
            "payerKPP" to "1234567890"
            "accountNo" to "44000000111100101023"
            "correspondNo" to "30181000100000000012"
            "payerBank" to "Сбербанк ПАО"
            "BIC" to "404525111"
            "recipientBank" to "Городской банк СПОК РУ"
            "recipientBIC" to "11122345"
            "recipientAccountNo" to "2210000111100101023"
            "recipientCorrNo" to "30181000100000000012"
            "recipientVAT" to "12345678912"
            "recipientKPP" to "1234567890"
            "recipient" to "ООО \"РОГА и КОПЫТА\""
            "paymentName" to "Оплата по счету N 122923 от 30.03.2025, 10000 руб., НДС 20%"
        }
        DocxOpen(output, autoSave = false) {
            body {
                val text = getParagraphs().joinToString("\n") { it.text() }
                assertEquals(
                    listOf(
                        "Order 123",
                        "Date: 30.03.2025",
                        "Amount: 10 000,00 ₽",
                        "Words: Десять тысяч рублей 00 копеек",
                        "Payer: ООО \"ПЕРДИЩЕВО\"",
                        "Bank: Сбербанк ПАО",
                        "Payment: Оплата по счету N 122923 от 30.03.2025, 10000 руб., НДС 20%"
                    ).joinToString("\n"),
                    text
                )
            }
        }
    }
}
