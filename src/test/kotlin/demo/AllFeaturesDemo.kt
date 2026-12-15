package io.github.alexmaryin.docxktm.demo

import io.github.alexmaryin.docxktm.DocxNew
import io.github.alexmaryin.docxktm.DocxOpen
import io.github.alexmaryin.docxktm.extensions.body
import io.github.alexmaryin.docxktm.extensions.footer
import io.github.alexmaryin.docxktm.extensions.getCells
import io.github.alexmaryin.docxktm.extensions.getParagraphs
import io.github.alexmaryin.docxktm.extensions.getRows
import io.github.alexmaryin.docxktm.extensions.header
import io.github.alexmaryin.docxktm.extensions.text
import io.github.alexmaryin.docxktm.getFooterContent
import io.github.alexmaryin.docxktm.getHeaderContent
import io.github.alexmaryin.docxktm.orientation
import io.github.alexmaryin.docxktm.pageSize
import io.github.alexmaryin.docxktm.models.BorderStyle
import io.github.alexmaryin.docxktm.models.CellStyle
import io.github.alexmaryin.docxktm.models.ParagraphStyle
import io.github.alexmaryin.docxktm.models.RowHeight
import io.github.alexmaryin.docxktm.models.RowStyle
import io.github.alexmaryin.docxktm.models.TableBorder
import io.github.alexmaryin.docxktm.models.TableStyle
import io.github.alexmaryin.docxktm.models.TableWidth
import io.github.alexmaryin.docxktm.models.TextStyle
import io.github.alexmaryin.docxktm.models.fromCmToEMU
import io.github.alexmaryin.docxktm.models.headerRowStyle
import io.github.alexmaryin.docxktm.parts.BlockContent
import io.github.alexmaryin.docxktm.parts.imageFromFile
import io.github.alexmaryin.docxktm.parts.pageDivider
import io.github.alexmaryin.docxktm.parts.paragraph
import io.github.alexmaryin.docxktm.parts.table
import io.github.alexmaryin.docxktm.parts.text
import io.github.alexmaryin.docxktm.templates.DocxTemplate
import io.github.alexmaryin.docxktm.templates.mergeTemplateStrMap
import io.github.alexmaryin.docxktm.values.Alignment
import io.github.alexmaryin.docxktm.values.CellTextDirection
import io.github.alexmaryin.docxktm.values.CurrencyFormat
import io.github.alexmaryin.docxktm.values.DateFormat
import io.github.alexmaryin.docxktm.values.Margins
import io.github.alexmaryin.docxktm.values.NumberFormat
import io.github.alexmaryin.docxktm.values.ParagraphSpacing
import io.github.alexmaryin.docxktm.values.Styles
import io.github.alexmaryin.docxktm.values.TableBorderType
import io.github.alexmaryin.docxktm.values.TableLayout
import io.github.alexmaryin.docxktm.values.UnderlineStyle
import io.github.alexmaryin.docxktm.values.VerticalAlign
import io.github.alexmaryin.docxktm.values.WordColor
import org.docx4j.model.structure.PageSizePaper
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale
import javax.imageio.ImageIO

internal data class DemoUser(val name: String, val age: Int, val gender: Gender)

internal enum class Gender { MALE, FEMALE, UNSPECIFIED }

private const val REPORT_TITLE = "DocxKtm Full Feature Demo"

private fun BlockContent.heading(text: String, styleName: String = Styles.HEADING_1) {
    paragraph(
        ParagraphStyle(
            styleName = styleName,
            spacing = ParagraphSpacing(before = 16, after = 8)
        )
    ) {
        text(text, TextStyle(bold = true, color = WordColor.Custom("#1F4E79")))
    }
}

private object DemoResources

private fun prepareDemoImage(target: File): String {
    target.parentFile?.mkdirs()
    val resource = DemoResources::class.java.getResourceAsStream("/test.png")
    if (resource != null) {
        resource.use { input -> target.outputStream().use { output -> input.copyTo(output) } }
    } else {
        val image = BufferedImage(320, 180, BufferedImage.TYPE_INT_RGB)
        val graphics = image.createGraphics()
        graphics.color = Color(31, 78, 121)
        graphics.fillRect(0, 0, image.width, image.height)
        graphics.color = Color.WHITE
        graphics.drawString("DocxKtm demo image", 90, 95)
        graphics.dispose()
        ImageIO.write(image, "png", target)
    }
    return target.absolutePath
}

