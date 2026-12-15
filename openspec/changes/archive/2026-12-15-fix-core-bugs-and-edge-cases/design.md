# Design

## Context

See `proposal.md` for motivation and `specs/` for required behavior. The project is a single-module Kotlin library on docx4j 17.3.8, MVEL2 2.6.0.Final, Kotlin 2.4.0, and kotlinx-serialization-json 1.12.0. The review in `docs/code-review.md` identifies defects across document lifecycle, content builders, headers/footers, images, styles, and templating. The existing `fix-docx4j-17-compatibility` change introduces `P.text()` and keeps direct-run text extraction; this design preserves that contract while adding wrapped-run handling and documentation.

## Goals / Non-Goals

**Goals:**
- Make generated OOXML structurally valid and preserve Word style inheritance.
- Make image IDs, page metadata, headers/footers, and template processing correct on both new and opened documents.
- Prevent invalid DSL nesting at compile time where practical and validate model values eagerly.
- Make template substitution safe for XML special characters and complete across all document parts.
- Make tests isolated, meaningful, and independent of stale generated artifacts.

**Non-Goals:**
- Replacing docx4j or rewriting the underlying OOXML model layer.
- Extracting text from hyperlinks, fields, tracked changes, content controls, or text boxes in `P.text()`; that can be a separate future capability. This change documents the direct-run scope and ensures wrapped direct runs are read.
- Full Word compatibility testing in Microsoft Word UI/CI; validation is through reloaded OOXML structure and text/extent assertions.
- Adding new document formats or rendering/PDF conversion.

## Decisions

### Document-wide image ID allocation
Use a package-scoped allocator that inspects existing `wp:docPr` IDs in main/header/footer parts when first needed and allocates monotonically increasing IDs at insertion time. Keep the allocator internal (for example, an internal registry keyed weakly by `WordprocessingMLPackage` or an equivalent package-level state holder) so multiple `body {}` blocks and header/footer blocks share the same sequence.

- Alternative: a counter on `Body` (`++imagesCount`) fixes only one body instance and still collides with existing documents and reused `WordImage` objects.
- Alternative: scan the package for the maximum ID on every insertion; simpler but O(document size) per image. Initializing once and updating on allocation is preferred.
- Allocate/validate at `imageFromFile` insertion time; binding should capture source bytes/metadata and validate file/format/dimensions early, while insertion assigns the final drawing ID. `WordImage` gets explicit byte-array equality/hashCode.

### Page metadata normalization
Define predefined `PageSize` constants with canonical portrait dimensions and compare dimensions as an unordered pair (min/max) for predefined matches. Add `LEGAL` and `B4JIS` constants. Return `PORTRAIT` when `w:orient` is absent. When `sectPr`/`pgSz`/dimensions are missing, treat the page as default A4 portrait; validate `Custom` dimensions > 0.

- Alternative: include orientation in `PageSize` values; rejected because existing API is size-only and orientation is exposed separately.
- Adding new sealed subclasses (`LEGAL`, `B4JIS`) is a minor source-compatibility consideration for exhaustive `when` matches; document in release notes.

### Header/footer lifecycle and rich content DSL
Introduce a shared internal header/footer manager that resolves existing parts by part name and relationship type from the document package/section references, creates a part only when absent, reuses one relation/reference per type/name, and attaches a new `sectPr` to the document body if the document has none (never rely on `sections.last()` when empty).

Replace the single-paragraph header/footer block with a `HeaderFooterScope` receiver that preserves existing `header { text("...") }` / `footer { pageNumber(...) }` syntax while also exposing `paragraph {}`, `table {}`, and image insertion; repeated blocks append to the same part. Keep the existing named-part constructor/API semantics but make part lookup collision-safe and deterministic.

- Alternative: keep only single-paragraph API and append paragraphs; rejected because it blocks tables/images and leaves rich content unsupported.

### Typed content scopes and conditional trailing paragraphs
Replace the identical loose `ContentProvider`/`ParagraphContent` interfaces with distinct DSL scopes: block-content scopes (body, header/footer, cell), paragraph-content scope (runs/images/fields), row scope (cells only), and table scope (rows only). Mark all public receiver types with `@DocxDsl`. Hide generic `add` from public callers where possible.

Defer table trailing-paragraph insertion to block-scope finalization: when a body or cell block ends with a table, append exactly one empty paragraph; when another block follows, do not add one. This matches OOXML/Word behavior without polluting every table insertion.

### Robust content extraction
Route all content accessors (`Body`, header/footer, table/row/cell helpers, `P.runs()`) through the existing generic unwrapping helper so direct and `JAXBElement`-wrapped elements are handled consistently. Preserve document order and return empty lists for absent parts/content.

### Style models and validation
Make style properties nullable/unset by default so emission only happens for explicitly set values:
- `TextStyle.color` defaults to unset/inherit; remove `align` (paragraph alignment belongs to `ParagraphStyle`).
- `ParagraphStyle.styleName`, `alignment`, and spacing emission are omitted unless explicitly set; an all-null spacing object emits nothing.
- `RowStyle` height/alignment/padding are optional; absent values emit no `trPr` children.
- `CellStyle` width/text-direction/vertical-align are optional; absent values emit no `tcPr` children except explicitly requested properties.
- `TableStyle` layout/width/borders are optional; `TableBorder.None` emits explicit disabled (`nil`) borders for all six edges.

