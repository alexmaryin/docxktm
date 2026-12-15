# templating Specification

## Purpose

Populate docx templates from string maps, typed objects, and JSON with safe literal substitution, comprehensive document coverage, scoped loops, reliable row expansion, deterministic formatting, and non-destructive processing.

## Requirements

### Requirement: Substituted values are XML-escaped literal text
Both simple string-map replacement and MVEL/object/JSON replacement SHALL treat substituted values as literal text, XML-escaping special characters and never re-parsing inserted values as XML markup or template expressions.

#### Scenario: XML special characters in replacement values
- **WHEN** a replacement value contains `&`, `<`, `>`, or quotes
- **THEN** the saved document opens successfully and displays the exact literal characters in the text

#### Scenario: Markup-like replacement value
- **WHEN** a replacement value contains text that looks like OOXML markup
- **THEN** it appears as literal text and does not create document elements

#### Scenario: Placeholder-like replacement value
- **WHEN** a replacement value contains another placeholder expression such as `${other}`
- **THEN** the inserted text remains literal `${other}` and is not evaluated in a second pass

#### Scenario: Escaping in simple string-map replacement
- **WHEN** a value with `&` or `<` is supplied to the simple string-map replacement path
- **THEN** the resulting document is valid and preserves the literal value

### Requirement: Templating covers the full document package
Template replacement SHALL process placeholders and loops in the main body, headers, footers, tables, nested tables, and text boxes rather than only the main document body.

#### Scenario: Placeholder in header and footer
- **WHEN** a template contains placeholders in its header and footer
- **THEN** both placeholders are replaced with the supplied values

#### Scenario: Placeholder in a nested table cell
- **WHEN** a template contains a placeholder inside a table nested in a cell
- **THEN** the placeholder is replaced with the supplied value

#### Scenario: Body and header processed in one call
- **WHEN** a caller invokes templating once on a document with placeholders in body and header
- **THEN** both locations are populated without requiring separate calls

### Requirement: Table loop rows expand in place
Expanding a table loop row SHALL insert generated rows at the original row position, preserving rows before and after the loop row and the collection's item order.

#### Scenario: Loop row between header and total rows
- **WHEN** a table has a header row, a loop row, and a total row
- **THEN** expanded rows appear between the header and total rows in item order

#### Scenario: Empty collection
- **WHEN** the loop collection is empty
- **THEN** the loop row is removed and surrounding rows remain in their original order

#### Scenario: Missing collection path
- **WHEN** the loop references a collection path that is not present in the data
- **THEN** templating fails with an explicit error naming the missing path instead of leaving raw loop markers

#### Scenario: Malformed loop definition
- **WHEN** a loop marker has a missing or malformed variable/collection definition
- **THEN** templating fails with a clear error describing the invalid marker

### Requirement: Multiple and nested table loops are supported
Templating SHALL process multiple independent loop rows in the same table, nested loops, and loops inside nested tables and headers/footers in document order.

#### Scenario: Multiple independent loop rows
- **WHEN** a table contains two different loop rows for two collections
- **THEN** each loop expands in its original position using its own collection

#### Scenario: Nested loops
- **WHEN** a row loop contains an inner loop over a collection belonging to the current outer item
- **THEN** rows expand for every outer item and its inner items with correct scoping

#### Scenario: Loop in a nested table
- **WHEN** a table cell contains a nested table with a loop row
- **THEN** the nested table loop expands in place

#### Scenario: Loop in a header or footer
- **WHEN** a header or footer contains a table with a loop row
- **THEN** the loop expands in the header or footer part

### Requirement: Loop context includes parent variables
Loop evaluation SHALL provide the current item variables layered over the parent data context, with inner loop variables shadowing outer variables of the same name.

#### Scenario: Parent variable referenced inside a loop
- **WHEN** a loop row references an item property and a top-level variable from outside the collection
- **THEN** both resolve to their supplied values

#### Scenario: Inner loop shadows outer variable
- **WHEN** an inner loop defines an item variable with the same name as an outer loop variable
- **THEN** the inner body uses the inner item while the outer variable remains available under its original scope outside the inner loop

#### Scenario: Missing key inside a loop
- **WHEN** a loop template references an absent value
- **THEN** the configured filler value is used

