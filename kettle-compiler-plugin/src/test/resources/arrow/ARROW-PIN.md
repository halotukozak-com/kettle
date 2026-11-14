# Arrow Source Pin

The pinned, vendored subset of REAL `arrow-core` Kotlin source this project's Arrow-facing tests compile.
Every `.kt` file under this directory (other than this one) is byte-identical to upstream — do not reformat,
reflow, or edit them. `ArrowSourceFixture.kt` (`kettle-compiler-plugin/src/test/kotlin/halotukozak/kettle/plugin/support/`)
is the single accessor every test uses to locate this tree.

Arrow tag: 2.2.3
Commit SHA: 5b3db44c73ff1cda844e02828427b6b5b000fee4
Fetched: 2026-08-27
Upstream root: `arrow-libs/core/`

## Vendored files

The JVM source set for `arrow-core` (and its `api(...)` sibling modules `arrow-atomic` and
`arrow-exception-utils`) is `commonMain` merged over `androidAndJvmMain`, with `androidAndJvmMain` winning on
overlapping declarations (it holds the real JVM `actual` implementation). This vendored tree lays that out
FLAT (`arrow/core/Either.kt`, `arrow/core/raise/Raise.kt`, ...) rather than mirroring upstream's KMP
source-set directories. Where an upstream file's `commonMain` (`expect`) and `androidAndJvmMain` (`actual`)
halves are BOTH needed (Kettle's test harness compiles both together with `-Xmulti-platform`/
`-Xcommon-sources`, described below), the `androidAndJvmMain` copy is vendored under an `...Actual.kt`
filename (or, where the upstream filename itself already differs across source sets, under its own real
name) so the two can coexist on disk.

