# DocxKtm

[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](https://opensource.org/licenses/Apache-2.0) [![Maven Central](https://img.shields.io/maven-central/v/io.github.alexmaryin/docxktm)](https://search.maven.org/search?q=g:io.github.alexmaryin%20AND%20a:docxktm) ![Kotlin](https://img.shields.io/badge/Kotlin-2.4.0-7F52FF.svg?logo=kotlin) [![Changelog](https://img.shields.io/badge/Changelog-1.3.6-orange)](CHANGELOG.md)

`DocxKtm` is a powerful and intuitive Kotlin DSL (Domain-Specific Language) for creating and manipulating Microsoft Word `.docx` files. Built as a wrapper around the robust `docx4j` Java library, `DocxKtm` simplifies document generation by providing a clean, readable, and expressive API, allowing you to define complex documents with idiomatic Kotlin code.

Whether you need to generate reports, invoices, or any other structured document, `DocxKtm` streamlines the process, freeing you from the verbosity of the underlying XML and Java APIs.

> **Upgrading from 1.3.4 or earlier?** Migration steps and breaking changes are documented in the [DocxKtm Changelog — Migration issues](CHANGELOG.md#migration-notes).

## Features

*   **Fluent Kotlin DSL:** A declarative, easy-to-read API for building documents.
*   **Document Creation & Editing:** Create new documents from scratch or open and modify existing ones.
*   **Rich Content:** Easily add and style paragraphs, text, tables, images, headers, and footers.
*   **Powerful Templating:**
    *   XML-safe key-value placeholder replacement (`${variable}`) across body, headers, footers, tables, and nested content.
    *   Advanced type-safe templating for classes, numbers, dates, and currencies with custom formatting based on `MVEL2` evaluations.
    *   **Rich `MVEL2` syntax support** for complex expressions, conditional logic, and loops within templates, including nested and table-row loops.
    *   **Dynamic table population** from collections of objects or JSON arrays, preserving row order and scoped loop variables.
    *   Literal values are XML-escaped and never re-evaluated as markup or template expressions.
*   **Comprehensive Styling:** Apply styles to text, paragraphs, tables, rows, and cells with inheritance-friendly optional properties, eager validation, and explicit border handling.
*   **Document Safety:** Document-wide unique image IDs, reliable header/footer reuse, descriptive file/JSON/validation errors, and editable content helpers such as `P.text()`.
*   **Full `docx4j` Access:** Drop down to the underlying `docx4j` API for advanced or unsupported features.

## Installation

Add the library to your project's dependencies.

#### Gradle (Kotlin DSL)

```kotlin
// build.gradle.kts
repositories {
    mavenCentral()
}

dependencies {
    implementation("io.github.alexmaryin:docxktm:1.3.6") // Replace with the latest version
}
```

#### Maven

```xml
<!-- pom.xml -->
<dependency>
    <groupId>io.github.alexmaryin</groupId>
    <artifactId>docxktm</artifactId>
    <version>1.3.6</version> <!-- Replace with the latest version -->
</dependency>
```

## Getting Started

### Creating a New Document

Use the `DocxNew` function to create a new document from scratch. The `body` block is the entry point for adding content.

```kotlin
fun main() {
    DocxNew("output/hello_world.docx") {
        body {
            paragraph {
                text("Hello, DocxKtm!")
            }
        }
    }
}
```

### Opening and Modifying an Existing Document

Use `DocxOpen` to load an existing `.docx` file, modify it, and save the changes to a new file (or overwrite the original).

```kotlin
fun main() {
    DocxOpen("input.docx", "modified.docx") {
        body {
            paragraph(ParagraphStyle(styleName = Styles.TITLE)) {
                text("This is a new title added to the document.")
            }
        }
    }
}
```

## DSL Reference

### Paragraphs and Text

The core of any document is its text. `DocxKtm` provides a simple way to add paragraphs and styled text runs.

```kotlin
// ... inside body { ... }
paragraph(ParagraphStyle(styleName = Styles.TITLE, alignment = Alignment.CENTER)) {
    text("Main Title")
}

paragraph(ParagraphStyle(spacing = ParagraphSpacing(before = 12, after = 24))) {
    text("This is the first run of text. ")
    text(
        "This is a second run, but bold and blue.",
        style = TextStyle(bold = true, color = WordColor.Blue)
    )
}

paragraph {
    text("This is the first line.", breakLine = true)
    text("This is the second line in the same paragraph.")
}
```

### Content Scopes

The DSL uses typed scopes to prevent invalid OOXML nesting:
- Block scopes (`body`, `header`, `footer`, table `cell`) accept `paragraph {}` and `table {}`.
- Paragraph scopes accept `text(...)`, `imageFromFile(...)`, and `pageNumber(...)`.
- Rows accept cells (`cell {}`) or the convenience methods `textInCell(...)` / `listInCells(...)`.

A single trailing empty paragraph is added automatically only when a table ends a body or table cell.

### Tables

Create complex tables with full control over styling for the table, rows, and cells. Style properties are optional: omitted properties inherit table/Word defaults instead of emitting overrides. `TableBorder.None` writes explicit disabled borders for all edges. Invalid widths, percentages, border widths, or colors fail fast with an explicit validation error.

```kotlin
// ... inside body { ... }
table(
    TableStyle(
        width = TableWidth.PageFit,
        borders = TableBorder.All(BorderStyle(type = TableBorderType.SINGLE, width = 1))
    )
) {
    // Header Row
    row(RowStyle(headerRow = true, height = RowHeight.AtLeast(20))) {
        cell(CellStyle(width = TableWidth.Percent(30))) {
            paragraph { text("Header 1", style = headerRowStyle) }
        }
        cell(CellStyle(width = TableWidth.Percent(70))) {
            paragraph { text("Header 2", style = headerRowStyle) }
        }
    }

    // Data Row
    row {
        textInCell("Data 1.1")
        textInCell("Data 1.2")
    }
    
    // Data row with simplified syntax for cells
    row {
        listInCells(List(3) { "Data 2.${it + 1}" })
    }

    // Row with spanned cells
    row {
        cell(CellStyle(spannedCells = 2, verticalAlign = VerticalAlign.CENTER)) {
            paragraph(ParagraphStyle(alignment = Alignment.CENTER)) {
                text("This cell spans two columns.")
            }
        }
    }
}
```

### Images

Embed images from files and control their size and placement. Image files are validated eagerly (missing/empty/unsupported/malformed files and non-positive dimensions fail with a clear message), drawing IDs are allocated uniquely across the whole document (including multiple body blocks and headers/footers), and reusing the same bound image still produces distinct drawing IDs.

```kotlin
// ... inside body { ... }
paragraph(ParagraphStyle(alignment = Alignment.CENTER)) {
    // Bind the image first to make it available to the document
    val image = bindImage(
        filename = "path/to/your/image.png",
        description = "My awesome image"
    )
    imageFromFile(image)
}

paragraph {
    // You can also specify a size (in EMU - English Metric Units)
    val sizedImage = bindImage(
        filename = "path/to/your/image.png",
        width = 5.fromCmToEMU(), // Set width to 5cm, height will be scaled
        height = 3.fromCmToEMU() // Or set both width and height
    )
    imageFromFile(sizedImage)
}
```

### Headers and Footers

Add headers and footers to your document, including dynamic page numbers and rich content. Repeated `header {}` / `footer {}` blocks append to the same part, and existing parts/relationships are reused when editing an opened document. You can mix direct text/page-number calls with multiple `paragraph {}` / `table {}` blocks, images, and named parts.

```kotlin
// ... inside DocxNew { ... }
header(ParagraphStyle(alignment = Alignment.CENTER)) {
    text("My Document Header")
}

body {
    // ... main document content
}

footer(ParagraphStyle(alignment = Alignment.RIGHT)) {
    text("Page ")
    // #p is replaced by the current page number
    // #t is replaced by the total number of pages
    pageNumber("page #p of #t")
}

// Rich header/footer content and repeated calls
header {
    paragraph { text("Section header") }
    table { row { textInCell("Header cell") } }
}
footer {
    imageFromFile(bindImage("path/to/logo.png"))
    pageNumber("Total pages: #t")
}
```

Page-number templates support `#p` and `#t` in any order and may repeat them. A non-null template without either token is rejected with a validation error (previously it could duplicate text). Omitting the template inserts only the current-page field; requested text style is applied to both literal text and field runs. Named parts can be supplied with `header(name = "/word/header_custom.xml") {}`.

Header/footer text extraction helpers (`getHeaderContent`, `getFooterContent`) return direct and JAXB-wrapped paragraphs in document order. Paragraph text can be read with `P.text()`; it concatenates direct runs only (further extraction helpers exist for tables, rows, cells, nested tables, and their text).


## Simple Templating

`DocxKtm` supports simple templating with placeholders in the format `${placeholder}`. It uses the library's own XML-safe replacement over the document parts, so values are inserted as literal text (including `&`, `<`, `>`, quotes, markup-looking text, and `${...}` sequences) and missing keys use the optional filler:

```kotlin
// ... inside body { ... }
    val replacementsMap = mapOf("name" to "Alex", "age" to "41")
    mergeTemplateStrMap(replacementsMap, filler = "")
```

Headers, footers, tables, and placeholders split across Word runs are handled as well. See `src/test/kotlin/templates/TemplatesPerformanceTests.kt` for the opt-in performance benchmark (`./gradlew performanceTest`); it is excluded from the normal test task.

## Advanced templating

`DocxKtm` ships with a powerful, type-safe templating engine.  
Design your `.docx` file once, drop `${placeholders}` anywhere (body, header, footer, table cell, nested table, text box, etc.) and populate them at runtime with a single Kotlin DSL block. Substituted values are XML-escaped literal text and are never re-evaluated as template expressions or markup.

---

### 1. Quick start

```kotlin
DocxTemplate(
    templateFilename = "template.docx",
    outputFilename  = "output.docx",
    filler          = "n/a"          // default = empty string
) {
    "name" to "John Doe"
}
```

---

### 2. Supported value types

| Type                     | Example                                                                | Notes                        |
|--------------------------|------------------------------------------------------------------------|------------------------------|
| **Text**                 | `"title" to "Invoice #12"`                                             |                              |
| **Numbers**              | `"qty" to 42`                                                          |                              |
| **Custom number format** | `"total" to 12345.67 with NumberFormat("#,##0.00")`                    | Any `DecimalFormat` pattern  |
| **Currency**             | `"price" to 99.99 with CurrencyFormat.USD`                             | Built-in: USD, EUR, RUB, CHF |
| **Date**                 | `"shipDate" to LocalDate.now() with DateFormat("dd.MM.yyyy")`          |                              |
| **Date-time**            | `"created" to LocalDateTime.now() with DateFormat("dd.MM.yyyy HH:mm")` |                              |

Number and date formatting use a deterministic default locale (`ru-RU`); override it inside the block with `locale = Locale.US` (or any locale) for OS-independent output. Assignments are applied in call order, so the last value assigned to a key wins across direct values, formatted values, maps, and JSON inputs.

JSON input preserves exact integer/decimal precision (integers render without `.0`), rejects malformed JSON and non-object top-level values immediately, and maps JSON `null` or missing values to the configured filler. Invalid loop collections and malformed loop markers fail with explicit errors instead of leaving raw markers in the document.

---

### 3. Bulk replacements

#### 3.1 From a `Map<String,Any>`

```kotlin
// Build the map outside the builder block: inside the block, `to` is the
// template-assignment DSL operator.
val data = mapOf(
    "customer" to "Alice",
    "age" to 30,
    "items" to listOf(1, 2, 3)
)
DocxTemplate("tpl.docx", "out.docx") {
    fromMap(data)
}
```

#### 3.2 From a data class

```kotlin
data class User(val name: String, val age: Int, val gender: Gender)

val user = User("Alex", 41, Gender.MALE)
"user" to user   // template: ${user.name}, ${user.age}, ${user.gender.name()}
```

#### 3.3 From JSON (String or JsonElement)

```kotlin
val json = """
{
  "order": {
    "id": 123,
    "customer": "Me",
    "items": [
      { "name": "Keyboard", "price": 119.99 },
      { "name": "Mouse",   "price":  49.99 }
    ]
  }
}
"""

fromJsonString(json)   // or fromJson(Json.parseToJsonElement(json))
```

---

### 4. Mix & match

All builders can live together in the same block:

```kotlin
val regionalData = mapOf("region" to "EMEA", "manager" to "Bo")
DocxTemplate("tpl.docx", "out.docx") {
    "reportTitle" to "Q2 Sales"
    "total" to 9876.5 with CurrencyFormat.EUR
    fromMap(regionalData)
    fromJsonString("""{"note":"Approved by CFO"}""")
}
```

---

### 5. Tips for your template.docx

* Use `${simpleKey}` for top-level values.
* Use `${object.field}` for nested properties (map keys or data-class members).
* For enums write `${user.gender.name()}`.
* Placeholders and loops inside body, tables, nested tables, headers, footers, and text boxes are all supported.
* Placeholders and loop markers split across Word runs are recognized.
* Missing keys render as the `filler` string (default: empty); JSON nulls use the same filler.
* Values are literal: markup-looking text such as `<w:br/>` or `${other}` is displayed as-is, not interpreted.
* To preserve existing template processing, bookmarks, content controls, comments, and unrelated package parts are not removed.

---

### MVEL2 Expression Language

Take full control of your templates with the MVEL2 expression language. This allows for complex logic, transformations, and data manipulation directly within your `.docx` template.

**Template file `mvel_template.docx`:**
```
> Customer: ${customer.name.toUpperCase()}
> 
> @if{customer.orders != empty}
>   Recent Orders:
>   @foreach{order : customer.orders}
>     - Order #${order.id} - Amount: ${order.amount}
>   @end{}
> @else{}
>   No recent orders.
> @end{}
```

**Kotlin code:**

```kotlin
data class Customer(val name: String, val orders: List<Order>)
data class Order(val id: Int, val amount: Double)

fun generateMvelReport() {
    val customer = Customer(
        name = "John Doe",
        orders = listOf(Order(1, 120.50), Order(2, 75.00))
    )

    DocxTemplate("mvel_template.docx", "mvel_report.docx") {
        "customer" to customer
    }
}
```

### Dynamic Table Population

Populate tables dynamically from a list of objects or a JSON string. `DocxKtm` automatically creates new rows for each item in the collection.

#### From a Collection of Objects

Define a table with a single data row and use the `@foreach{item : collection_name}` syntax in the first cell of that row. Loop rows expand in place, keeping header/footer rows around them in order; empty collections remove the loop row, and missing collections fail explicitly. Parent/top-level variables remain available inside loops, and inner loops can reference properties of the current outer item. Multiple independent loop rows and nested loops are supported, including loops in nested tables and headers/footers.

**Template file `table_template.docx`:**

| Product Name                                   | Quantity              | Price              |
|------------------------------------------------|-----------------------|--------------------|
| `@foreach{product : products}${product.name}` | `${product.quantity}` | `${product.price}` |

**Kotlin code:**

```kotlin
data class Product(val name: String, val quantity: Int, val price: Double)

fun generateProductTable() {
    val products = listOf(
        Product("Laptop", 1, 1200.00),
        Product("Mouse", 2, 25.50),
        Product("Keyboard", 1, 75.00)
    )

    DocxTemplate("table_template.docx", "product_table.docx") {
        "products" to products
    }
}
```

## Migration & Changelog

For breaking changes, migration steps, resolved bugs, and dependency updates in this release, see the dedicated **[Changelog and Migration Guide](CHANGELOG.md)** — in particular **[Migration notes for 1.3.5](CHANGELOG.md#migration-notes)** (removed `TextStyle.align`, inherited style defaults, page-number template validation, header/footer reuse, XML-safe templating, JSON/loop behavior, and locale configuration).

## Examples

You may find much more detailed samples for using DocxKtm in tests sources `src/test/kotlin`

### Full-feature demo

Run the demo task to generate a single document containing as many DocxKtm features as possible (styles, images, tables, headers/footers, page numbers, simple and advanced templating, JSON/MVEL2, dynamic table rows, formatting, and document editing):

```bash
./gradlew demo
```

The document is saved to `demo/all-features-demo.docx` in the project directory. You can also run `io.github.alexmaryin.docxktm.demo.AllFeaturesDemoKt` from an IDE, optionally passing a custom output path as the first argument.

## Contributing

Contributions are welcome! Please feel free to submit a pull request or create an issue for bugs, questions, or feature requests.

1.  Fork the repository.
2.  Create a new feature branch (`git checkout -b feature/your-feature`).
3.  Commit your changes (`git commit -am 'Add some feature'`).
4.  Push to the branch (`git push origin feature/your-feature`).
5.  Create a new Pull Request.

## License

Copyright 2025 Alex Maryin

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

   [http://www.apache.org/licenses/LICENSE-2.0](http://www.apache.org/licenses/LICENSE-2.0)

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
