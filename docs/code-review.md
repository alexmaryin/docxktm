# Code Review — DocxKtm

Reviewed the updated working tree without making source changes. This revision reflects the latest local changes:

- Kotlin `2.2.10` → `2.4.0`
- `docx4j-JAXB-ReferenceImpl` `11.5.5` → `17.3.8`
- `mvel2` `2.5.0.Final` → `2.6.0.Final`
- `kotlinx-serialization-json` `1.9.0` → `1.12.0`
- Project version `1.3.4` → `1.3.5`
- New `P.text()` extension and docx4j-17 test migration (`src/test/kotlin/ParagraphTextTest.kt`, `tableTestUtils.kt`, and test assertions)
- New OpenSpec change under `openspec/changes/fix-docx4j-17-compatibility/`
- `TemplatesPerformanceTests` now runs on a worker thread with a 4 MB stack

These changes are uncommitted in the working tree. The docx4j 17 compatibility work addressed the removed `P.toString()` text extraction, but none of the high-impact bugs in the main library code below were fixed; the only main-source change is `P.text()`.

## Verdict

The library has a clean small core and a pleasant DSL, but there are still several correctness bugs that can produce broken or silently wrong documents, plus significant test-suite blind spots. The most important areas to fix remain:

1. Image IDs and image handling.
2. Page size/orientation handling.
3. Header/footer reuse when editing existing documents.
4. Template replacement escaping, header/footer support, and table row ordering.
5. Number/date pending replacement ordering.
6. Tests that currently assert nothing or pass only because stale artifacts exist.

## What changed in the latest update

### Improved

- **Explicit paragraph text extraction was added.** `P.text()` in `src/main/kotlin/extensions/paragraph.kt` concatenates text from direct paragraph runs, handling both direct `Text` and `JAXBElement<Text>` children. This avoids relying on docx4j generated-model `toString()` behavior removed in 17.x.
- **Test assertions migrated to `P.text()`.** Paragraph, header/footer, table, and template tests no longer compare `"${paragraph}"` against `org.docx4j.wml.P@<hash>`.
- **`Tr.assertCellsEquals` now compares real cell paragraph text** instead of `Tc.content.toString()`, so the helper itself is more meaningful. It still returns `Boolean`, and callers still ignore the result (see test issues below).
- **Focused `ParagraphTextTest` coverage was added** for multiple runs, empty paragraphs, direct vs wrapped text nodes, and non-text run content.
- **Performance test stack overflow was mitigated** by running `TemplatesPerformanceTests` on a 4 MB-stack worker thread.

### New issues introduced or still visible in the latest update

1. **Accidental unused import in `build.gradle.kts`.**
   ```kotlin
   import org.jetbrains.kotlin.gradle.idea.proto.com.google.protobuf.api
   ```
   This is unrelated to the build, references an internal/introduced Kotlin Gradle plugin package, and should be removed. It looks like an IDE auto-import accident.

2. **`P.text()` intentionally only extracts direct-run text, which is narrower than users may expect.**
   It uses `P.runs()` (`content.filterIsInstance<R>()`) and then only `Text` children of those runs. It excludes text inside hyperlinks, `w:fldSimple`/complex fields, tracked changes (`w:ins`/`w:del`), smart tags, content controls, text boxes, tabs/breaks, and nested paragraph content. This is documented in the OpenSpec design as a non-goal, but the public KDoc should state the direct-run limitation clearly. Consider using `getDocxElements<R>()` in `P.runs()` as well for consistency with the library's generic unwrapping helper.

3. **Performance test is still part of the normal test suite.** The 4 MB worker stack works around the MVEL2 stack-overflow symptom, but the test still generates 5,000 paragraphs and runs a benchmark during `./gradlew test`. Keep it disabled/tagged as a benchmark so normal CI stays fast and deterministic.

4. **`assertCellsEquals` still returns `Boolean` and callers still ignore it.** The helper implementation is improved, but `TableTest` and `MVELTemplatesTest` call it without an assertion wrapper. If it were enforced, it could expose stale-template expectations (see below).

5. **New files are currently untracked.** `src/test/kotlin/ParagraphTextTest.kt`, `openspec/`, and `docs/` are untracked in git. Make sure intended files are committed and generated `temp/` artifacts remain untracked.

6. **README version drift increased.** `README.md` still instructs users to depend on `1.3.2`, while `build.gradle.kts` is now `1.3.5`.

## High-impact bugs (still present)

### 1. Image `id` is never incremented — all images use `id = 1`

