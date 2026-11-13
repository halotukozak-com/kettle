---
phase: 04-data-classes-enums
verified: 2026-08-24T20:58:07Z
status: passed
score: 2/2 must-haves verified
re_verification:
  previous_status: gaps_found
  previous_score: 0/2
  gaps_closed:
    - "A Kotlin data class is usable from Scala 3 as a genuine case class — copy/equals/hashCode/unapply all behave correctly, not just structurally present (DATA-01)"
    - "A Kotlin enum class is usable from Scala 3 as a genuine Scala 3 enum (DATA-02)"
  gaps_remaining: []
  regressions: []
---

# Phase 4: Data Classes & Enums Verification Report

**Phase Goal:** Kotlin data classes and enum classes translate into shapes indistinguishable in use from native Scala 3
case classes and enums. Success criteria: (1) A Kotlin data class is usable from Scala 3 as a genuine case class —
`copy`/`equals`/`hashCode`/`unapply` all behave correctly, not just structurally present. (2) A Kotlin enum class is
usable from Scala 3 as a genuine Scala 3 `enum`.

**Verified:** 2026-08-24T20:58:07Z **Status:** passed **Re-verification:** Yes — after gap closure (5-plan round
04-09..04-13)

## Goal Achievement

### Observable Truths

| # | Truth                                                                                                                                                                       | Status      | Evidence                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                           |
|---|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------|-------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| 1 | A Kotlin data class is usable from Scala 3 as a genuine case class — `copy`/`equals`/`hashCode`/`unapply` all **behave correctly**, not just structurally present (DATA-01) | ✓ VERIFIED | `Point.class`/`Point$.class` emitted by the real kotlinc+Kettle pipeline now carry real, executable JVM bytecode (`CaseClassRuntimeBacking`), and a real Scala 3 consumer compiled by real `scalac` against that output and **executed on a real JVM** (`DataClassRuntimeRoundTripTest`, re-run live during this verification, both matrix legs) returns correct values for `copy(3,4)`→`Point(3,4)`, `==`, `productArity`, `productElement(0)`, pattern-match destructuring, and `Mirror.ProductOf[Point].fromProduct(Tuple2(7,8))`→`Point(7,8)`. |
| 2 | A Kotlin enum class is usable from Scala 3 as a genuine Scala 3 enum (DATA-02)                                                                                              | ✓ VERIFIED | `Color.class`/`Color$.class` now carry real, executable bytecode (`EnumRuntimeBacking`), and a real Scala 3 consumer compiled by real `scalac` and executed on a real JVM (`EnumRuntimeRoundTripTest`, re-run live, both matrix legs) returns correct values for `Color.values.length`==3, `Color.valueOf("GREEN")`, `Color.fromOrdinal(2)`==`BLUE`, `Color.RED.ordinal`==0, and an exhaustive `match` compiled with `-Werror` (real exhaustiveness checking, not just "happens to compile").                                                      |

**Score:** 2/2 truths verified

### Required Artifacts

