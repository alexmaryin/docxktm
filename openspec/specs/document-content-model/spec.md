# document-content-model Specification

## Purpose

Provide a typed document DSL that only permits valid OOXML content nesting and reliably extracts paragraphs, tables, cells, and text from created and opened documents.

## Requirements

### Requirement: Typed content scopes reject invalid nesting
The document DSL SHALL expose distinct scopes for block content, paragraph content, table rows, and table cells so invalid OOXML nesting is rejected before document generation.

#### Scenario: Block content is not accepted inside a paragraph
- **WHEN** a caller attempts to place a paragraph or table inside a paragraph content block
- **THEN** the API rejects that nesting at compile time

#### Scenario: Paragraphs are not accepted directly inside a row
- **WHEN** a caller attempts to place a paragraph directly into a table row instead of a cell
- **THEN** the API rejects that nesting at compile time

#### Scenario: Nested tables are allowed inside cells
- **WHEN** a caller places a table inside a table cell block alongside paragraphs
- **THEN** the document is generated with the nested table and cell paragraphs in order

### Requirement: Valid content scopes remain ergonomic
The DSL SHALL continue to support body paragraphs, tables, rows, cells, nested tables, and header/footer content through their valid scopes, with DSL markers applied to all builder scopes.

#### Scenario: Standard body and table authoring
- **WHEN** a caller builds paragraphs, a table, rows, and cells using the DSL
- **THEN** the generated document reloads with the same paragraphs, table rows, and cell text

### Requirement: Table trailing paragraph is conditional
The library SHALL NOT append an empty paragraph after every table. It SHALL add one empty paragraph only when a table is the final block of the body or a table cell and OOXML structure requires a trailing paragraph.

#### Scenario: Table followed by a paragraph
- **WHEN** a caller adds a table and then adds a paragraph to the same body or cell
- **THEN** no extra blank paragraph is inserted between the table and the following paragraph

#### Scenario: Table at the end of a body
- **WHEN** a caller finishes a body block whose final block is a table
- **THEN** exactly one empty paragraph follows the table

#### Scenario: Table at the end of a cell
- **WHEN** a caller finishes a cell block whose final block is a table
- **THEN** exactly one empty paragraph follows the nested table inside the cell

### Requirement: Body content extraction handles wrappers
The body paragraph and table accessors SHALL return paragraphs and tables in document order regardless of whether elements are direct children or JAXB-wrapped elements.

#### Scenario: Reading created content
- **WHEN** a document is created with paragraphs and tables and reopened
- **THEN** the paragraph and table accessors return all corresponding elements in document order

#### Scenario: Reading mixed direct and wrapped content
- **WHEN** a document contains a mix of direct and JAXB-wrapped paragraph or table elements
- **THEN** the accessors include both forms and do not throw cast exceptions

#### Scenario: Reading an empty document
- **WHEN** a document has no paragraphs or no tables
- **THEN** the corresponding accessor returns an empty list

### Requirement: Header and footer content extraction handles wrappers
Header and footer content accessors SHALL extract paragraphs regardless of direct or JAXB-wrapped representation and SHALL NOT fail when a named part is absent.

#### Scenario: Reading header and footer paragraphs
- **WHEN** header or footer parts are created, saved, reopened, and queried
- **THEN** their paragraphs are returned in document order with their text intact

#### Scenario: Querying an absent header or footer part
- **WHEN** a caller requests content for a header or footer part that does not exist
- **THEN** the accessor returns an empty list

### Requirement: Table element extraction preserves order
Row, cell, paragraph, and nested-table extraction helpers SHALL return only elements of the requested type, in document order, from both direct and wrapped content.

#### Scenario: Extracting rows, cells, and nested tables
- **WHEN** a table containing rows, cells, paragraphs, and nested tables is reopened and queried
- **THEN** each helper returns the matching elements in document order without including unrelated content

### Requirement: Paragraph text extraction includes wrapped runs
Paragraph text extraction SHALL concatenate text from direct paragraph runs and JAXB-wrapped run elements in document order, while ignoring non-text run content such as breaks, tabs, and drawings.

#### Scenario: Wrapped run elements
- **WHEN** a paragraph contains direct runs, wrapped run elements, and wrapped text nodes
- **THEN** the extracted text is the ordered concatenation of all text values

#### Scenario: Non-text run objects
- **WHEN** a run contains breaks, tabs, or drawings alongside text
- **THEN** those objects are ignored and are not represented in the extracted text

#### Scenario: Paragraph without text
- **WHEN** a paragraph contains no text runs
- **THEN** the extracted text is an empty string
