# Changelog

All notable changes to DocxKtm are documented in this file.

## [1.3.6] - 2026-12-16

Patch release with a header/footer image relationship fix and a full-feature demo generator.

### Added

- Full-feature demo document generator (`AllFeaturesDemo`) and `./gradlew demo` task, producing `demo/all-features-demo.docx` with styles, images, tables, headers/footers, page numbers, templating, MVEL2/JSON, dynamic table rows, and document editing.

### Fixed

- Images inserted into headers or footers were attached to the main document part instead of the header/footer part relationships. This could make LibreOffice display broken header/footer images as red fallback text containing the image path on every page. Images now use the correct source-part relationships, including inside header/footer tables, and drawing names use the base filename instead of a full local path.
- Added a regression test ensuring body, header, and footer images each have relationships on their own document part.

## [1.3.5] - 2026-12-15

This release includes the docx4j 17 compatibility work and the core bug-fix/edge-case hardening change.

### Added

- `P.text()` extension for explicit paragraph text extraction without relying on generated docx4j `toString()` behavior.
- Typed DSL content scopes (`BlockContent`, `ParagraphContent`, `RowContent`, `@DocxDsl`) to prevent invalid OOXML nesting.
- Rich header/footer content scopes supporting multiple paragraphs, tables, images, page-number fields, repeated blocks, and named parts.
- `PageSize.Legal` and `PageSize.B4JIS`, orientation-independent page-size matching, and `PageSize.Custom` validation.
- Document-wide image ID allocation (`ImageIdAllocator`) with insertion-time IDs across body, header, footer, and opened documents.
- Eager image validation for missing, unreadable, empty, malformed, unsupported, and non-positive-dimension image inputs.
- Content extraction helpers handling direct and JAXB-wrapped paragraphs, tables, rows, cells, nested tables, and run elements.
- Deterministic, configurable template formatting locale via `DocxTemplateBuilder.locale` (default `ru-RU`).
- Non-destructive template run normalization and safe literal substitution across body, headers, footers, nested tables, and text boxes.
- In-place table row loop expansion with multiple/nested loops, parent-variable scoping, empty-collection handling, and explicit missing/malformed loop errors.
- JSON precision preservation (integers/decimals), JSON null/filler handling, and immediate invalid/non-object JSON errors.
- Optional `filler` parameter for `mergeTemplateStrMap` and consistent missing-key filler behavior.
- Migration-focused KDoc comments on affected helpers/models and this changelog.
- Opt-in performance benchmark task: `./gradlew performanceTest`.

### Changed

- Style properties are now explicitly optional/inherited by default; only configured properties are emitted.
  - `TextStyle.color` defaults to `null` (inherit) instead of forcing black.
  - Default paragraph, row, cell, and table styles no longer emit unwanted `jc`, `spacing`, `trHeight`, `tblCellSpacing`, `tcW`, `textDirection`, or `vAlign` overrides.
  - `TableBorder.None` emits explicit `nil` borders for all six edges.
- `DocxNew` creates missing parent directories when auto-saving and leaves the filesystem untouched when `autoSave = false`.
- `DocxOpen` reports missing files and directory paths with meaningful exceptions; save failures include destination path and original cause.
- Header/footer blocks reuse existing parts/relationships and append on repeated calls instead of overwriting or duplicating references.
- Page-number templates support `#p`/`#t` in any order and repetition; field runs receive the requested text style.
- Paragraph `between` spacing uses exact line spacing (`lineRule=EXACT`) and round-trips in points; spacing/alignment/font-size helpers are null-safe.
- Templating values are XML-escaped literal text and are never re-evaluated as XML markup or template expressions.
- Table loop rows expand in original position; loop context layers item variables over parent data (inner loops shadow outer names).
- Template builder assignments are applied immediately in call order; later assignments win across values, maps, and JSON.
- JSON integers render without a trailing `.0`; decimals preserve precision; JSON null uses the configured filler.
- Kotlin updated to `2.4.0`, docx4j to `17.3.8`, MVEL2 to `2.6.0.Final`, and kotlinx-serialization-json to `1.12.0`.
- Tests use isolated temporary workspaces and regenerated fixtures; tracked `temp/` test artifacts were removed and ignored.
- Kotlinx serialization JSON is exposed as an `api` dependency for public `JsonElement` APIs; accidental Gradle state and `mavenLocal()` were removed.

### Fixed

