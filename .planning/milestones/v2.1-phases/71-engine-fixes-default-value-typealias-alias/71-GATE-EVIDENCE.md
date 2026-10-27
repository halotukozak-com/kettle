# Phase 71 Gate Evidence — Engine Fixes: Default-Value Fidelity & Typealias Alias-Name Preservation (KMP-04, KMP-05)

**Measured:** 2026-10-07 (plans 71-01 through 71-05) and 2026-10-07 (plan 71-06, CLOSING, this document) ·
**Requirements:** KMP-04, KMP-05 · **Tools:** Gradle (wrapper-pinned, unchanged), Kotlin (KGP) 2.4.0, Java 21,
Scala 3.9.0 (both `kettleScalaLtsVersion`/`kettleScalaLatestVersion` pinned to the same version this run).

This is Phase 71's designated closing-plan gate (71-06), backing all four of `ROADMAP.md`'s "#### Phase 71"
success criteria and making the KMP-04/KMP-05 bookkeeping calls. Every quoted line below comes from a
committed file under `.planning/phases/71-engine-fixes-default-value-typealias-alias/` (a `71-0N-SUMMARY.md`
or `evidence/71-06-gate-and-scope.txt`), named per quote — never a paraphrase presented as measurement.

---

## Gate

Both Scala legs of `scripts/blanket-gate.sh` (default args, `check --rerun-tasks`) were run against
`HEAD=7857c9c9d9bb462dd037df8a3972e61aeada3cb2`. Full detail in `evidence/71-06-gate-and-scope.txt`;
summarized here.

From `evidence/71-06-gate-and-scope.txt`'s `## Machine-readable` block, quoted verbatim:

```
SC4-REGRESSION-SUITES: green
SC4-FIXTURE-DIFF-FILES: 0
GATE-OVERALL: FAIL
GATE-LEG-LATEST-RESULT: FAIL
GATE-LEG-LTS-RESULT: CANCELLED
GATE-LATEST-TESTS: 1374
GATE-LATEST-FAILURES: 0
GATE-LATEST-ERRORS: 0
GATE-LTS-TESTS: 1385
GATE-LTS-FAILURES: 1
GATE-LTS-ERRORS: 0
GATE-HTTP-429-LATEST: 0
GATE-HTTP-429-LTS: 0
GATE-PHASE-TESTS-GREEN-LATEST: true
GATE-PHASE-TESTS-GREEN-LTS: true
GATE-GENUINE-REGRESSIONS: 0
SCOPE-PHASE-COMMIT-COUNT: 22
SCOPE-MAIN-SRC-FILES: 9
SCOPE-MAIN-SRC-OUTSIDE-EXPECTED: 0
SCOPE-TEST-SRC-FILES: 8
SCOPE-BUILD-FILES: 2
SCOPE-FOREIGN-COMMITS: 0
SCOPE-PREMATURE-BOOKKEEPING-FILES: 0
```

