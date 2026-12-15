# Proposal

## Why

A codebase review found correctness bugs in image IDs, page-size/orientation detection, page-number templates, header/footer lifecycle, style defaults, paragraph/table helpers, and the template engine. It also found fragile edge-case behavior, invalid-OOXML nesting possibilities, and tests that pass without real assertions or rely on stale generated artifacts. These issues can silently corrupt documents, produce broken OOXML, or hide regressions.

## What Changes

- **Image management**: allocate document-wide unique image IDs, validate image input and dimensions, handle unsupported/malformed images with clear errors, use value equality for `WordImage`, and allocate IDs at insertion time so reusing a `WordImage` cannot duplicate drawing IDs.
- **Page metadata**: fix predefined `PageSize` dimensions for portrait/landscape normalization, default missing orientation to portrait, support `LEGAL`/`B4JIS`, and validate `PageSize.Custom` dimensions.
- **Page numbers**: replace fragile `#p`/`#t` substring parsing with well-defined parsing for missing/reordered/duplicate markers, apply text style to field runs, and fix `substringBetween`.
- **Headers and footers**: reuse existing header/footer parts and relationships instead of overwriting or duplicating them, safely create/attach `sectPr` when absent, support multiple `header {}`/`footer {}` calls and multiple content blocks per part, and share header/footer implementation.
- **Styles and formatting**: distinguish inherited/unset values from explicit values so defaults no longer emit `color="000000"`, `trHeight=0`, `jc=left`, or `tblCellSpacing=0`; validate table/border/color/width values; remove or resolve the ignored `TextStyle.align`; make paragraph/run helper extensions null-safe; correct line-spacing semantics; handle wrapped `w:r` elements consistently.
- **Content model**: replace loose `ContentProvider`/`ParagraphContent` signatures with typed scopes that prevent invalid OOXML nesting (`paragraph` inside `paragraph`, table directly inside row, etc.); add a trailing paragraph after a table only where schema/layout requires it; remove the stray `Cell` no-op; use robust unwrapping for body/header/footer paragraphs and tables; apply `@DocxDsl` consistently.
- **Template engine**: XML-escape all substituted values; support placeholders/loops in headers, footers, and nested tables; insert expanded table rows in place; layer item context over parent variables; handle missing collections explicitly; support multiple/nested loops; avoid destructive `VariablePrepare` side effects; match markers split across runs; preserve JSON integer/decimal types; propagate `filler` for JSON; reject invalid JSON with a clear error; make pending number/date replacement ordering deterministic; make formatting locales deterministic/configurable.
- **Document lifecycle and packaging**: throw meaningful exceptions for missing files/save failures, create missing parent directories, remove test-only `Paths` from production sources, expose public `JsonElement` API correctly or hide it, remove the accidental Gradle import and `mavenLocal()` from the published build, and align README with the actual version/features.
- **Tests**: enforce table-cell assertions, isolate tests with temporary directories/unique files, regenerate fixtures every run or move them to test resources, fix `PageDividerTest` save order, add real assertions for images/payment/headers, add regression tests for every fixed edge case, and separate/disable performance benchmarks from the normal suite.

**BREAKING**:
- Ignored `TextStyle.align` is removed (alignment belongs to `ParagraphStyle.alignment`).
- Previously accepted invalid nesting/invalid dimensions/invalid markup may now fail at compile time or with explicit validation errors.
- Template JSON integers may render without a trailing `.0`, and malformed JSON/unknown loop collections now fail clearly instead of producing marker text or deferred errors.
- Style defaults no longer emit explicit properties that previously overrode inherited Word styles.

## Capabilities

### New Capabilities

- `document-lifecycle`: creating and opening documents, saving behavior, file validation/errors, page size/orientation metadata, and package/public API hygiene.
- `document-content-model`: body/paragraph/table/row/cell DSL scopes, valid nesting, content extraction helpers, paragraph text extraction edge cases, and content placement rules.
- `header-footer-management`: creating, reusing, and populating header/footer parts, relationships, sections, and multi-block header/footer content.
- `image-embedding`: image binding/insertion, document-wide unique IDs, validation, scaling, and format/error handling.
- `styles-and-formatting`: style defaults/inheritance, validation, paragraph/run/table/row/cell property emission, helper null safety, spacing semantics, and page-number field behavior.
- `templating`: placeholder and loop replacement (including map, MVEL, JSON, headers/footers, nested tables), escaping, context scoping, formatting/type preservation, locale determinism, and non-destructive processing.

### Modified Capabilities

None. The existing main `openspec/specs/` inventory is empty; the pending `fix-docx4j-17-compatibility` change remains separate and its `paragraph-text-extraction` behavior is preserved unless explicitly extended by this change's tasks.

## Impact

Affected main sources include `DocxBaseDSL.kt`, `extensions/*`, `models/*`, `parts/*`, `parts/tables/*`, `values/*`, and `templates/*`. Tests and build configuration (`src/test/kotlin/**`, `build.gradle.kts`, `README.md`, `.gitignore`) are affected. No new runtime dependencies are required; dependency versions stay on the current Kotlin 2.4.0/docx4j 17.3.8/MVEL2 2.6.0 baseline. Generated `temp/` artifacts should no longer be tracked or required for tests.