Add constructor validation for widths, percentages, border widths, colors, and page dimensions with descriptive `IllegalArgumentException` messages. Map `ParagraphSpacing.between` to exact line spacing in twips with `lineRule=EXACT`; reading only converts explicit line values back to points and returns nulls when absent/ambiguous. Make `P.alignment()`, `P.spacing()`, and `R.fontSize()` null-safe (`fontSize()` returns `Int?`; alignment maps all `JcEnumeration` values with a documented fallback).

### Page-number token parser and field styling
Replace substring arithmetic with a token scanner that splits the template on `#p` and `#t` into literal/field segments, supports any order/repetition, and rejects non-null templates with no tokens with a clear error. Build styled field content as runs inside `w:fldSimple` (or complex field runs) carrying the same `rPr` as literal text so field results inherit requested styling. Fix `substringBetween` to treat missing delimiters by position rather than blindly adding delimiter lengths.

### Template engine processing
Use a shared part-processing pipeline for main document, headers, footers, and other template-bearing parts:
- Normalize placeholder/loop markers split across runs by walking paragraph text nodes and merging only the runs participating in a marker, preserving unrelated runs, bookmarks, content controls, comments, and revision metadata. Do not call destructive `VariablePrepare.prepare(document)`.
- Apply escaping to substituted values: wrap MVEL output expressions with an XML-escaping helper (or evaluate text placeholders at node level) so literal values are escaped before unmarshalling while template XML remains valid. Verify both string-map and MVEL paths with `&<>"'` and markup-looking values. Values are never reparsed as template expressions.
- Process table row loops in place by index, not remove+append. Expand multiple rows, nested loops, nested tables, and loops in header/footer parts. Layer item variables over the parent dictionary (inner shadows outer) and pass parent data into row evaluation.
- Treat missing collection paths and malformed loop markers as explicit template errors; remove loop rows for empty collections. Compile row templates once per loop definition, not per item.
- Replace `listAtPath` with a path resolver that traverses maps and readable object properties/collections, supporting parent and nested data contexts.
- Normalize JSON with one converter: parse numbers preserving integer/long vs decimal precision (e.g., `JsonPrimitive` content or long/BigDecimal parsing), convert JSON null to the filler consistently, reject invalid JSON immediately with parse details, reject non-object top-level values clearly, and pass `filler` through the JSON merge path.

### Builder assignment ordering and locale determinism
Store the default formatted value immediately when a number/date is assigned and let `with` overwrite it; remove/replace the deferred `pending` commit model so later assignments always win across all builder entry points. Preserve `commitPending()` as a harmless no-op or remove internal usage while keeping API compatible.

Add an explicit formatting locale setting to the template builder (default documented fixed Russian locale unless a caller overrides) and use it for `DecimalFormatSymbols` and `DateTimeFormatter.ofPattern`; keep `CurrencyFormat` rules deterministic from its declared locale/symbols. Remove hard-coded `Locale("ru","RU")` construction inside individual formatters.

### Test and packaging cleanup
Move `Paths` to test sources and use JUnit temporary directories or unique filenames per test. Regenerate fixtures unconditionally per run or store hand-authored fixtures in `src/test/resources`; remove tracked `temp/` artifacts and ignore `temp/`. Change `assertCellsEquals` to perform a real assertion (returning `Unit` or requiring an assertion call), align template fixture generators with expectations, fix `PageDividerTest` to save before reopening, add assertions to image/payment/header tests, and add regression tests for every scenario in `specs/`. Tag/disable `TemplatesPerformanceTests` in normal `test` runs. Remove the accidental Gradle import and `mavenLocal()` from the published build, align README with version/features, and make the serialization JSON dependency `api` if `JsonElement` remains in public signatures (or hide it behind library-specific overloads).

## Risks / Trade-offs

- **MVEL expression escaping**: wrapping expressions textual-AST style may be fragile for expressions containing `}` inside strings; mitigate with parser-aware token scanning and extensive tests for conditionals, loops, nested property access, and markup-looking values.
- **Breaking API changes**: nullable style properties, removed `TextStyle.align`, stricter validation, and richer header/footer scope can break source compatibility for consumers. Mitigate by documenting migration in README/release notes and preserving existing DSL call forms where feasible.
- **MVEL control directives spanning XML**: existing templates rely on MVEL directives crossing paragraph/table boundaries; keep existing directive semantics while restricting escaping to output expressions, and add compatibility fixtures.
- **Header/footer part discovery**: documents may use non-default part names or first/even references; mitigate by resolving through section references and part relationships first, then default new parts, with tests for default/named parts.
- **Template processing across parts**: unmarshalling/marshalling full parts can alter unsupported XML extensions; mitigate by preserving untouched parts, avoiding destructive preparation, and exercising reload round-trips.
- **Page metadata changes**: adding `LEGAL`/`B4JIS` to a sealed class affects exhaustive `when` in consumers; document as minor source-breaking.

## Migration Plan

1. Land model/helper/validation changes and update unit tests; document source-breaking style/API changes in README.
2. Implement document lifecycle, page metadata, typed content scopes, content extraction, and header/footer lifecycle with new regression tests.
3. Implement image validation/unique IDs and template pipeline changes with interoperability fixtures and escaping/loop regression tests.
4. Clean up build/test fixtures and repository artifacts; run full suite and validate scenarios against saved/reopened documents.
5. Rollback is by reverting the change branch; published library behavior changes are isolated to the new version.

## Open Questions

None blocking design. Exact public names for the locale configuration helper and internal allocator implementation can be finalized during implementation without changing required behavior.