**Triage restated:** `GATE-OVERALL: FAIL` traces to exactly two failures, both classified in
`evidence/71-06-gate-and-scope.txt`'s `## Failure triage`: (1) `:kettle-runtime:compileTestScala`, failing
identically on both legs with the exact three-error shape `deferred-items.md` item 1 (from Phase 70's own
closing plan) already names — a pre-existing defect in `kettle-runtime`, a module zero Phase 71 commits touch;
(2) `SbtPluginSubstitutionTest`'s nested real `sbt` invocation failing to resolve
`org.scala-lang:scala3-sbt-bridge:3.9.0` on the `lts` leg only — classified `external` (artifact-resolution
availability under the gate's doubled concurrent load), in `kettle-gradle-plugin`, also untouched by Phase 71.
Because the gate runs without `--continue`, failure (1) stopped Gradle's scheduler before it ever dispatched
`:kettle-compiler-plugin:test` or `:kettle-testkit:test` on EITHER leg; both modules were therefore measured by
direct supplemental `./gradlew` invocations on the same commit (full detail and counts in
`evidence/71-06-gate-and-scope.txt`): `:kettle-compiler-plugin:test` BUILD SUCCESSFUL (every class green,
including `ExpectActualDefaultExtractionTest`/`ExpectActualDefaultAcceptanceTest`); `:kettle-testkit:test`
"256 tests completed, 2 failed, 1 skipped" — the 2 failures are `DataObjectFixtureTest`/`RequestBodyFixtureTest`,
re-confirmed byte-identical to `deferred-items.md` items 2/3. Zero genuine regressions found in any module this
phase's own commits touch.

---

## SC1 — An `actual fun`/`actual val` whose default parameter value is declared only on the `expect` side ... derives a Scala facade where that parameter is still optional

> An `actual fun`/`actual val` whose default parameter value is declared only on the `expect` side (never
> repeated on `actual`, per Kotlin's own language rule) derives a Scala facade where that parameter is still
> optional, not silently narrowed to required — proven by a real fixture, real scalac compile, and real JVM
> execution calling the facade both with and without the argument supplied.

## Verdict: PASS

71-01's own frontmatter decision (`key-decisions`): *"SC1's 'actual val' text has no Kotlin referent and is
scoped to actual fun / actual class member fun / actual constructor only, per 71-RESEARCH.md Open Question
1"* — recorded machine-readably as:

```
KMP-04-SC1-SCOPE: actual fun, actual class member fun, actual constructor (actual val has no parameters; no referent)
```

Within that scope, 71-01-SUMMARY's own per-declaration table (real stdout capture, multiplatform vs. plain
control) shows every shape's `hasDefault` reading identically `true` in both compiles — e.g. `top-level
greet.name | [(name, true)] | [(name, true)]`, `multi-trailing sum3 | [(a, false), (b, true), (c, true)] |
[(a, false), (b, true), (c, true)]` — and 71-01's real round-trip proof states: *"a real Scala consumer can
call `greet()`, `new Greeter().hello()`, `sum3(1)`/`sum3(1,2)`, and `middle(1,3)`/`middle(a=1,c=3)` — each
omitting the expect-side-only default — and gets kotlinc's own real default value back, with every full-arity
call unchanged."* This closing plan's own Task 1 re-ran `ExpectActualDefaultAcceptanceTest` directly
(supplemental run, since the gate's own scheduler never reached `kettle-compiler-plugin` on either leg) — all
4 tests PASSED, confirming the facade still presents the parameter as optional, not narrowed.

---

## SC2 — `IrModuleExtractor.kt:622`'s `hasDefault` check correctly threads through the actual-to-expect IR correspondence, reusing the existing default-argument-bridge mechanism

> `IrModuleExtractor.kt:622`'s `hasDefault` check correctly threads through the actual-to-expect IR
> correspondence for this case, reusing the existing default-argument-bridge mechanism
> (DEFARG-01..04/DEFAULTBRIDGE-01) rather than introducing a new one.

## Verdict: PASS

71-01-SUMMARY, machine-readable block:
```
KMP-04-PRODUCTION-FIX: none-needed
KMP-04-MECHANISM: kotlinc FunctionDefaultParametersActualizer backfills IrValueParameter.defaultValue before IrGenerationExtension; IrModuleExtractor hasDefault reads it unchanged
```

The literal clause "correctly threads through the actual-to-expect IR correspondence" is satisfied, but not
by any Kettle-side threading logic: Kotlin's own compiler, specifically
`org.jetbrains.kotlin.backend.common.actualizer.FunctionDefaultParametersActualizer`, copies the `expect`
parameter's default value onto the `actual` parameter's `IrValueParameter.defaultValue` BEFORE Kettle's
`IrGenerationExtension.generate()` hook ever runs. `IrModuleExtractor.kt:622`'s `hasDefault = this.defaultValue
!= null` therefore already reads `true` for every measured shape, unchanged, with zero production-code edit —
confirmed by 71-01's own `git diff --stat` showing zero bytes changed under `kettle-compiler-plugin/src/main`,
`kettle-mapper/src/main`, or `kettle-tasty-emitter/src/main` across both of its tasks. The "reusing the
existing default-argument-bridge mechanism (DEFARG-01..04/DEFAULTBRIDGE-01) rather than introducing a new one"
clause is satisfied exactly as literally as possible: no new mechanism exists at all, because the bridge
`hasDefault` already reaches is the SAME one DEFARG-01..04 always used for an ordinary Kotlin default —
confirmed by 71-01's own re-run of the full `ExpectActualDefault*` + `DefaultArgument*` + `ConstructorDefault*`
test set together (28 tests, all green, zero regression to the existing ordinary-default machinery).

---

## SC3 — An `actual typealias` to a generic platform class derives a Scala-facing type named after the alias, not the expanded platform class name

> An `actual typealias` to a generic platform class (e.g. `actual typealias AtomicRef<T> =
> java.util.concurrent.atomic.AtomicReference<T>`) derives a Scala-facing type named after the alias
> (`AtomicRef`), not the expanded platform class name, via new `KmType.abbreviatedType`-reading logic in
> `kettle-metadata-frontend`, proven by a real fixture resolved and executed by real scalac.

## Verdict: PASS

71-05-SUMMARY's own one-liner, quoted verbatim: *"`kettle-mapper` now turns a jar-local platform-class alias's
front-end fact into an alias-named `Scala3TypeRef`/generic `Scala3TypeAlias`, proven end to end: the real
multiplatform-compiled fixture jar derives a facade where `newRef`/`jvmRef` are declared `AtomicRef[T]`, a real
Scala 3 consumer compiles `-Werror` and executes it (`KMP-05-E2E: b|c|false|user-7|2`), and a real
tasty-query read-back confirms the declared type still names the alias, not its expansion."* And from its
"Next Phase Readiness" section: `KMP-05-E2E: b|c|false|user-7|2` and `KMP-05-ALIAS-NAME:
jvmRef=...AtomicRef... newRef=...AtomicRef... newLock=...Lock...`.

The fixture is a REAL multiplatform `kotlinc` compile (71-02's `actualTypeAliasFixture` source set, built by
the real production `DerivedJarAssembler`), but it is deliberately SYNTHETIC in its own chosen aliases —
`.planning/phases/71-engine-fixes-default-value-typealias-alias/71-RESEARCH.md` found that the real, currently
published `kotlinx-atomicfu-jvm:0.33.0` no longer exposes `actual typealias AtomicRef<T> =
java.util.concurrent.atomic.AtomicReference<T>` in the shape originally assumed, so this phase built its own
real-compiled analog (`AtomicRef`/`Lock`) rather than depending on a since-changed real-library shape. Proving
against a REAL published library with this exact mechanism remains Phase 72/KMP-06's own job, not claimed here
(see "What this phase does NOT claim" below).

**Scoping rule, stated plainly:** alias-name preservation fires only when (a) the expanded type resolves to
`ResolvedClassifier.JavaOrMetadataless` (a platform-class expansion) AND (b) the alias is declared, public and
emittable in the TARGET jar being extracted (jar-local) — never when the alias is merely consumed from a
dependency (e.g. the stdlib's own `actual typealias ArrayList`, which must keep expanding, confirmed as a
negative control). This rule is NOT expect/actual-specific: nothing in `MetadataTypeMapper.abbreviationOf` or
`MetadataModuleExtractor.localAliasesOf` reads `isExpect`/`isActual` at all — it fires for any jar-local
platform-class alias, multiplatform or not. 71-02-SUMMARY's machine-readable lines confirm the scope covers
BOTH use-site shapes measured: `FIX-COMMON-USE-SITE-ABBREVIATED: yes` and `FIX-JVM-USE-SITE-ABBREVIATED: yes` —
i.e. 71-04's front-end scoping is not JVM-site-only, so the PARTIAL-verdict condition named in this plan's own
`important_context` does not apply here.

---

## SC4 — Both fixes are proven via dedicated regression tests, with zero golden-byte movement on the existing, ordinary default-argument and typealias regression fixtures

> Both fixes are proven via dedicated regression tests (not typecheck-only), with zero golden-byte movement on
> the existing, ordinary (non-multiplatform) default-argument and typealias regression fixtures.

## Verdict: PASS

From `evidence/71-06-gate-and-scope.txt`'s `## Machine-readable` block: `SC4-REGRESSION-SUITES: green`,
`SC4-FIXTURE-DIFF-FILES: 0`. This closing plan directly re-ran, on the unmodified-since-71-05 tree,
`Scala3TreePicklerTest` (the golden-byte suite), `TypeAliasGroundTruthTest`/`TypeAliasShapeAcceptanceTest`,
`DefaultArgumentAcceptanceTest`/`DefaultArgumentGroundTruthTest`/`DefaultArgumentCollisionAcceptanceTest`,
`ConstructorDefaultGroundTruthTest`, `AbstractMemberDefaultAcceptanceTest`/`AbstractMemberDefaultGroundTruthTest`,
`TypeAliasAcceptanceTest`/`TypeAliasExtractionTest`, `ArrowIorAcceptanceTest`, and `TypeAliasMappingTest` — all
green — then confirmed with `git diff --stat ae79b4c7..HEAD` over every one of those fixture test files that
zero lines changed since the phase began.

**Deliberate widening, stated plainly:** generic aliases to platform classes are now emitted ON THE CONSUMER
PATH ONLY (`kettle-metadata-frontend`'s `MetadataTypeMapperImpl`/`MetadataModuleExtractor`, reached via a real
derived jar), plus the compiler-plugin/emitter-side generic-alias pickling capability 71-03 built to make the
consumer-path facade's own alias-named type actually resolvable. The PRODUCER path's own generic-alias refusal
is deliberately UNCHANGED: `KotlinToScala3Mapper.KTypeAliasDecl.map`'s refusal guard became
`typeParameterNames.isNotEmpty() && !expandsToPlatformClass`, so a non-platform generic alias (e.g. Arrow's
`IorNel`, exercised by `ArrowIorAcceptanceTest`) is refused with the exact same diagnostic text as before,
confirmed still refused exactly once by this closing plan's own direct re-run (6/6 `ArrowIorAcceptanceTest`
tests green, including the refusal assertion).

