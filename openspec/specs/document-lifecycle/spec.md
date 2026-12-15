# document-lifecycle Specification

## Purpose

Create, open, and save WordprocessingML documents with reliable file handling, meaningful errors, accurate page metadata, and clean public packaging.

## Requirements

### Requirement: Document creation saves reliably
The library SHALL create parent directories for a new document path when auto-save is enabled, and SHALL NOT write any file when auto-save is disabled.

#### Scenario: Creating a document in a missing nested directory
- **WHEN** a caller creates a new document at `output/nested/report.docx` with auto-save enabled
- **THEN** the parent directories are created and a readable docx file exists at that path

#### Scenario: Creating a document with auto-save disabled
- **WHEN** a caller creates a new document with auto-save disabled
- **THEN** the library does not create or modify the target file on disk

### Requirement: Missing input files fail with a meaningful error
Opening a non-existent path or a directory as a document SHALL fail with an exception whose message names the invalid path and explains the problem.

#### Scenario: Opening a missing document
- **WHEN** a caller opens `missing.docx` that does not exist
- **THEN** the operation fails with an exception whose message mentions `missing.docx` and that the file does not exist

#### Scenario: Opening a directory as a document
- **WHEN** a caller passes a directory path to the open operation
- **THEN** the operation fails with an exception identifying the path as not a file

### Requirement: Save failures preserve destination and cause
When saving a document fails, the library SHALL report the destination path and retain the original failure as the exception cause.

#### Scenario: Saving to an unwritable destination
- **WHEN** saving a document fails because the destination cannot be written
- **THEN** the thrown exception names the destination path and has the original failure as its cause

### Requirement: Page size detection is orientation-independent
The page-size accessor SHALL compare page dimensions independent of orientation, returning a predefined size for matching A4, A5, A3, Letter, Legal, or B4JIS dimensions in either portrait or landscape.

#### Scenario: Recognizing portrait A4
- **WHEN** a document page has width 11907 and height 16839 twips
- **THEN** the page-size accessor returns the predefined A4 size

#### Scenario: Recognizing landscape A4
- **WHEN** a document page has width 16839 and height 11907 twips
- **THEN** the page-size accessor returns the predefined A4 size

#### Scenario: Recognizing Legal and B4JIS pages
- **WHEN** a document page matches Legal or B4JIS dimensions in either orientation
- **THEN** the page-size accessor returns the corresponding predefined page size

#### Scenario: Custom page size preserves dimensions
- **WHEN** a document page has dimensions that match no predefined size
- **THEN** the page-size accessor returns a custom size containing the document's actual width and height

#### Scenario: Invalid custom page size is rejected
- **WHEN** a caller constructs a custom page size with zero or negative width or height
- **THEN** construction fails with an explicit validation error

### Requirement: Orientation detection defaults to portrait
The orientation accessor SHALL return portrait when the page orientation attribute is absent, and SHALL return the explicit orientation when present.

#### Scenario: Page without orientation attribute
- **WHEN** a document's page size has no orientation attribute
- **THEN** the orientation accessor returns portrait

#### Scenario: Explicit landscape page
- **WHEN** a document's page size explicitly specifies landscape
- **THEN** the orientation accessor returns landscape

### Requirement: Missing page metadata is handled without null failures
When a document section or page-size element is missing, metadata accessors SHALL treat the document as default A4 portrait instead of throwing a null-pointer exception.

#### Scenario: Document with missing page-size element
- **WHEN** a document's only section has no page-size element
- **THEN** the page-size accessor returns A4 and the orientation accessor returns portrait

#### Scenario: Document with no section properties
- **WHEN** a document has no section properties at all
- **THEN** metadata accessors return default A4 portrait metadata without throwing

### Requirement: Production artifact has no test-path side effects
Using the production library SHALL NOT create test directories or expose test-only path helpers, and public API types SHALL be available to consumers through the library's published dependencies.

#### Scenario: Library use only affects requested outputs
- **WHEN** a consumer creates a document in a new working directory
- **THEN** no `temp/` or `docxOut/` directories are created automatically

#### Scenario: Consumer compiles against public JSON API
- **WHEN** a consumer project depends only on the published library and calls a public API method that accepts a JSON element
- **THEN** the required JSON types are available on the consumer compile classpath without adding extra dependencies

### Requirement: Build configuration is clean and publishable
The library build SHALL NOT contain unrelated imports or `mavenLocal()` in the published repository resolution, and README usage versions SHALL match the project version.

#### Scenario: Building the published configuration
- **WHEN** the project build script is compiled and parsed
- **THEN** it contains no accidental internal-plugin imports and no `mavenLocal()` repository entry

#### Scenario: Documentation version check
- **WHEN** README installation snippets are compared with the declared project version
- **THEN** the documented version matches the declared version
