# Tasks

## 1. Build, packaging, and test foundation

- [x] 1.1 Remove the accidental Gradle import and `mavenLocal()` from `build.gradle.kts`; expose `kotlinx-serialization-json` via `api` if `JsonElement` remains in public signatures (or hide it behind library-specific overloads); verify the build script compiles with `./gradlew help`.
- [x] 1.2 Move the test-only `Paths` helper out of `src/main/kotlin` into test sources and verify production classes contain no filesystem path constants or directory-creation side effects.
- [x] 1.3 Replace shared fixed test paths with `@TempDir` or per-test unique directories; save `PageDividerTest` files before reopening them; eliminate test-order dependencies in `DocxBaseDSLTest` and shared `test.docx` usage; verify focused tests pass in isolation.
- [x] 1.4 Update template fixture setup to regenerate fixtures unconditionally or load fixtures from `src/test/resources`; align `template_MVEL2_table.docx` generation and assertions; remove tracked `temp/` artifacts and ignore `temp/` in `.gitignore`; verify a clean test run needs no pre-existing files.
- [x] 1.5 Make `assertCellsEquals` perform a real assertion (or enforce its result everywhere), update all callers, and verify table/template tests fail when an expected cell text is wrong.
- [x] 1.6 Tag or disable `TemplatesPerformanceTests` from the normal test task while keeping a way to run it explicitly; verify `./gradlew test` completes without the 5,000-paragraph benchmark.
- [x] 1.7 Update README version/installation snippets and remove claims not backed by behavior; verify documented version matches `build.gradle.kts`.

## 2. Document lifecycle and page metadata

- [x] 2.1 Update `DocxNew` to create missing parent directories when auto-saving, leave the filesystem untouched when `autoSave = false`, and include destination/cause context on save failures; add tests for nested creation, disabled auto-save, and failure cause.
- [x] 2.2 Update `DocxOpen` validation so missing files and directory paths throw meaningful exceptions naming the path; add tests for both cases and verify no `kotlin.Unit` message remains.
- [x] 2.3 Fix `PageSize` constants to canonical portrait dimensions, normalize predefined comparisons for portrait/landscape, add Legal/B4JIS, and validate `Custom` dimensions; add tests for portrait/landscape A4/A5/A3/Letter/Legal/B4JIS/custom/invalid sizes.
- [x] 2.4 Fix `orientation()` and `pageSize()` to default missing orientation to portrait and handle missing `sectPr`/`pgSz`/dimension fields as default A4 portrait without NPE; add tests for missing metadata and explicit orientations.
- [x] 2.5 Verify consumer-facing dependency exposure with a compile check for public JSON APIs and add a test asserting library use creates no `temp/` or `docxOut/` directories.

## 3. Document content model and extraction

- [x] 3.1 Introduce distinct typed DSL scopes (`BlockContent`, `ParagraphContent`, `RowContent`, etc.) with `@DocxDsl` annotations, hide loose generic `add` from public use, and prevent invalid nesting; verify existing valid DSL tests still compile and invalid nesting forms are removed or rejected.
- [x] 3.2 Implement conditional trailing-paragraph handling at body/cell scope finalization so a table at the end of a body/cell gets one empty paragraph while a table followed by another block gets none; add tests for body, cell, nested table, and consecutive blocks.
- [x] 3.3 Remove the stray no-op in `Cell` and ensure cell property emission is based only on explicit style values; verify cell tests pass.
- [x] 3.4 Route body/header/footer/table/row/cell extraction helpers through generic wrapper unwrapping and preserve document order; add tests for mixed direct/wrapped elements and empty/absent content.
- [x] 3.5 Update `P.runs()` to handle wrapped run elements and document the direct-run scope of `P.text()`; add tests for wrapped run elements and update `ParagraphTextTest` accordingly.
- [x] 3.6 Update README DSL/content-model documentation to describe valid scopes and content helpers; verify examples match the public API.

## 4. Header and footer management

- [x] 4.1 Implement shared header/footer part resolution that reuses existing parts and relationships by type/name, appends repeated block calls, creates/attaches a body `sectPr` when absent, and avoids `sections.last()` crashes; add tests for repeated calls, opened existing headers/footers, missing sections, and named parts.
- [x] 4.2 Extend the header/footer DSL with a scoped receiver supporting multiple paragraphs, tables, page-number fields, and image insertion while preserving existing `header { text(...) }`/`footer { pageNumber(...) }` call syntax; add rich-content header/footer tests and reopen verification.
- [x] 4.3 Update README header/footer documentation and examples; verify documented calls compile/package as described.

## 5. Image embedding

