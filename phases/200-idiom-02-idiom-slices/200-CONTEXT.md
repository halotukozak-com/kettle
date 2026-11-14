# Phase 200: Idiom Slices by Module - Context

**Gathered:** 2026-11-14 (planning only; nothing executed)
**Requirements:** IDIOM-02
**Depends on:** Phase 199

## Goal

The idiomatic-Kotlin fix list from the census is applied module by module in behaviour-preserving slices, each proven by the named proof P1-P4 and committed before the next starts.

## Decisions already made

- Every slice is behaviour-preserving. Where a slice cannot be, it is not a slice of this milestone (it becomes a candidate in the census).
- Value classes change JVM signatures (name mangling) and the published API, so this milestone lands before v1.0.0 freezes the API.
- Standing code style (user memory): plain idiomatic Kotlin, no clever constructs; `for`+`if` over `filter`/`forEach` chains when `continue`/`break` were removed; fewer comments (no phase or requirement citations in comments); semantic helpers (`isConstructor`-style) over raw flag tests; extension functions over thin wrapper subclasses.
- Execution style (user memory): test-first; do not run full suites locally, push the feature branch and watch GitHub CI; commit each validated slice before the next starts; ≤4-5 parallel agents; Sonnet for GSD executors; never merge PRs unasked, never post GitHub comments unasked.
- Slices of different phases touch the same files, so phases 199-204 execute strictly in number order; plans inside a phase list their own waves.
- Named proof for a slice (used by every slice plan below): (P1) public API parity: `javap -public -s -cp <module jar before> <classes>` equals the same listing after, for every class the slice touches, except the signatures a value-class plan intends to change (listed in its plan); (P2) per-module test counts and pass sets from CI before and after are identical (`.github/scripts/failing_tests.py` style comparison of the JUnit XML); (P3) for derivation output, the kettle-testkit regression fixtures (`expected.check`) are unchanged; (P4) ktlint and `allWarningsAsErrors` stay green.
- Lenses per slice: (a) nullability (`!!`, `requireNotNull`, `as?` chains, unchecked `as T`), (b) collections (`buildList`/`for`+`if`, not blanket rewrites), (c) scope functions (`.let` only for null handling or a real scope), (d) data modelling (Pair/Triple to named data classes, catch-all `else -> error` sites checked one by one), (e) API shape (default arguments over overload families, `internal` by default is Phase 204), (f) immutability (no leaked MutableList). Rewrites that would change a sealed hierarchy go through the kotlin-invariant-sealed-hierarchy skill, one hierarchy per plan.

## Verified starting facts (read-only grep, 2026-11-14)

- 123 `src/main` Kotlin files across the build modules (kettle-tasty-emitter 51, kettle-mapper 12, kettle-metadata-frontend 12, kettle-testkit 12, kettle-util 10, kettle-model 8, kettle-compiler-plugin 7, kettle-consumer 4, kettle-gradle-plugin 4, kettle-consumer-support 3; `examples/` and buildSrc are separate). The earlier figures of 126 and 140 were an arithmetic slip and a count that included examples and buildSrc; BASELINE.md states the file set.
- Largest files: Scala3TreePickler.kt 1774 lines, RuntimeBackingSpecBuilders.kt 1351, Scala3Tree.kt 1040, ModuleFacadeRuntimeBacking.kt 969, FunctionMapping.kt 760.
- `inline fun`: 36 declarations in main sources after the census script fix: kettle-util 35 (NonEmptyString 25), kettle-tasty-emitter 1.
- Value classes declared today: tasty-emitter `asm/AsmCode.kt` (APIVersion, ClassFileVersion, AccessFlag, NewArrayType, MethodHandleKind, FrameType, VerificationType, Opcode), `ClassReader.kt` ParsingOptions, `Type.kt` Type and nested Sort, `model/QualifiedRef.kt` QualifiedRef; kettle-util `NonEmptyString` (with `@PublishedApi internal` members) and `ZipFile` with nested ZipEntries. That is 15 declarations including nested ones, against the roadmap's 13.
- The 14 queued name fields and the RuntimeBackingSpec forwarder cluster are already `NonEmptyString` (user confirmed 2026-11-14 that "Name" means `NonEmptyString`); they are not slices of this phase or of the value-class phases.
- Measured counts (BASELINE.md): `!!` 3; `requireNotNull`/`checkNotNull` 32 (Scala3TreePickler, RuntimeBackingSpecCodec, RuntimeBackingSpecBuilders, RuntimeBackingPass 4 each, ModuleMapping 3); `as?` 31; `as T` 7; `mutable*Of` 88; `.let {` 102; `.forEach` 7; `else null` 3; `Pair`/`Triple` 19; `else -> error/throw` 6; anonymous `object :` 11.
- No `explicitApi` setting in any build script. ktlint 2.0.0-ALPHA-4 runs through buildSrc `KettleKtlint.kt` with `config/ktlint/baseline.xml`; Kotlin warnings are errors (`allWarningsAsErrors`).
- Related skills that apply during execution: kettle-type-driven-migration, kettle-value-class-derivation, kettle-kotlin-idiom-helpers, kotlin-continue-break-removal, kotlin-invariant-sealed-hierarchy, repo-wide-pattern-sweep, kettle-measurement-first-planning.

## Out of scope

Behaviour changes, new features, engine gap fixes (v2.6 gap pool), test hygiene beyond what a touched file needs, and publishing (v0.28).

## Approved ranking and plan order (user, 2026-11-14)

The slices follow RANKED-LIST.md rows, not module groups. Each plan names the modules it touches; within a plan modules go smallest first.

| plan | rows | sites | note |
|---|---|---|---|
| 200-01 | 1, 2, 3, 4, 6 | 3 + 6 + 3 + 7 + 7 = 26 | low-risk batch, all modules |
| 200-02 | 5 | 32 | sealed-variant fields; one hierarchy per commit; before row 11 |
| 200-03 | 7, 9 | 88 + 19 | `mutable*Of` only for non-escaping locals; Pair/Triple to named data classes |
| 200-04 | 10, 11 | 11 + 31 | per-site judgement; row 11 after row 5 |
| 200-05 | 8 (limited) | measured first | only `.let` chains of three or more or nested ones, not wholesale (user decision) |

`explicitApi()` and `internal` by default before v1.0.0 stay in the closing phase. Value-class and type rows (V2, V3, V4) belong to the value-class phases; inline rows I1 and I2 to the inline-audit phase.