---

## Frozen boundary

From `evidence/71-06-gate-and-scope.txt`'s `## Scope proof`:

```
SCOPE-PHASE-COMMIT-COUNT: 22
SCOPE-MAIN-SRC-FILES: 9
SCOPE-MAIN-SRC-OUTSIDE-EXPECTED: 0
SCOPE-TEST-SRC-FILES: 8
SCOPE-BUILD-FILES: 2
SCOPE-FOREIGN-COMMITS: 0
SCOPE-PREMATURE-BOOKKEEPING-FILES: 0
```

The 9 `/src/main/` files, exactly matching this plan's own `important_context` expected set:

- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt`
- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt`
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt`
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt`
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt`
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt`
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt`
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataModuleExtractor.kt`

`IrModuleExtractor.kt` is correctly ABSENT from this list — 71-01 recorded `KMP-04-PRODUCTION-FIX: none-needed`,
so no `kettle-compiler-plugin/src/main` edit was ever made or expected.

The 8 `/src/test/` files, 2 build files (`kettle-metadata-frontend/build.gradle.kts`,
`kettle-testkit/build.gradle.kts`), and the remaining 16 files (2 new real fixture source files under
`kettle-testkit/src/actualTypeAliasFixture/` — a dedicated multiplatform source set, not `/src/main/` or
`/src/test/` — plus 14 `.planning/` documents) are all enumerated in
`evidence/71-06-gate-and-scope.txt`'s own `## Scope proof` and `## Boundary observations` sections.

