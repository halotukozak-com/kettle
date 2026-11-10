---
phase: 143-testutil-02-kotest-matchers
plan: 02
status: complete
requirements: [TESTUTIL-02]
---

# 143-02 kettle-model: assertTrue/assertFalse to Kotest matchers

## Result

50 `assertTrue`/`assertFalse` calls in 4 test files are now Kotest matchers; the kept-sites ledger is empty.
`kettle-model/build.gradle.kts` gained `testImplementation(libs.kotest.assertions.core)`.

| File | Calls | Matchers used |
|---|---|---|
| `KettlePluginCoordinatesTest.kt` | 1 | `shouldStartWith` (message restated the values, dropped) |
| `intermediate/KTypeRefTest.kt` | 7 | `shouldBeTrue` / `shouldBeFalse` on boolean properties |
| `intermediate/KotlinDeclsTest.kt` | 37 | `shouldBeTrue` / `shouldBeFalse`, `shouldBeEmpty` (collections), `shouldContain` (String receiver) |
| `intermediate/UnsupportedFeatureTest.kt` | 5 | `shouldStartWith`, `shouldContain`, `shouldNotContain`, `shouldNotBeBlank` inside `withClue` (the two messages named the enum entry, kept verbatim) |

Method: the `in` receiver was checked at every site (all `... in exception.message!!` and `... in feature.render()`
are String receivers). The `KotlinDeclsTest` and `KTypeRefTest` sites were rewritten with a regex limited to three
shapes (`assertTrue/False(<ident>.<boolProperty>)`, `assertTrue(<ident>.<collection>.isEmpty())`,
`assertTrue("<literal>" in exception.message!!)`); the full diff was reviewed line by line and the parity run proves
the outcome. The remaining sites were edited by hand.

## Parity

`python3 143-tools/test-counts.py compare` on `./gradlew :kettle-model:cleanTest :kettle-model:test` (the after run
with `--no-build-cache --rerun-tasks`): before `tests=180 failures=0 errors=0 skipped=0`, after
`tests=180 failures=0 errors=0 skipped=0`, exit 0. Baselines: `143-baselines/kettle-model.{before,after}.{totals,cases}`.

## Deferred: foreign-dirty

Dirty in the main tree from an IDE at execution time (` M`); not edited or committed here, left for plan 143-25:

- `kettle-model/src/test/kotlin/dev/kettle/model/intermediate/DataObjectRequireTest.kt` (4 calls)
- `kettle-model/src/test/kotlin/dev/kettle/model/intermediate/InnerClassDeclTest.kt` (3 calls)
- `kettle-model/src/test/kotlin/dev/kettle/model/scala3/Scala3TreeTest.kt` (66 calls)

(`kettle-model/src/main/.../scala3/Scala3Tree.kt` is also dirty; main code, no assertions.)

## Module residual grep

`git grep -cE 'assert(True|False)\(' -- kettle-model/src` leaves exactly the 73 calls in the three deferred files
above (4 + 3 + 66); nothing else.

## Notes

- Kotest adds `kotlinx-coroutines-core` 1.10.2 and `kotlin-reflect` 2.2.21 to this module's test runtime classpath
  (newly present; the module had neither before, so nothing to conflict with). No constraint or exclude needed.
- The test compile prints `Unused return value of ...` warnings for constructors inside `assertThrows { }` lambdas
  (for example in `KTypeRefTest`, `KotlinDeclsTest`, `UnsupportedFeatureTest`). They sit on lines this plan did not
  touch and concern Kettle constructors, not a matcher. The baseline run reused cached compile output, so it printed
  no `w:` lines to compare against.
- `assert(a != c) { ... }` in `KTypeRefTest` is Kotlin's `assert`, out of scope for this phase.

Self-Check: PASSED