### Requirement: Markers split across runs are recognized
Placeholder and loop markers that Word split across multiple adjacent runs SHALL still be recognized and replaced while preserving surrounding text and run formatting.

#### Scenario: Placeholder split across runs
- **WHEN** a template placeholder is distributed across two or more text runs in a paragraph
- **THEN** templating replaces the complete placeholder as if it were contiguous

#### Scenario: Loop marker split across runs
- **WHEN** a table loop marker is split across runs in a cell
- **THEN** the loop is recognized and expanded correctly

#### Scenario: Unrelated formatting preserved
- **WHEN** runs containing a split placeholder have surrounding styled text
- **THEN** replacement does not remove unrelated paragraphs, tables, or formatting outside the marker

### Requirement: Template preparation is non-destructive
Templating SHALL NOT remove unrelated document content such as bookmarks, content controls, comments, revision metadata, or other parts when preparing text for replacement.

#### Scenario: Bookmark and content control preservation
- **WHEN** a template contains bookmarks or content controls outside replaced placeholders
- **THEN** those bookmarks and content controls remain present in the output document

#### Scenario: Comments and other parts preservation
- **WHEN** a template containing comments, footnotes, or headers/footers is populated
- **THEN** those parts remain present and valid after processing

### Requirement: JSON input is validated with typed values
JSON template input SHALL reject invalid JSON and non-object top-level values with clear errors, preserve distinction between integer and decimal numbers, handle nested structures, and apply the configured filler for null or missing values.

#### Scenario: Invalid JSON string
- **WHEN** a caller supplies malformed JSON text
- **THEN** the operation fails immediately with a parse error describing the invalid input rather than silently falling back to null

#### Scenario: Non-object top-level JSON
- **WHEN** a caller supplies a top-level JSON array, scalar, or null
- **THEN** the operation fails with a clear error that a JSON object is required

#### Scenario: JSON integer values
- **WHEN** JSON contains integer values such as `30`, `1`, or a large identifier
- **THEN** templates render them without a trailing `.0` and without precision loss for values within 64-bit integer range

#### Scenario: JSON decimal values
- **WHEN** JSON contains decimal values such as `119.99`
- **THEN** templates render the decimal value with its precision preserved

#### Scenario: JSON null and missing values
- **WHEN** JSON contains a null value or omits a placeholder key
- **THEN** the configured filler is rendered consistently

#### Scenario: Filler applied to JSON templates
- **WHEN** a caller configures a non-empty filler and populates a JSON template
- **THEN** missing or null JSON values render the configured filler instead of an empty default

### Requirement: Builder assignments are order-sensitive
Template builder assignments SHALL follow call order so the last value assigned to a key wins across unformatted numbers, formatted numbers, dates, strings, maps, and JSON inputs.

#### Scenario: Numeric value overridden by string value
- **WHEN** a caller assigns a number to a key and later assigns a string to the same key
- **THEN** the string value is used in the output

#### Scenario: Formatted number overridden by map value
- **WHEN** a caller assigns a formatted number and later supplies the same key through a map
- **THEN** the later map value is used in the output

#### Scenario: Pending number default formatting
- **WHEN** a caller assigns a number without an explicit format
- **THEN** the default number formatting is applied without overriding later assignments

#### Scenario: Formatted number and date chains
- **WHEN** a caller applies a number format, currency format, or date format to a pending value
- **THEN** the formatted value is used and the pending entry is not committed again later

### Requirement: Formatting is locale-deterministic and configurable
Number, currency, and date formatting SHALL use an explicit documented locale/symbol configuration independent of the JVM default locale, and callers SHALL be able to configure the formatting locale.

#### Scenario: Same output under different JVM locales
- **WHEN** the same template is formatted with numeric, currency, and date values under two different JVM default locales
- **THEN** the rendered output is identical

#### Scenario: Explicit locale configuration
- **WHEN** a caller configures an English or Russian formatting locale
- **THEN** decimal/grouping separators and month names follow the configured locale

#### Scenario: Currency formatting locale
- **WHEN** a caller formats a value with a currency format
- **THEN** the symbol, decimal separator, and grouping are applied deterministically according to the configured currency/locale rules
