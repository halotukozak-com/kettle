---
phase: 17-value-classes-unsigned-primitives
plan: 02
subsystem: mapper
tags: [value-class, jvm-inline, erase-everywhere, name-mangling, runtime-backing, tasty, unsigned-primitives]

# Dependency graph
requires:
  - phase: 17-value-classes-unsigned-primitives (17-01)
    provides: "17-VALUE-CLASS-VERDICT.md (valclass-01 route: ship, target shape: erase-everywhere, valclass scope: functions), the box-vs-erase matrix + every -<hash> mangled name, MANGLED_METHOD_HAS_UNMANGLED_BRIDGE=false"
  - phase: 16-generic-constructor-type-inference-f-bounds
    provides: "the post-Phase-16 Scala3TreePickler (primaryConstructor change) this plan must leave byte-identical"
provides:
  - "KTypeRef.valueClassUnderlying: KTypeRef? (additive, defaulted) populated by IrType.toKTypeRef from the value class's primary constructor -- works for source value classes AND kotlin.UInt/ULong/UByte/UShort"
  - "Scala3TypeMapping.tableStakesValueClassUnderlying(ref): position-scoped erase of a table-stakes value class to its underlying primitive/String; the unrepresentableReason/unrepresentableConstruct refusal chains are byte-unchanged"
  - "Scala3DefDef.valueClassMangledHost flag + RuntimeBackingSpec.Forwarder.HostNameResolution{EXACT,KOTLIN_VALUE_CLASS_MANGLED}"
  - "ModuleFacadeRuntimeBacking .class-scan resolution of kotlinc's -<hash> value-class-mangled host method (prefix + erased-descriptor, exactly one match; 0/>1 -> located skip)"
  - "sidecar `forwarder` line format extended additively with an optional trailing ` mangled` token (absent => EXACT)"
  - "ValueClassAcceptanceTest flipped: raw(stretch(3.0))==6.0 and label(greet(\"bob\"))==\"hi bob\" from a -Werror Scala consumer; the value-class name is absent from emitted TASTY"
affects: [17-03, 17-04, phase-18-milestone-validation]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Position-scoped type erase: a helper consulted ONLY at specific mapper call sites (mapFunction return + value params), never a toScala3 branch, so every non-table-stakes position stays refused by construction"
    - "Never-trust-a-computed-name over the real class file, extended from descriptor to NAME: resolve kotlinc's undocumented -<hash> mangle by scanning the compiled host .class (single prefix+descriptor match), skip-with-reason on ambiguity"
    - "Additive sidecar line-format evolution: append an optional trailing token, treat absent as the pre-existing default -- every older sidecar parses unchanged"

key-files:
  created:
    - "kettle-model/src/test/kotlin/dev/kettle/model/intermediate/KTypeRefTest.kt"
    - "kettle-mapper/src/test/kotlin/dev/kettle/mapper/ValueClassMappingTest.kt"
  modified:
    - "kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt"
    - "kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt"
    - "kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt"
    - "kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt"
    - "kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt"
    - "kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt"
    - "kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt"
    - "kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassAcceptanceTest.kt"
    - "kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassIrProbeTest.kt (2 stale 17-01 pins inverted, as 17-01 itself predicted)"
    - "kettle-mapper/src/test/kotlin/dev/kettle/mapper/Scala3TypeMappingTest.kt"
    - "kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ModuleFacadeRuntimeBackingTest.kt"
    - "kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingSpecTest.kt"

key-decisions:
  - "Fork branch executed: SHIP (17-VALUE-CLASS-VERDICT.md line `valclass-01 route: ship`, re-confirmed unchanged; no re-measurement)"
  - "The value-class name reaches emitted TASTY nowhere -- erase-everywhere -- so Scala3TreePickler.kt is byte-identical (acceptance criterion met, not a hope)"
  - "kotlin.UInt/ULong/UByte/UShort already ship through the SAME generic mechanism (their valueClassUnderlying reads kotlin.Int/Long/Byte/Short from IR); 17-03 becomes purely guards + a UnsignedPrimitiveAcceptanceTest, matching verdict `valclass-02 route: rides-01`"
  - "An `Any`/type-parameter RETURN position stays refused even when a parameter erased -- kotlinc BOXES the returned value class (17-01 asAny-WBzxQrk(D)Ljava/lang/Object;), which erase-everywhere cannot represent"
  - "A value-class-mangled fun with a Kotlin default parameter is refused (documented narrow gap): the reduced-arity `<name>$default` is itself mangled"