`src/main/kotlin/parts/Body.kt:18,39-42`

```kotlin
private var imagesCount = 0L
...
val nextId = imagesCount + 1
return WordImage(..., nextId, ...)
```

`imagesCount` is never updated. Multiple images get duplicate `wp:docPr id` values, which violates the OOXML requirement that drawing IDs be unique and can trigger Word repair prompts. Existing output files contain `<wp:docPr id="1" .../>`.

Also:

- `Body.bindImage` reads the file eagerly on every call and does not validate it up front.
- `imageFromFile` uses `ImageIO.read(...)` without handling `null` for SVG/EMF/WMF or malformed images (`ContentProvider.kt:68-70`).
- `WordImage` is a `data class` containing `ByteArray`, giving reference-based `equals`/`hashCode`.

### 2. Page size/orientation logic is wrong for portrait documents

`src/main/kotlin/values/PageSize.kt:9-16`  
`src/main/kotlin/DocxBaseDSL.kt:79-92`

All predefined sizes store landscape dimensions (`width > height`), e.g. `A4(16839, 11907)`, and `isEqual` checks only exact `w == width && h == height`.

With docx4j, default `DocxNew` creates a portrait A4 document with `w=11907, h=16839`. Therefore:

- `pageSize()` returns `PageSize.Custom(11907, 16839)` instead of `PageSize.A4`.
- It only recognizes the predefined types when the page happens to be landscape.

`orientation()` returns `sectPr.pgSz.orient`, but docx4j does not set `orient` for portrait pages; it is `null` at runtime even though the function is declared to return non-null `STPageOrientation`. That should default to `PORTRAIT`. Also `PageSize` does not model `LEGAL`/`B4JIS`, even though `DocxNew` accepts `PageSizePaper` values for them.

### 3. `pageNumber()` template parsing is broken for edge cases

`src/main/kotlin/parts/Paragraph.kt:40-57`  
`src/main/kotlin/extensions/strings.kt:9-13`

`substringBetween` is incorrect when the first delimiter is absent:

```kotlin
val startIndex = indexOf(firstDelimiter).coerceAtLeast(0)
return substring(startIndex + firstDelimiter.length, lastIndex)
```

If `firstDelimiter` is missing, it starts at 0 but still advances by `firstDelimiter.length`, dropping the first two characters instead of returning the whole string as the KDoc claims. It also throws if `secondDelimiter` occurs before `firstDelimiter`.

`pageNumber` compounds this:

- With a template containing only `#p` (e.g. `"Page #p!"`), `substringAfter("#t")` returns the whole original template, duplicating text.
- With neither `#p` nor `#t`, it appends the original template twice plus a page field.
- It always adds empty text runs for empty segments.
- The field itself (`w:fldSimple`) has no run properties, so the `style` parameter does not affect the page number/total pages field, only surrounding literal text.

The existing test only covers the exact canonical `"page #p of #t"` path.

### 4. Header/footer editing can overwrite existing parts or duplicate references

`src/main/kotlin/parts/Header.kt:18-31`  
`src/main/kotlin/parts/Footer.kt:18-31`

Each `header {}` / `footer {}` call constructs a brand-new `HeaderPart`/`FooterPart` with the fixed default part name and does:

```kotlin
document.parts.put(header)
...
document.mainDocumentPart.addTargetPart(header)
...
section.egHdrFtrReferences.add(this)
```

Issues:

- Calling `header {}` twice in the same document replaces the part map entry, while adding another `w:headerReference`. Previous header content is lost and relationships can become stale.
- Opening an existing document that already has `/word/header.xml` or `/word/footer.xml` and calling `header {}`/`footer {}` can overwrite/duplicate the existing header/footer instead of reusing it.
- `document.documentModel.sections.last()?.sectPr ?: createSectPr()` does not handle an empty sections list safely (`last()` can throw), and a newly created `sectPr` is not attached to the document body.
- Header/footer DSL supports only one paragraph; no tables/images/multiple paragraphs.

### 5. Default styles emit unwanted explicit values

Several places apply defaults unconditionally, which overrides Word style inheritance:

- `Paragraph` with a style writes `pStyle`, `jc`, and an empty `spacing` element (`Paragraph.kt:24-33`).
- `Row` with default `RowStyle()` writes `trHeight w:val="0" hRule="auto"`, `jc left`, and `tblCellSpacing w:w="0" type="auto"` for every row (`Row.kt:22-46`).
- `run.applyProperties` always writes `color = "000000"` because `TextStyle.color` defaults to `WordColor.Default` (`000000`) instead of inherit/auto (`run.kt:19-29`). This forces default runs to black and prevents heading/theme styles from controlling their color.
- `TableStyle()` with `borders = TableBorder.None` still creates an empty `tblBorders` container (`Table.kt:14-23`).

