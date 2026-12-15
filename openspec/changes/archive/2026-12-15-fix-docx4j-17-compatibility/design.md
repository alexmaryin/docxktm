# Design

## Context

See `proposal.md` for motivation. The project now builds against `org.docx4j:docx4j-JAXB-ReferenceImpl:17.3.8`. In this line:

- The generated WML objects have no custom `P.toString()`; it falls back to `Object.toString()` (`org.docx4j.wml.P@<hash>`). The old hand-written `P.getParagraphContent()` helper was also removed.
- `org.docx4j.TextUtils.getText`/`extractText` is deprecated since 17.3.4 in favor of the `org.docx4j.model.text.Texts` model.
- The new `Texts` model intentionally changes extraction semantics: it inserts newlines for `w:br` and tabs for `w:tab`, so tests asserting concatenated run text would need expectation changes if migrated directly.

The library already exposes paragraph helpers in `src/main/kotlin/extensions/paragraph.kt` (`P.runs()`, `P.alignment()`, `P.spacing()`) and has an internal `List<Any>.getDocxElements<T>()` unwrapper in `extensions/tables.kt`.

## Goals / Non-Goals

**Goals:**
- Restore explicit, dependency-safe paragraph text extraction through a public extension.
- Keep existing test expectations unchanged and make the full test suite pass under docx4j 17.3.8.
- Avoid deprecated docx4j APIs and avoid relying on generated model `toString()` behavior.

**Non-Goals:**
- Migrating assertions to docx4j's newer `Texts` text model or changing newline/tab extraction semantics.
- Adding text extraction for hyperlinks, fields, smart tags, or nested paragraph content beyond the paragraph's direct runs.
- Enforcing previously ignored `assertCellsEquals` boolean results or fixing unrelated template/expectation drift.
- Changing the dependency version or unrelated Kotlin/Gradle updates already present in the working tree.

## Decisions

- **Add `P.text(): String` in `extensions/paragraph.kt`.** Implement it by iterating `P.runs()`, unwrapping run content with the existing `getDocxElements<Text>()` helper, and concatenating `Text.value` in order. This preserves the old `P.toString()` contract exercised by the tests, handles both direct `Text` objects and `JAXBElement<Text>` wrappers, and works before and after save/reload.
  - Alternative: use `TextUtils.getText(p)` — matches current tests but is deprecated in 17.3.8 and requires marshalling.
  - Alternative: use `PlainText.of(Texts.of(p, TextOptions()))` — uses the supported new API but changes line-break/tab output and would require updating test expectations plus trimming trailing block newlines.
  - Alternative: override `toString()` on generated `P` — not possible without modifying/forking docx4j generated classes.
- **Keep library extraction scoped to direct runs.** `P.runs()` already defines direct paragraph runs; matching that boundary avoids behavior changes for hyperlink/smart-tag content and keeps the helper simple and predictable.
- **Update test call sites rather than changing expected strings.** Replace `"${paragraph}"` assertions with `paragraph.text()` across paragraph, header/footer, table, and template tests. Update `Tr.assertCellsEquals` to compare `getParagraphs().joinToString("") { it.text() }` instead of `content.toString()`, preserving its Boolean return contract.
- **Add focused tests for the extension itself.** Existing integration tests cover saved/reloaded paragraphs and merged templates; add small unit assertions for empty paragraphs, multiple runs, direct vs wrapped text nodes, and ignored non-text run content.

## Risks / Trade-offs

- Extracted text excludes runs nested inside hyperlinks/smart tags/fields, just as the old `P.toString()` did → document the direct-run scope; revisit using `Texts` separately if richer extraction is needed.
- `TextUtils.getText` would have been a one-line match, but deprecation makes it a future break → use local extraction built on existing library helpers.
- `Tr.assertCellsEquals` still returns a Boolean that some existing tests ignore → preserve contract in this change; enforcing it could surface unrelated failures and should be handled separately.