patterns-established:
  - "The runtime-backing forwarder resolves kotlinc's -<hash> name-mangle by a compiled-.class prefix+erased-descriptor scan; ambiguity (0 or >1) -> runtimeBacking.skipped with a located reason, never emitted bytecode"

requirements-completed: []

# Metrics
duration: ~2.5h (two full fast-leg gate runs, one deviation fix between them)
completed: 2026-09-03
---

# Phase 17 Plan 02: VALCLASS-01 Table-Stakes Value Classes Summary

**A Kotlin top-level function taking or returning a single-field `@JvmInline value class` over a primitive or `String`, at a direct non-nullable position, now ships: the value class is erased to its underlying type in emitted TASTY (the value-class name reaches TASTY nowhere) and a runtime-backing forwarder resolves kotlinc's real `-<hash>` name-mangled host method by scanning the compiled `.class`. `Scala3TreePickler.kt` is byte-identical.**

## Performance

- **Duration:** ~2.5h (across two full fast-leg gate runs + one deviation fix)
- **Completed:** 2026-09-03T21:40Z
- **Tasks:** 3
- **Files modified:** 8 production/test source + 2 created + 4 test edits (14 total)

## Fork branch executed

**SHIP.** `17-VALUE-CLASS-VERDICT.md` line `valclass-01 route: ship` (with `target shape: erase-everywhere`, `valclass scope: functions`). Re-read at the top of every task; no re-measurement performed. The `refuse-better-diagnostic` branch did not fire.

## Accomplishments

- **`KTypeRef.valueClassUnderlying: KTypeRef? = null`** (additive, defaulted). Populated in `IrType.toKTypeRef` with exactly the snippet the plan's `<interfaces>` gave:
  ```kotlin
  valueClassUnderlying =
      if (classSymbol.owner.isValue) {
          classSymbol.owner.primaryConstructor
              ?.parameters
              ?.singleOrNull { it.kind == IrParameterKind.Regular }
              ?.type
              ?.toKTypeRef()
      } else {
          null
      }
  ```
  **It works for `kotlin.UInt`** — measured green: `addU`'s extracted `UInt` parameter carries `valueClassUnderlying?.dottedName == "kotlin.Int"`. So 17-01's `UINT_IR_MATCHES_SOURCE_VC = true` holds at the IR level, not only in bytecode. No `@OptIn` needed — `primaryConstructor`/`parameters` do not require `UnsafeDuringIrConstructionAPI` (the same `w:` opt-in warnings already fired for the pre-existing `classIdOrFail`/`isValue` reads on `classSymbol.owner` in this function; kept consistent with local style).
- **`Scala3TypeMapping.tableStakesValueClassUnderlying(ref)`** + `VALUE_CLASS_UNDERLYING_ALLOWLIST` (`kotlin.Int/Long/Short/Byte/Boolean/Char/Float/Double/String`). Returns null for: not-a-value-class, nullable, nested value class, non-primitive underlying. `unrepresentableConstruct`/`unrepresentableReason` are **byte-unchanged** (0 lines removed from the refusal functions). Carries the `// 17-03: iface-impl guard goes here` marker.
- **`KotlinToScala3Mapper.mapFunction`** consults it first at the return-type site and the value-parameter loop; `Scala3DefDef.valueClassMangledHost` marks the affected functions. Two narrow refusals added: (a) a value-class-mangled fun with a Kotlin default parameter; (b) an `Any`/type-parameter RETURN position (deviation, see below).
- **The mangled-name scan** — `RuntimeBackingSpec.Forwarder` gains `HostNameResolution { EXACT, KOTLIN_VALUE_CLASS_MANGLED }`; `ModuleFacadeRuntimeBacking` resolves the real host method by `shape.members.keys.filter { it.startsWith("$name-") && it.endsWith(descriptor) }`, exactly one match → `INVOKESTATIC`/`INVOKEVIRTUAL` under the resolved `stretch-WBzxQrk`-style name; 0 or >1 → `runtimeBacking.skipped += "<located reason>"`, never emitted bytecode. **`forwarder.descriptor` is already the erased `(D)D`** because the mapper erased `Meters`→`Double` before `JvmDescriptors` ran.
- **Sidecar** — the `forwarder` line format is extended ADDITIVELY: an optional trailing ` mangled` token, always last (after any companion suffix). Absent ⇒ `EXACT`, so every pre-17-02 sidecar parses byte-identically. `RuntimeBackingSpecTest` round-trips it + a legacy-line compatibility assertion.
- **`ValueClassAcceptanceTest` flipped** — see "Executed consumer values" below.

