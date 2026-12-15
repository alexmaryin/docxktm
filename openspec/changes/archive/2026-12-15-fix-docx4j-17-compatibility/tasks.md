# Tasks

## 1. Add paragraph text extraction

- [x] 1.1 Add `P.text(): String` in `src/main/kotlin/extensions/paragraph.kt` that concatenates `Text.value` from each direct run, handling direct `Text` children and `JAXBElement<Text>` wrappers via existing helpers; verify `./gradlew compileKotlin` succeeds.
- [x] 1.2 Add focused tests for the extension covering multiple runs, an empty paragraph, direct vs wrapped text nodes, and ignored non-text run content (break/tab/drawing); verify the focused test class passes with `./gradlew test --tests "*ParagraphTextTest*"`.

## 2. Migrate tests and helper

- [x] 2.1 Replace `"${paragraph}"` text assertions in `ParagraphTest.kt`, `HeaderFooterTest.kt`, `TableTest.kt`, `SimpleMergeTests.kt`, `SimpleDSLTemplatesTests.kt`, and `MVELTemplatesTest.kt` with `.text()` calls; verify `./gradlew test --tests "*ParagraphTest*" --tests "*HeaderFooterTest*" --tests "*TableTest*" --tests "*TemplatesTest*"` passes.
- [x] 2.2 Update `Tr.assertCellsEquals` in `src/test/kotlin/tableTestUtils.kt` to compare paragraph text through the new extension while preserving its Boolean return contract; verify table and MVEL template tests compile and pass.

## 3. Verify full compatibility

- [x] 3.1 Run `./gradlew test` and verify all tests pass under docx4j 17.3.8.
- [x] 3.2 Verify `src/main` and `src/test` contain no reliance on `P.toString()` text extraction or deprecated `org.docx4j.TextUtils` usage (`grep -R "TextUtils" src` and check paragraph assertions use `.text()`).
- [x] 3.3 Stabilize `TemplatesPerformanceTests` against MVEL2 stack overflow by running the benchmark body on a worker thread with a 4 MB stack; verify five consecutive focused runs and the full suite pass.

## Workflow follow-up

- Archive the change after the project's review requirements are satisfied.
- Verify the archived specs and change result.