private val demoJson = """
    {
      "orderId": "ORD-2026-001",
      "approved": true,
      "total": 299.99,
      "items": [
        { "sku": "KB-2026-B", "desc": "Mechanical keyboard", "qty": 1, "unitPrice": 119.99 },
        { "sku": "MS-2026-X", "desc": "Wireless mouse", "qty": 2, "unitPrice": 15.00 },
        { "sku": "MN-2026-11", "desc": "FullHD monitor", "qty": 1, "unitPrice": 150.00 }
      ]
    }
""".trimIndent()

/**
 * Generates a single docx demonstrating as many DocxKtm features as possible.
 *
 * Run with `./gradlew demo`, or call [main] from an IDE. The default output is
 * `demo/all-features-demo.docx` relative to the project directory.
 */
fun main(args: Array<String>) {
    val outputFile = File(args.firstOrNull() ?: "demo/all-features-demo.docx").absoluteFile
    val workDir = Files.createTempDirectory("docxktm-demo-").toFile()
    try {
        generateAllFeaturesDemo(workDir, outputFile)
    } finally {
        workDir.deleteRecursively()
    }
    println("Demo document created: ${outputFile.path}")
}

/**
 * Builds the demo through three public entry points:
 * 1. `DocxNew` creates a template document with every layout/content feature.
 * 2. `DocxTemplate` populates placeholders, MVEL expressions, loops, JSON,
 *    formatting, and a dynamic table row.
 * 3. `DocxOpen` performs a simple `mergeTemplateStrMap` pass, appends a closing
 *    section, and saves the final document.
 */
