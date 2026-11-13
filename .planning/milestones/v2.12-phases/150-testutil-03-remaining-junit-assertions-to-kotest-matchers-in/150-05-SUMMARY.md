---
phase: 150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in
plan: 05
subsystem: testing
tags: [kotest, matchers, kmodule, metadata-diagnostics]
requires: ["150-01", "150-02"]
provides:
  - KClassDecl kind / no-superclass matchers (dev.kettle.model.testing, kettle-model testFixtures)
  - MetadataDiagnostic matchers (dev.kettle.metadata.support, kettle-metadata-frontend test sources)
affects: [150-07 through 150-21]
key-files:
  created:
    - kettle-model/src/testFixtures/kotlin/dev/kettle/model/testing/KModuleMatchers.kt
    - kettle-model/src/test/kotlin/dev/kettle/model/testing/KModuleMatchersTest.kt
    - kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/support/MetadataDiagnosticMatchers.kt
    - kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/support/MetadataDiagnosticMatchersTest.kt
metrics:
  completed: 2026-11-11
---

# Phase 150 Plan 05: KModule and MetadataDiagnostic matchers Summary

Two shapes of the KClassDecl family and four MetadataDiagnostic matchers shipped tests-first with failure-message tests. The
planned `shouldHaveSuperClass(simpleName)`, `shouldHaveSuperInterfaces` and `shouldBeInFile` were dropped by the 3-site rule.
No existing test file was rewritten.

## Shape tally (git grep over test sources at HEAD 9afc5071)

The plan's premise ("dozens of lines" of superClass/superInterfaces in IrModuleExtractorTest) did not hold: the real counts are
small.

| Candidate | Sites | Verdict |
|-----------|-------|---------|
| `shouldHaveKind` (`assertEquals(KDeclKind.X, d.kind)`) | 12 (IrModuleExtractorTest 5, MetadataClassExtractionTest 4, MetadataDataObjectExtractionTest, DataObjectRequireTest, KotlinDeclsTest) | keep |
| `shouldHaveNoSuperClass` (`assertNull(d.superClass)`) | 4 (IrModuleExtractorTest 91 and 99, MetadataClassExtractionTest 78 and 93) | keep |
| `shouldHaveSuperClass(simpleName)` | 1 simple-name form (IrModuleExtractorTest 116); the others compare `dottedName`, package+name or a whole `KTypeRef` | drop |
| `shouldHaveSuperInterfaces(simpleNames)` | 2 (IrModuleExtractorTest 94, 117) | drop |
| `shouldHaveSingleDiagnostic` | 6 (ClassifierRefNormalizationTest, MetadataMemberExtractionTest, MetadataClassExtractionTest, TooNewMetadataVersionDiagnosticTest x3 on filtered lists) | keep |
| `shouldHaveNoDiagnostics` | 6+ (`diagnostics.all.shouldBeEmpty()` and filtered-empty variants) | keep |
| `shouldHaveSubject` | 4 (ClassifierRefNormalizationTest, MetadataReaderTest x2, TooNewMetadataVersionDiagnosticTest) | keep |
| `shouldHaveReasonContaining` | 3 (MetadataMemberExtractionTest, TooNewMetadataVersionDiagnosticTest x2) | keep |
| `shouldBeInFile` | 1 (MetadataClassExtractionTest 170; MetadataMemberExtractionTest 169 is a declaration location, not a diagnostic) | drop |

No shape of at least 10 sites was missing, so nothing was added beyond the candidate list.

## What changed

Four new files (listed in key-files) plus the eight baseline files. No `build.gradle.kts` change: the `testFixturesApi(project(":kettle-util"))`
line that the matcher file needs (it reads `NonEmptyString` through `KClassDecl.simpleName`) landed on master with plan 150-04
(commit 23a0b821) while this plan ran. My own first attempt added `testFixturesImplementation(project(":kettle-util"))`; it was
reverted in favour of master's line.

## Matcher catalogue

### dev.kettle.model.testing (kettle-model testFixtures, `KModuleMatchers.kt`)

| Signature | Semantics | Failure message |
|-----------|-----------|-----------------|
| `infix fun KClassDecl.shouldHaveKind(kind: KDeclKind): KClassDecl` | `decl.kind == kind`; returns receiver | `<simpleName> should be <expected> but was <actual>` |
| `fun KClassDecl.shouldHaveNoSuperClass(): KClassDecl` | `decl.superClass == null`; returns receiver | `<simpleName> should have no superclass but extended <superClass dottedName>` |

Factories: `haveKind(kind)`, `haveNoSuperClass()` (`Matcher<KClassDecl>`). Both wrappers are `@IgnorableReturnValue`.

### dev.kettle.metadata.support (kettle-metadata-frontend `src/test`, `MetadataDiagnosticMatchers.kt`)

Visible only to kettle-metadata-frontend's own tests (it is a test-source helper, not a fixture). The planned consumers in
kettle-consumer cannot import it; for those keep `filter`/`single` plus `shouldBe`.

