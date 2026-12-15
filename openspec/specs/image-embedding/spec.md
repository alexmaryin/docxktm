# image-embedding Specification

## Purpose

Embed images into document bodies and headers/footers with unique drawing identifiers, validated inputs, predictable aspect-ratio sizing, and value-safe image models.

## Requirements

### Requirement: Drawing identifiers are unique document-wide
Every inserted image SHALL receive a drawing identifier that is unique across the entire document, including across multiple body blocks, headers, footers, and repeated insertions of the same image object.

#### Scenario: Multiple images in one body block
- **WHEN** a caller inserts three images in one body block
- **THEN** the generated document contains three distinct drawing identifiers

#### Scenario: Images across separate body blocks
- **WHEN** a caller inserts an image in one body block and another image in a later body block of the same document
- **THEN** the two images have different drawing identifiers

#### Scenario: Reusing the same image object
- **WHEN** a caller inserts the same bound image object twice in one document
- **THEN** both drawings are present with distinct drawing identifiers

#### Scenario: Image inserted in a header or footer
- **WHEN** a caller inserts images in the body and in a header or footer
- **THEN** all drawing identifiers are unique across the package

### Requirement: Image identifiers are allocated at insertion
Image insertion SHALL allocate the final drawing identifier when the drawing is added to the document rather than relying on a counter that resets with each content block or binding call.

#### Scenario: Binding multiple images before insertion
- **WHEN** a caller binds several images and inserts them in any order
- **THEN** inserted drawings receive unique identifiers regardless of binding order

#### Scenario: Bound image never inserted
- **WHEN** a caller binds an image but does not insert it
- **THEN** no drawing is added to the document and no identifier collision occurs for later inserts

### Requirement: Image inputs are validated before insertion
The library SHALL reject missing files, unreadable or empty image data, unsupported image formats, and images whose dimensions cannot be determined with an explicit error naming the filename, without leaving invalid drawing XML in the document.

#### Scenario: Missing image file
- **WHEN** a caller binds an image from a path that does not exist
- **THEN** an explicit exception identifies the missing file path

#### Scenario: Malformed or unsupported image data
- **WHEN** a caller attempts to insert bytes that are not a readable supported image
- **THEN** an explicit exception names the image source and no invalid drawing is added

#### Scenario: Empty image data
- **WHEN** a caller supplies empty image bytes
- **THEN** insertion fails with an explicit validation error

### Requirement: Image sizing follows EMU and aspect-ratio rules
When explicit dimensions are supplied, they SHALL be interpreted as EMU; when only one dimension is supplied, the other SHALL be computed from the original pixel aspect ratio; when neither is supplied, original pixel dimensions SHALL be converted to EMU. Non-positive dimensions SHALL be rejected.

#### Scenario: Both width and height supplied
- **WHEN** a caller supplies positive width and height in EMU
- **THEN** the generated drawing extent matches those values

#### Scenario: Only width supplied
- **WHEN** a caller supplies only width
- **THEN** height is scaled from the original image aspect ratio and the drawing uses the supplied width

#### Scenario: Only height supplied
- **WHEN** a caller supplies only height
- **THEN** width is scaled from the original image aspect ratio and the drawing uses the supplied height

#### Scenario: No dimensions supplied
- **WHEN** a caller supplies no dimensions
- **THEN** the drawing extent is the original pixel dimensions converted to EMU

#### Scenario: Non-positive dimension supplied
- **WHEN** a caller supplies zero or negative width or height
- **THEN** binding or insertion fails with an explicit validation error

### Requirement: Image metadata values are value-comparable and escaped
Image objects SHALL compare equal when their metadata and byte content are equal, and image filename/description text SHALL be XML-escaped so special characters remain literal metadata.

#### Scenario: Equal image objects
- **WHEN** two image objects have identical filenames, descriptions, IDs, dimensions, and byte contents
- **THEN** they compare equal with matching hash codes

#### Scenario: Special characters in image metadata
- **WHEN** an image filename or description contains `&`, `<`, `>`, or quotes
- **THEN** the saved document opens with the literal characters preserved in the drawing metadata
