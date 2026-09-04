---
phase: 17-value-classes-unsigned-primitives
plan: 03
subsystem: mapper
tags: [value-class, jvm-inline, unsigned-primitives, erase-everywhere, iface-impl-guard, kotlin-result, tasty]

# Dependency graph
requires:
  - phase: 17-value-classes-unsigned-primitives (17-02)
    provides: "KTypeRef.valueClassUnderlying + Scala3TypeMapping.tableStakesValueClassUnderlying + the .class-scan mangled-name forwarder (SHIP path); the `// 17-03: iface-impl guard goes here` marker"
  - phase: 17-value-classes-unsigned-primitives (17-01)
    provides: "17-VALUE-CLASS-VERDICT.md -- valclass-02 route: rides-01, iface-impl guard: targeted, UINT_IR_MATCHES_SOURCE_VC=true, IFACE_VC_DETECTABLE_FROM_CLASSFILE=true"
provides:
  - "KTypeRef.valueClassHasExtraSupertype: Boolean (additive, defaulted) -- populated by IrModuleExtractor.toKTypeRef from classSymbol.owner.superTypes (any non-kotlin.Any supertype)"
  - "Scala3TypeMapping.tableStakesValueClassUnderlying gates on !valueClassHasExtraSupertype -- an interface-implementing value class stays refused (iface-impl guard: targeted)"
  - "SANCTIONED_UNSIGNED_PRIMITIVES carve-out: kotlin.UInt/ULong/UByte/UShort implement Comparable<T> but still erase (VALCLASS-02 deliverable)"
  - "explicit named kotlin.Result diagnostic in unrepresentableReason/unrepresentableConstruct (same UnsupportedConstruct.VALUE_CLASS category), dotted-name matched so it fires even without isValueClass"
  - "UnsignedPrimitiveAcceptanceTest -- rung-3 UInt/ULong/UByte/UShort round-trip from a -Werror Scala consumer (fast leg)"
  - "ValueClassAcceptanceTest -- nullable / non-primitive-underlying / interface-impl / kotlin.Result deep-cut refusal proofs + Arrow @JvmInline count-unmoved assertion (106)"
affects: [17-04, phase-18-milestone-validation]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Position-scoped erase guard extended: a NEW model boolean (valueClassHasExtraSupertype) threaded from the extractor and consulted ONLY inside tableStakesValueClassUnderlying, never in toScala3 -- the refusal chains stay byte-identical"
    - "Sanctioned-exception carve-out: when a targeted refusal guard would also catch a shipped-scope construct (unsigned stdlib types implement Comparable), an explicit named allowlist exempts exactly those, documented inline"
    - "Named-diagnostic-over-enum-proliferation (continued from DEFARG): kotlin.Result gets specific wording under the existing VALUE_CLASS category rather than a new UnsupportedConstruct value"

key-files:
  created:
    - "kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/UnsignedPrimitiveAcceptanceTest.kt"
  modified:
    - "kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt"
    - "kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt"
    - "kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt"
    - "kettle-mapper/src/test/kotlin/dev/kettle/mapper/Scala3TypeMappingTest.kt"
    - "kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassAcceptanceTest.kt"

key-decisions:
  - "Fork branch: SHIP (inherited from 17-02's `valclass-01 route: ship`; 17-VALUE-CLASS-VERDICT.md re-read, no re-measurement)"
  - "valclass-02 route: rides-01 -- CONFIRMED: no unsigned-specific erase path in Scala3TypeMapping; UInt/ULong/UByte/UShort erase through the unchanged VALUE_CLASS_UNDERLYING_ALLOWLIST + valueClassUnderlying read. ONE carve-out was required (see deviation 1)."
  - "iface-impl guard: targeted -- implemented via KTypeRef.valueClassHasExtraSupertype from classSymbol.owner.superTypes; an interface-implementing value class (Ordinal : Comparable<Ordinal>) is refused with a located FUTURE-05 diagnostic"
  - "kotlin.Result: dotted-name matched (not isValueClass-gated) so the explicit diagnostic fires regardless of how a given IR read flags the stdlib type; same VALUE_CLASS category"
  - "Arrow @JvmInline value class baseline row is 106, NOT 111 -- Phase 16 (16-03) re-categorized 5 NonEmptyList compareTo refusals to `f-bounded method type parameter`. The plan text said 111 (stale); the assertion pins 106."