| Signature | Semantics | Failure message |
|-----------|-----------|-----------------|
| `fun Iterable<MetadataDiagnostic>.shouldHaveSingleDiagnostic(): MetadataDiagnostic` | exactly one element; returns it | `expected exactly one metadata diagnostic but found <n>:` then one `subject: reason` per line |
| `fun Iterable<MetadataDiagnostic>.shouldHaveNoDiagnostics()` | empty | `expected no metadata diagnostics but found <n>:` then one `subject: reason` per line |
| `infix fun MetadataDiagnostic.shouldHaveSubject(subject: String): MetadataDiagnostic` | subject equals; returns receiver | `diagnostic subject should be <expected> but was <actual>` |
| `infix fun MetadataDiagnostic.shouldHaveReasonContaining(fragment: String): MetadataDiagnostic` | `fragment in reason`; returns receiver | `diagnostic reason should contain <fragment> but was <reason>` |

Factories: `haveSingleDiagnostic()`, `haveNoDiagnostics()`, `haveSubject(subject)`, `haveReasonContaining(fragment)`.

Usage notes: `shouldHaveSingleDiagnostic` replaces the `assertEquals(1, x.size)` plus `.single()` pair and also works on
filtered lists (`all.filter { ... }`). It does not replace an exact-reason check; keep `reason shouldBe "..."` for that.
`shouldHaveNoDiagnostics` replaces `.shouldBeEmpty()` only where the failure should list the diagnostics; a `withClue` that
already prints them can stay.

## Evidence

RED (before any matcher file existed, `:kettle-model:compileTestKotlin :kettle-metadata-frontend:compileTestKotlin`, log
`150-05-red.log`):
`e: KModuleMatchersTest.kt:29:16 Unresolved reference 'shouldHaveKind' on receiver of type 'KClassDecl'.` (also 30:20, 35:57,
`shouldHaveNoSuperClass` 42:19, 43:16, 48:59) and `e: MetadataDiagnosticMatchersTest.kt:18:24 Unresolved reference
'shouldHaveSingleDiagnostic' on receiver of type 'List<MetadataDiagnostic>'.` (also `shouldHaveNoDiagnostics`,
`shouldHaveSubject`, `shouldHaveReasonContaining`). The kettle-model matcher file was briefly moved aside to obtain this RED,
because it had been written in the same step as the test.

GREEN: `KModuleMatchersTest` tests=4 failures=0; `MetadataDiagnosticMatchersTest` tests=9 failures=0 (both re-run on master
HEAD 23a0b821 after rebasing away my own build change).

Worktrees cut from 9afc5071; master advanced to 23a0b821 (plans 150-04 and a mapper refactor). The final GREEN was re-run at
23a0b821; the parity runs below were at 9afc5071 (my four files do not interact with the changed files, except the build line
that master now carries).

Scoped parity (`compare` exit 0 for both):

| Module | Scope | before | after |
|--------|-------|--------|-------|
| kettle-model | whole module | 194/0/0/0 | 198/0/0/0 (4 allowed additions: KModuleMatchersTest) |
| kettle-metadata-frontend | ClassifierRefNormalizationTest, MetadataClassExtractionTest, MetadataMemberExtractionTest, TooNewMetadataVersionDiagnosticTest | 34/0/0/0 | 34/0/0/0 |

(tests/failures/errors/skipped.) The metadata-frontend matcher test class is outside the scoped filters, so its 9 tests are
evidenced by the separate GREEN run above, not by `compare`.

Downstream visibility: `:kettle-compiler-plugin:compileTestKotlin :kettle-mapper:compileTestKotlin` BUILD SUCCESSFUL, 0 `e:`
lines (at 9afc5071 and again at 23a0b821). No `w:` line mentions the new files.

## Residual grep

Not applicable: no existing test file was rewritten.

## Type ledger

No `assertEquals` / `assertNotEquals` site rewritten (0 checked).

## Non-infix matchers

None. `shouldHaveNoSuperClass` and `shouldHaveNoDiagnostics` take no argument and are dot-form by rule.

## Deferred: foreign-dirty

`KotlinDecls.kt` is clean in the main tree at the time of writing; signatures were read from the worktree. Signature drift risk:
the matchers depend on `KClassDecl.kind`, `.simpleName`, `.superClass?.dottedName` and `MetadataDiagnostic.subject/reason`. A
type-driven migration of these fields (for example `subject` to `Name`) would force a one-line change in the matcher.

## Deviations

- Candidate set reduced from 9 to 6 matchers by the 3-site rule (tally above).
- No new build line: master already carried `testFixturesApi(project(":kettle-util"))` from plan 150-04.
- The two foreign-dirty user files (`ContextParameterIrProbeTest.kt`, `ExtensionReceiverIrProbeTest.kt`) were not touched.

## Unverified

- IDE inspections; negated matcher forms (no tests).
- Matchers used from a real consumer test: none is used yet, so the testFixtures runtime visibility from kettle-compiler-plugin
  is compile-checked only.
- Full-module runs of metadata-frontend, mapper and compiler-plugin (CI).
- The kettle-model parity run was at 9afc5071, not at the final 23a0b821.