## Task Commits

1. **Task 1: `KTypeRef.valueClassUnderlying` + extractor + unit tests** — `7823901` (feat)
2. **Task 2: erase at the two mapper call sites, refusal chains unchanged** — `f758b16` (feat)
3. **Task 3: `.class`-scan mangled-name resolution + flip the acceptance test** — `d55c176` (feat)
4. **Deviation fix (found by the full gate): refuse a value-class-erased fun returning `kotlin.Any` / a type parameter** — `d9aa080` (fix)

**Plan metadata:** this commit (docs: complete 17-02).

_TDD note: Tasks 1 & 2 were `tdd="true"`. The RED/GREEN split was compressed into one commit per task (tests + implementation together), each verified green before commit; the "measured, not assumed" discipline was preserved via the extracted-model probe assertions and the mapper-level behaviour tests._

## The mangled-name scan — resolved names

| Function | Scala-visible | Erased descriptor | Real kotlinc host method resolved |
|----------|---------------|-------------------|----------------------------------|
| `stretch` | `stretch` | `(D)D` | `stretch-WBzxQrk` on `kettle/sample/VCKt` (acceptance test uses `MetersKt`-shaped fixture) |
| `greet` | `greet` | `(Ljava/lang/String;)Ljava/lang/String;` | `greet-u2C2qPs` on `NameKt` |

0-candidate and >1-candidate both route to `runtimeBacking.skipped` with a located reason — proven by two dedicated `ModuleFacadeRuntimeBackingTest` cases (hand-built host `.class` with zero / two matching mangled methods → skip + `assertThrows(NoSuchMethodException)` on the module method). The EXACT path is byte-unchanged (a fourth test freezes it).

## Scala3TreePickler.kt byte-identity

**Confirmed byte-identical.** `git diff --stat` shows zero change to `Scala3TreePickler.kt` and to `Scala3TreePicklerTest.kt`. Live post-Phase-16 state: last touched by 16-02 (`bd67202` / `2ef0397`, the GENINFER-02 `primaryConstructor` change) — unmoved by this plan. The erase-everywhere shape means the pickler only ever sees `Double` / `Int` / `String` where `Meters` / `UInt` / `Name` appeared; no `OPAQUE`, no new node. **No pickler need was discovered** — the ROADMAP's "touches both shared files" claim was optimistic re: the pickler, exactly as the plan's `<objective>` flagged.

`Scala3TreePicklerTest` goldens, all `*GroundTruthTest`, `TastyQueryReadBackTest`, `MirrorAcceptanceTest`, both Arrow acceptance tests, and `ARROW-COVERAGE-BASELINE.md` — all green AND byte-unmoved on disk (`git diff --stat` empty).

## Executed consumer values (fast leg, 3.8.4, `-Werror`)