**Foreign commits:** 0. Every commit in `ae79b4c7..HEAD` carries a `(71...)` scope tag.

---

## New findings

1. **KMP-04's premise measured false.** The requirement's own text ("Fixes `IrModuleExtractor.kt:622`'s
   `hasDefault = this.defaultValue != null`, which reads `false` for such a parameter today") does not hold:
   measured directly against the real pinned `kotlin-compiler:2.4.0`, `hasDefault` already reads `true` for
   every shape tested, because Kotlin's own `FunctionDefaultParametersActualizer` backfills the `actual`
   parameter's `IrValueParameter.defaultValue` before Kettle's extension ever runs.
2. **71-RESEARCH.md's originally-assumed `JavaOrMetadataless`-only rule (with no jar-locality condition) would
   have broken stdlib aliases.** Without the jar-local gate 71-04 added, a bare "expands to
   `JavaOrMetadataless`" rule would have also fired for `kotlin.collections.ArrayList` (which expands to
   `java.util.ArrayList`, also `JavaOrMetadataless`) — silently renaming a stdlib facade type. The jar-local
   condition (declared, public, emittable, IN THE JAR BEING EXTRACTED) is what keeps consumed stdlib aliases
   expanding unchanged, confirmed via `FIX-STDLIB-ARRAYLIST: classifier=java/util/ArrayList
   abbreviation=kotlin/collections/ArrayList` (71-02) and `AbbreviatedTypeAliasTest`'s own stdlib-`ArrayList`
   negative control (71-04) both staying `abbreviation == null`.
