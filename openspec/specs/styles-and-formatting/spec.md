# styles-and-formatting Specification

## Purpose

Apply text, paragraph, table, row, and cell styles with predictable inheritance, validation, safe helper extensions, correct spacing semantics, and robust page-number fields.

## Requirements

### Requirement: Unspecified style properties are inherited
Style objects SHALL distinguish unset/inherited properties from explicitly configured values, and the library SHALL omit OOXML properties that were not explicitly requested so Word style inheritance is preserved.

#### Scenario: Default text style
- **WHEN** text is added with the default text style
- **THEN** the generated run does not contain an explicit color property overriding inherited style color

#### Scenario: Default row style
- **WHEN** a table row is created with default row style settings
- **THEN** the row does not emit default height, alignment, or cell-spacing elements

#### Scenario: Default cell style
- **WHEN** a table cell is created with default cell style settings
- **THEN** the cell does not emit default width, text-direction, or vertical-alignment overrides

#### Scenario: Default paragraph style
- **WHEN** a paragraph is created with default paragraph style settings
- **THEN** the paragraph does not emit explicit alignment or empty spacing elements

#### Scenario: Explicit style properties
- **WHEN** a caller explicitly configures color, bold, row height, row alignment, cell padding, paragraph alignment, or paragraph spacing
- **THEN** the corresponding OOXML properties are emitted with the requested values

### Requirement: TextStyle does not expose ignored alignment
Text and run styles SHALL NOT expose an alignment property; paragraph alignment SHALL be controlled through paragraph style configuration.

#### Scenario: Alignment is controlled at paragraph level
- **WHEN** a caller sets paragraph alignment through paragraph style
- **THEN** the generated paragraph has the requested alignment and no per-run alignment property is needed

#### Scenario: Text style alignment is unavailable
- **WHEN** a caller constructs a text style
- **THEN** the text style API does not contain an ignored alignment field

### Requirement: Table border None disables borders explicitly
Applying the `None` table border style SHALL explicitly disable all table edges rather than emitting an empty borders container that may inherit visible borders.

#### Scenario: Table styled with no borders
- **WHEN** a table is created with the `None` border style
- **THEN** the generated table borders explicitly mark top, bottom, left, right, inside-horizontal, and inside-vertical edges as disabled

### Requirement: Style dimensions and colors are validated
Table widths, border widths, and custom colors SHALL be validated when constructed so invalid values fail immediately with a clear error instead of producing invalid OOXML.

#### Scenario: Percentage width out of range
- **WHEN** a caller constructs a percentage table width below 0 or above 100
- **THEN** construction fails with an explicit validation error

#### Scenario: Non-positive fixed width or border width
- **WHEN** a caller constructs a fixed width or border width that is zero or negative
- **THEN** construction fails with an explicit validation error

#### Scenario: Valid custom color
- **WHEN** a caller constructs a custom color from a valid six-digit hexadecimal value
- **THEN** the color is accepted and rendered in OOXML color format

#### Scenario: Invalid custom color
- **WHEN** a caller constructs a custom color from a non-hexadecimal or wrong-length string
- **THEN** construction fails with an explicit validation error

### Requirement: Paragraph spacing helpers are null-safe and round-trip
Spacing helpers SHALL return empty spacing values for paragraphs lacking paragraph or spacing properties, and `between` SHALL represent line spacing in points using an explicit line rule that round-trips correctly.

#### Scenario: Paragraph without paragraph properties
- **WHEN** spacing is read from a paragraph with no paragraph properties or no spacing element
- **THEN** the helper returns empty spacing fields without throwing

#### Scenario: Line spacing round-trip
- **WHEN** a paragraph is configured with line spacing of 16 points
- **THEN** the OOXML line value is 320 twips with an explicit line rule of exact and reading spacing returns 16 points

#### Scenario: Before and after spacing
- **WHEN** before or after spacing in points is configured and later read
- **THEN** the values round-trip in points

### Requirement: Alignment helper handles all values
Paragraph alignment extraction SHALL default to left when no alignment is explicitly set and SHALL NOT throw when encountering any OOXML alignment enumeration value.

#### Scenario: Missing alignment
- **WHEN** a paragraph has no justification property
- **THEN** the alignment helper returns left

#### Scenario: All supported alignment values
- **WHEN** a paragraph has any OOXML justification value including justified, distribute, start, end, or Kashida variants
- **THEN** extraction returns the corresponding alignment value or a documented fallback without throwing

### Requirement: Font-size helper handles inherited sizes
Run font-size extraction SHALL return null when a run has no explicit size property or run properties, rather than throwing a null-pointer exception.

#### Scenario: Run with explicit font size
- **WHEN** a run has a half-point size value of 24
- **THEN** the font-size helper returns 12 points

#### Scenario: Run without explicit font size
- **WHEN** a run has no run properties or no size element
- **THEN** the font-size helper returns null

### Requirement: Page number templates parse tokens safely
Page-number fields SHALL parse `#p` (current page) and `#t` (total pages) tokens in any order and repeat count, preserve surrounding literal text, and reject templates containing neither token with a clear error.

#### Scenario: Canonical template with both tokens
- **WHEN** a caller uses a template such as `page #p of #t`
- **THEN** the output contains literal text and a current-page field and total-pages field in the specified positions

#### Scenario: Template with only current-page token
- **WHEN** a caller uses a template containing `#p` but no `#t`
- **THEN** the surrounding literal text appears once and only a current-page field is inserted

#### Scenario: Template with only total-pages token
- **WHEN** a caller uses a template containing `#t` but no `#p`
- **THEN** the surrounding literal text appears once and only a total-pages field is inserted

#### Scenario: Reordered or repeated tokens
- **WHEN** a template places `#t` before `#p` or repeats a token
- **THEN** fields are emitted at each token position without errors or text corruption

#### Scenario: Template without tokens
- **WHEN** a caller passes a non-null template containing neither `#p` nor `#t`
- **THEN** the operation fails with a clear validation error before modifying the paragraph

#### Scenario: Null template
- **WHEN** a caller passes no template
- **THEN** only a current-page field is inserted

### Requirement: Page number field styling is applied
The requested text style SHALL apply to both literal template text and the generated page-number/total-page field runs.

#### Scenario: Styled page-number field
- **WHEN** a page-number field is inserted with an explicit font size and bold style
- **THEN** both field instructions carry matching run properties so the rendered page number uses the requested styling

### Requirement: Substring-between helper handles missing delimiters
The substring-between helper SHALL NOT drop leading characters when the first delimiter is absent and SHALL treat a closing delimiter before the opening delimiter as absent after the opening delimiter.

#### Scenario: First delimiter missing
- **WHEN** the helper is called on text without the first delimiter
- **THEN** it returns text from the beginning up to the second delimiter or the whole string when the second delimiter is also missing

#### Scenario: Second delimiter before first
- **WHEN** the closing delimiter occurs before the opening delimiter
- **THEN** the helper returns text after the opening delimiter to the end without throwing
