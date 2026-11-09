# Phase 133 gate evidence

## Phase base

`ddadee8d41dd9a380156f304b8cfc03f44729352` (parent of the phase's first plan commit `f2203936`). Single Scala leg 3.9.0.

## Library results

| Library | Verdict | Assertions planned/passed | Categories exercised | Library-wide skip count | Call-site skips | Taxonomy category per failure | Underived siblings |
|---|---|---|---|---|---|---|---|
| `kotest-assertions-core-jvm:6.2.6` | FULL PASS | 6/6 (+1 confirmed reified boundary, not counted) | generics | 2 `skipped` + 127 `mapperUnsupported` + 5 `frontEndDiagnostics` (library-wide; none at a call site) | 0 | none | `kotest-assertions-shared-jvm-6.2.6.jar`, `kotest-common-jvm-6.2.6.jar`, `kotlinx-coroutines-core-jvm-1.10.2.jar`, `kotlinx-coroutines-test-jvm-1.10.2.jar` (all 4 carry `.kotlin_module`; `kotlinx-coroutines-jdk8-1.10.2.jar` carries none, `kotlin-stdlib`/`kotlin-reflect` are stdlib-family, `java-diff-utils`/`annotations`/`opentest4j` are plain Java) |
| `okio-jvm:3.18.2` | PARTIAL | 8/6 (plan text said 7; its own A-E list sums to 8) | companion/object factory (`ByteString.Companion.encodeUtf8`, PASS); generics (`use<T : Closeable, R>`, PASS); vararg (`ByteString.Companion.of(vararg Byte)`, PINNED-GAP) | 3 `skipped` + 22 `mapperUnsupported` (+14 `frontEndDiagnostics`) | 1 refuse: `okio.Companion.of` (mapperUnsupported); 1 non-blocking skip touching `okio/ByteString` (`[size]` runtime backing) | `okio.Companion.of`: 2 | none with Kotlin `@Metadata` (`kotlin-stdlib-2.5.0-Beta2.jar` denylisted; `annotations-13.0.jar` plain Java) |
| `sqldelight runtime-jvm` (`app.cash.sqldelight:runtime-jvm:2.4.1`) | PARTIAL | 8/4 (floor 4: 2 pass + 2 pinned; interface-stub 4: 2 pass + 2 pinned) | `generics` (PASS: `EnumColumnAdapter<T : Enum<T>>`; generic `executeQuery[R]`/`Query[String].execute[R]` overrides dispatched end-to-end up to the `QueryResult` gap), `enum` (PASS), `vararg` (PINNED: interface `notifyListeners`), `valueClass` (PINNED: generic `QueryResult.Value`) | 0 skipped; 11 mapperUnsupported; 1 frontEndDiagnostic (`kotlin/Throwable` unresolved supertype, `Transacter.kt`) | 3: `app.cash.sqldelight.db.Value` (QueryResult.Value), `SqlDriver.addListener`, `SqlDriver.removeListener` | `QueryResult.Value` construction: 2; `QueryResult` implemented from Scala (`$init$`): 3; interface vararg `notifyListeners`: 3; `SqlDriver.addListener`/`removeListener`: 2 | none with Kotlin `@Metadata` (`kotlin-stdlib-2.5.0-Beta2.jar` denylisted, `annotations-13.0.jar` plain Java) |
| `kotlinx-io-core-jvm:0.9.2` | FULL PASS | 5/5 | none of the locked 9-item set; additionally exercised: real indexed-access `operator fun get` (`Buffer`), top-level extension-function facade (`Utf8Kt`) | 0 (`skipped`); 3 `mapperUnsupported` (SEALED-01 on `Sink`/`Source`/`FileSystem`, not at any call site) | 0 | n/a | `kotlinx-io-bytestring-jvm-0.9.2.jar` (plus denylisted `kotlin-stdlib-2.5.0-Beta2.jar` and plain, non-metadata `annotations-13.0.jar`) |

KOTEST-ASSERTIONS-CORE-VERDICT: FULL PASS

OKIO-VERDICT: PARTIAL

SQLDELIGHT-RUNTIME-VERDICT: PARTIAL

KOTLINX-IO-VERDICT: FULL PASS

Per-class XML (final gate run): Kotest 5 tests, Okio 6, SQLDelight 7, kotlinx-io 4, collision 1; all `failures="0" errors="0" skipped="0"`.

## Scope notes

- Kotest: only the matcher DSL is in scope; the `Spec`-class family (`kotest-runner-junit5`, `kotest-framework-engine`) is not derived or claimed.
- SQLDelight: DSL construction only; `sqldelight-sqlite-driver`/`sqldelight-jdbc-driver`, JDBC, native SQLite and the Gradle codegen plugin are out of scope.
- kotlinx-io: the `files`/`Path`/`FileSystem` sub-package is not inspected and not claimed.
- The collision check covers this wave's own four libraries only; the broader eight-library cross-wave check belongs to Phase 134.
- Harness note: the shared gate template's `declarationNameOf(it.render())` comparison on `mapperUnsupported` is vacuous (the rendered text begins with the declaration kind, e.g. `function`). Okio and SQLDelight replaced it with a check on `UnsupportedFeature.declarationName`; Kotest's gate already uses `declarationName` for `mapperUnsupported` (its `declarationNameOf` use is on `skipped` messages, where it is meaningful). The kotlinx-io gate still applies `declarationNameOf` to rendered `mapperUnsupported` text, and its forbidden names use the slash form (`kotlinx/io/Buffer.<init>`), so that half of its check cannot match a dotted mapper name. It was NOT changed here (proof tests are outside this plan's scope guard). It was verified by hand instead: the kotlinx-io run prints exactly 3 `mapperUnsupported` entries (sealed `Sink`, `Source`, `files.FileSystem`, each with a non-public subclass), none naming `Buffer` or `Utf8Kt`, so the FULL PASS verdict stands. Recommended follow-up: switch that check to `declarationName` with dotted names.

## Cross-library collision check

Test: `KotestOkioSqldelightKotlinxIoCollisionTest` (JUnit XML `tests="1" skipped="0" failures="0" errors="0"`, `BUILD SUCCESSFUL`). The combined `-Werror` Scala consumer compiled against all four derived jars plus the de-duplicated union of siblings, with no `Toplevel definition` message.

WAVE2IO-DUPLICATE-ENTRIES: []
WAVE2IO-SHARED-FACADE-PACKAGES: []
WAVE2IO-COMBINED-E2E: alpha,alpha|5,hello|Hearts,Spades|65,true

COLLISION-CHECK: ZERO COLLISION

## Module gate

Command: `./gradlew :kettle-testkit:test --rerun --console=plain` in a detached worktree at master `52374d5a` plus the new collision test file.

BUILD FAILED in 10m 45s

XML totals (all `kettle-testkit/build/test-results/test/TEST-*.xml`): 397 tests, 1 skipped, 10 failures, 0 errors. None of the 10 failures is in a class this phase added.

| Test | Reproduces on base? | Classification |
|---|---|---|
| `NativeScalaRuntimeShapeTest` > a consumer of a native case class and enum reaches for exactly the frozen member set | yes | pre-existing |
| `NativeScalaRuntimeShapeTest` > the native consumer executes and returns a real value | yes | pre-existing |
| `ActualTypeAliasConsumerProofTest` > a real Scala 3 consumer compiles -Werror ... | yes | pre-existing |
| `MonomorphicActualTypeAliasConsumerProofTest` > a real Scala 3 consumer names both monomorphic aliases ... | yes | pre-existing |
| `AllLibrariesCollisionTest` > all nine derivable sweep libraries ... | yes | pre-existing |
| `CollectionsLoggingHtmlKoinCollisionTest` > the four derived jars ... | yes | pre-existing |
| `CoroutinesDatetimeCollisionTest` > the two wave-3 derived jars ... | yes | pre-existing |
| `JsonReflectiveLibrariesCollisionTest` > the four derived jars ... | yes | pre-existing |
| `KotlinLoggingRealLibraryConsumerProofTest` > setting KotlinLoggingConfiguration's derived var property ... | yes | pre-existing |
| `KotlinxSerializationJsonRealLibraryConsumerProofTest` > JsonObject's Map-style element access ... | yes | pre-existing |

Base reproduction: detached worktree at `ddadee8d`, same classes with `--rerun`; the same 10 tests FAILED and the remaining methods of those classes PASSED. Visible cause on the first one inspected: the Scala fixture source in each failing test is a single-line `def run: String =     val ...` (a syntax error, `[E018] expression expected but val found`), a defect in those older tests' source that predates this phase. Not attributed to, and not fixed by, this phase.

## Zero engine fix

`git log $BASE..HEAD --grep='(133-0'` lists 15 commits (including this plan's collision-test and Known-gap commits); `git show --stat --format= <sha> -- '*/src/main/*'` is empty for every one. `git log $BASE..HEAD --grep='(133-0' -- '*.gradle.kts'` lists no commits.

## Carry-forward

- No `docs/` page other than `FEATURE_PARITY.md` needed a change.
- kotlinx-io gate follow-up (see Scope notes).
- The roadmap success criteria say "both Scala 3 matrix legs"; the repo has a single Scala leg (3.9.0) today, so every verdict is single-leg.

PHASE133-GATE: PASS (disclosed: 10 pre-existing kettle-testkit failures reproduced on the phase base; Okio and SQLDelight verdicts are PARTIAL with disclosed gaps)