- `object Consumer { def run: Double = kettle.sample.raw(kettle.sample.stretch(3.0)) }` → **`6.0`** (the exact value 17-01's `MetersProbe.run` produced natively), with `out.kettleWarnings.isEmpty()` and `out.attribution.runtimeBacking.skipped.isEmpty()`.
- `object Consumer { def run: String = kettle.sample.label(kettle.sample.greet("bob")) }` → **`"hi bob"`**, same empty-warnings / empty-skipped assertions.
- `val f: Double => Double = kettle.sample.stretch` compiles under `-Werror` — `stretch` has Scala type `Double => Double`.
- A consumer that writes `kettle.sample.Meters(3.0)` **fails to compile** — `kettle.sample.Meters` is unresolvable; the value-class name never reached TASTY.

## Sub-cases that stay refused (covered by a green assertion)

| Sub-case | Fixture | Where asserted |
|----------|---------|----------------|
| generic position `List<Meters>` | `fun inList(xs: List<Meters>): Int` | `ValueClassAcceptanceTest` + `ValueClassMappingTest` + `ValueClassIrProbeTest` |
| nullable position `Meters?` | `fun boxNullable(m: Meters?): Meters?` | `ValueClassIrProbeTest` + `ValueClassMappingTest` |
| `Any` / type-parameter return | `fun asAny(m: Meters): Any` | `ValueClassIrProbeTest` (`asAny` pin, kept green via the deviation guard) |
| non-primitive underlying | `value class Names(val all: List<String>)` | `ValueClassIrProbeTest` + `Scala3TypeMappingTest` |
| nested value class underlying | hand-built | `Scala3TypeMappingTest` |
| type-argument position | `List<Meters>` recursion | `Scala3TypeMappingTest` (unchanged `unrepresentableReason`) |
| value-class fun + default param | `fun scaled(m: Meters, by: Double = ...)` | `ValueClassMappingTest` |

## Decisions Made

See frontmatter `key-decisions`. Headline: SHIP per verdict; erase-everywhere ⇒ pickler byte-identical; unsigned primitives already ride the generic mechanism; `Any`-return position refused (boxing).

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] An `Any` / type-parameter RETURN position was shipping when it must stay refused**
- **Found during:** the mandatory full fast-leg gate (Task 3's `<verify>` step), which reran `ValueClassIrProbeTest`.
- **Issue:** `fun asAny(m: Meters): Any` erased its parameter to `Double` and shipped. But 17-01's `BOX_VS_ERASE_MATRIX` measured `asAny-WBzxQrk(D)Ljava/lang/Object;` — kotlinc BOXES the returned value class (`box-impl`) up to `Object`. Under erase-everywhere the Scala consumer would receive a phantom `kettle.sample.Meters` instance typed `Any` — a value-class-name leak at runtime. The plan's `must_haves` and 17-01's SUMMARY both list `asAny` as a pin that MUST STAY GREEN.
- **Fix:** `KotlinToScala3Mapper.mapFunction` refuses (located `FUTURE-05` diagnostic) when `valueClassMangledHost && (fn.returnType.dottedName == "kotlin.Any" || fn.returnType.isTypeParameterRef)`.
- **Files modified:** `KotlinToScala3Mapper.kt`
- **Verification:** `ValueClassIrProbeTest` `asAny` pin green; full fast-leg gate green (`BUILD SUCCESSFUL in 8m 51s`).
- **Committed in:** `d9aa080`

**2. [Rule 1 - Bug / expected inversion] Two 17-01 measurement pins in `ValueClassIrProbeTest` went stale**
- **Found during:** the same full-gate run.
- **Issue:** 17-01 pinned `stretch`/`raw`/`addU` as refused and its own SUMMARY predicted "**EXPECTED TO BE INVERTED by 17-02 (`stretch`/`raw`) and 17-03 (`addU`)**". They now ship — `addU`/`wideU`/`byteU`/`shortU` too, because `kotlin.UInt` etc. ride the same generic mechanism (verdict `valclass-02 route: rides-01`). Also the 17-01 "KTypeRef carries NO underlying field" reflection pin was inverted (its own KDoc said "17-02 adds `valueClassUnderlying`").
- **Fix:** rewrote the two tests to assert `stretch`/`raw`/`addU`/`wideU`/`byteU`/`shortU` are NOT refused and a `-Werror` consumer resolves `stretch`, while `boxNullable`/`inList`/`asAny` stay refused from the same fixture. The `Names`/`asAny` still-refused test kept (renamed, now green via deviation 1).
- **Files modified:** `ValueClassIrProbeTest.kt` (test only)
- **Committed in:** `7823901` (the underlying-field pin) and `d9aa080` (the stretch/raw/addU pins)

**3. [Rule 3 - Plan filename drift] `Scala3Decls.kt` does not exist**
- The plan's `files_modified` and acceptance-criteria greps name `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Decls.kt`. The real file is `Scala3Tree.kt` (`data class Scala3DefDef` at :252). `valueClassMangledHost` was added there. Two acceptance-criteria grep lines that hard-code the wrong path will not match — the substance (`grep -q 'valueClassMangledHost'` in the actual model file) is satisfied.

---

**Total deviations:** 3 (2 auto-fixed bugs — one a genuine correctness gap, one the expected 17-01 pin inversion; 1 plan filename drift).
**Impact on plan:** no scope creep. The `Any`-return guard is a correctness requirement the plan's own `must_haves` demanded. `Scala3TreePickler.kt` stayed byte-identical throughout.

## Issues Encountered

- The first full fast-leg gate run FAILED on the two `ValueClassIrProbeTest` pins above (`BUILD FAILED in 10m 6s`, 420 tests, 2 failed). Diagnosed from the log, fixed in `d9aa080`, re-ran green (`BUILD SUCCESSFUL in 8m 51s`).
- Both gate runs were managed as a single background Gradle invocation with no second Gradle started concurrently (concurrent-build corruption hazard respected). `ps aux` confirmed no other session's build running in this checkout; the `kettle-lts` worktree was idle.

## Requirements / bookkeeping

- **NO requirement ID ticked.** `.planning/REQUIREMENTS.md` (`git grep -c 'VALCLASS-01\|VALCLASS-02'` unchanged at 5) and `.planning/FEATURE-PARITY.md` UNMODIFIED. 17-04 ticks VALCLASS-01/VALCLASS-02.
- `git stash list` empty throughout.

## Next Phase Readiness

- **17-03** (VALCLASS-02 + still-refused guards): the four unsigned types ALREADY ship through 17-02's mechanism unchanged — 17-03 is now purely (a) a `UnsignedPrimitiveAcceptanceTest` (rung-3 execution proof + the note that a Scala consumer gets the raw round-trip value, never unsigned-correct arithmetic), (b) the `iface-impl guard: targeted` at the `// 17-03: iface-impl guard goes here` marker in `Scala3TypeMapping.tableStakesValueClassUnderlying` (read `classSymbol.owner.superTypes`, refuse any non-`kotlin.Any` supertype), (c) an explicit named `kotlin.Result` refusal.
- **17-04** (closing): tick VALCLASS-01/02 "Validated (fast leg)"; regression guard incl. `ARROW-COVERAGE-BASELINE.md` `@JvmInline value class` count unmoved at 111 and the post-Phase-16 pickler unmoved; both showcases on the 3.8.4 leg.
- **Tracked limitations for 17-03 / 17-04 / Phase 18:**
  - A value-class-erased fun with a Kotlin **default parameter** is refused (`fun scaled(m: Meters, by: Double = 1.0)`) — the `<name>$default` is itself mangled; a documented narrow gap.
  - A value-class-erased fun returning **`kotlin.Any` / a type parameter** is refused (kotlinc boxes the returned value class).
  - **Class-member / property / constructor-parameter** value-class positions: the mapper's `mapFunction` erase is NOT gated to top-level only, so a class-member value-class fun would also erase — but the runtime-backing forwarder scan is `ModuleFacadeRuntimeBacking`-only, so a non-facade host degrades to a `runtimeBacking.skipped` located skip (safe, never mis-emitted). `valclass scope: functions` shipped scope is top-level functions; class members are a documented follow-up.
  - Both-legs (3.3.8) confirmation batched to Phase 18 per the "v1.1 Phases 14-17 fast-leg-only" policy.

---
*Phase: 17-value-classes-unsigned-primitives*
*Completed: 2026-09-03*

## Self-Check: PASSED

- All created files on disk: `KTypeRefTest.kt`, `ValueClassMappingTest.kt`, `17-02-SUMMARY.md`.
- All 4 task commits present in `git log`: `7823901`, `f758b16`, `d55c176`, `d9aa080`.
- `grep` guards: `valueClassUnderlying` in `KotlinDecls.kt` + `IrModuleExtractor.kt`; `valueClassMangledHost` in `Scala3Tree.kt`; `tableStakesValueClassUnderlying` + `VALUE_CLASS_UNDERLYING_ALLOWLIST` + `17-03: iface-impl guard` in `Scala3TypeMapping.kt`; `startsWith` + `KOTLIN_VALUE_CLASS_MANGLED` in the emitter; `invokeObjectMethod` + `runtimeBacking.skipped` + `kettleWarnings.isEmpty` + `6.0` + `FUTURE-05` in `ValueClassAcceptanceTest.kt` — all present.
- Full fast-leg gate: `./gradlew build --continue -PscalaTestVersion=3.8.4` → `BUILD SUCCESSFUL in 8m 51s`.
- Per-plan regression guard (`--rerun`): `Scala3TreePicklerTest`, all `*GroundTruthTest`, `TastyQueryReadBackTest`, `MirrorAcceptanceTest`, `ValueClassAcceptanceTest`, `ArrowEitherAcceptanceTest`, `ArrowIorAcceptanceTest` — all green; `git diff --stat` on `Scala3TreePickler.kt` / `Scala3TreePicklerTest.kt` / `ARROW-COVERAGE-BASELINE.md` empty (byte-unmoved).
- Scope: `git status --porcelain | grep -c 'REQUIREMENTS.md\|FEATURE-PARITY.md\|ROADMAP.md'` = 0 (before bookkeeping); `git stash list` empty; no requirement ID ticked.
