---
phase: 04-data-classes-enums
verified: 2026-08-19T00:00:00Z
status: gaps_found
score: 0/2 must-haves verified
gaps:
  - truth: "A Kotlin data class is usable from Scala 3 as a genuine case class — copy/equals/hashCode/unapply all behave correctly, not just structurally present (DATA-01)"
    status: failed
    reason: "Every Kettle-emitted .class file (case-class root and companion module alike) is written by KettleClassFileWriter.emptyClass(), which hard-codes methods_count=0 and fields_count=0. All TASTY-declared signatures (apply/copy/equals/hashCode/unapply/_1/_2/productArity/etc.) exist only in the .tasty attribute, never as JVM bytecode. A real scalac consumer typechecks against these signatures, but nothing can actually run: there is no <init> in the class file, so even constructing an instance at runtime is impossible, let alone calling copy/equals/hashCode/unapply. The phase's own acceptance tests (DataClassAcceptanceTest, DataClassUnapplyAcceptanceTest) only call ScalaOracle.compile (a pure scalac typecheck), never execute the compiled code on a JVM, so no test in the phase could have caught this. REQUIREMENTS.md itself still lists DATA-01 as `[ ] Pending`, and 04-07-SUMMARY.md/04-08-SUMMARY.md explicitly document this gap and name an unplanned 04-09 as the plan required to close it."
    artifacts:
      - path: "kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/KettleClassFileWriter.kt"
        issue: "emptyClass() always emits methods_count=0, fields_count=0 — confirmed by direct read of the file; used unconditionally for every emitted class (Scala3TastyEmitter.kt:76,94 and TastyAttributionPass.kt:74)"
      - path: "kettle-mapper/src/main/kotlin/dev/kettle/mapper/CaseClassSynthesis.kt"
        issue: "Synthesizes TASTY-level method *signatures* (copy, equals, hashCode, unapply, Mirror.Product surface) but no code path in the pipeline ever emits a JVM method body for them"
      - path: "kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DataClassAcceptanceTest.kt"
        issue: "Proves typechecking only (ScalaOracle.compile); no test executes/instantiates the emitted class on a JVM, so runtime correctness of copy/equals/hashCode/unapply is unverified by the phase's own test suite"
      - path: "kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DataClassUnapplyAcceptanceTest.kt"
        issue: "Same limitation — pattern-match destructuring is proven to typecheck, not to execute correctly"
    missing:
      - "A plan (named 04-09 in prior SUMMARYs but never created) that gives Kettle-emitted case-class/companion classes real JVM bytecode method bodies for apply/copy/equals/hashCode/toString/canEqual/productArity/productElement/_1../_N/unapply, backed by tests that actually load and execute the emitted class on a JVM (not just typecheck a consumer against it)"
  - truth: "A Kotlin enum class is usable from Scala 3 as a genuine Scala 3 enum (DATA-02)"
    status: failed
    reason: "Identical root cause to DATA-01: Kettle-emitted enum root and companion classes (Color.class / Color$.class) are also written via KettleClassFileWriter.emptyClass() with zero methods and zero fields, including no MODULE$ static field on the companion. values()/valueOf()/fromOrdinal()/ordinal() and every case val (Color.RED etc.) exist only as TASTY-declared signatures; none are backed by executable bytecode. REQUIREMENTS.md still lists DATA-02 as `[ ] Pending`, and both 04-06-SUMMARY.md and 04-08-SUMMARY.md explicitly document this and name the same unplanned 04-09 as required to close it."
    artifacts:
      - path: "kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/KettleClassFileWriter.kt"
        issue: "Same emptyClass() used for enum root and enum companion classes — no MODULE$, no method bodies for values/valueOf/fromOrdinal/ordinal, no case-val fields"
      - path: "kettle-mapper/src/main/kotlin/dev/kettle/mapper/EnumSynthesis.kt"
        issue: "Synthesizes the Mirror.Sum/enum companion scaffolding at the TASTY-signature level only; no runtime backing"
      - path: "kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SimpleEnumAcceptanceTest.kt"
        issue: "Proves typechecking + exhaustivity diagnostics only (ScalaOracle.compile); no test loads/executes the emitted enum on a JVM"
      - path: "kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/EnumClassCaseAcceptanceTest.kt"
        issue: "Same limitation for parameterised/per-entry-override enums"
    missing:
      - "The same 04-09-class plan must also give enum root/companion classes real JVM bytecode (MODULE$ initialization, values/valueOf/fromOrdinal/ordinal bodies, case-val fields), verified by tests that execute the emitted enum on a JVM"
---

# Phase 4: Data Classes & Enums Verification Report

**Phase Goal:** Kotlin data classes and enum classes translate into shapes indistinguishable in use from native Scala 3 case classes and enums. Success criteria: (1) A Kotlin data class is usable from Scala 3 as a genuine case class — copy/equals/hashCode/unapply all behave correctly, not just structurally present. (2) A Kotlin enum class is usable from Scala 3 as a genuine Scala 3 enum.