fun generateAllFeaturesDemo(workDir: File, outputFile: File): File {
    workDir.mkdirs()
    outputFile.parentFile?.mkdirs()

    val templateFile = File(workDir, "all-features-template.docx")
    val imagePath = prepareDemoImage(File(workDir, "demo-image.png"))

    DocxNew(
        filename = templateFile.absolutePath,
        pageSize = PageSizePaper.A4,
        landscape = false
    ) {
        header(ParagraphStyle(alignment = Alignment.CENTER)) {
            paragraph(ParagraphStyle(alignment = Alignment.CENTER)) {
                text(
                    $$"${reportTitle}",
                    TextStyle(bold = true, size = 16, color = WordColor.Blue)
                )
            }
            paragraph(ParagraphStyle(alignment = Alignment.CENTER)) {
                text(
                    $$"Template-filled header placeholder: ${reportTitle} — header supports paragraphs, tables, images, and page fields",
                    TextStyle(italic = true, size = 9, color = WordColor.Custom("666666"))
                )
            }
            table(
                TableStyle(
                    layoutType = TableLayout.AUTOFIT,
                    width = TableWidth.Percent(100),
                    borders = TableBorder.All(BorderStyle(width = 1, color = WordColor.Custom("4472C4")))
                )
            ) {
                row(RowStyle(alignment = Alignment.CENTER)) {
                    textInCell("Header table", TextStyle(bold = true, size = 8), ParagraphStyle(alignment = Alignment.CENTER))
                    textInCell(
                        $$"Generated for ${reportTitle}",
                        TextStyle(size = 8),
                        ParagraphStyle(alignment = Alignment.CENTER)
                    )
                }
            }
            paragraph(ParagraphStyle(alignment = Alignment.CENTER)) {
                imageFromFile(bindImage(imagePath, "Header image", width = 1.5.fromCmToEMU()))
            }
        }

        body {
            paragraph(
                ParagraphStyle(styleName = Styles.TITLE, alignment = Alignment.CENTER)
            ) {
                text($$"${reportTitle}", TextStyle(color = WordColor.Custom("#1F4E79")))
            }
            paragraph(
                ParagraphStyle(styleName = Styles.SUBTITLE, alignment = Alignment.CENTER)
            ) {
                text(
                    "All DocxKtm features in a single document",
                    TextStyle(italic = true, size = 14, color = WordColor.Custom("666666"))
                )
            }
            paragraph(ParagraphStyle(alignment = Alignment.CENTER)) {
                text(
                    "Created with DocxNew • A4 portrait • styles, images, tables, headers, footers, page numbers, and templating",
                    TextStyle(size = 10)
                )
            }

            // -----------------------------------------------------------------
            // 1. Paragraphs and text styles
            // -----------------------------------------------------------------
            heading("1. Paragraphs, Styles & Text Formatting")
            paragraph(ParagraphStyle(spacing = ParagraphSpacing(before = 6, after = 8))) {
                text("TextStyle: ")
                text("bold", TextStyle(bold = true))
                text(", ")
                text("italic", TextStyle(italic = true))
                text(", ")
                text("single underline", TextStyle(underlined = UnderlineStyle.SINGLE))
                text(", ")
                text("double underline", TextStyle(underlined = UnderlineStyle.DOUBLE))
                text(", ")
                text("dashed underline", TextStyle(underlined = UnderlineStyle.DASH))
                text(", ")
                text("wavy underline", TextStyle(underlined = UnderlineStyle.WAVE))
                text(", ")
                text("strike", TextStyle(strike = true))
                text(", ")
                text("double strike", TextStyle(doubleStrike = true))
                text(", ")
                text("capitalized", TextStyle(capitalized = true))
                text(", ")
                text("small caps", TextStyle(small = true))
                text(", ")
                text("blue", TextStyle(color = WordColor.Blue))
                text(", ")
                text("red", TextStyle(color = WordColor.Red))
                text(", ")
                text("custom green", TextStyle(color = WordColor.Custom("#008000")))
                text(", ")
                text("size 18", TextStyle(size = 18))
            }

            paragraph(
                ParagraphStyle(
                    styleName = Styles.HEADING_2,
                    spacing = ParagraphSpacing(before = 10, after = 4)
                )
            ) {
                text("Heading 2 via Styles.HEADING_2")
            }
            paragraph(ParagraphStyle(styleName = Styles.HEADING_3)) {
                text("Heading 3 via Styles.HEADING_3")
            }
            paragraph(ParagraphStyle(styleName = Styles.QUOTATIONS)) {
                text("Quotation style via Styles.QUOTATIONS")
            }
            paragraph(ParagraphStyle(styleName = Styles.CODE)) {
                text("Preformatted Text style via Styles.CODE")
            }

            paragraph(ParagraphStyle(alignment = Alignment.LEFT)) {
                text("Alignment.LEFT (default/left aligned)")
            }
            paragraph(ParagraphStyle(alignment = Alignment.CENTER)) {
                text("Alignment.CENTER")
            }
            paragraph(ParagraphStyle(alignment = Alignment.RIGHT)) {
                text("Alignment.RIGHT")
            }
            paragraph(ParagraphStyle(alignment = Alignment.JUSTIFIED)) {
                text(
                    "Alignment.JUSTIFIED stretches this longer paragraph across both margins so the spacing between " +
                        "words is adjusted automatically by Word."
                )
            }
            paragraph(ParagraphStyle(alignment = Alignment.DISTRIBUTE)) {
                text("Alignment.DISTRIBUTE")
            }

            paragraph(
                ParagraphStyle(
                    spacing = ParagraphSpacing(before = 12, after = 6, between = 18)
                )
            ) {
                text(
                    "Paragraph spacing: before = 12 pt, after = 6 pt, between = 18 pt (exact line spacing).",
                    breakLine = true
                )
                text("Second line in the same paragraph, created with text(..., breakLine = true).")
            }

            // -----------------------------------------------------------------
            // 2. Images
            // -----------------------------------------------------------------
            heading("2. Images")
            paragraph(ParagraphStyle(alignment = Alignment.CENTER)) {
                val defaultSize = bindImage(imagePath, "Image at default pixel dimensions")
                imageFromFile(defaultSize)
            }
            paragraph(ParagraphStyle(alignment = Alignment.CENTER, spacing = ParagraphSpacing(after = 2))) {
                text("Image at default dimensions (px → EMU conversion is automatic)", TextStyle(italic = true, size = 8))
            }
            paragraph(ParagraphStyle(alignment = Alignment.CENTER)) {
                val widthOnly = bindImage(imagePath, "Width only: 2.5 cm", width = 2.5.fromCmToEMU())
                imageFromFile(widthOnly)
                text("  ")
                val heightOnly = bindImage(imagePath, "Height only: 2 cm", height = 2.0.fromCmToEMU())
                imageFromFile(heightOnly)
                text("  ")
                val explicit = bindImage(
                    imagePath,
                    "Explicit 3 x 2 cm",
                    width = 3.fromCmToEMU(),
                    height = 2.fromCmToEMU()
                )
                imageFromFile(explicit)
                text("  ")
                val reused = bindImage(imagePath, "Reused bound image")
                imageFromFile(reused)
                imageFromFile(reused)
            }
            paragraph(ParagraphStyle(alignment = Alignment.CENTER)) {
                text(
                    "Width-only, height-only, explicit width+height, and one bound image reused twice (unique drawing IDs)",
                    TextStyle(italic = true, size = 8)
                )
            }

            // -----------------------------------------------------------------
            // 3. Tables
            // -----------------------------------------------------------------
            heading("3. Tables")
            paragraph {
                text(
                    "Table with fixed layout, percentage width, double blue borders, styled header row, " +
                        "cell padding/borders, vertical alignment, text direction, cell spanning, and a nested table."
                )
            }
            table(
                TableStyle(
                    layoutType = TableLayout.FIXED,
                    width = TableWidth.Percent(100),
                    borders = TableBorder.All(
                        BorderStyle(type = TableBorderType.DOUBLE, width = 2, color = WordColor.Blue)
                    )
                )
            ) {
                row(
                    RowStyle(
                        headerRow = true,
                        height = RowHeight.AtLeast(24),
                        alignment = Alignment.CENTER,
                        padding = TableWidth.Fixed(2)
                    )
                ) {
                    cell(
                        CellStyle(
                            width = TableWidth.Percent(25),
                            verticalAlign = VerticalAlign.CENTER,
                            noWrap = true
                        )
                    ) {
                        paragraph(ParagraphStyle(alignment = Alignment.CENTER)) {
                            text("Header 1", headerRowStyle)
                        }
                    }
                    cell(CellStyle(width = TableWidth.Percent(25), verticalAlign = VerticalAlign.CENTER)) {
                        paragraph(ParagraphStyle(alignment = Alignment.CENTER)) {
                            text("Header 2", headerRowStyle)
                        }
                    }
                    cell(
                        CellStyle(
                            width = TableWidth.Percent(50),
                            verticalAlign = VerticalAlign.CENTER,
                            textDirection = CellTextDirection.TOP_RIGHT
                        )
                    ) {
                        paragraph(ParagraphStyle(alignment = Alignment.CENTER)) {
                            text("Rotated header (TOP_RIGHT)", headerRowStyle)
                        }
                    }
                }

                row(RowStyle(height = RowHeight.Exact(30), alignment = Alignment.CENTER)) {
                    cell(
                        CellStyle(
                            width = TableWidth.Percent(25),
                            padding = Margins.all(4),
                            verticalAlign = VerticalAlign.CENTER
                        )
                    ) {
                        paragraph { text("Padded cell") }
                    }
                    cell(
                        CellStyle(
                            spannedCells = 2,
                            width = TableWidth.Percent(75),
                            verticalAlign = VerticalAlign.CENTER
                        )
                    ) {
                        paragraph(ParagraphStyle(alignment = Alignment.CENTER)) {
                            text("Spanned 2 cells (VerticalAlign.CENTER)")
                        }
                    }
                }

                row {
                    cell(CellStyle(width = TableWidth.Percent(25), verticalAlign = VerticalAlign.TOP)) {
                        paragraph { text("Nested table:", TextStyle(bold = true, size = 9)) }
                        table(
                            TableStyle(
                                layoutType = TableLayout.FIXED,
                                width = TableWidth.Percent(100),
                                borders = TableBorder.OnlyMargin(
                                    BorderStyle(type = TableBorderType.DOTTED, width = 1, color = WordColor.Custom("70AD47"))
                                )
                            )
                        ) {
                            row(RowStyle(headerRow = true, height = RowHeight.AtLeast(18))) {
                                listInCells(
                                    listOf("Nested A", "Nested B"),
                                    headerRowStyle,
                                    ParagraphStyle(alignment = Alignment.CENTER)
                                )
                            }
                            row {
                                listInCells(listOf("Cell 1", "Cell 2"), TextStyle(size = 9))
                            }
                        }
                    }
                    cell(
                        CellStyle(
                            width = TableWidth.Percent(25),
                            verticalAlign = VerticalAlign.BOTTOM,
                            padding = Margins.all(3),
                            borderStyle = TableBorder.Custom(
                                top = BorderStyle(TableBorderType.DOT_DASH, 2, WordColor.Red),
                                bottom = BorderStyle(TableBorderType.DOTTED, 2, WordColor.Custom("7030A0")),
                                left = BorderStyle(TableBorderType.DASHED, 1, WordColor.Custom("FF7F00")),
                                right = BorderStyle(TableBorderType.SINGLE, 1, WordColor.Custom("70AD47"))
                            ),
                            textDirection = CellTextDirection.TOP_LEFT
                        )
                    ) {
                        paragraph { text("Custom cell borders, padding, bottom vertical alignment.", TextStyle(size = 9)) }
                        paragraph { text("Multiple paragraphs in a cell.", TextStyle(size = 9)) }
                    }
                    cell(CellStyle(width = TableWidth.Percent(50), verticalAlign = VerticalAlign.CENTER)) {
                        paragraph(ParagraphStyle(alignment = Alignment.CENTER)) {
                            imageFromFile(bindImage(imagePath, "Image inside a table cell", width = 2.fromCmToEMU()))
                        }
                        paragraph(ParagraphStyle(alignment = Alignment.CENTER)) {
                            text("Image inside a table cell", TextStyle(italic = true, size = 8))
                        }
                    }
                }

                row(RowStyle(alignment = Alignment.RIGHT, padding = TableWidth.Fixed(1))) {
                    listInCells(
                        listOf("listInCells #1", "listInCells #2", "listInCells #3"),
                        TextStyle(size = 9)
                    )
                }
            }

            paragraph(ParagraphStyle(spacing = ParagraphSpacing(before = 10, after = 4))) {
                text("Custom table borders (all six edge types) and TableBorder.None:", TextStyle(bold = true))
            }
            table(
                TableStyle(
                    layoutType = TableLayout.AUTOFIT,
                    width = TableWidth.PageFit,
                    borders = TableBorder.Custom(
                        top = BorderStyle(TableBorderType.DOUBLE, 2, WordColor.Blue),
                        bottom = BorderStyle(TableBorderType.DASHED, 1, WordColor.Red),
                        left = BorderStyle(TableBorderType.DOTTED, 1, WordColor.Custom("70AD47")),
                        right = BorderStyle(TableBorderType.DOT_DASH, 1, WordColor.Custom("FF7F00")),
                        horizontalEdges = BorderStyle(TableBorderType.SINGLE, 1, WordColor.Custom("7F7F7F")),
                        verticalEdges = BorderStyle(TableBorderType.DOT_DOT_DASH, 1, WordColor.Custom("7030A0"))
                    )
                )
            ) {
                row {
                    listInCells(
                        listOf(
                            "Custom top/bottom/left/right/inside borders",
                            "Border types: DOUBLE, DASHED, DOTTED, DOT_DASH, SINGLE, DOT_DOT_DASH"
                        ),
                        TextStyle(size = 9)
                    )
                }
            }
            table(
                TableStyle(
                    width = TableWidth.Auto,
                    borders = TableBorder.None
                )
            ) {
                row {
                    cell(
                        CellStyle(
                            borderStyle = TableBorder.All(
                                BorderStyle(TableBorderType.SINGLE, 1, WordColor.Custom("70AD47"))
                            ),
                            padding = Margins.all(3)
                        )
                    ) {
                        paragraph { text("TableBorder.None at table level with an explicit cell border", TextStyle(size = 9)) }
                    }
                }
            }

            // -----------------------------------------------------------------
            // 4. Templating
            // -----------------------------------------------------------------
            pageDivider()
            heading("4. Templating")
            paragraph {
                text(
                    "Placeholders, type formatting, map/data-class/JSON inputs, MVEL2 expressions, conditionals, loops, " +
                        "dynamic table rows, literal escaping, and filler values."
                )
            }

            heading("4.1 Values, Maps, Data Classes, JSON, and Formatting", Styles.HEADING_2)
            paragraph {
                text($$"Map placeholder: ${reportTitle} — rendered from fromMap(...).")
            }
            paragraph {
                text($$"Data class: ${user.name}, age ${user.age}, gender ${user.gender.name()}; MVEL2 expression: ${user.name.toUpperCase()}.")
            }
            paragraph {
                text($$"Numbers: default ${quantity}, NumberFormat(\"#,##0.00\") ${price}, raw decimal ${ratio}.")
            }
            paragraph {
                text($$"Currencies: USD ${usd}, EUR ${eur}, RUB ${rub}, CHF ${chf}.")
            }
            paragraph {
                text($$"Dates: LocalDate ${reportDate}, LocalDateTime ${reportDateTime}.")
            }
            paragraph {
                text($$"JSON: order ${orderId}, approved=${approved}, item count ${items.size()}, total ${total}.")
            }
            paragraph(ParagraphStyle(spacing = ParagraphSpacing(before = 4, after = 6))) {
                text($$"Literal escaping: ${escapedValue}")
            }
            paragraph(ParagraphStyle(spacing = ParagraphSpacing(before = 4, after = 6))) {
                text($$"Missing key uses configured filler: ${missingValue}")
            }
            paragraph(ParagraphStyle(spacing = ParagraphSpacing(before = 4, after = 6))) {
                text($$"Simple mergeTemplateStrMap pass: ${simpleMergeValue}")
            }

            heading("4.2 MVEL2 Conditionals and Block Loops", Styles.HEADING_2)
            paragraph { text("@if{approved}") }
            paragraph {
                text(
                    $$"Conditional branch taken: order ${orderId} is approved. Items: ${items.size()}.",
                    TextStyle(color = WordColor.Custom("2E7D32"))
                )
            }
            paragraph { text("@else{}") }
            paragraph { text("Conditional branch: order is not approved.") }
            paragraph { text("@end{}") }
            paragraph { text("@foreach{item : items}") }
            paragraph {
                text(
                    $$"• ${item.sku} — ${item.desc} × ${item.qty} @ ${item.unitPrice} = ${item.qty * item.unitPrice}",
                    TextStyle(size = 10)
                )
            }
            paragraph { text("@end{}") }

            heading("4.3 Dynamic Table Row Loop", Styles.HEADING_2)
            paragraph {
                text(
                    "One template row expands into one row per collection item, keeping header and total rows in place."
                )
            }
            table(
                TableStyle(
                    width = TableWidth.Percent(100),
                    borders = TableBorder.All(BorderStyle(width = 1, color = WordColor.Custom("BFBFBF")))
                )
            ) {
                row(RowStyle(headerRow = true, alignment = Alignment.CENTER)) {
                    listInCells(
                        listOf("SKU", "Description", "Qty", "Unit Price", "Amount"),
                        headerRowStyle,
                        ParagraphStyle(alignment = Alignment.CENTER)
                    )
                }
                row {
                    textInCell($$"@foreach{item : items}${item.sku}")
                    textInCell($$"${item.desc}")
                    textInCell($$"${item.qty}")
                    textInCell($$"${item.unitPrice}")
                    textInCell($$"${item.qty * item.unitPrice}")
                }
                row {
                    cell(CellStyle(spannedCells = 4)) {
                        paragraph(ParagraphStyle(alignment = Alignment.RIGHT)) {
                            text("TOTAL", TextStyle(bold = true))
                        }
                    }
                    cell {
                        paragraph(ParagraphStyle(alignment = Alignment.RIGHT)) {
                            text($$"${total}", TextStyle(bold = true))
                        }
                    }
                }
            }
        }

        footer(ParagraphStyle(alignment = Alignment.CENTER)) {
            paragraph(ParagraphStyle(alignment = Alignment.CENTER)) {
                text("Footer: ", TextStyle(size = 9, italic = true))
                pageNumber("Page #p of #t", TextStyle(size = 9, bold = true))
                text($$"  |  ${reportTitle}", TextStyle(size = 9))
            }
            paragraph(ParagraphStyle(alignment = Alignment.CENTER)) {
                imageFromFile(bindImage(imagePath, "Footer image", width = 1.2.fromCmToEMU()))
            }
        }
    }

    val mapValues = mapOf(
        "reportTitle" to REPORT_TITLE,
        "escapedValue" to """A & B <C> "quotes" and <w:br/> stay literal text""",
        // Intentionally resolves to the same marker first; the simple
        // merge pass below replaces it with the final literal value.
        "simpleMergeValue" to "\${simpleMergeValue}"
    )

    // Advanced template pass: placeholders, MVEL, JSON, formatting, and table loop.
    DocxTemplate(
        templateFilename = templateFile.absolutePath,
        outputFilename = outputFile.absolutePath,
        filler = "N/A"
    ) {
        locale = Locale.US
        fromMap(mapValues)
        "user" to DemoUser("Alex Maryin", 41, Gender.MALE)
        "quantity" to 42
        "price" to 12345.67 with NumberFormat("#,##0.00")
        "ratio" to 3.14159
        "usd" to 1234.5 with CurrencyFormat.USD
        "eur" to 1234.5 with CurrencyFormat.EUR
        "rub" to 1234.5 with CurrencyFormat.RUB
        "chf" to 1234.5 with CurrencyFormat.CHF
        "reportDate" to LocalDate.of(2026, 12, 16) with DateFormat("dd.MM.yyyy")
        "reportDateTime" to LocalDateTime.of(2026, 12, 16, 14, 30) with DateFormat("MMMM dd, yyyy HH:mm")
        fromJsonString(demoJson)
    }

    // Open/edit/save pass: simple string-map merge plus an appended closing section.
    DocxOpen(outputFile.absolutePath) {
        body {
            mergeTemplateStrMap(
                mapOf("simpleMergeValue" to "filled by Body.mergeTemplateStrMap(...) in a second DocxOpen pass")
            )

            pageDivider()
            heading("5. Document Lifecycle & Extraction Helpers")
            paragraph {
                text(
                    "This closing section was appended by reopening the generated document with DocxOpen(...), " +
                        "editing the body, and auto-saving to the same file."
                )
            }
            paragraph {
                text(
                    "Open a generated document with DocxOpen(path, autoSave = false) to inspect it without writing changes; " +
                        "pass a second filename to save an edited copy."
                )
            }
        }
    }

    printSummary(outputFile)
    return outputFile
}

private fun printSummary(outputFile: File) {
    DocxOpen(outputFile.absolutePath, autoSave = false) {
        val pageSize = pageSize()
        val orientation = orientation()
        val header = getHeaderContent().joinToString(" | ") { it.text() }
        val footer = getFooterContent().joinToString(" | ") { it.text() }
        body {
            val paragraphs = getParagraphs()
            val tables = getTables()
            val firstTable = tables.firstOrNull()
            val firstRow = firstTable?.getRows()?.firstOrNull()
            val cellText = firstRow?.getCells()?.firstOrNull()?.getParagraphs()?.firstOrNull()?.text()
            val leftovers = paragraphs.map { it.text() }.filter { it.contains("\${") }
            check(leftovers.isEmpty()) { "Unresolved template placeholders remain: $leftovers" }
            check(cellText == "Header 1") { "Unexpected first table cell: $cellText" }

            println(
                "Verified demo docx: pageSize=$pageSize, orientation=$orientation, " +
                    "bodyParagraphs=${paragraphs.size}, tables=${tables.size}, " +
                    "header=\"$header\", footer=\"$footer\""
            )
        }
    }
}
