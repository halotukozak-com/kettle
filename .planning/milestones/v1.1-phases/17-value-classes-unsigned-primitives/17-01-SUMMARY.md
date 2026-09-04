---
phase: 17-value-classes-unsigned-primitives
plan: 01
subsystem: testing
tags: [value-class, jvm-inline, unsigned-primitives, name-mangling, opaque-type, ground-truth, asm, tasty]

# Dependency graph
requires:
  - phase: 16-generic-constructor-type-inference-f-bounds
    provides: the post-Phase-16 Scala3TreePickler (primaryConstructor change) the 17-04 regression guard must confirm unmoved
provides:
  - "ValueClassIrProbeTest — kotlinc 2.4.0 measurement of the @JvmInline value-class ABI: full -impl method sets for Meters/Name, access flags, BOX_VS_ERASE_MATRIX, every -<hash> mangled name, MANGLED_METHOD_HAS_UNMANGLED_BRIDGE=false"
  - "kotlin.UInt/ULong/UByte/UShort IR-parity measurement: UINT_IR_MATCHES_SOURCE_VC=true, the four (II)I/(J)J/(B)B/(S)S descriptors, the four underlying types"
  - "IFACE_VC_DETECTABLE_FROM_CLASSFILE=true + the measured surprise that bump(Ordinal):Ordinal still erases despite Comparable"
  - "ValueClassGroundTruthTest — native scalac opaque-type Meters TASTY shape (NATIVE_OPAQUE_TYPEDEF_TAGS, OPAQUE tag 35, no TYPEBOUNDS), executes to 6.0, both legs, COMPARISON REFERENCE / NOT A TARGET"
  - "17-VALUE-CLASS-VERDICT.md — target shape: erase-everywhere; valclass-01 route: ship; valclass-02 route: rides-01; valclass scope: functions; iface-impl guard: targeted"
  - "today's FUTURE-05 refusal pinned for stretch/raw/addU (to be inverted) and for Names/asAny (to stay refused)"
affects: [17-02, 17-03, 17-04, phase-18-milestone-validation]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Ground-truth-first, no-requirement-ID measurement plan (11-01/12-01/13-01/14-01/15-01 precedent), two files across two modules (kotlinc+ASM in kettle-compiler-plugin, real-scalac TASTY dump in kettle-tasty-emitter)"
    - "Machine-readable verdict document with per-line decision-rule tables derived from measured values (13-INNER-VERDICT / 14-DEFARG-VERDICT precedent)"

key-files:
  created:
    - "kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassIrProbeTest.kt"
    - "kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ValueClassGroundTruthTest.kt"
    - ".planning/phases/17-value-classes-unsigned-primitives/17-VALUE-CLASS-VERDICT.md"
  modified: []

key-decisions:
  - "target shape: erase-everywhere — value-class name never appears in emitted TASTY; consumer sees Double/Int/String; zero Scala3TreePickler change (Table A: direct param+return erase to underlying, single-candidate mangled-name .class scan, opaque would need new OPAQUE pickler support)"
  - "valclass-01 route: ship — all Table B rows yes (erase-everywhere target, unique mangled-name match for stretch/greet, no private+synthetic bridge ambiguity)"
  - "valclass-02 route: rides-01 — UINT_IR_MATCHES_SOURCE_VC=true and addU/wideU/byteU/shortU descriptors are (II)I/(J)J/(B)B/(S)S; 17-03 is a small guards-plus-fixtures plan, no Scala3TypeMapping special-casing"
  - "valclass scope: functions — top-level functions only for the shipped tick (ModuleFacadeRuntimeBacking); class-member/property/ctor-param positions documented as a follow-up"
  - "iface-impl guard: targeted — classSymbol.owner.superTypes is reachable in IrType.toKTypeRef; 17-03 refuses a value class with any non-kotlin.Any supertype with a located diagnostic"

patterns-established:
  - "The mangle hash depends on the erased value-class parameter shape, not the full descriptor (stretch/raw/asAny all share -WBzxQrk); nullable boxes with a distinct suffix; generic position is not mangled at all"

requirements-completed: []

# Metrics
duration: ~3h (across a stop/resume; gate build 8m)
completed: 2026-09-03
---

# Phase 17 Plan 01: Value-Class & Unsigned-Primitive Ground Truth Summary