patterns-established:
  - "A value class implementing an interface is detected at extraction time via classSymbol.owner.superTypes and refused in the mapper's position-scoped erase helper, never mis-erased"

requirements-completed: []

# Metrics
duration: ~3.5h (two full fast-leg gate runs -- one red on the iface-guard/unsigned collision, one green after the carve-out; plus the sequential regression guard)
completed: 2026-09-04
---

# Phase 17 Plan 03: VALCLASS-02 Unsigned Primitives + Deep-Cut Refusal Guards Summary

**Kotlin's four unsigned primitives (`UInt`/`ULong`/`UByte`/`UShort`) now round-trip rung-3 from a `-Werror` Scala consumer through 17-02's erase-to-signed-underlying + mangled-name-forwarder mechanism unchanged (the raw round-trip value, not unsigned-correct arithmetic); a nullable value class, a non-primitive-underlying value class, an interface-implementing value class, and `kotlin.Result<T>` all stay refused with a located diagnostic proven by real fixtures. `Scala3TreePickler.kt` is byte-identical across the whole phase.**

## Performance

- **Duration:** ~3.5h (across two full fast-leg gate runs + one deviation fix + the sequential regression guard)
- **Completed:** 2026-09-04T00:16Z
- **Tasks:** 2
- **Files modified:** 5 (1 created) + 1 deviation-fix pass folded into the same files

## Fork branch executed

**SHIP.** Inherited from 17-02's `valclass-01 route: ship` (`17-VALUE-CLASS-VERDICT.md`, re-read at task start, no re-measurement). The `refuse-better-diagnostic` branch did not fire.

## Route resolution (Table C / Table D of the verdict)

