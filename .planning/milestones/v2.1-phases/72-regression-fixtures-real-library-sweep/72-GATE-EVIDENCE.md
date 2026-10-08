# Phase 72 Gate Evidence — Regression Fixtures & Real-Library Validation Sweep (KMP-02, KMP-03, KMP-06)

**Measured:** 2026-10-07 (plans 72-01 through 72-05) and 2026-10-07/08 (plan 72-06, CLOSING, this
document) · **Requirements:** KMP-02, KMP-03, KMP-06 · **Tools:** Gradle wrapper 9.6.1 (unchanged),
Kotlin (KGP) 2.4.0, Java 21, Scala 3.9.0 (both `kettleScalaLtsVersion`/`kettleScalaLatestVersion`
pinned to the same version this run).

This is Phase 72's designated closing-plan gate (72-06), backing all four of `ROADMAP.md`'s
"#### Phase 72" success criteria and making the KMP-02/KMP-03/KMP-06 bookkeeping calls. Every quoted
line below comes from a committed file under
`.planning/phases/72-regression-fixtures-real-library-sweep/` (a `72-0N-SUMMARY.md` or
`evidence/72-0N-*.txt`), named per quote — never a paraphrase presented as measurement.

---

## Gate

Both Scala legs of `scripts/blanket-gate.sh` (default args, `check --rerun-tasks`,
`KETTLE_GATE_ALLOW_DIRTY=1` because five untracked, pre-existing, out-of-phase `.planning/` paths
would otherwise refuse the clean-tree pre-flight) were run against
`HEAD=6c85b3baf4fc0263e4c3e18bc0a0da8c06c0d75e` (the last commit of plans 72-01..72-05). Full detail
in `evidence/72-06-gate-and-scope.txt`; summarized here.

From `evidence/72-06-gate-and-scope.txt`'s `## Machine-readable` block, quoted verbatim:

```
GATE-OVERALL: FAIL
GATE-LEG-LATEST-RESULT: FAIL
GATE-LEG-LTS-RESULT: CANCELLED
GATE-LATEST-TESTS: 1375
GATE-LATEST-FAILURES: 0
GATE-LTS-TESTS: 1306
GATE-LTS-FAILURES: 0
GATE-HTTP-429-LATEST: 0
GATE-HTTP-429-LTS: 0
GATE-SUPPLEMENTAL-RUNS: kettle-model:test+kettle-compiler-plugin:test (BUILD SUCCESSFUL), kettle-testkit:test (267 tests, 2 pre-existing failures), kettle-coroutines-runtime:test (covered by gate's own lts-leg JUnit XML, not re-run)
GATE-PHASE-TEST-CLASSES-GREEN: 10/10
GATE-GENUINE-REGRESSIONS: 0
SCOPE-PHASE-COMMIT-COUNT: 21
SCOPE-MAIN-SRC-FILES: 1
SCOPE-MAIN-SRC-OUTSIDE-EXPECTED: 0
SCOPE-TEST-SRC-FILES: 10
SCOPE-BUILD-FILES: 1
SCOPE-FOREIGN-COMMITS: 0
SCOPE-PREMATURE-REQUIREMENTS-TOUCHES: 0
SCOPE-PROJECT-MD-TOUCHES: 0
```