Better model: distinguish "not specified/inherit" (`null`) from explicit values, and only emit OOXML properties that were explicitly set.

### 6. `TextStyle.align` is exposed but ignored

`src/main/kotlin/models/TextStyle.kt:28`

There is no alignment handling in `applyProperties` or in `text()`. Test code even passes `normalTextStyle.copy(size = 28, align = Alignment.CENTER)` in `TableTest.kt:59`, but it has no effect. Alignment belongs to paragraph/run properties depending on intent, so either implement it or remove it.

### 7. Unsafe extension helpers

`src/main/kotlin/extensions/paragraph.kt`  
`src/main/kotlin/extensions/run.kt`

- `P.spacing()` does `with(pPr.spacing)` and throws if `pPr` or `spacing` is null. This is very common for paragraphs in opened documents or paragraphs created without `ParagraphStyle`.
- `P.alignment()` uses `Alignment.entries.first { it.value == jc }`; if docx4j contains a `JcEnumeration` value not mapped in the enum, this throws `NoSuchElementException`.
- `R.fontSize()` does `rPr.sz.val` and throws NPE if the run has no explicit size (e.g. inherited from style).
- `spacing.between` writes `w:line` in twips without setting `lineRule`. In Word, `w:line` defaults to 240ths of a line, not twips, so `between = 16` becomes ≈1.33 line spacing rather than 16pt exact line height.

### 8. `ContentProvider.table()` always injects an empty paragraph

`src/main/kotlin/parts/ContentProvider.kt:50-59`

```kotlin
Table(style).apply { ... }
paragraph {}
```

This adds a blank paragraph after every table, even in the middle of a table cell or between tables. In cells it can add unwanted spacing; in the body it changes layout. If the intent is to satisfy a Word schema requirement after a table at the end of a cell/body, that should be conditional and handled at the correct scope.

Related design issue: `Paragraph` implements both `ContentProvider` and `ParagraphContent` with identical interfaces, so invalid nesting (`paragraph { table {} }`, `paragraph { paragraph {} }`, or `row { paragraph {} }`) is possible and produces invalid OOXML. Typed builder/content interfaces should prevent this.

### 9. `Cell` contains a stray no-op

`src/main/kotlin/parts/tables/Cell.kt:44`

```kotlin
cellProperties.tcW
cellProperties.tcW = cellStyle.width.toTblWidth()
```

The standalone property access is a leftover/no-op.

### 10. Template replacements do not XML-escape substituted values

`src/main/kotlin/templates/mergeExtensions.kt`

Both template paths insert raw strings into marshalled XML:

- `mergeTemplateMap` uses `TemplateRuntime.execute(...)` on marshalled XML, then unmarshals it.
- `mergeTemplateStrMap` delegates to docx4j `variableReplace`, whose `XmlUtils.replace` also performs raw string substitution.

A replacement value containing `&`, `<`, `>`, or malformed XML will either fail unmarshalling or inject arbitrary XML into the document. There is no test for template values containing XML-special characters. This is both a correctness and security issue.

Also, MVEL expressions in templates can execute arbitrary methods on values supplied to the template, which matters if template files are untrusted.

## Template-engine bugs

`src/main/kotlin/templates/mergeExtensions.kt`

1. **Table loop rows are moved to the end of the table.**

   ```kotlin
   table.content.remove(row)
   table.content.addAll(newRows)
   ```

   If a table has a header row, a loop row, and a total/footer row, expanded rows are appended after the footer row. Rows should be inserted at the original row index.

2. **Missing collection leaves raw loop markers in the document.**

   `dict.listAtPath(collectionVar)?.let { ... }` does nothing when the path is missing, leaving `@foreach{...}` text in the output. Decide whether that should remove the row, render filler, or fail clearly.

3. **Row loop context loses parent variables.**

   Row evaluation uses `itemContext = mapOf(itemVar to item)` only. Any top-level variables referenced inside the row (e.g. `${currency}`) resolve to `filler` instead of the top-level dictionary. The item context should be layered over the parent dictionary.

4. **`listAtPath` only works through maps, not data-class properties.**

   Table loops from JSON/maps work; `customer.orders` where `customer` is a Kotlin data class does not, despite body-level MVEL loops supporting objects.