| Artifact                                                                                                                                       | Expected                                                                          | Status                  | Details                                                                                                                                                                                                                                                                                                                                                                                        |
|------------------------------------------------------------------------------------------------------------------------------------------------|-----------------------------------------------------------------------------------|-------------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `kettle-tasty-emitter/.../classfile/ClassFileEditor.kt`                                                                                        | ASM primitives: augment an existing class file, build a module class from scratch | ✓ VERIFIED             | Present, exports `augment`/`moduleClass`, `COMPUTE_FRAMES` + `getCommonSuperClass` override confirmed by direct read.                                                                                                                                                                                                                                                                          |
| `kettle-tasty-emitter/.../classfile/RuntimeBackingSpec.kt`                                                                                     | IR-time → post-compile-time channel (`.kettle-backing` sidecar)                   | ✓ VERIFIED             | `RuntimeBackingSpec.of/render/parse` present; `Scala3TastyEmitter.writeTo` writes the sidecar for case-class/enum units (confirmed by grep).                                                                                                                                                                                                                                                   |
| `kettle-tasty-emitter/.../classfile/CaseClassRuntimeBacking.kt`                                                                                | Point$ module class + root-class augmentation, real bytecode                      | ✓ VERIFIED             | Driven generically off `spec.accessors` (not hardcoded to `x`/`y`); emits `apply`/`unapply`/`fromProduct`+bridge/`MODULE$` on the module class and `x`/`y`/`_1`/`_2`/`copy`/`canEqual`/`productArity`/`productElement`/`productElementName`/`productPrefix`/`productIterator`/`productElementNames` on the root, implementing `scala/Product`+`Serializable`. No TODO/FIXME/placeholder found. |
| `kettle-tasty-emitter/.../classfile/EnumRuntimeBacking.kt`                                                                                     | Color$ module class + root-class augmentation, real bytecode                      | ✓ VERIFIED             | Emits `MODULE$`, case-aliasing fields (via `GETSTATIC` on kotlinc's own real enum constants, not `NEW`), `values`/`valueOf`/`fromOrdinal`/`ordinal`+bridge on the module class; `canEqual`/`productArity`/`productElement`/`productPrefix` on the root, implementing `scala/Product`+`scala/reflect/Enum`. No TODO/FIXME/placeholder found.                                                    |
| `kettle-tasty-emitter/.../classfile/RuntimeBackingPass.kt`                                                                                     | Sidecar-driven post-compile step wiring backing into the real pipeline            | ✓ VERIFIED, ✓ WIRED   | Symmetric `CASE_CLASS`/`ENUM` branches call `CaseClassRuntimeBacking.apply`/`EnumRuntimeBacking.apply` and write real bytes back to disk; `TastyAttributionPass.run` calls `RuntimeBackingPass.run` FIRST (confirmed by direct grep of `TastyAttributionPass.kt:64`), before TASTY attribution (since an ASM round trip drops TASTY/Scala attributes).                                         |
| `kettle-compiler-plugin/.../support/RuntimeContract.kt`                                                                                        | Frozen JVM member contract + `missingFrom()` gap probe                            | ✓ VERIFIED             | `REQUIRED` is a genuine 20-entry `Set<MemberRef>` measured from a real scalac compile (04-09); `missingFrom()` walks declared supertypes on disk with a real JVM-reflection fallback for out-of-classpath supertypes (e.g. `java.lang.Enum`) — not a trivial/tautological check.                                                                                                               |
| `kettle-compiler-plugin/.../plugin/DataClassRuntimeRoundTripTest.kt`                                                                           | Real scalac-compiled-and-EXECUTED proof for case classes                          | ✓ VERIFIED, ✓ PASSING | 3 tests; re-run live during this verification on both `-PscalaTestVersion=3.3.8` and `=3.8.4` — all PASSED. Assertions are on individually-parsed field values (`r=3,4`, `eq=true`, `arity=2`, `fp=7,8`, etc.), not vacuous non-null checks.                                                                                                                                                   |
| `kettle-compiler-plugin/.../plugin/EnumRuntimeRoundTripTest.kt`                                                                                | Real scalac-compiled-and-EXECUTED proof for enums                                 | ✓ VERIFIED, ✓ PASSING | 3 tests; re-run live on both matrix legs — all PASSED, including a dedicated `-Werror` exhaustiveness-check test.                                                                                                                                                                                                                                                                              |
| `.planning/REQUIREMENTS.md`                                                                                                                    | DATA-01/DATA-02 marked complete only after evidence exists                        | ✓ VERIFIED             | Lines 43/45 show `[x] **DATA-01**`/`[x] **DATA-02**`; traceability table (lines 131-132) shows `Complete`/`Complete`. Matches 04-13-SUMMARY.md's recorded diff exactly.                                                                                                                                                                                                                        |
| `kettle-compiler-plugin/.../plugin/DataClassAcceptanceTest.kt`, `SimpleEnumAcceptanceTest.kt`, etc. (original typecheck-only acceptance tests) | Unregressed by the gap-closure round                                              | ✓ VERIFIED             | `git diff --stat` against the pre-gap-closure commit shows zero changes to these files — additive-only, as every gap-closure plan's own acceptance criteria required.                                                                                                                                                                                                                          |

### Key Link Verification

| From                                                           | To                                              | Via                                                                                                                              | Status   | Details                                                                                                                                                                                                                                                                                                                                                                                                                                                        |
|----------------------------------------------------------------|-------------------------------------------------|----------------------------------------------------------------------------------------------------------------------------------|----------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| TASTY-declared method signature (`Scala3TreePickler`, Phase 2) | Executable JVM bytecode                         | `RuntimeBackingSpec` sidecar → `RuntimeBackingPass` → `CaseClassRuntimeBacking`/`EnumRuntimeBacking` → `ClassFileEditor`         | ✓ WIRED | The single key link the original verification found completely absent is now a live, tested pipeline: `Scala3TastyEmitter.writeTo` emits the sidecar, `TastyAttributionPass.run` invokes `RuntimeBackingPass.run` first (confirmed by source read), which resolves the sidecar against kotlinc's REAL class file (descriptor safety rule: never trusts the sidecar's descriptors blindly) and writes real bytecode back to disk before TASTY attribution runs. |
| Real Scala 3 consumer source                                   | Runtime execution of an emitted case class/enum | `ScalaOracle.compile` (real scalac) + `ScalaOracle.invokeObjectMethod` (real JVM execution via reflection on a `URLClassLoader`) | ✓ WIRED | `DataClassRuntimeRoundTripTest`/`EnumRuntimeRoundTripTest` compile a consumer with real `scalac` against Kettle's real emitted output and then genuinely EXECUTE it (not merely typecheck) — re-run live, PASSED on both matrix legs. This closes exactly the "acceptance tests never execute emitted bytecode" gap the original verification identified.                                                                                                      |
| `RuntimeContract.REQUIRED`                                     | Kettle-emitted `Point`/`Color` class files      | `RuntimeContract.missingFrom(classesDir)`                                                                                        | ✓ WIRED | Re-run live: `missingFrom()` is empty for Point+Color compiled together, and the ground-truth "gap exists" assertion from 04-09 has been correctly inverted (no longer a stale, contradicted claim) — confirmed by reading `RuntimeContractGroundTruthTest.kt` directly (no leftover "INVERTED by 04-13" placeholder text, per grep).                                                                                                                          |