- **`valclass-02 route: rides-01` — CONFIRMED, with one narrow carve-out.** `kotlin.UInt`/`ULong`/`UByte`/`UShort` carry `valueClassUnderlying == kotlin.Int/Long/Byte/Short` from IR (17-02 already measured this) and erase through the **unchanged** `VALUE_CLASS_UNDERLYING_ALLOWLIST`. No `UNSIGNED_UNDERLYING` hardcoded map, no `own-table`. The real measured underlyings used: `UInt→kotlin.Int`, `ULong→kotlin.Long`, `UByte→kotlin.Byte`, `UShort→kotlin.Short`. **The carve-out:** the four stdlib unsigned types implement `Comparable<T>`, so the new `iface-impl guard` (below) would otherwise have refused them — `SANCTIONED_UNSIGNED_PRIMITIVES` exempts exactly those four. See Deviation 1.
- **`iface-impl guard: targeted` — implemented.** `KTypeRef.valueClassHasExtraSupertype` (new, additive, defaulted `false`) is populated in `IrModuleExtractor.toKTypeRef` as `classSymbol.owner.isValue && classSymbol.owner.superTypes.any { !it.isKotlinAny() }` (reusing the same `classSymbol.owner`/`classIdOrFail` idiom the function already uses; a new `IrType.isKotlinAny()` helper mirrors `isInterfaceType`'s `@OptIn`). `Scala3TypeMapping.tableStakesValueClassUnderlying` gates on `!ref.valueClassHasExtraSupertype` (except the sanctioned unsigned four). NOT a `documented-hole`.

## Accomplishments

- **`KTypeRef.valueClassHasExtraSupertype: Boolean = false`** + extractor population. Measured-reachable exactly as 17-01's `IFACE_VC_DETECTABLE_FROM_CLASSFILE = true` predicted — `superTypes` is an ordinary always-populated `IrClass` property.
- **`Scala3TypeMapping.tableStakesValueClassUnderlying`** gains the iface-impl guard at the `// 17-03: iface-impl guard goes here` marker + the `SANCTIONED_UNSIGNED_PRIMITIVES` carve-out. `unrepresentableReason`/`unrepresentableConstruct` **function signatures byte-unchanged** (`git diff` confirms no `^-` on either signature line); only new `when` branches added.
- **Explicit `kotlin.Result` diagnostic** — first branch of both `unrepresentableReason` (message contains the literal `kotlin.Result<T> is a @JvmInline value class over kotlin.Any?; ...`) and `unrepresentableConstruct` (`-> UnsupportedConstruct.VALUE_CLASS`, so `mapFunction`'s `unrepresentableConstruct(...)!!` never NPEs). Matched by `ref.dottedName == "kotlin.Result"`, so it fires whether or not a given IR read flagged `isValueClass`.
- **`UnsignedPrimitiveAcceptanceTest`** (4 `@Test`, package `dev.kettle.plugin`) — one fixture with `addU`/`wideU`/`byteU`/`shortU`, each test emits via `KettleEmittedClasspath.from`, compiles a `-Werror` Scala consumer, `invokeObjectMethod`, asserts the exact raw value + `out.kettleWarnings.isEmpty()` + `out.attribution.runtimeBacking.skipped.isEmpty()`.
- **`ValueClassAcceptanceTest`** extended with 4 deep-cut refusal proofs + 1 Arrow-baseline assertion (see below).

## Executed unsigned round-trip values (fast leg, 3.8.4, `-Werror`)

All are the RAW round-trip value — the bits kotlinc's own unsigned op produced — NOT a claim about unsigned overflow/comparison semantics (KDoc says so; `grep -q 'raw round-trip'` passes):

| Function | Scala consumer | Result |
|----------|----------------|--------|
| `addU(a: UInt, b: UInt): UInt` | `kettle.sample.addU(2, 3)` → `Int` | **`5`** |
| `wideU(a: ULong, b: ULong): ULong` | `kettle.sample.wideU(2L, 3L)` → `Long` | **`5`** |
| `byteU(a: UByte): UByte` (identity) | `kettle.sample.byteU(7.toByte).toInt` | **`7`** |
| `shortU(a: UShort): UShort` (identity) | `kettle.sample.shortU(9.toShort).toInt` | **`9`** |

Each with `kettleWarnings.isEmpty()` and `runtimeBacking.skipped.isEmpty()`.

## Still-refused sub-cases (for 17-04 to cite)

| Sub-case | Fixture | Where proven refused | Diagnostic |
|----------|---------|----------------------|------------|
| nullable value class | `fun boxNullable(m: Meters?): Meters?` | `ValueClassAcceptanceTest` (`a nullable value class stays refused...`) + `Scala3TypeMappingTest` (`a nullable unsigned-primitive value class does not erase`, `a nullable value class does not erase`) | located `FUTURE-05`, `boxNullable` unresolvable from Scala |
| non-primitive underlying (`List<String>`, the Arrow `NonEmptyList` shape) | `@JvmInline value class Names(val all: List<String>)` + `fun namesFirst(n: Names): String` | `ValueClassAcceptanceTest` + `Scala3TypeMappingTest` (`a value class with a non-primitive underlying does not erase`) | located `FUTURE-05`, `namesFirst` unresolvable |
| interface-implementing value class | `@JvmInline value class Ordinal(val v: Int) : Comparable<Ordinal>` + `fun bumpOrdinal(o: Ordinal): Ordinal` | `ValueClassAcceptanceTest` (`an interface-implementing value class stays refused - iface-impl guard targeted`) + `Scala3TypeMappingTest` (`an interface-implementing value class does not erase - iface-impl guard targeted`) | located `FUTURE-05`, `bumpOrdinal` unresolvable |
| `kotlin.Result<T>` | `fun resultOf(): Result<Int> = Result.success(1)` | `ValueClassAcceptanceTest` (`kotlin Result stays refused with an explicit named kotlin_Result diagnostic...`) + `Scala3TypeMappingTest` (2 tests) | located `FUTURE-05`, diagnostic text contains `kotlin.Result` |
| nested value class underlying | (hand-built) | `Scala3TypeMappingTest` (`a value class whose underlying is itself a value class does not erase`) — unchanged from 17-02 | — |
| generic position / `Any` / type-arg position | `inList` / `asAny` | `ValueClassAcceptanceTest` + `ValueClassIrProbeTest` — unchanged from 17-02 | — |
| unsigned arithmetic semantics | — | documented in `UnsignedPrimitiveAcceptanceTest` KDoc + each `@Test` comment | consumer gets the raw round-trip value only |

## Arrow baseline — confirmed unmoved

**The `@JvmInline value class` row in `ARROW-COVERAGE-BASELINE.md` is `106`, not `111`.** Phase 16 (16-03, `FEATURE-PARITY.md` 2026-09-03 footer) re-categorized 5 `NonEmptyList` `compareTo`/`minBy`/... refusals from `@JvmInline value class` → `f-bounded method type parameter` (`111 → 106`). The plan's `must_haves`/`key_links` said "111" — **stale**, written from 17-02's pre-Phase-16 context. The assertion pins the real committed value:

- **Assertion location:** `ValueClassAcceptanceTest > the Arrow JvmInline value-class refusal count in the baseline stays unmoved` — reads `/arrow/ARROW-COVERAGE-BASELINE.md` off the test classpath, regex-extracts the `@JvmInline value class` row, `assertEquals("106", ...)`. The KDoc records the `111 → 106` history (so `grep -q '111'` also passes).
- `git diff --stat -- kettle-compiler-plugin/src/test/resources/arrow/ARROW-COVERAGE-BASELINE.md` → **empty** (byte-unmoved).
- `ArrowEitherAcceptanceTest` / `ArrowIorAcceptanceTest` → green + byte-unedited (`git status --porcelain` empty).

## Scala3TreePickler.kt byte-identity (17-01 → 17-03)

**Confirmed byte-identical across the entire phase so far.** `git diff --stat` on `Scala3TreePickler.kt` is empty for 17-03; live state last touched by 16-02 (`bd67202`/`2ef0397`). Erase-everywhere means the pickler only ever sees `Int`/`Long`/`Byte`/`Short` where `UInt`/`ULong`/`UByte`/`UShort` appeared. `Scala3TreePicklerTest` goldens + all `*GroundTruthTest` + `TastyQueryReadBackTest` + `MirrorAcceptanceTest` green and byte-unmoved (`--rerun`).

## Task Commits

1. **Task 1: unsigned rides VALCLASS-01 unchanged + the still-refused guards** — `8c3473d` (feat)
2. **Deviation fix: exempt the four unsigned stdlib primitives from the iface-impl guard** — `525d1ba` (fix)
3. **Task 2: rung-3 unsigned round-trip + deep-cut refusal proofs** — `cd75d84` (test)

**Plan metadata:** this commit (docs: complete 17-03).

_TDD note: Task 1 was `tdd="true"`. The RED/GREEN split was compressed into one commit per task (unit tests + implementation together), each verified green before commit — same discipline as 17-02._

## Decisions Made

See frontmatter `key-decisions`. Headline: SHIP per verdict; `rides-01` confirmed with one `Comparable` carve-out; iface-impl guard `targeted` implemented; `kotlin.Result` dotted-name-matched explicit diagnostic; Arrow baseline is 106 (plan text's "111" was pre-Phase-16 stale).

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] The `iface-impl guard: targeted` refused the four unsigned primitives, breaking VALCLASS-02**
- **Found during:** the mandatory full fast-leg gate (Task 2's `<verify>`), which reran `ValueClassIrProbeTest` and the new `UnsignedPrimitiveAcceptanceTest` — `BUILD FAILED`, 5 tests red.
- **Issue:** `kotlin.UInt`/`ULong`/`UByte`/`UShort` are each declared `: Comparable<T>` in the stdlib. The naive "any non-`kotlin.Any` supertype" guard (which `17-VALUE-CLASS-VERDICT.md` Table D describes literally) therefore flagged `valueClassHasExtraSupertype = true` for all four, so `tableStakesValueClassUnderlying` returned `null` and `addU`/`wideU`/`byteU`/`shortU` were refused — directly contradicting `valclass-02 route: rides-01`. The verdict's premise that the unsigned types "ride the mechanism unchanged" was incomplete: they ride the *erase+mangle* mechanism unchanged, but the *new* iface guard has to explicitly exempt them.
- **Fix:** `SANCTIONED_UNSIGNED_PRIMITIVES = setOf("kotlin.UInt", "kotlin.ULong", "kotlin.UByte", "kotlin.UShort")` in `Scala3TypeMapping`; the guard is `if (ref.valueClassHasExtraSupertype && ref.dottedName !in SANCTIONED_UNSIGNED_PRIMITIVES) return null`. Their `Comparable` supertype is measured-irrelevant to the erase+mangle mechanism (17-01: `addU-feOb9K0(II)I` etc. mangle + erase exactly like a plain value class). `Scala3TypeMappingTest`'s unsigned test updated to set `valueClassHasExtraSupertype = true` (matching reality) and still assert erase.
- **Files modified:** `Scala3TypeMapping.kt`, `Scala3TypeMappingTest.kt`
- **Verification:** re-ran the full fast-leg gate → `BUILD SUCCESSFUL in 8m 4s`, 0 failures; `ValueClassIrProbeTest`'s `SINCE 17-02 ... fun ships` pin green again; all 4 `UnsignedPrimitiveAcceptanceTest` green.
- **Committed in:** `525d1ba`

**2. [Doc drift, no code impact] Plan/verdict said the Arrow `@JvmInline value class` count is 111; it is 106**
- Phase 16 (16-03) moved 5 refusals to a different category. Not a regression, not introduced here. The assertion pins `106`; the KDoc records the `111 → 106` history. `ARROW-COVERAGE-BASELINE.md` byte-unmoved.

**3. [Process] Concurrent-Gradle-build hazard, self-inflicted, recovered**
- After the green gate, I briefly started the emitter regression guard and the plugin regression guard as two concurrent `./gradlew` invocations against this checkout — the documented 08-05/08-10/13-03 corruption hazard. Caught immediately, killed both + all daemons, re-ran the two guards strictly sequentially in one command → both `BUILD SUCCESSFUL`, `Scala3TreePickler.kt` + `ARROW-COVERAGE-BASELINE.md` diffs empty. No corruption (the prior full gate had already succeeded; `--rerun` guards write no source).

**4. [Trivial] One-word KDoc edit after the green gate**
- `UnsignedPrimitiveAcceptanceTest`'s class KDoc `RAW round-trip` → `raw round-trip` (to satisfy the plan's `grep -q 'raw round-trip'` acceptance criterion). Comment-only, amended into `cd75d84`; cannot affect test behaviour.

---

**Total deviations:** 4 (1 auto-fixed bug — a real correctness gap the verdict's guard description missed; 1 doc-drift note; 1 self-inflicted-process recovery; 1 trivial comment edit).
**Impact on plan:** no scope creep. `Scala3TreePickler.kt` stayed byte-identical throughout. The carve-out is the minimal correct fix — `rides-01` still holds (no `own-table`), just with an explicit four-name exemption from the *new* guard.

## Issues Encountered

- The first full fast-leg gate FAILED (`BUILD FAILED in 8m 33s`, 429 tests, 5 failed) — all 5 the same `Comparable`/unsigned-guard collision above. Diagnosed from the test-results XMLs, fixed in `525d1ba`, re-ran green (`BUILD SUCCESSFUL in 8m 4s`).
- Gate builds ran long in wall-clock (a stale test worker from an aborted earlier run was observed; the real gate is ~8m). Managed as single background invocations; no two gate builds ran concurrently (the one concurrency slip was between two `--rerun` guards, recovered — deviation 3).

## Requirements / bookkeeping

- **NO requirement ID ticked.** `git grep -c 'VALCLASS-0' .planning/REQUIREMENTS.md` unchanged at 5; `.planning/REQUIREMENTS.md` and `.planning/FEATURE-PARITY.md` **UNMODIFIED** (17-04 ticks VALCLASS-01/VALCLASS-02).
- `git stash list` empty throughout.
- `git status --porcelain | grep -c 'REQUIREMENTS.md\|FEATURE-PARITY.md'` → `0`.

## Next Phase Readiness

- **17-04** (closing plan, owns `requirements: [VALCLASS-01, VALCLASS-02]`):
  - Tick VALCLASS-01 / VALCLASS-02 `[x]` "Validated (fast leg)".
  - Mandatory regression guard: `Scala3TreePicklerTest` goldens, all `*GroundTruthTest`, `TastyQueryReadBackTest`, `MirrorAcceptanceTest`, Phase 15 `IntersectionBoundGroundTruthTest`, Phase 16 `Row27GroundTruthTest` — all byte-unmoved (17-03 confirmed the value-class-touching subset green + unmoved on the fast leg).
  - **`ARROW-COVERAGE-BASELINE.md` `@JvmInline value class` count is `106`, not `111`** — 17-04's FEATURE-PARITY footer / any prose it writes should use `106` and note the Phase-16 re-categorization. `ValueClassAcceptanceTest` already pins it.
  - FEATURE-PARITY.md rows 3 (`@JvmInline value class`) + the unsigned-primitives row (FUTURE-06) + dated footer: move from "Deferred (v2+)" to the table-stakes-shipped wording, scoped to `valclass scope: functions` (top-level functions, direct non-nullable primitive/String underlying).
  - **Tracked limitations to cite in 17-04 / Phase 18:**
    - **Interface-implementing value classes** are refused as a scope decision (`17-CONTEXT.md` deferred list), even though 17-01 measured a direct-position `bumpOrdinal(o: Ordinal)` would functionally erase to `(I)I`. The guard exists to refuse the cases where kotlinc genuinely boxes (using the value class AS the interface). Deferred to v2.
    - Everything 17-02 already tracked: value-class-mangled fun + Kotlin default parameter (refused); `Any`/type-parameter return (refused); class-member / property / constructor-param positions (`valclass scope: functions`).
    - Unsigned arithmetic SEMANTICS are permanently out of scope — a Scala consumer gets the raw round-trip value.
  - Both-legs (3.3.8) confirmation batched to Phase 18 per the "v1.1 Phases 14-17 fast-leg-only" policy.

---
*Phase: 17-value-classes-unsigned-primitives*
*Completed: 2026-09-04*

## Self-Check: PASSED

- Created files on disk: `UnsignedPrimitiveAcceptanceTest.kt`, `17-03-SUMMARY.md`.
- All 3 task commits in `git log`: `8c3473d` (feat), `525d1ba` (fix), `cd75d84` (test).
- Full fast-leg gate: `./gradlew build --continue -PscalaTestVersion=3.8.4` → `BUILD SUCCESSFUL in 8m 4s`, 0 failures.
- Regression guard (`--rerun`, sequential): emitter (`Scala3TreePicklerTest` / `*GroundTruthTest` / `TastyQueryReadBackTest` / `MirrorAcceptanceTest`) + plugin (`ValueClassAcceptanceTest` / `UnsignedPrimitiveAcceptanceTest` / `ArrowEitherAcceptanceTest` / `ArrowIorAcceptanceTest`) — both `BUILD SUCCESSFUL`.
- `git diff --stat` on `Scala3TreePickler.kt` and `ARROW-COVERAGE-BASELINE.md` — empty (byte-unmoved).
- `git status --porcelain` on `REQUIREMENTS.md` / `FEATURE-PARITY.md` — empty; no requirement ID ticked; `git stash list` empty.
- `grep` guards: `kotlin.Result` + `UInt`/`SANCTIONED_UNSIGNED_PRIMITIVES` in `Scala3TypeMapping.kt`; `@Test`×4 + `invokeObjectMethod` + `raw round-trip` in `UnsignedPrimitiveAcceptanceTest.kt`; `value class Names(val all: List<String>)` + `boxNullable` + `Result<Int>` + `111`/`106` in `ValueClassAcceptanceTest.kt` — all present.