5. **Template compiled inside the item loop.**

   `TemplateCompiler.compileTemplate(templateRowXml)` runs for every item; compile once per row template.

6. **Headers/footers are never processed.**

   `mergeTemplateMap` only marshals `document.mainDocumentPart.jaxbElement`. The README claims placeholders in headers and footers are supported, but they are not. Both `mergeTemplateMap` and `mergeTemplateStrMap` have this limitation.

7. **Nested tables and multiple/nested row loops are not handled.**

   `Body.getTables()` only returns top-level tables, and only the first `@foreach` match in a row is processed.

8. **`VariablePrepare.prepare(document)` has destructive side effects.**

   By default it removes content controls, bookmarks, revision IDs, and proofing errors from the document. That may be surprising when the caller only wants replacement.

9. **Regex matching on marshalled row XML is fragile.**

   Word frequently splits text across multiple runs; `VariablePrepare` only joins runs under limited conditions. Markers split across differently formatted runs may not match.

10. **`filler` is ignored for JSON merge.**

    `DocxTemplates.kt:44-45` calls `mergeTemplateJSON(it)`, which calls `mergeTemplateMap(jsonElement.toPlainMap())` with the default empty filler. `DocxTemplate(filler = "n/a") { fromJsonString(...) }` will not use `"n/a"` for missing keys.

11. **Invalid JSON is silently converted to `JsonNull`.**

    `DocxTemplateBuilder.fromJsonString` catches `SerializationException` and stores `JsonNull`; later `toPlainMap()` throws `"Top-level JSON element must be an object or null"` even though null is rejected. This should either throw immediately with the parse error or explicitly support null.

12. **JSON numbers are always `Double`.**

    Integers become `30.0`, `1.0`, etc., visible in generated text (e.g. tests expect `x1.0` and `30.0 years old`). Large IDs may lose precision. Prefer preserving integer/long values and only using decimal/double when necessary.

13. **Dead/duplicate utilities.**

    `toPlain` and `toPlainValue` duplicate conversion logic with inconsistent handling of `JsonNull` (`null` vs `""`); `findJsonArray` and `Map.findCollection` appear unused.

14. **Pending replacement ordering bug.**

    `DocxTemplateBuilder` stores numeric/date `to` values in a `pending` list and commits them after the whole block. If the same key is overridden later via `fromMap`, string `to`, etc., `commitPending()` overwrites the later value. `PendingDate` also takes `Any` rather than a typed date. Committing defaults eagerly and allowing `with` to overwrite would avoid this.

15. **Formatting locale is hard-coded.**

    Number formatting always uses `DecimalFormatSymbols(Locale("ru", "RU"))` with space grouping, while `CurrencyFormat` uses currency locales but overrides grouping. Date patterns use the JVM default locale, so output for month names can vary by machine. Formatting locale/symbols should be configurable or documented and deterministic.

## API/design/refactor opportunities

- `Body.getParagraphs()`/`getTables()` do not use the existing `getDocxElements<T>()` helper. `getTables()` does `filterIsInstance<JAXBElement<Tbl>>()`, which is unchecked at runtime and can fail if other `JAXBElement` content appears; `getParagraphs()` misses wrapped `P` elements.
- `P.runs()` also uses raw `filterIsInstance<R>()`; using `getDocxElements<R>()` would make paragraph helpers consistent with the rest of the extensions if wrapped run elements ever occur.
- `extensions/tables.kt` already has a good generic unwrapping helper — use it consistently for body/header/footer content.
- `Paragraph`/`ContentProvider`/`ParagraphContent` interfaces are too loose and allow invalid nesting. Consider separate `BodyScope`, `CellScope`, `ParagraphContentScope` types with `@DocxDsl` markers applied consistently.
- `@DocxDsl` is only on `Body`, `DocxTemplateBuilder`, and pending classes; `Table`, `Row`, `Cell`, `Paragraph` are not annotated, so the DSL marker does little.
- `Body.bindImage` is conceptually a document-level image registry, not a body operation; also using context receiver `context(body: Body)` ties images to `Body` only, making images in headers/footers impossible.
- `DocxNew`/`DocxOpen` use `println` instead of a logger and lose exception context. `DocxOpen`'s `check(file.isFile) { println(...) }` makes the exception message `kotlin.Unit` because `println` returns `Unit`. `DocxNew` also does not create missing parent directories, despite the README example using `output/hello_world.docx`.
- `Paths` is a test utility living in `src/main/kotlin`, creating `temp/` and `docxOut/` directories as a side effect on property access. Move it to test sources.
- `Header`/`Footer` duplicate nearly identical logic; extract a shared `HeaderFooterPart` helper and reuse existing parts/relationships.
- `TableWidth`, `BorderStyle`, `WordColor.Custom`, `PageSize.Custom` lack validation (negative widths, invalid hex colors, percentages > 100).
- `Header`/`Footer` use fully qualified `io.github.alexmaryin.docxktm.docxFactory` instead of the shared import; minor cleanup.
- `README.md` advertises header/footer placeholder support that is not implemented, and is now further behind the build version (`1.3.2` vs `1.3.5`).
- `DocxTemplateBuilder.fromJson(json: JsonElement)` exposes `kotlinx.serialization.json.JsonElement` in public API while the dependency is `implementation`, not `api`. Consumers using that API may not get the type on their compile classpath. The Kotlin serialization compiler plugin also seems unnecessary if no serializable classes are used.
- `repositories { mavenLocal() }` in the published build can shadow Maven Central; generally remove from library build or make opt-in.
- `build.gradle.kts` contains an accidental import of `org.jetbrains.kotlin.gradle.idea.proto.com.google.protobuf.api`; remove it and verify clean build script compilation.