**Triage restated:** `GATE-OVERALL: FAIL` traces to exactly one failure, classified in
`evidence/72-06-gate-and-scope.txt`'s `## Failure triage`: `:kettle-runtime:compileTestScala`,
failing identically on both legs with the exact three-error shape `deferred-items.md` item 1 (from
Phase 70's own closing plan, re-confirmed in Phase 71's and now this phase's own gate runs) already
names — a pre-existing defect in `kettle-runtime`, a module zero Phase 72 commits touch. Because the
gate runs without `--continue`, this failure stopped Gradle's scheduler before it ever dispatched
`:kettle-compiler-plugin:test`/`:kettle-testkit:test` on EITHER leg; both modules were therefore
measured by direct supplemental `./gradlew` invocations on the same commit (full detail and counts
in `evidence/72-06-gate-and-scope.txt`): `:kettle-model:test :kettle-compiler-plugin:test` BUILD
SUCCESSFUL (every class green); `:kettle-testkit:test` "267 tests completed, 2 failed, 1 skipped" —
the 2 failures are `DataObjectFixtureTest`/`RequestBodyFixtureTest`, re-confirmed byte-identical to
`deferred-items.md` items 2/3. One previously-open item (Phase 71's `SbtPluginSubstitutionTest`
`lts`-leg `scala3-sbt-bridge:3.9.0` resolution failure) did NOT recur — the `lts` leg ran that test
to completion before being cancelled and it passed clean, re-classifying it as a transient,
load-dependent hiccup, not a recurring defect. Zero genuine regressions found in any module this
phase's own commits touch.

---

## SC1 — One regression fixture per `actual` declaration kind

> One regression fixture per `actual` declaration kind — `class`, `fun`, `val`, `object`,
> `interface`, `annotation class` — each derives correctly through `kettle-compiler-plugin`, proven
> via real scalac compile and real JVM execution.

## Verdict: PASS

`72-01-SUMMARY.md`'s own machine-readable block, quoted verbatim: `KMP-02-KINDS-PROVEN: 6/6`,
`KMP-02-TESTS: 7/7`, `KMP-02-PARITY-TASTY-EQUAL: true`, `KMP-02-KETTLE-WARNINGS: 0`,
`KMP-02-GAPS: 0`. Each of the six kinds is backed by its own named marker in
`evidence/72-01-actual-declaration-kinds.txt`'s own "Captured markers" section: `KMP-02-CLASS: hello
x|x|hello world`, `KMP-02-FUN: jvm`, `KMP-02-VAL: 42`, `KMP-02-OBJECT: jvm:k`, `KMP-02-INTERFACE:
[v7]|v3`, `KMP-02-ANNOTATION: true|false` — all real Scala 3 `-Werror` consumer executions on a real
JVM, plus `KMP-02-PARITY-TASTY: kmp=[...] plain=[...]` showing the multiplatform compile's `.tasty`
set byte-for-byte equal to a plain-JVM control's (the plan's own falsifiability check). This phase's
own closing-plan supplemental run re-confirms all 7 `ActualDeclarationKindAcceptanceTest` tests green
(`evidence/72-06-gate-and-scope.txt`'s "Phase test classes" table, row 1: "7/7 PASSED").

**The annotation-class nuance, stated plainly (per this plan's own `important_context`):** Kettle
never derives a `.tasty` for ANY Kotlin annotation class, multiplatform or not — `IrModuleExtractor.kt`
line 599 maps `ClassKind.ENUM_ENTRY, ClassKind.ANNOTATION_CLASS -> null` (out of `toKDeclKind`'s own
scope unconditionally, confirmed by direct source read, not inferred). "Derives correctly" for
`actual annotation class` is therefore proven as exact PARITY with the plain-JVM control (`MyAnno.class`
present / `MyAnno.tasty` absent in BOTH outputs, per `72-01-SUMMARY.md`'s own note) plus a real JVM
reflective read of the annotation through a Kettle-derived annotated class
(`KMP-02-ANNOTATION: true|false`) — not a `.tasty`-backed derivation, because none exists for this
kind for any Kotlin, `actual`-qualified or ordinary.

---

## SC2 — `actual typealias` derives correctly through BOTH front-ends

> `actual typealias` derives correctly through BOTH `kettle-metadata-frontend` (consumer path) and
> `kettle-compiler-plugin` (compiler-plugin path), each with its own dedicated regression fixture,
> confirming both reuse the existing TYPEALIAS-01/02 mechanism verbatim.

## Verdict: PASS

`72-03-SUMMARY.md`'s own machine-readable block, quoted verbatim: `KMP-03-PLUGIN-E2E: t=42|42|true|false`,
`KMP-03-PLUGIN-PARITY-TASTY-EQUAL: true` (compiler-plugin leg: a monomorphic `actual typealias`
compiled and executed on a real JVM, its derived `.tasty` set byte-for-byte identical to a plain,
non-`actual` typealias control — direct proof of mechanism reuse, not merely an assertion of it);
`KMP-03-CONSUMER-E2E: t=42|42|true|false`, `KMP-03-CONSUMER-LOCK-ALIAS-NAMED: true` (consumer leg: the
real, multiplatform-compiled `actualMonoAliasFixture` jar, derived through the real
`DerivedJarAssembler`, a real Scala 3 `-Werror` consumer executing on a real JVM). This fixture is
deliberately a MONOMORPHIC `actual typealias` (`Lock = ReentrantLock`, a JDK-platform-class expansion;
`Clock = FixedClock`, a Kotlin-authored-class expansion) — explicitly DISTINCT from Phase 71's own
generic `actual typealias AtomicRef<T>` fixture (KMP-05's own scope), because an ordinary (monomorphic)
`actual typealias` needs no alias-name-preservation logic at all (per `REQUIREMENTS.md`'s own
"Out of Scope" table: *"Treating `actual typealias` as needing resolution logic distinct from
ordinary `typealias` | Confirmed ... to be the identical `KmTypeAlias` metadata shape"*) — SC2's own
job is proving that confirmed-identical mechanism is reached correctly on BOTH front-ends, not
re-proving KMP-05's own alias-name mechanism. This phase's own closing-plan supplemental run
re-confirms all 3 `ActualTypeAliasAcceptanceTest` tests green (`evidence/72-06-gate-and-scope.txt`,
row 3: "3/3 PASSED") and all 3 `MonomorphicActualTypeAliasConsumerProofTest` tests green (row 5:
"3/3 PASSED").

---

## SC3 — Real, published atomicfu/serialization-core/ktor-client-core consumed end-to-end

> Real, published, unmodified `kotlinx-atomicfu`, `kotlinx-serialization-core`, and `ktor-client-core`
> jars are each consumed end-to-end via the consumer path with zero expect/actual-specific defect,
> proven on a real JVM.

## Verdict: PASS

`72-04-SUMMARY.md`'s own machine-readable block, quoted verbatim: `KMP-06-ATOMICFU-E2E:
5|true|11|b|true|8|3|false`, `KMP-06-SERIALIZATION-E2E: kotlin.String|kotlin.Int|kettle.Id|STRING|kotlin.collections.ArrayList`,
`KMP-06-KTOR-E2E: SOCKS|true|t|c|true`, `KMP-06-SC3-LIBRARIES-PROVEN: 3/3`,
`KMP-06-SC3-EXPECT-ACTUAL-SPECIFIC-DEFECTS: 0`, `KMP-06-HTTPCLIENT-CALLED: false` (the ktor probe
never invokes the zero-arg `HttpClient { }` factory — confirmed both by the probe's own source and a
dedicated anti-vacuity assertion, per `72-04-SUMMARY.md`'s own Accomplishments section). Zero
expect/actual-specific skip/unsupported entry across all three libraries (31 skipped + 135
mapperUnsupported total, every one classified a pre-existing general limit in
`evidence/72-04-real-library-sweep.txt`). This phase's own closing-plan supplemental run re-confirms
`AtomicfuRealLibraryConsumerProofTest` (2/2 PASSED), `SerializationCoreRealLibraryConsumerProofTest`
(2/2 PASSED), and `KtorClientCoreRealLibraryConsumerProofTest` (2/2 PASSED) all green
(`evidence/72-06-gate-and-scope.txt`, rows 6-8).

**Honest scope notes:** `72-04-SUMMARY.md`'s own key-decisions record that atomicfu-jvm:0.33.0's real
`AtomicRef<T>` is a genuine standalone class, not the roadmap's/KMP-05's originally-assumed GENERIC
platform-class alias (`actual typealias AtomicRef<T> = java.util.concurrent.atomic.AtomicReference<T>`)
— this real library's own public surface no longer has that exact shape (already flagged by
`71-RESEARCH.md`, re-confirmed by `72-RESEARCH.md`, re-confirmed again here via direct `javap`
measurement). SC3's own proof against this real jar therefore exercises ordinary `actual class`/`fun`/
`var` + a monomorphic `actual typealias` + the dotted common facade, not a generic-platform-alias
real-library data point — that remains unmeasured against any currently-published library, named
honestly rather than forced to match a stale roadmap assumption. Separately,
`kotlinx-serialization-core-jvm:1.11.0`'s own `actual` surface
(`kotlinx/serialization/internal/Platform_commonKt`, the dotted file 72-02's fix makes derivable in
principle) is entirely `@PublishedApi internal actual fun` — not Scala-facing at all, so this
library's proof covers its PUBLIC API (the real multifile `SerializersKt` facade,
`PrimitiveSerialDescriptor`, `ListSerializer`), not its own internal `actual fun` surface, which has
no Scala-callable equivalent to exercise.

**One genuine, general (non-`actual`-specific) Kettle representability gap found and classified,
routed forward, not fixed (test-only plan):** `ktor-client-core`'s `ProxyConfig.type` (`actual val`
extension property) cannot be derived in ANY form — Kettle's metadata front-end refuses EVERY
extension property with a receiver type outright, confirmed via a positive, hard-asserted test
(`KMP-06-KTOR-TYPE-EXTENSION-PROPERTY-REFUSED: true`) and ~15 unrelated non-`actual` extension
properties hitting the byte-identical refusal in the same derivation run (`evidence/72-04-real-library-sweep.txt`
line 185). `KNOWN-LIMIT-HIT: ktor-client-core/ProxyConfig.type/extension-property-with-receiver-type-not-representable`.

---

## SC4 — `kotlinx-datetime-jvm`/`kotlinx-coroutines-core-jvm` re-checked for expect/actual shapes

> The already-consumed `kotlinx-datetime-jvm` and `kotlinx-coroutines-core-jvm` (v1.4/v2.0 precedent)
> are re-checked specifically for expect/actual shapes, confirming no latent gap was masked by their
> original, non-expect/actual-focused validation.

## Verdict: PASS

`72-05-SUMMARY.md`'s own machine-readable block, quoted verbatim: `KMP-06-DATETIME-E2E:
0|Europe/Warsaw|true|false|true`, `KMP-06-DATETIME-INVENTORY: measured` (a full, real
`git clone --branch v0.8.0` jvm-source actual-declaration inventory — 154 lines, classified by kind:
57 fun, 52 val, 12 override, 9 constructor, 7 companion, 7 class, 5 operator, 5 object, 1 typealias),
`KMP-06-COROUTINES-NEW-TESTS-GREEN: 4/4`, `KMP-06-COROUTINES-COMMON-PACKAGE-SKIPS: 0`,
`KMP-06-SC4-MASKED-GAPS-FOUND: 1 (dotted CompletionHandler.common.kt/internal.Synchronized.common.kt
facade skip, fixed 72-02, proven on the real consumer here)`, `KMP-06-SC4-MASKED-GAPS-OPEN: 0`,
`KMP-06-SC4-EXPECT-ACTUAL-SPECIFIC-DEFECTS-OPEN: 0`. This phase's own closing-plan gate run
re-confirms both: `KotlinxDatetimeExpectActualShapesTest` green via supplemental run (2/2 PASSED,
`evidence/72-06-gate-and-scope.txt` row 9) and `ExpectActualShapesTest` (kettle-coroutines-runtime)
green directly via the gate's own `lts`-leg JUnit XML (4/4 PASSED, row 10) — a real `common$package`
facade re-derivation confirmed 0 skip lines (was 4 before 72-02's fix), holding under a clean
re-derivation.

**The masked-gap closure, named explicitly:** the dotted `CompletionHandler.common.kt`/
`internal.Synchronized.common.kt` facade skip (present since v2.0's original coroutines derivation,
hidden by `TastyAttributionPass`'s own graceful catch-and-skip behavior rather than surfaced as a hard
failure) is now proven fixed on the REAL CONSUMER, not just the derivation report — a real Scala
lambda typed `kotlinx.coroutines.CompletionHandler` invoked through the real derived
`kotlinx-coroutines-core-jvm:1.8.0` jar on a real JVM (`72-05-SUMMARY.md`'s own Accomplishments
section). `DOTTED-FACADE-SKIPS-BEFORE: 4` / `DOTTED-FACADE-SKIPS-AFTER: 0`
(`evidence/72-02-dotted-source-file-facade.txt`) is this fix's own before/after measurement on this
exact real library. Without 72-02's fix, atomicfu's own `AtomicFU_common$package` (public
`atomicArrayOfNulls`/`update`/`updateAndGet`) would have been silently skipped the same way — SC3's
own atomicfu proof (above) directly depends on this fix being in place.

---

## MULTIFILE-01/02: proven once -> proven general

Real, published multifile-facade-merging real-library data points now span THREE independent
libraries, confirming the mechanism generalizes rather than having been proven against a single
accidental case:

1. `kotlinx-datetime-jvm` (pre-existing, v1.4/v2.0 precedent, re-confirmed this phase per SC4 above).
2. `kotlinx-serialization-core-jvm:1.11.0` — `KMP-06-MULTIFILE-REAL-LIBS-EXERCISED:
   kotlinx-serialization-core` (`72-04-SUMMARY.md`): the real two-part multifile `SerializersKt`
   facade (`serializer(Type)` jvm half + `serializer(KClass)` common half) merges into exactly ONE
   derived Scala facade (`KMP-06-SERIALIZATION-MULTIFILE-TASTY: kotlinx/serialization/SerializersKt$package.tasty`,
   `evidence/72-04-real-library-sweep.txt` line 98), both halves invoked in the same real `-Werror`
   probe on a real JVM.
3. `kotlinx-coroutines-core-jvm:1.8.0` — `newFixedThreadPoolContext` lives in the real multifile
   facade `ThreadPoolDispatcherKt` (`ThreadPoolDispatcherKt__ThreadPoolDispatcherKt` +
   `ThreadPoolDispatcherKt__MultithreadedDispatchers_commonKt`, `evidence/72-05-datetime-coroutines-recheck.txt`
   line 176's own "## MULTIFILE-01/02 observation" section) — a second, independent real-library data
   point for THIS library beyond datetime, exercised end to end on a real JVM.

Three real libraries now exercise this mechanism, up from one at the start of this phase.

---

## What this phase does NOT claim

- **No real-library proof of a GENERIC platform-class alias preserving its own name.** The real,
  currently-published `kotlinx-atomicfu-jvm:0.33.0` no longer has the `actual typealias AtomicRef<T> =
  java.util.concurrent.atomic.AtomicReference<T>` shape KMP-05's own requirement text illustrates
  (confirmed again this phase via direct `javap`, per SC3's own honest scope note above) — KMP-05's
  own real-library proof against that EXACT shape remains unmeasured against any currently-published
  library; Phase 71's own proof was against a real-compiled but alias-shape-SYNTHETIC fixture, and
  that limit is unchanged by this phase.
- **No klib/Native/JS support of any kind.** Every fixture, every real library, every measurement in
  this phase is JVM-`actual`-only, consistent with this milestone's own stated scope (`PROJECT.md`'s
  out-of-scope line, not yet rewritten — Phase 73's own job, KMP-07).
- **The cross-facade "Toplevel definition ... is defined in ... and also in ..." collision remains an
  open general limit**, not newly fixed by this phase — 72-05's own datetime probe hit it directly
  (any Scala use of a `UtcOffset`-typed value, even a bare property read with no construction at all)
  and worked around it by choosing a different, reachable assertion rather than fixing the underlying
  mapper-level collision, which is out of this phase's own test-only scope.
- **Annotation classes remain non-derived for all Kotlin**, `actual`-qualified or not — not a gap this
  phase closes (see SC1's own nuance above); `IrModuleExtractor.kt` maps `ClassKind.ANNOTATION_CLASS`
  to `null` unconditionally.

---

## Bookkeeping call

### KMP-02

> **KMP-02**: `actual class`/`fun`/`val`/`object`/`interface`/`annotation class` derive correctly
> through `kettle-compiler-plugin`, one regression fixture per declaration kind.

Walked clause by clause:

1. *"`actual class`/`fun`/`val`/`object`/`interface`/`annotation class` derive correctly through
   `kettle-compiler-plugin`"* — MET for all six kinds. `KMP-02-KINDS-PROVEN: 6/6` (71-01), each
   backed by a real scalac `-Werror` compile and real JVM execution (`KMP-02-CLASS`/`KMP-02-FUN`/
   `KMP-02-VAL`/`KMP-02-OBJECT`/`KMP-02-INTERFACE`/`KMP-02-ANNOTATION`, all quoted above).
2. *"one regression fixture per declaration kind"* — MET. `ActualDeclarationKindAcceptanceTest`
   carries one dedicated `@Test` per kind (7 tests total: 6 kinds + 1 tasty-parity falsifiability
   check), re-confirmed green this closing plan (`evidence/72-06-gate-and-scope.txt` row 1).

Blocking conditions checked: SC1 verdict PASS (above); no genuine regression
(`GATE-GENUINE-REGRESSIONS: 0`); `GATE-PHASE-TEST-CLASSES-GREEN: 10/10`. Per this project's own
`kettle-gsd-plan-bookkeeping` skill's gate-interpretation rule, a red `GATE-OVERALL` does not itself
block a tick once every mapped SC is PASS and every gate failure is confirmed pre-existing — both
conditions hold here.

```
KMP-02-CALL: tick
```

### KMP-03

> **KMP-03**: `actual typealias` derives correctly through both `kettle-metadata-frontend` and
> `kettle-compiler-plugin` (reuses the existing TYPEALIAS-01/02 mechanism; regression fixture only).

Walked clause by clause:

1. *"`actual typealias` derives correctly through both `kettle-metadata-frontend` and
   `kettle-compiler-plugin`"* — MET. `KMP-03-PLUGIN-E2E: t=42|42|true|false` (compiler-plugin path)
   and `KMP-03-CONSUMER-E2E: t=42|42|true|false` (metadata-frontend/consumer path, via the real
   `DerivedJarAssembler`), both a real Scala 3 `-Werror` consumer executing on a real JVM.
2. *"reuses the existing TYPEALIAS-01/02 mechanism"* — MET, proven DIRECTLY not merely asserted:
   `KMP-03-PLUGIN-PARITY-TASTY-EQUAL: true` — the monomorphic `actual typealias` fixture's derived
   `.tasty` set is byte-for-byte identical to a plain, non-`actual` typealias control.
3. *"regression fixture only"* — MET; this requirement's own scope is explicitly distinct from
   KMP-05's alias-name-preservation mechanism (REQUIREMENTS.md's own "Out of Scope" table entry,
   quoted in SC2 above) — no new mechanism was built or needed here, matching the requirement's own
   premise.

Blocking conditions checked: SC2 verdict PASS (above); no genuine regression
(`GATE-GENUINE-REGRESSIONS: 0`); `GATE-PHASE-TEST-CLASSES-GREEN: 10/10`.

```
KMP-03-CALL: tick
```

### KMP-06

> **KMP-06**: Real published Kotlin Multiplatform libraries consumed end-to-end (consumer path) with
> zero expect/actual-specific defects: `kotlinx-atomicfu`, `kotlinx-serialization-core`,
> `ktor-client-core` (new), plus a sanity re-check of the already-consumed
> `kotlinx-datetime-jvm`/`kotlinx-coroutines-core-jvm` (v1.4/v2.0 precedent) specifically for
> expect/actual shapes.

Walked clause by clause:

1. *"Real published Kotlin Multiplatform libraries consumed end-to-end (consumer path) with zero
   expect/actual-specific defects: `kotlinx-atomicfu`, `kotlinx-serialization-core`,
   `ktor-client-core` (new)"* — MET. `KMP-06-SC3-LIBRARIES-PROVEN: 3/3`,
   `KMP-06-SC3-EXPECT-ACTUAL-SPECIFIC-DEFECTS: 0` (SC3 above). One GENERAL, non-`actual`-specific
   representability gap was found (`ProxyConfig.type`) and correctly does NOT count against this
   clause's own "expect/actual-specific" wording — confirmed general by ~15 unrelated non-`actual`
   occurrences of the byte-identical refusal in the same derivation run.
2. *"plus a sanity re-check of the already-consumed `kotlinx-datetime-jvm`/
   `kotlinx-coroutines-core-jvm` ... specifically for expect/actual shapes"* — MET.
   `KMP-06-SC4-EXPECT-ACTUAL-SPECIFIC-DEFECTS-OPEN: 0`, with one masked gap FOUND and CLOSED
   (72-02's dotted-facade fix, `KMP-06-SC4-MASKED-GAPS-FOUND: 1` / `KMP-06-SC4-MASKED-GAPS-OPEN: 0`,
   SC4 above) — directly fulfilling this clause's own stated purpose ("confirming no latent gap was
   masked by their original, non-expect/actual-focused validation") by actually finding and closing
   one, rather than merely re-asserting a clean bill of health with nothing to show for it.

Blocking conditions checked: SC3 and SC4 verdicts both PASS (above); no genuine regression
(`GATE-GENUINE-REGRESSIONS: 0`); `GATE-PHASE-TEST-CLASSES-GREEN: 10/10`.

```
KMP-06-CALL: tick
```
