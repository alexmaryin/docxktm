# paragraph-text-extraction Specification

## Purpose
Provides an explicit way to read the text content of a paragraph from a docx4j document so callers and tests do not depend on generated model `toString()` behavior that changes between docx4j versions.

## Requirements

### Requirement: Paragraph text extraction
The library SHALL provide a paragraph text extension that returns the concatenated text of the paragraph's direct runs in document order.

#### Scenario: Multiple runs in one paragraph
- **WHEN** a paragraph contains multiple text runs, including runs split across several `w:t` nodes
- **THEN** the extracted text is the concatenation of each run's text values in document order with no added separators

#### Scenario: Line break in a paragraph
- **WHEN** a paragraph contains two text runs separated by a line-break run element
- **THEN** the extracted text concatenates the text values without inserting a newline character

#### Scenario: Empty paragraph
- **WHEN** a paragraph has no text runs
- **THEN** the extracted text is an empty string

#### Scenario: Non-text run content
- **WHEN** a run contains non-text objects such as breaks, tabs, or drawings
- **THEN** those objects are ignored and only text values contribute to the result

### Requirement: Text node wrapper compatibility
The paragraph text extension SHALL extract text from both direct text objects and JAXB-wrapped text objects in run content.

#### Scenario: Saved and reopened document
- **WHEN** a document is saved and reopened through docx4j and its paragraph is read with the text extension
- **THEN** the paragraph returns its visible run text regardless of whether text nodes are direct children or wrapped elements

### Requirement: docx4j 17 compatibility
The library SHALL extract paragraph text without relying on the removed paragraph `toString()` text method or on deprecated docx4j text utilities.

#### Scenario: Reading paragraphs under docx4j 17.3.8
- **WHEN** the test suite runs against `org.docx4j:docx4j-JAXB-ReferenceImpl:17.3.8`
- **THEN** paragraph, header/footer, table, and template text assertions compare against extracted paragraph text and all tests pass