**kotlinc 2.4.0's real `@JvmInline value class` ABI is measured from bytecode (full `-impl` sets, the
box-vs-erase matrix, every `-<hash>` mangled name), `kotlin.UInt`/`ULong`/`UByte`/`UShort` are proven to
ride the same erase+mangle mechanism, the native `opaque type` shape is dumped as a comparison reference,
and `17-VALUE-CLASS-VERDICT.md` resolves the target shape to erase-everywhere with VALCLASS-01/02 both
shipping.**

## Performance

- **Duration:** ~3h (stop/resume mid-plan; fast-leg gate build 8m 2s)
- **Started:** 2026-09-03T~19:00Z
- **Completed:** 2026-09-03T20:55:29Z
- **Tasks:** 3
- **Files modified:** 3 created, 0 production

## Accomplishments

- **`ValueClassIrProbeTest`** (10 tests, both legs) — freezes, from real kotlinc 2.4.0 bytecode:
  - `METERS_METHOD_SET` / `NAME_METHOD_SET` — the full 12-method `-impl` set with access flags. Real
    `<init>(D)V` is `private synthetic` (`0x1002`); `constructor-impl(D)D` is `public static` (`0x9`)
    returning the **unboxed** underlying; `box-impl` / `unbox-impl` are `synthetic`; a public instance
    `getV()D` getter and delegating `equals`/`hashCode`/`toString` also exist.
  - `BOX_VS_ERASE_MATRIX` — `stretch-WBzxQrk(D)D`, `raw-WBzxQrk(D)D`, `asAny-WBzxQrk(D)Ljava/lang/Object;`
    (all three share `-WBzxQrk`: same erased param shape, different returns);
    `boxNullable-ZHXpzh4(Lkettle/sample/Meters;)Lkettle/sample/Meters;` (nullable BOXES, distinct suffix);
    `inList(Ljava/util/List;)I` (**not mangled** — generic position).
  - `MANGLED_METHOD_HAS_UNMANGLED_BRIDGE = false` — no plain `stretch` alongside the mangled one.
  - `UINT_IR_MATCHES_SOURCE_VC = true` — `addU-feOb9K0(II)I`, `wideU-VKZWuLQ(J)J`, `byteU-7apg3OU(B)B`,
    `shortU-xj2QHRw(S)S`; `constructor-impl` descriptors `(I)I`/`(J)J`/`(B)B`/`(S)S`; underlyings
    `kotlin.Int`/`Long`/`Byte`/`Short`. The one shape difference (`kotlin.UInt` has no public
    `getData()I`, only a `getData$annotations()` synthetic) is immaterial to the erase mechanism.
  - `IFACE_VC_SUPERTYPES = ["java.lang.Comparable"]`, `IFACE_VC_DETECTABLE_FROM_CLASSFILE = true`.
    **Surprise:** `bump(o: Ordinal): Ordinal` still compiles to erased `bump-3ee8mFU(I)I` despite
    `Ordinal : Comparable<Ordinal>` — direct-position erase is NOT suppressed by interface implementation.
  - Today's refusal pinned: `stretch`/`raw`/`addU` produce located `FUTURE-05` diagnostics and are absent
    from emitted TASTY (a `-Werror` consumer importing `kettle.sample.stretch` fails to resolve);
    `first` (`Names`, non-primitive underlying) and `asAny` (`Any`-position) likewise.
- **`ValueClassGroundTruthTest`** (4 tests, both legs) — native scalac `opaque type Meters = Double`:
  - `NATIVE_OPAQUE_TYPEDEF_TAGS = [TYPEDEF(131), IDENTtpt(111), TYPEREF(117), TERMREFpkg(64), OPAQUE(35)]`
    — a plain type-alias `TYPEDEF` plus a trailing `OPAQUE` flag byte; **NO `TYPEBOUNDS`/`TYPEBOUNDStpt`
    node**. Underlying resolves to `scala.Double`. The `meters$` module class also carries `OPAQUE`.
  - `MetersProbe.run` = `meters.raw(meters.stretch(meters.apply(3.0)))` executes to exactly `6.0` — the
    value 17-02's erase path must reproduce with the consumer writing `Double`, not `Meters`.
  - `KETTLE_EMITS_OPAQUE = false` — `Scala3TreePickler` has zero `OPAQUE` support (0-hit grep). Marked
    **COMPARISON REFERENCE, NOT A TARGET.**
