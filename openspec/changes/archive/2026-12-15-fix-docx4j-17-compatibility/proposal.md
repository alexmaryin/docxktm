# Proposal

## Why

`org.docx4j:docx4j-JAXB-ReferenceImpl` was upgraded from the 11.5.x line to `17.3.8`. The 17.x generated WML model removed the old hand-written `org.docx4j.wml.P.toString()` text-extraction method (and the related `getParagraphContent()` helpers), so tests that read paragraph text as `"${paragraph}"` now compare against `org.docx4j.wml.P@<hash>` instead of the paragraph's text. Sixteen tests fail for this reason, and the same pattern silently breaks the table-cell test helper.

## What Changes

- Add an explicit paragraph text extension `P.text(): String` in `io.github.alexmaryin.docxktm.extensions` that concatenates the text of the paragraph's direct runs in document order, handling both direct `org.docx4j.wml.Text` children and `JAXBElement<Text>` wrappers and ignoring non-text run content.
- Do not rely on the removed `P.toString()` or on the deprecated `org.docx4j.TextUtils` API; this avoids re-introducing deprecated dependency usage and does not change existing line-break/tab concatenation behavior expected by the tests.
- Update tests that asserted `"${paragraph}"` to assert `paragraph.text()` instead, including paragraph, header/footer, table, and template tests.
- Update the `Tr.assertCellsEquals` test helper to compare paragraph text through the new extension instead of `Tc.content.toString()`.
- Keep the already-upgraded docx4j `17.3.8` dependency; no downgrade or additional dependency changes.

## Capabilities

### New Capabilities

- `paragraph-text-extraction`: Reading the plain text content of a paragraph (`P`) through the library's extension API without relying on removed docx4j model `toString()` behavior.

### Modified Capabilities

None.

## Impact

- `src/main/kotlin/extensions/paragraph.kt` (new `P.text()` extension)
- `src/test/kotlin/ParagraphTest.kt`, `HeaderFooterTest.kt`, `TableTest.kt`
- `src/test/kotlin/tableTestUtils.kt`
- `src/test/kotlin/templates/SimpleMergeTests.kt`, `SimpleDSLTemplatesTests.kt`, `MVELTemplatesTest.kt`
- Dependency baseline: `org.docx4j:docx4j-JAXB-ReferenceImpl:17.3.8` in `build.gradle.kts` (unchanged by this change)