- [x] 5.1 Add a package/document-wide image ID allocator that initializes from existing drawings, allocates at insertion time, and works across multiple body blocks and header/footer parts; add tests for multiple images, separate body blocks, reused image objects, and images in headers/footers.
- [x] 5.2 Add eager image validation for missing/unreadable/empty/malformed/unsupported files and non-positive dimensions with errors naming the filename/source, without adding invalid drawing XML; add tests for each failure mode.
- [x] 5.3 Implement aspect-ratio sizing for width-only/height-only/no-dimension cases and explicit EMU width+height; add reloaded extent tests for each sizing mode.
- [x] 5.4 Give `WordImage` byte-based value equality/hashCode and ensure filename/description XML escaping covers special characters; add equality and metadata-round-trip tests.
- [x] 5.5 Integrate image insertion with the header/footer rich content scope from task 4.2 and verify images in body, header, and footer share unique IDs; update README image examples if needed.

## 6. Styles, validation, helpers, and page numbers

- [x] 6.1 Make `TextStyle`, `ParagraphStyle`, `RowStyle`, `CellStyle`, and `TableStyle` properties unset/inherited by default and emit only explicitly configured OOXML properties; remove `TextStyle.align`; add tests asserting default runs have no forced color and default paragraphs/rows/cells emit no unwanted overrides.
- [x] 6.2 Emit explicit disabled (`nil`) edge borders for `TableBorder.None` and add a test inspecting all six table border edges.
- [x] 6.3 Add validation for table widths, percentages, fixed widths, border widths, and custom hex colors with clear errors; add tests for invalid and valid boundary values.
- [x] 6.4 Implement exact line-spacing semantics (`between` in points with `lineRule=EXACT`), null-safe `P.spacing()`, robust mapping in `P.alignment()`, and nullable `R.fontSize()`; add tests for missing properties, round-trips, all alignment values, and inherited size.
- [x] 6.5 Replace `pageNumber` template parsing with a token scanner supporting `#p`/`#t` in any order/repetition, rejection of tokenless non-null templates, and styled field runs; fix `substringBetween` for missing/reordered delimiters; add tests for all specified scenarios and field styling.
- [x] 6.6 Update existing style/table/paragraph/header-footer tests for the new inheritance/validation behavior and update README styling/page-number documentation; verify documented behavior matches tests.

## 7. Template engine

- [x] 7.1 Implement non-destructive run normalization that detects placeholder and loop markers split across runs while preserving unrelated runs, bookmarks, content controls, comments, and revision metadata; remove destructive `VariablePrepare.prepare` usage; add preservation and split-marker tests.
- [x] 7.2 Add XML-safe literal substitution for both simple string-map and MVEL/object/JSON paths, ensuring values are escaped as text and never re-parsed as XML or template expressions; add tests for `&`, `<`, `>`, quotes, markup-looking values, and `${other}` values.
- [x] 7.3 Extend template processing to headers, footers, nested tables, and text boxes while preserving other package parts; add tests for placeholders/loops in each location and combined body/header processing.
- [x] 7.4 Rework table loop expansion to insert rows in place, support multiple/nested loops and loops in nested tables/headers/footers, layer item context over parent variables, report missing collections/malformed markers clearly, remove rows for empty collections, and compile row templates once per loop; add regression tests for row ordering and scoping edge cases.
- [x] 7.5 Replace JSON conversion with a single typed converter: reject invalid JSON and non-object top-level values immediately with clear errors, preserve integer/decimal precision, map null consistently to filler, and propagate configured filler through JSON merging; add tests for all JSON cases.
- [x] 7.6 Replace deferred pending number/date commits with order-preserving assignment semantics so later values always win across strings/numbers/dates/maps/JSON; add tests for override order and formatted chains.
- [x] 7.7 Add explicit configurable locale handling and remove hard-coded per-formatter locales; add tests proving identical output under different JVM default locales and different output under explicit locale settings.
- [x] 7.8 Remove dead/duplicate template utilities and unify JSON/path conversion helpers; verify unused code is deleted and `listAtPath` supports map paths and readable object properties; add path-resolution tests.
- [x] 7.9 Update README templating documentation with escaping, headers/footers, loop ordering/context, JSON behavior, filler, and locale configuration; verify claims match implemented behavior and regression tests.

## 8. Integration verification

- [x] 8.1 Run `./gradlew test` with a clean temporary workspace and verify all tests pass without relying on pre-existing `temp/` files or ignored assertions.
- [x] 8.2 Verify every scenario in `openspec/changes/fix-core-bugs-and-edge-cases/specs/` has an associated automated test or documented verification, and fix any gaps.
- [x] 8.3 Run `openspec validate --strict fix-core-bugs-and-edge-cases` and verify the change validates cleanly.
- [x] 8.4 Check `git status` for unintended generated artifacts and confirm only intended source, test, build, documentation, and OpenSpec files are modified.

## Workflow follow-up

- Archive the change after implementation and review are complete.
- Verify the archived specs reflect the implemented behavior.