- **`17-VALUE-CLASS-VERDICT.md`** — five machine-readable verdict lines, each derived by its stated
  decision-rule table, plus every measured ABI/IR/TASTY fact verbatim, the ship-or-refuse fork
  (resolved to **ship** for both VALCLASS-01 and VALCLASS-02), and the per-plan consequences + locked
  design decisions for 17-02/17-03/17-04.

## Verdict-line values

| Line | Value | Forcing decision-table row |
|------|-------|----------------------------|
| `target shape:` | `erase-everywhere` | Table A rows 1–2 both `yes` (direct param+return erase; single-candidate `.class` scan) |
| `valclass-01 route:` | `ship` | Table B all `yes` (erase-everywhere target; unique `stretch`/`greet` mangled match; no bridge ambiguity) |
| `valclass-02 route:` | `rides-01` | Table C both `yes` (`UINT_IR_MATCHES_SOURCE_VC`; four descriptors `(II)I`/`(J)J`/`(B)B`/`(S)S` in the allowlist) |
| `valclass scope:` | `functions` | 17-RESEARCH OQ4 + DEFARG-01/03 top-level-only precedent (fixture is all top-level) |
| `iface-impl guard:` | `targeted` | Table D `yes` (`classSymbol.owner.superTypes` reachable in `toKTypeRef`, already read in `extractClass`) |

## Task Commits

1. **Task 1: Measure kotlinc value-class ABI + box-vs-erase matrix + UInt/iface-impl IR probes** — `11b8c79` (test)
2. **Task 2: Dump native scalac opaque-type Meters shape** — `90f4fc3` (test)
3. **Task 3: Write 17-VALUE-CLASS-VERDICT.md + run the plan gate** — `0ed98e4` (docs)

**Plan metadata:** this commit (docs: complete 17-01)

## Files Created/Modified

- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassIrProbeTest.kt` — MEASUREMENT ONLY,
  10 `@Test`, kotlinc 2.4.0 + ASM read-back + `result.extractedModules` probe + today's refusal pin
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ValueClassGroundTruthTest.kt` — MEASUREMENT
  ONLY, 4 `@Test`, real-scalac native `opaque type` TASTY dump + probe execution, both legs
- `.planning/phases/17-value-classes-unsigned-primitives/17-VALUE-CLASS-VERDICT.md` — the machine-readable
  verdict + measured-facts record

## Decisions Made

All five verdict-line values, each derived by its stated decision rule from a measured value — see the
table above and `17-VALUE-CLASS-VERDICT.md` §"Decision rules". The ship-or-refuse fork resolved to
**ship** for both requirements: VALCLASS-01 ships table-stakes erase-everywhere + `.class`-scan
mangled-name forwarding (17-02); VALCLASS-02 rides that mechanism unchanged for the four unsigned types
(17-03); still-refused sub-cases (generic/nullable/`Any` position, non-primitive underlying, nested,
interface-implementing, `kotlin.Result`, unsigned arithmetic, class members) get located diagnostics.

## Deviations from Plan

### Deviations (Rule 3 — blocking-issue prevention)

**1. [Rule 3] Task 9/10 fixtures gained a trivial always-supported sibling function**
- **Found during:** Task 1 (writing `ValueClassIrProbeTest`)
- **Issue:** `KettleEmittedClasspath.from` has a `check(attribution.total > 0)` sanity guard. In tests 9
  and 10 every declaration in the two value-class fixtures is refused, risking a zero-TASTY abort of the
  test harness itself (not a Kettle behaviour).
- **Fix:** added a one-line `fun sanity(x: Int): Int = x` / `fun sanity2(...)` sibling source to each
  `KettleEmittedClasspath.from` call so the harness has something to attribute. Does not affect the
  `stretch`/`raw`/`addU`/`first`/`asAny` `FUTURE-05` assertions or the `-Werror` consumer check.
- **Files modified:** `ValueClassIrProbeTest.kt` (test only)
- **Verification:** both legs green.
- **Committed in:** `11b8c79`

**2. [Rule 1 — measured-not-assumed] Test 6 assertion re-framed to match real extractor behaviour**
- **Found during:** Task 1
- **Issue:** the plan's Task-1 test-6 wording ("assert the functions referencing Meters were refused")
  conflates extraction (which `KettleCompilation.compile` runs) with mapping (which it does not — refusal
  happens later, in the mapper). `result.extractedModules` still contains `stretch`/`raw` with
  `isValueClass=true` `KTypeRef`s.