**Verified:** 2026-08-19
**Status:** gaps_found
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | A Kotlin data class is usable from Scala 3 as a genuine case class — copy/equals/hashCode/unapply all **behave correctly**, not just structurally present (DATA-01) | ✗ FAILED | Every Kettle-emitted `.class` file is written by `KettleClassFileWriter.emptyClass()`, which hard-codes `methods_count = 0` and `fields_count = 0` (confirmed by direct read of the source — see below). All synthesized case-class members exist only as TASTY-declared signatures; none have JVM bytecode bodies. A real JVM cannot even construct the class (no `<init>` bytecode), let alone execute `copy`/`equals`/`hashCode`/`unapply`. Only typechecking (`scalac` compile-only) is proven by the phase's tests. |
| 2 | A Kotlin enum class is usable from Scala 3 as a genuine Scala 3 enum (DATA-02) | ✗ FAILED | Same root cause: enum root and companion classes are emitted via the identical `emptyClass()` path with no `MODULE$`, no case-val fields, and no method bodies for `values`/`valueOf`/`fromOrdinal`/`ordinal`. Only typechecking + exhaustivity-diagnostic behavior (a `scalac`-level static check, not a runtime one) is proven. |

**Score:** 0/2 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/KettleClassFileWriter.kt` | Carrier `.class` file writer | ✓ EXISTS, ⚠️ ROOT CAUSE OF GAP | `emptyClass()` (lines 36-58) writes `constant_pool_count=5`, `methods_count=0`, `fields_count=0` unconditionally. Its own doc comment states: "The produced class is deliberately empty — public, extends `java.lang.Object`, no fields, no methods, no attributes." Used for every emitted root class and companion module class (`Scala3TastyEmitter.kt:76,94`; `TastyAttributionPass.kt:74`). |
| `kettle-mapper/src/main/kotlin/dev/kettle/mapper/CaseClassSynthesis.kt` | Case-class member/Mirror.Product synthesis | ✓ EXISTS, ✓ SUBSTANTIVE (signature level), ✗ NOT RUNTIME-WIRED | Produces `Scala3DefDef` signatures for `copy`/`equals`/`hashCode`/`unapply`/etc. and the `Mirror.Product` surface (per 04-05/04-07 SUMMARYs); no code path turns these into executable bytecode. |
| `kettle-mapper/src/main/kotlin/dev/kettle/mapper/EnumSynthesis.kt` | Enum companion/Mirror.Sum synthesis | ✓ EXISTS, ✓ SUBSTANTIVE (signature level), ✗ NOT RUNTIME-WIRED | Same pattern as `CaseClassSynthesis` for enums (per 04-05/04-06/04-08 SUMMARYs). |
| `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` | TASTY signature pickling | ✓ EXISTS, ✓ SUBSTANTIVE | Confirmed present; pickles the TASTY tree/flag shape (not bytecode) — this is the half of the problem that IS solved. |
| `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DataClassAcceptanceTest.kt` | DATA-01 real-pipeline acceptance | ✓ EXISTS, ✓ SUBSTANTIVE, ⚠️ TYPECHECK-ONLY | 8 tests, all routed through `ScalaOracle.compile`/`consumerResult` (a compile-only oracle, `ScalaCompileResult`). No test instantiates or invokes the emitted class on a JVM. |
| `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DataClassUnapplyAcceptanceTest.kt` | DATA-01 destructuring acceptance | ✓ EXISTS, ✓ SUBSTANTIVE, ⚠️ TYPECHECK-ONLY | Same pattern — 6 tests, all `ScalaOracle.compile`. |
| `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SimpleEnumAcceptanceTest.kt` | DATA-02 real-pipeline acceptance | ✓ EXISTS, ✓ SUBSTANTIVE, ⚠️ TYPECHECK-ONLY | 9 tests, all `ScalaOracle.compile`. |
| `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/EnumClassCaseAcceptanceTest.kt` | DATA-02 parameterised/override acceptance | ✓ EXISTS, ✓ SUBSTANTIVE, ⚠️ TYPECHECK-ONLY | 7 tests, all `ScalaOracle.compile`. |

### Key Link Verification

| From | To | Via | Status | Details |
|------|----|----|--------|---------|
| TASTY-declared method signature (`Scala3TreePickler`) | Executable JVM bytecode (`.class` method body) | Class-file emission (`KettleClassFileWriter`) | ✗ NOT_WIRED | `KettleClassFileWriter.emptyClass()` emits `methods_count=0` unconditionally — no signature synthesized by `CaseClassSynthesis`/`EnumSynthesis` ever reaches a real method body in the `.class` file. This is the single key link the whole phase goal depends on, and it is completely absent. |
| Acceptance test (`DataClassAcceptanceTest` etc.) | Runtime execution of emitted class | JVM instantiation/invocation | ✗ NOT_WIRED | All acceptance tests call `ScalaOracle.compile`, a pure `scalac` typecheck; none load the compiled classes into a JVM and invoke a method or read a value. The test suite cannot detect the missing-bytecode gap by construction. |

### Requirements Coverage

| Requirement | Source Plans | Description | Status | Evidence |
|-------------|-------------|--------------|--------|----------|
| DATA-01 | 04-01, 04-02, 04-03, 04-04, 04-05, 04-07 | Generated TASTY represents Kotlin data classes as genuine Scala 3 case classes (correct `copy`/`equals`/`hashCode`/`unapply` shape, not a copy of Kotlin's synthetic methods) | ✗ BLOCKED | REQUIREMENTS.md line 43 still shows `[ ] DATA-01`. TASTY-representation half is solid (04-01/04-02/04-04/04-05/04-07 acceptance evidence, all green). Runtime-behavior half is missing — see gaps above. Every plan that touched DATA-01 explicitly declined to mark it complete for this exact reason. |
| DATA-02 | 04-01, 04-02, 04-03, 04-05, 04-06, 04-08 | Generated TASTY represents Kotlin enum classes as Scala 3 enums | ✗ BLOCKED | REQUIREMENTS.md line 45 still shows `[ ] DATA-02`. Same pattern: TASTY-representation half solid (04-01/04-02/04-06/04-08), runtime-behavior half missing. |

No orphaned requirements: REQUIREMENTS.md's "Data Classes & Enums" section (lines 41-45) declares exactly DATA-01 and DATA-02 for this phase, and both are claimed by at least one plan's `requirements:` frontmatter.

### Anti-Patterns Found

| File | Line | Pattern | Severity | Impact |
|------|------|---------|----------|--------|
| `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/KettleClassFileWriter.kt` | 36-58 | `emptyClass()` — deliberate, well-documented zero-method/zero-field class file, used for every emitted class | 🛑 Blocker | This is the direct, confirmed mechanism behind both DATA-01 and DATA-02 failing. Not a hidden stub — it is documented in the file's own KDoc as intentional current scope — but it is precisely the gap the phase's success criteria call out ("behave correctly, not just structurally present"). |
| `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DataClassAcceptanceTest.kt`, `DataClassUnapplyAcceptanceTest.kt`, `SimpleEnumAcceptanceTest.kt`, `EnumClassCaseAcceptanceTest.kt` | throughout | All assertions route through `ScalaOracle.compile` (typecheck-only); none execute emitted bytecode on a JVM | ⚠️ Warning | Not itself a defect (these tests do what they say — prove TASTY-level typechecking), but it means the "genuine case class"/"genuine Scala 3 enum" claim in the phase goal has zero automated coverage anywhere in the codebase today. A human/future-plan verification step must add JVM-execution-level tests. |

### Human Verification Required

None — the gap is conclusively demonstrable by direct code inspection (`KettleClassFileWriter.emptyClass()` hard-codes zero methods/fields) and is not a matter of subjective judgment. No further human testing is needed to confirm the gap; it is only needed to confirm the *fix* once 04-09 (or equivalent) is planned and executed.

### Gaps Summary

Both observable truths this phase promised — genuine, runtime-correct case classes and genuine, runtime-correct Scala 3 enums — fail for the identical, single root cause: `KettleClassFileWriter.emptyClass()` is used unconditionally for every Kettle-emitted `.class` file and hard-codes zero methods and zero fields. The TASTY half of the problem (getting `scalac` to *typecheck* a consumer against `copy`/`equals`/`hashCode`/`unapply`/`values`/`valueOf`/`fromOrdinal` signatures) is genuinely solid — 04-01 through 04-08 collectively deliver real-kotlinc-to-real-scalac acceptance evidence, on both Scala matrix legs, that is well beyond "structurally present." But the phase's own stated success criteria explicitly require *behavioral* correctness ("behave correctly, not just structurally present"), and nothing in the codebase or its test suite proves or could prove that today, because no test in the phase ever loads or executes an emitted class on a JVM — every acceptance test bottoms out in a compile-only `ScalaOracle.compile` call.

This is not a surprise discovered by this verification: 04-07-SUMMARY.md and 04-08-SUMMARY.md both explicitly, prominently declined to mark DATA-01/DATA-02 complete for exactly this reason, named a "04-09 (runtime backing)" plan as required to close the gap, and that gap is already tracked in STATE.md's Blockers/Concerns section and in ROADMAP.md's Phase 4 entry. This verification independently confirms, by direct inspection of `KettleClassFileWriter.kt` and the acceptance-test call chains, that the claim is accurate and precisely scoped: the missing piece is JVM bytecode method bodies (and, for enums, a `MODULE$` field and case-val fields) for the already-correctly-TASTY-declared synthesized members. Phase 4 cannot reach `passed` status until a plan (the previously-named 04-09, or an equivalent) adds real bytecode backing plus tests that execute emitted classes on a JVM, and REQUIREMENTS.md's DATA-01/DATA-02 are marked complete on that evidence.

---

*Verified: 2026-08-19*
*Verifier: Claude (gsd-verifier)*