## Test-suite and repository hygiene issues

1. **`assertCellsEquals` still returns `Boolean` and callers ignore it.**

   `src/test/kotlin/tableTestUtils.kt` now correctly compares cell paragraph text via `.text()`, but callers in `TableTest.kt` and `MVELTemplatesTest.kt` still invoke it without `assertTrue`, so cell-content assertions verify nothing. Enforcing them may expose stale expectations (below).

2. **Stale template cache hides failures.**

   `TemplatesTestBase.setup()` only regenerates templates if `!File.exists()`. Existing `temp/templates/template_MVEL2_table.docx` has 4 columns, while the generator source in `TemplatesTestBase.kt:120-135` creates 5 columns. Tests continue to use the stale file. Templates should always be regenerated into a clean temp directory or stored as explicit test resources.

3. **`PageDividerTest` opens the file before `DocxNew` saves it.**

   `PageDividerTest.kt:17-29` calls `DocxOpen` inside the `DocxNew` block, before `DocxNew` calls `save`. On a clean clone where `temp/docxOut/page_divider.docx` does not exist, this test fails; it currently only passes because a previously generated file is present.

4. **Tests depend on test order and shared filenames.**

   `DocxBaseDSLTest` creates `test.docx` in one test and opens it in another without setup dependency; `ParagraphTest` also writes `test.docx`. Use `@TempDir` or unique filenames per test.

5. **Many tests have no assertions.**

   `ImagesTest` only creates files; it never verifies image count, IDs, dimensions, relationships, or duplicated IDs. `PaymentTemplateTest` only checks that execution does not throw. `HeaderFooterTest` now uses `.text()` but still checks only paragraph text, not header references, field instructions, or styling.

6. **Missing coverage for known failure modes.**

   No tests for portrait `pageSize()`, multiple images, editing existing headers/footers, XML-special characters in template values, table loop row ordering, missing loop collections, parent variables in table loops, headers/footers in templates, invalid JSON, or pending replacement override ordering.

7. **Generated artifacts and local files are tracked.**

   `temp/docxOut/*.docx` and `temp/templates/*.docx` are tracked in git, and every test run modifies them. `temp/` should be gitignored and generated test fixtures removed from version control. There are also checked-in `.idea` files, notebooks, `sample.docx`, and `.continue` files unrelated to the library.

8. **Performance test runs as a normal unit test.**

   `TemplatesPerformanceTests` now runs inside a 4 MB-stack thread, which hides the MVEL2 stack overflow for the 5,000-repetition benchmark, but it is still executed by `./gradlew test`; that makes the suite slow and potentially flaky. Disable or separate it from normal tests.

## Suggested priorities

**First fixes:** remove accidental Gradle import; image IDs; page size/orientation; page number parser; header/footer part reuse; XML escaping for template values; table loop insertion order and loop context; pending replacement ordering; template header/footer support or correcting README.

**Then improve tests:** make assertions real, isolate tests with clean fixtures, add regression tests for every bug above, and remove generated artifacts from git. Keep `P.text()` focused but document its direct-run scope or extend it for hyperlinks/fields later.

**Then refactor:** typed content scopes, explicit/default-null style properties (stop emitting `000000` color and default row properties), shared header/footer implementation, move test paths out of main sources, and clean up template conversion utilities/formatting locale configuration.