- **Fix:** test 6 asserts what is actually true — `Meters`'s own `KClassDecl` is ABSENT from extraction
  (dropped at `IrModuleExtractor.kt:215`), while `stretch`/`raw` DO appear with `isValueClass=true`
  param/return `KTypeRef`s, and `constructor-impl`'s `D` return descriptor recovers the underlying from
  the compiled class. `SOURCE_VC_UNDERLYING = "kotlin.Double"`.
- **Files modified:** `ValueClassIrProbeTest.kt` (test only)
- **Committed in:** `11b8c79`

**3. [Rule 3] Real TASTY path for the native opaque dump is `meters.tasty`, not `meters$.tasty`**
- **Found during:** Task 2
- **Issue:** the plan suggested `"kettle/ref/meters$.tasty"`; real scalac writes `kettle/ref/meters.tasty`.
- **Fix:** used the real path; recorded the deviation in the test KDoc and the verdict.
- **Committed in:** `90f4fc3`

**4. [Rule 3] Native opaque probe needs a `raw` un-wrapper, not an `extension` accessor**
- **Found during:** Task 2
- **Issue:** the plan's probe `meters.stretch(meters.apply(3.0)): Double` fails to typecheck — `Meters` is
  opaque outside the object, so the result is not a `Double` at the use site.
- **Fix:** added `def raw(m: Meters): Double = m` inside `object meters` and made the probe
  `meters.raw(meters.stretch(meters.apply(3.0)))` → `6.0`.
- **Committed in:** `90f4fc3`

---

**Total deviations:** 4 (1 measurement re-framing, 3 blocking-issue prevention) — all test-only, none
touching production code or the verdict's substance.
**Impact on plan:** none — every measured fact the plan asked for was captured; the verdict lines are
exactly the plan's decision rules applied to real values.

## Issues Encountered

- The fast-leg gate (`./gradlew build --continue -PscalaTestVersion=3.8.4`) ran ~8m and was managed via a
  background task + watcher to respect the concurrent-Gradle-build corruption hazard (no second Gradle
  invocation started while it ran). `BUILD SUCCESSFUL in 8m 2s`.
- Executor was stopped once by the user mid-Task-3 and resumed cleanly from `git log` / `git status`
  (Tasks 1–2 already committed).

## Scope guard (the defining property of this plan)

- `git status --porcelain | grep -c 'src/main'` → `0`
- `git status --porcelain | grep -c 'REQUIREMENTS.md\|FEATURE-PARITY.md\|ROADMAP.md'` → `0` (before
  bookkeeping)
- `git status --porcelain -- kettle-compiler-plugin kettle-tasty-emitter kettle-model kettle-mapper` → no
  production files (both test files committed)
- `git stash list` → empty
- NO requirement ID ticked — VALCLASS-01/02 remain `- [ ]` Pending; 17-04 ticks them.

## Next Phase Readiness

- **17-02** (VALCLASS-01) can proceed directly from `17-VALUE-CLASS-VERDICT.md` §"Consequences for 17-02"
  without re-measuring: add `KTypeRef.valueClassUnderlying`, the position-scoped
  `Scala3TypeMapping.tableStakesValueClassUnderlying` helper, the `ModuleFacadeRuntimeBacking` `.class`
  mangled-name scan; `Scala3TreePickler` stays byte-identical.
- **17-03** (VALCLASS-02) rides 17-02 unchanged for the four unsigned types + adds the still-refused
  guards (nullable / non-primitive-underlying / interface-implementing / `kotlin.Result`).
- **17-04** ticks both requirements "Validated (fast leg)", runs the regression guard incl. the Arrow
  `@JvmInline value class` count unmoved at 111 and the post-Phase-16 pickler unmoved.
- No blockers.

---
*Phase: 17-value-classes-unsigned-primitives*
*Completed: 2026-09-03*

## Self-Check: PASSED

- All 3 created files + SUMMARY exist on disk.
- Task commits `11b8c79`, `90f4fc3`, `0ed98e4` all present in `git log`.
- `ValueClassIrProbeTest` has 10 `@Test`; `ValueClassGroundTruthTest` has 4 `@Test` (matches acceptance criteria).
- Fast-leg full gate `BUILD SUCCESSFUL in 8m 2s`; both new test classes green on BOTH legs (3.8.4 + 3.3.8).
- Zero production files modified; no requirement ID ticked; `git stash list` empty.