| vendored path                                      | upstream path                                                                                              | source set                                                                                                                                                   |
|----------------------------------------------------|------------------------------------------------------------------------------------------------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `arrow/core/Either.kt`                             | `arrow-libs/core/arrow-core/src/commonMain/kotlin/arrow/core/Either.kt`                                    | commonMain                                                                                                                                                   |
| `arrow/core/Option.kt`                             | `arrow-libs/core/arrow-core/src/commonMain/kotlin/arrow/core/Option.kt`                                    | commonMain                                                                                                                                                   |
| `arrow/core/Ior.kt`                                | `arrow-libs/core/arrow-core/src/commonMain/kotlin/arrow/core/Ior.kt`                                       | commonMain                                                                                                                                                   |
| `arrow/core/NonEmptyList.kt`                       | `arrow-libs/core/arrow-core/src/commonMain/kotlin/arrow/core/NonEmptyList.kt`                              | commonMain                                                                                                                                                   |
| `arrow/core/NonEmptySet.kt`                        | `arrow-libs/core/arrow-core/src/commonMain/kotlin/arrow/core/NonEmptySet.kt`                               | commonMain                                                                                                                                                   |
| `arrow/core/NonEmptyCollection.kt`                 | `arrow-libs/core/arrow-core/src/commonMain/kotlin/arrow/core/NonEmptyCollection.kt`                        | commonMain                                                                                                                                                   |
| `arrow/core/Iterable.kt`                           | `arrow-libs/core/arrow-core/src/commonMain/kotlin/arrow/core/Iterable.kt`                                  | commonMain                                                                                                                                                   |
| `arrow/core/map.kt`                                | `arrow-libs/core/arrow-core/src/commonMain/kotlin/arrow/core/map.kt`                                       | commonMain                                                                                                                                                   |
| `arrow/core/predef.kt`                             | `arrow-libs/core/arrow-core/src/commonMain/kotlin/arrow/core/predef.kt`                                    | commonMain                                                                                                                                                   |
| `arrow/core/raise/Raise.kt`                        | `arrow-libs/core/arrow-core/src/commonMain/kotlin/arrow/core/raise/Raise.kt`                               | commonMain                                                                                                                                                   |
| `arrow/core/raise/Builders.kt`                     | `arrow-libs/core/arrow-core/src/commonMain/kotlin/arrow/core/raise/Builders.kt`                            | commonMain                                                                                                                                                   |
| `arrow/core/raise/Fold.kt`                         | `arrow-libs/core/arrow-core/src/commonMain/kotlin/arrow/core/raise/Fold.kt`                                | commonMain                                                                                                                                                   |
| `arrow/core/raise/Effect.kt`                       | `arrow-libs/core/arrow-core/src/commonMain/kotlin/arrow/core/raise/Effect.kt`                              | commonMain                                                                                                                                                   |
| `arrow/core/raise/ErrorHandlers.kt`                | `arrow-libs/core/arrow-core/src/commonMain/kotlin/arrow/core/raise/ErrorHandlers.kt`                       | commonMain                                                                                                                                                   |
| `arrow/core/raise/Mappers.kt`                      | `arrow-libs/core/arrow-core/src/commonMain/kotlin/arrow/core/raise/Mappers.kt`                             | commonMain                                                                                                                                                   |
| `arrow/core/raise/RaiseAccumulate.kt`              | `arrow-libs/core/arrow-core/src/commonMain/kotlin/arrow/core/raise/RaiseAccumulate.kt`                     | commonMain                                                                                                                                                   |
| `arrow/core/raise/Trace.kt`                        | `arrow-libs/core/arrow-core/src/commonMain/kotlin/arrow/core/raise/Trace.kt`                               | commonMain                                                                                                                                                   |
| `arrow/core/raise/RaiseCancellationException.kt`   | `arrow-libs/core/arrow-core/src/androidAndJvmMain/kotlin/arrow/core/raise/RaiseCancellationException.kt`   | androidAndJvmMain (`actual` for `Fold.kt`'s embedded `expect sealed class RaiseCancellationException`)                                                       |
| `arrow/core/raise/CancellationExceptionNoTrace.kt` | `arrow-libs/core/arrow-core/src/androidAndJvmMain/kotlin/arrow/core/raise/CancellationExceptionNoTrace.kt` | androidAndJvmMain (`actual` for `Fold.kt`'s embedded `expect fun NoTrace`)                                                                                   |
| `arrow/core/NonFatal.kt`                           | `arrow-libs/core/arrow-exception-utils/src/commonMain/kotlin/arrow/core/NonFatal.kt`                       | commonMain (`expect fun NonFatal`)                                                                                                                           |
| `arrow/core/NonFatalActual.kt`                     | `arrow-libs/core/arrow-exception-utils/src/androidAndJvmMain/kotlin/arrow/core/NonFatal.kt`                | androidAndJvmMain (`actual fun NonFatal`; renamed on disk only — upstream filename is also `NonFatal.kt` — to coexist with the commonMain copy above)        |
| `arrow/core/nonFatalOrThrow.kt`                    | `arrow-libs/core/arrow-exception-utils/src/commonMain/kotlin/arrow/core/nonFatalOrThrow.kt`                | commonMain                                                                                                                                                   |
| `arrow/core/ThrowableUtils.kt`                     | `arrow-libs/core/arrow-exception-utils/src/commonMain/kotlin/arrow/core/ThrowableUtils.kt`                 | commonMain                                                                                                                                                   |
| `arrow/atomic/Atomic.kt`                           | `arrow-libs/core/arrow-atomic/src/commonMain/kotlin/arrow/atomic/Atomic.kt`                                | commonMain (`expect class Atomic<V>` plus `update`/`loop`/etc.)                                                                                              |
| `arrow/atomic/AtomicActual.kt`                     | `arrow-libs/core/arrow-atomic/src/androidAndJvmMain/kotlin/arrow/atomic/Atomic.kt`                         | androidAndJvmMain (`actual typealias Atomic<V> = java.util.concurrent.atomic.AtomicReference<V>`; renamed on disk to coexist with the commonMain copy above) |
| `arrow/atomic/AtomicInt.kt`                        | `arrow-libs/core/arrow-atomic/src/commonMain/kotlin/arrow/atomic/AtomicInt.kt`                             | commonMain (`expect class AtomicInt`)                                                                                                                        |
| `arrow/atomic/AtomicIntActual.kt`                  | `arrow-libs/core/arrow-atomic/src/androidAndJvmMain/kotlin/arrow/atomic/AtomicInt.kt`                      | androidAndJvmMain (`actual typealias AtomicInt = java.util.concurrent.atomic.AtomicInteger`; renamed on disk to coexist with the commonMain copy above)      |
| `arrow/atomic/AtomicBoolean.kt`                    | `arrow-libs/core/arrow-atomic/src/commonMain/kotlin/arrow/atomic/AtomicBoolean.kt`                         | commonMain (no `androidAndJvmMain` override — self-contained, built on `AtomicInt`)                                                                          |

`ArrowCoreInternalException.kt` and `MemoizedDeepRecursiveFunction.kt` (the `commonMain`/`androidAndJvmMain`
overlap pair the original planning measurement flagged) are NOT vendored — the closure loop below never
needed either declaration for `Either`/`Option`/`Ior`/`NonEmptyList`/the required `raise` surface to resolve.

## Why this subset

Seeded with `Either.kt`, `Option.kt`, `Ior.kt`, `NonEmptyList.kt`, `predef.kt` and the `raise` package files
Either/Option's own imports name directly (`Raise`, `either`, `fold`, `EagerEffect`, `Effect`, `SingletonRaise`,
`option`, `recover`). The closure loop (real kotlinc, `KettleCompilation.compileFiles`) then forced in, in
order: `NonEmptyList.kt` itself turned out to import `arrow.core.raise.RaiseAccumulate` directly and to be a
`value class` implementing `NonEmptyCollection<E>` with `align`/`padZip` methods built on `Iterable<E>`
extensions — pulling in `RaiseAccumulate.kt`, `NonEmptyCollection.kt`, `Iterable.kt`, and (via
`Iterable.kt`'s own `crosswalkMap`) `map.kt`; `NonEmptySet.kt` (another `value class`) followed from
`RaiseAccumulate.kt`'s own import; `Atomic`/`AtomicInt`/`AtomicBoolean` (from `arrow-atomic`) and
`NonFatal`/`nonFatalOrThrow`/`ThrowableUtils` (from `arrow-exception-utils`) followed from `raise/Builders.kt`,
`raise/Fold.kt`, and `raise/Raise.kt`'s own imports; `RaiseCancellationException.kt`/
`CancellationExceptionNoTrace.kt` are the JVM `actual` bodies `raise/Fold.kt`'s own embedded `expect`
declarations need. Nothing beyond this closure was added — `arrow-fx-coroutines`, delegated properties, and
every other real-world Arrow surface stay out of scope per 08-CONTEXT.md.

## Kotlin compatibility

Arrow 2.2.3's `gradle/libs.versions.toml` pins `kotlin = "2.4.0"`; this repo's `gradle/libs.versions.toml`
pins `kotlin = "2.4.0"`. Exact match — 08-RESEARCH.md Open Question 1 resolved, no version-drift risk
accepted.

## Raise packaging

`arrow.core.raise` is a package INSIDE `arrow-core` (both `commonMain` and `androidAndJvmMain`), and
`arrow/core/Either.kt` imports `arrow.core.raise.Raise`/`either`/`fold`. Source-level exclusion is therefore
IMPOSSIBLE without breaking the kotlinc compile. ARROW-02's "excluding Raise" is implemented as
TASTY-emission skipping via the unsupported-feature registry (08-04). 08-RESEARCH.md Open Question 2 resolved.

## Harness

kctfork 0.13.0 exposes `SourceFile.fromPath(java.io.File)` (javap-verified) — 08-RESEARCH.md Open Question 3 resolved;
no fallback needed. `KettleCompilation.compileFiles` additionally passes two experimental kotlinc
flags this vendored tree genuinely needs (both scoped to `compileFiles` only — `compile`'s inline-string path
is untouched):

- `-Xreturn-value-checker=check`, because `Either.kt` uses the Kotlin 2.4 `@IgnorableReturnValue` annotation,
  whose mere presence is itself a compile error while the checker is DISABLED (kotlinc's default).
- `-Xmulti-platform` plus `-Xcommon-sources=<paths>` (only when at least one vendored file contains a
  top-level `actual` declaration), because this vendored tree contains real Kotlin Multiplatform `expect`/
  `actual` pairs (`Atomic`, `AtomicInt`, `NonFatal`, `RaiseCancellationException`/`NoTrace`). `compileFiles`
  detects the split automatically: any file containing a top-level `actual` declaration is the "platform"
  fragment; every other vendored file — matching real upstream provenance — is the "common" fragment.

## Kettle pipeline gap closure (08-01 Task 2 finding)

Compiling this subset through the REAL, full Kettle pipeline (not just kotlinc) surfaced two genuine,
previously-unexercised gaps in `IrModuleExtractor` — both narrowly fixed as part of this plan (production
code, not vendoring), since without them the whole module's extraction/emission aborted, not just the
individual unsupported declaration:

1. `ClassKind.ANNOTATION_CLASS`/`ENUM_ENTRY` and Kotlin `value class` (`@JvmInline value class`) declarations
   — `NonEmptyCollection.kt`'s `PotentiallyUnsafeNonEmptyOperation` annotation class, and `NonEmptyList`/
   `NonEmptySet`/`raise.Trace`'s own `value class` nature — used to hard-throw (`UnsupportedOperationException`/an
   unhandled `ClassKind` branch), aborting extraction of every OTHER
   declaration in the same file. `IrModuleExtractor.extractClass` now returns `null` (skips) for these three
   cases instead, consistent with docs/contributing/architecture.md's own "skip with warning, not abort the module" design.
   A general, diagnosable unsupported-feature registry remains 08-04's job.
2. A top-level Kotlin extension PROPERTY with its own type parameter (`arrow.atomic.Atomic.kt`'s
   `public var <T> Atomic<T>.value: T`) crashed TASTY emission with
   `IllegalArgumentException: type-parameter reference 'T' has no enclosing class to qualify it` —
   `IrModuleExtractor` already documented extension properties as an unmeasured, out-of-scope construct (06-RESEARCH.md
   Pitfall 4) but did not previously skip them; it now does (`IrProperty.hasExtensionReceiver()`), so a generic
   extension property is silently absent from the module
   rather than crashing it.

Both fixes are extraction-time SKIPS only — no new mapping/emission behavior was added, and no existing
acceptance test's assertions changed except the one regression test that asserted the old hard-throw
(`IrModuleExtractorTest.kt`, updated to assert the new skip-and-continue behavior instead).