- Image drawing IDs were always `1`; IDs are now unique per document and allocated at insertion time.
- Page size constants stored landscape dimensions and failed for portrait documents; predefined sizes now match both orientations and missing metadata defaults to A4 portrait.
- Page-number templates could duplicate text or drop characters for missing/reordered `#p`/`#t` tokens and in `substringBetween`.
- Headers/footers could overwrite existing parts or duplicate references when called repeatedly or when editing opened documents.
- `ContentProvider.table()` unconditionally appended empty paragraphs; trailing paragraphs are now added only when a table ends a body or table cell.
- `Cell` contained a stray no-op property access.
- `P.spacing()`, `P.alignment()`, and `R.fontSize()` could throw on missing or inherited properties.
- Template replacement values containing `&`, `<`, `>`, quotes, markup-like text, or `${...}` could break XML or be re-evaluated.
- Template loops could move rows to the end of tables, lose parent variables, leave raw markers for missing collections, or fail on markers split across Word runs.
- `VariablePrepare` could remove bookmarks/content controls while preparing templates; preparation is now non-destructive.
- Invalid JSON was silently converted to null and JSON filler was ignored; both are corrected.
- Template formatting depended on the JVM default locale and hard-coded per-formatter locales.
- Table-cell assertions were silently ignored and tests depended on stale tracked template files or test execution order.

### Migration notes

#### Styles and formatting

- `TextStyle.align` was removed because it had no effect. Use `ParagraphStyle(alignment = Alignment.CENTER)`.
- `TextStyle.color` now defaults to `null` (inherit). If you relied on default black, pass `color = WordColor.Black` explicitly.
- `ParagraphStyle.styleName`/`alignment` and row/cell/table style properties are nullable and default to inherited values. Pass explicit values where you previously relied on emitted defaults.
- `RowHeight.Auto` is treated as unset; explicit `AtLeast`/`Exact` heights must be positive.
- Invalid table widths/percentages, border widths, custom colors, and page sizes now throw `IllegalArgumentException`.

#### Document lifecycle and content model

- `DocxNew` now creates missing parent directories; `DocxOpen` now throws `IllegalArgumentException` with a path message for missing/non-file paths.
- `Paragraph`, `Body`, `HeaderFooterScope`, `Cell`, and `Row` now implement distinct typed scopes. Invalid nesting (for example a table inside a paragraph or a paragraph directly in a row) no longer compiles.
- Access document package content from nested DSL blocks through `document` (e.g. `document.mainDocumentPart`) where needed; DSL marker scopes hide unrelated outer receivers.
- `P.runs()`/`P.text()` include direct and JAXB-wrapped runs/text nodes, but intentionally remain direct-run scoped (hyperlinks, fields, tracked changes, and text boxes are not included in `P.text()`).

#### Page sizes, page numbers, headers/footers

- `PageSize.Letter`/`A4`/`A5`/`A3` now use canonical portrait dimensions; comparisons still match landscape documents. Add branches for new `PageSize.Legal` and `PageSize.B4JIS` if you have exhaustive `when` expressions.
- A non-null `pageNumber(template)` must contain `#p` and/or `#t`; templates without tokens now throw `IllegalArgumentException` instead of inserting corrupted text.
- `header {}` / `footer {}` now accept a `HeaderFooterScope` supporting `paragraph {}`, `table {}`, images, and existing direct `text(...)`/`pageNumber(...)` calls. Repeated calls append to the same part instead of replacing content.
- Named parts can be added with `header(name = "/word/header_custom.xml") {}` / `footer(name = ...) {}`; when a requested reference type is already used, an unused type is chosen automatically or an explicit error is thrown if all are occupied.

#### Images

- `bindImage` now validates files/formats/dimensions immediately and returns a `WordImage` with a legacy `id` placeholder (`0`); drawing IDs are allocated uniquely at insertion. Reusing the same `WordImage` is safe and produces distinct drawing IDs.
- `WordImage` equality/hashCode now compare byte content; do not rely on `id` for drawing identity.

#### Templating

- Replacement values are literal text. If you need to insert XML markup dynamically, this is intentionally not supported; build document content with the DSL instead.
- `DocxTemplate` now processes headers, footers, nested tables, and text boxes, and preserves bookmarks/content controls/comments.
- Table loop rows expand in place. A missing collection path or malformed `@foreach` marker now throws `IllegalArgumentException` instead of leaving markers in the output.
- Loop item variables resolve over parent variables; nested loops shadow outer variables.
- JSON input must be a top-level object. Invalid JSON or non-object JSON throws immediately; JSON `null` and missing values use `filler`.
- JSON numbers preserve integer/decimal precision (for example `1` renders as `1`, not `1.0`).
- Builder assignments are applied immediately; the last assignment for a key wins. `commitPending()` remains as a deprecated no-op.
- `DocxTemplateBuilder.locale` defaults to `ru-RU` for deterministic number/date formatting; set it explicitly (e.g. `locale = Locale.US`) if you need locale-specific output. `CurrencyFormat` keeps deterministic per-currency rules.
- `mergeTemplateStrMap(dict, filler = "")` now accepts an optional filler and escapes values/processes headers, footers, and tables.

#### Build and tests

- The performance benchmark is excluded from `./gradlew test`; run `./gradlew performanceTest` explicitly.
- Tests no longer depend on repository `temp/` files; `temp/` is gitignored.
