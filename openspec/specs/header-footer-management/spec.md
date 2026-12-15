# header-footer-management Specification

## Purpose

Create, reuse, and populate document headers and footers safely across new and existing documents, including multiple content blocks and named parts.

## Requirements

### Requirement: Header and footer parts are reused
Adding header or footer content to a document SHALL reuse an existing part and relationship for the same header/footer type and name instead of replacing the part or creating duplicate references.

#### Scenario: Adding content twice to the default header
- **WHEN** a caller invokes the header block twice in the same document
- **THEN** both content additions appear in the same header part in order and the section has exactly one default header reference

#### Scenario: Editing an existing document header
- **WHEN** a caller opens a document that already has a default header and adds another header block
- **THEN** existing header content is preserved, the existing header part is reused, and no duplicate default header reference or orphan part is created

#### Scenario: Editing an existing document footer
- **WHEN** a caller opens a document that already has a default footer and appends footer content
- **THEN** existing footer content is preserved and the footer part and relationship are reused

### Requirement: Missing section properties are created and attached
When a document has no section properties or section list, adding a header or footer SHALL create a section properties element and attach it to the document body before adding the reference.

#### Scenario: Adding a header to a document without section properties
- **WHEN** a caller adds a header to a document whose body has no section properties
- **THEN** the operation succeeds without exception, the new section properties are attached to the body, and the header reference is present after reopening

#### Scenario: Adding a footer to a document with an empty section list
- **WHEN** a caller adds a footer to a document whose section model has no sections
- **THEN** the operation succeeds without throwing and the footer reference is attached to a valid body section

### Requirement: Multiple header and footer calls accumulate content
Repeated header or footer blocks for the same part SHALL append content rather than overwrite earlier content.

#### Scenario: Multiple header blocks
- **WHEN** a caller adds two header blocks with different paragraphs
- **THEN** the reopened header contains both paragraphs in insertion order

#### Scenario: Multiple footer blocks
- **WHEN** a caller adds two footer blocks with different paragraphs
- **THEN** the reopened footer contains both paragraphs in insertion order

### Requirement: Header and footer blocks support rich content
Header and footer blocks SHALL support multiple paragraphs, tables, images, and page-number fields through the same valid content scopes used in the document body.

#### Scenario: Header with multiple paragraphs and a table
- **WHEN** a caller adds two paragraphs and a table inside a header block
- **THEN** the reopened header contains the paragraphs and table in order

#### Scenario: Footer with an image and page number
- **WHEN** a caller adds an image and a page-number field inside a footer block
- **THEN** the reopened footer contains a valid image drawing with a document-unique ID and a page-number field

### Requirement: Named header and footer parts do not collide
Header and footer APIs SHALL allow distinct named parts without overwriting unrelated parts or adding duplicate references for the same name.

#### Scenario: Creating distinct named parts
- **WHEN** a caller adds a default header and a separately named header
- **THEN** both parts exist with their own relationships and content and neither overwrites the other