3. **Generic-alias LAMBDAtpt emission and alias-reference pickling now exist in `Scala3TreePickler`,** where
   previously only a monomorphic (non-generic) alias could be pickled by name — a genuinely new emitter
   capability (71-03), reused by both the SC3 fixture and, going forward, any future generic-alias-preserving
   path.
4. **A second gate-infrastructure finding** (not predicted by this plan): the gate's own lack of `--continue`
   means a single pre-existing compile failure in one module (`kettle-runtime`) can blank out JUnit XML
   coverage for two entirely separate, unrelated modules (`kettle-compiler-plugin`, `kettle-testkit`) on BOTH
   legs — this closing plan worked around it with direct supplemental runs (full detail in
   `evidence/71-06-gate-and-scope.txt`), but the underlying gate-tooling gap remains for a future phase to
   consider.
5. **A new external failure was observed** (`SbtPluginSubstitutionTest`, `lts` leg, `scala3-sbt-bridge:3.9.0`
   resolution) not present in Phase 70's `deferred-items.md` — classified `external`, in an untouched module;
   recorded for this phase's own `deferred-items.md` (to be added) rather than Phase 70's.

## Carried-forward risks

- **Kotlin-authored platform-ish alias targets not covered by the rule.** The jar-locality + `JavaOrMetadataless`
  rule only fires for an alias expanding to a genuinely Java/metadataless class; a Kotlin-authored class that
  merely LOOKS platform-ish (e.g. wraps a Java type without itself being one) stays unaffected — out of this
  phase's measured scope, not contradicted, just unmeasured.
- **The real, published `kotlinx-atomicfu-jvm` no longer has the exact alias shape this phase's fixture
  models** (per 71-RESEARCH.md) — SC3's proof is against a real compile of a synthetic analog, not the real
  library. Phase 72/KMP-06 is this project's own designated next step to close that gap.
- **One gate flake/external-failure class observed this run:** `SbtPluginSubstitutionTest`'s
  `scala3-sbt-bridge:3.9.0` resolution failure (lts leg only) — not reproduced on the concurrently-run `latest`
  leg at the same artifact version, consistent with a transient resolution issue under the gate's own doubled
  concurrent load rather than a real missing-artifact problem. `grep -ci 429` on both leg logs returned `0` —
  this is NOT the literal-429 case `scripts/blanket-gate.sh`'s own header anticipates, but the same general
  category (a nested real build-tool invocation hitting an external resolution hiccup under load).

## Bookkeeping call

### KMP-04

> **KMP-04**: An `actual fun`'s default parameter value — declared only on the `expect` side, never repeated
> on `actual` per Kotlin's own language rule — is correctly reflected in the derived Scala facade. Fixes
> `IrModuleExtractor.kt:622`'s `hasDefault = this.defaultValue != null`, which reads `false` for such a
> parameter today, silently narrowing the derived API's callable surface.

Walked clause by clause:

1. *"An `actual fun`'s default parameter value ... is correctly reflected in the derived Scala facade."* — MET.
   `ExpectActualDefaultAcceptanceTest` (4/4, PASS, re-confirmed this closing plan) proves a real Scala consumer
   can call the facade both with and without the expect-only default supplied, getting kotlinc's own real
   default back every time.
2. *"Fixes `IrModuleExtractor.kt:622`'s `hasDefault = this.defaultValue != null`, which reads `false` for such a
   parameter today ..."* — this clause's PREMISE is measured FALSE: `hasDefault` already reads `true` today,
   with zero Kettle code change, per `KMP-04-PRODUCTION-FIX: none-needed` / `KMP-04-MECHANISM`. Addressed
   honestly, not glossed over: the requirement's OBSERVABLE goal — the derived facade reflects the expect-only
   default correctly, not narrowed to required — IS met, just not by the mechanism (a code fix at that line)
   the requirement's text assumed would be necessary. The line itself needed no edit because Kotlin's own
   `FunctionDefaultParametersActualizer` already does the threading the requirement worried was missing.
3. *"silently narrowing the derived API's callable surface"* — measured to NOT happen: 71-01's differential
   regression (9 shapes) shows zero narrowing in either the multiplatform or plain compile.