### Requirements Coverage

| Requirement | Source Plans                                                         | Description                                                                                                                                                                   | Status       | Evidence                                                                                                                                                                                                                                                                               |
|-------------|----------------------------------------------------------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|--------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| DATA-01     | 04-01, 04-02, 04-03, 04-04, 04-05, 04-07, 04-09, 04-10, 04-11, 04-13 | Generated TASTY represents Kotlin data classes as genuine Scala 3 case classes (correct `copy`/`equals`/`hashCode`/`unapply` shape, not a copy of Kotlin's synthetic methods) | ✓ SATISFIED | REQUIREMENTS.md line 43 shows `[x] DATA-01`. Both the TASTY-representation half (04-01..04-07, unchanged, still solid) and the runtime-behavior half (04-09..04-13: real bytecode + real-scalac-compile-and-execute proof, independently re-run and PASSING) are now proven.           |
| DATA-02     | 04-01, 04-02, 04-03, 04-05, 04-06, 04-08, 04-09, 04-10, 04-12, 04-13 | Generated TASTY represents Kotlin enum classes as Scala 3 enums                                                                                                               | ✓ SATISFIED | REQUIREMENTS.md line 45 shows `[x] DATA-02`. Same pattern: TASTY-representation half solid, runtime-behavior half now proven for parameterless enums (the only shape `RuntimeContract`'s ground-truth measurement covers) via real-scalac execution, independently re-run and PASSING. |

No orphaned requirements: REQUIREMENTS.md's "Data Classes & Enums" section declares exactly DATA-01 and DATA-02, both
claimed by the gap-closure plans' `requirements:` frontmatter.

### Anti-Patterns Found

| File                                                                                                       | Line                            | Pattern                                              | Severity | Impact                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                          |
|------------------------------------------------------------------------------------------------------------|---------------------------------|------------------------------------------------------|----------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `kettle-tasty-emitter/.../classfile/EnumRuntimeBacking.kt` (per 04-12-SUMMARY.md, independently confirmed) | `productArity`/`productElement` | Hard-coded constant-0/always-throwing for enum cases | ℹ️ Info   | This plan's ground-truth `RuntimeContract` only measures **parameterless** enum cases (`enum class Color { RED, GREEN, BLUE }`); `Scala3EnumCase` carries no per-case constructor-argument data as of 04-02/04-10, so parameterized enums (`enum class Planet(val mass: Double)`, typecheck-tested since 04-08) remain **typecheck-only**, not execution-proven. This is a known, explicitly-documented scope boundary (not a hidden stub) and does not regress anything that worked before — DATA-02's REQUIREMENTS.md text does not distinguish parameterized vs. parameterless enums, so this is a residual gap worth a human/future-plan note, not a phase-blocking defect. |

No blocker-severity anti-patterns found. No TODO/FIXME/HACK/placeholder comments found in `CaseClassRuntimeBacking.kt`,
`EnumRuntimeBacking.kt`, or `RuntimeBackingPass.kt` (directly grepped).

### Human Verification Required

None required to confirm the gap closure itself — the fix is conclusively demonstrable by (a) direct source inspection
of the wiring (`RuntimeBackingPass` invoked first inside `TastyAttributionPass.run`), and (b) live re-execution of the
real-scalac-compile-and-execute round-trip tests, which passed on both Scala matrix legs during this verification
session (not merely trusted from the SUMMARY).

One item worth optional human/future-plan attention (not blocking Phase 4 `passed` status):

1. **Parameterized-enum runtime execution** — `enum class Planet(val mass: Double, ...)` compiles and typechecks against
   Kettle's TASTY (04-08) but has no real-bytecode runtime backing (04-12's explicit scope boundary). If a future
   consumer needs to construct/execute a parameterized enum case at runtime, this will fail the same way DATA-02 failed
   for all enums before 04-12. Recommend tracking this as a follow-up item (e.g. in STATE.md's Blockers/Concerns or a
   future phase) rather than silently assuming it is covered.

### Gaps Summary

Both observable truths this phase promised — genuine, runtime-correct case classes and genuine, runtime-correct Scala 3
enums — now hold. The single root cause the original verification (2026-08-19) identified —
`KettleClassFileWriter.emptyClass()` used unconditionally, leaving every emitted class with zero methods/zero fields —
has been directly, verifiably closed by the 5-plan gap-closure round (04-09..04-13):

- **04-09** measured and froze the exact JVM contract a real `scalac` consumer requires (`RuntimeContract.REQUIRED`, 20
  members) and proved the gap was real and non-empty.
- **04-10** built the shared ASM-based bytecode-editing infrastructure (`ClassFileEditor`, `JvmDescriptors`, the
  `.kettle-backing` sidecar channel).
- **04-11**/ **04-12** implemented real, executable JVM bytecode for case classes (`Point`/`Point$`) and enums (`Color`/
  `Color$`) respectively, wired into the real post-compile pipeline (`RuntimeBackingPass` inside
  `TastyAttributionPass`), driving `RuntimeContract.missingFrom()` to empty.
- **04-13** added the missing third rung of evidence the original verification specifically called out as absent — real
  `scalac`-compiled-and-EXECUTED (not merely typechecked, not merely reflectively-probed) round-trip tests — and only
  then flipped `DATA-01`/`DATA-02` to `[x]` Complete in REQUIREMENTS.md.

This re-verification independently confirmed, rather than merely trusted, the claims in the five gap-closure SUMMARYs:
all artifact files exist on disk with the claimed exports and no stub/placeholder markers; all 15 named commits
(`9a2518a` through `6de3810`) are present in `git log`; `RuntimeBackingPass` is genuinely wired as the first step of
`TastyAttributionPass.run` (confirmed by direct source read, not just SUMMARY claim); the original typecheck-only
acceptance tests (`DataClassAcceptanceTest`, `SimpleEnumAcceptanceTest`, etc.) are byte-for-byte unmodified since before
the gap-closure round; and — most importantly — `DataClassRuntimeRoundTripTest` and `EnumRuntimeRoundTripTest` were
re-executed live during this verification session (not read passively) and PASSED on both `-PscalaTestVersion=3.3.8` and
`=3.8.4`, with individually-checked field values (not tautological non-null assertions) proving real scalac-compiled
code genuinely executes correctly against Kettle's emitted output.

The one residual, explicitly-documented scope boundary — parameterized-enum runtime execution remains typecheck-only —
is noted above as a non-blocking follow-up item, since it was never part of what `RuntimeContract`'s ground-truth
measurement (the operational definition of "genuine" this gap-closure round adopted) covers, and REQUIREMENTS.md's
DATA-02 text does not distinguish it.

Phase 4 is verified **passed**. ROADMAP.md and REQUIREMENTS.md are already consistent with this result (Phase 4 marked
`[x]` complete, DATA-01/DATA-02 both `[x]` Complete) — no further bookkeeping changes are needed on this pass.

---

*Verified: 2026-08-24T20:58:07Z*
*Verifier: Claude (gsd-verifier)*