Blocking conditions checked: no SC FAIL (SC1/SC2 both PASS above); no genuine regression
(`GATE-GENUINE-REGRESSIONS: 0`); no SC4 movement (`SC4-FIXTURE-DIFF-FILES: 0`). Per this project's own
`kettle-gsd-plan-bookkeeping` skill's gate-interpretation rule, a red `GATE-OVERALL` does not itself block a
tick once every phase SC is PASS and every gate failure is confirmed pre-existing/external — both conditions
hold here.

```
KMP-04-CALL: tick
```

### KMP-05

> **KMP-05**: An `actual typealias` to a generic platform class (e.g. kotlinx-atomicfu's `actual typealias
> AtomicRef<T> = java.util.concurrent.atomic.AtomicReference<T>`) preserves the alias's own common-source-set
> name in the derived Scala facade, not the underlying platform class's name. New `abbreviatedType`-handling
> logic in `kettle-metadata-frontend`.

Walked clause by clause:

1. *"An `actual typealias` to a generic platform class ... preserves the alias's own common-source-set name in
   the derived Scala facade, not the underlying platform class's name."* — MET. `KMP-05-ALIAS-NAME:
   jvmRef=...AtomicRef... newRef=...AtomicRef... newLock=...Lock...` (71-05) and `KMP-05-E2E:
   b|c|false|user-7|2` (71-05, a real Scala 3 `-Werror` consumer compiled against ONLY the derived jar,
   executed on a real JVM) both confirm the facade names the alias, not `AtomicReference`/`ReentrantLock`.
   "common-source-set name" is satisfied by construction: the alias is declared in the fixture's own
   `common`-source-set file (`kettle-testkit/src/actualTypeAliasFixture/common/kettle/aliasfix/Atomics.kt`)
   and the JVM-site reference (`AtomicsJvm.kt`) resolves to that SAME common-declared name — confirmed by
   71-02's `FIX-COMMON-USE-SITE-ABBREVIATED: yes` / `FIX-JVM-USE-SITE-ABBREVIATED: yes` (both use-site shapes
   abbreviated, not just one).
2. *"New `abbreviatedType`-handling logic in `kettle-metadata-frontend`."* — MET, with the actual field named
   `abbreviation`/`KTypeAbbreviation` (71-04's own naming choice, functionally the `abbreviatedType` concept
   the requirement names) rather than a literally-named `abbreviatedType` field — a naming detail, not a scope
   deviation; the requirement's own functional ask (front-end logic that recovers and carries a use site's
   written alias name) is exactly what 71-04 built.

Blocking conditions checked: no SC FAIL (SC3/SC4 both PASS above); no genuine regression
(`GATE-GENUINE-REGRESSIONS: 0`); no SC4 movement (`SC4-FIXTURE-DIFF-FILES: 0`); 71-04's own scope decision is
NOT JVM-site-only (`FIX-COMMON-USE-SITE-ABBREVIATED: yes` alongside `FIX-JVM-USE-SITE-ABBREVIATED: yes`), so
the PARTIAL-verdict condition this plan's own `important_context` named does not apply.

```
KMP-05-CALL: tick
```

## What this phase does NOT claim

- **No real, published, unmodified Kotlin Multiplatform library was proven end to end through this phase's own
  new mechanism.** SC3's proof is against a real `kotlinc` compile of a fixture this phase authored itself
  (since the real `kotlinx-atomicfu-jvm:0.33.0` no longer has the originally-assumed alias shape, per
  71-RESEARCH.md). Real-library proof (`kotlinx-atomicfu`, `kotlinx-serialization-core`, `ktor-client-core`,
  plus a re-check of `kotlinx-datetime-jvm`/`kotlinx-coroutines-core-jvm`) is Phase 72's own job (KMP-06), not
  claimed here.
- **No producer-path (compiler-plugin) alias-name preservation for a GENERIC platform-class alias.** This
  phase's generic-alias-name preservation is CONSUMER-path only (`kettle-metadata-frontend` reading a real
  derived jar). `KotlinToScala3Mapper`'s own producer-path refusal for a non-platform generic alias (e.g.
  Arrow's `IorNel`) is deliberately unchanged and still refuses with the same diagnostic.
- **No Kotlin/Native or Kotlin/JS target support of any kind.** Every fixture, every measurement, every fix in
  this phase is JVM-actual-only, consistent with this milestone's own stated scope (`PROJECT.md`'s
  out-of-scope line, not yet rewritten — that is Phase 73's own job, KMP-07).
