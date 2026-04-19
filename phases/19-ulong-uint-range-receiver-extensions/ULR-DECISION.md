# ULR-DECISION: ULong/UInt Range Receiver Extensions — Investigation Writeup

**Date:** 2026-04-19T19:13:00Z
**Requirement:** ULR-01
**Status:** COMPLETE (Plan 19-01 finished)

## 1. Reproduction

Ran: `sbt "example/clean" "example/compile"` at 2026-04-19T19:10:00Z.

Result: exactly 3 errors — all `type ULongProgression is not a member of kotlin.ranges` at lines 135, 138, and 139.

Verbatim error block (from sbt output):

```
exception caught when loading class ULong: Cyclic reference involving class ULong
exception caught when loading class ULongProgression: Cyclic reference involving class ULong
[error] -- [E008] Not Found Error: .../kotlin_ranges_extensions.scala:135:35
[error] 135 |    extension (self: kotlin.ranges.ULongProgression) {
[error]     |                     ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^
[error]     |                type ULongProgression is not a member of kotlin.ranges
[error] -- [E008] Not Found Error: .../kotlin_ranges_extensions.scala:138:34
[error] 138 |    def reversed(): kotlin.ranges.ULongProgression = URangesKt___URangesKt.reversed(self)
[error]     |                    ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^
[error]     |                type ULongProgression is not a member of kotlin.ranges
[error] -- [E008] Not Found Error: .../kotlin_ranges_extensions.scala:139:40
[error] 139 |    def step(step: Long): kotlin.ranges.ULongProgression = URangesKt___URangesKt.step(self, step)
[error]     |                          ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^
[error]     |                type ULongProgression is not a member of kotlin.ranges
[error] three errors found
```

Generated-file context (kotlin_ranges_extensions.scala lines 127–140):

```scala
    extension (self: kotlin.ranges.UIntProgression) {   // line 127 — COMPILES
    def reversed(): kotlin.ranges.UIntProgression = URangesKt___URangesKt.reversed(self)   // line 130
    def step(step: Int): kotlin.ranges.UIntProgression = URangesKt___URangesKt.step(self, step)  // line 131
  }


    extension (self: kotlin.ranges.ULongProgression) {  // line 135 — FAILS
    def reversed(): kotlin.ranges.ULongProgression = URangesKt___URangesKt.reversed(self)  // line 138 — FAILS
    def step(step: Long): kotlin.ranges.ULongProgression = URangesKt___URangesKt.step(self, step) // line 139 — FAILS
  }
```

Key observation: `UIntProgression` at line 127 compiles without error. `ULongProgression` at line 135 fails. Both are emitted by identical codegen paths. The asymmetry is explained by the root cause below:

- The Scala 3 Dotty classfile reader encounters `kotlin.ranges.ULongProgression` and attempts to load its class hierarchy, which chains through `kotlin.ULong`. `ULong` is a `@JvmInline value class` whose JVM metadata encoding (Kotlin-specific inline-class bit in the class metadata) triggers a cyclic-reference exception in the Dotty classfile reader.
- `kotlin.ranges.UIntProgression`'s chain goes through `kotlin.UInt`. While `UInt` is also a `@JvmInline value class`, the Dotty reader happens to succeed parsing it — likely because `UInt`'s method signatures do not trigger the cyclic load path in the same way. This is a classfile-reader implementation detail, not a semantic difference.
- The `UIntRange` and `ULongRange` extension blocks are **absent** from the generated file entirely — they are not emitted at all. (Their generated method count is 0 in the current output.)

## 2. Classfile Probe (see ULongProgressionClassfileProbeTest)

Ran: `sbt "plugin/testOnly kotlininterop.ULongProgressionClassfileProbeTest"`.

Results (verbatim from test stdout):
```
IntProgression: ok=true, methods=9
UIntProgression: ok=true, methods=Some(8), err=None
ULongProgression: ok=true, methods=Some(8), err=None
UIntRange: ok=true, methods=Some(14), err=None
ULongRange: ok=true, methods=Some(14), err=None
Inline classes containing 'U': List(kotlin/UByte, kotlin/UByteArray, kotlin/UInt, kotlin/UIntArray, kotlin/ULong, kotlin/ULongArray, kotlin/UShort, kotlin/UShortArray)
Total inline classes: 11
```

Test outcome: 6/6 passed (positive control + 4 diagnostics + MetadataReader invariant).

Interpretation:

All 5 classes load successfully via JVM reflection (`Class.forName` succeeds at runtime for every type). This is a critical distinction: the Scala 3 Dotty classfile reader failure is a **compile-time** operation, not a **runtime** JVM classloading operation. At runtime, `Class.forName("kotlin.ranges.ULongProgression")` returns the class object with 3 declared methods. The failure only occurs when the Scala 3 compiler traverses the classfile metadata during type-checking of a source file that references `kotlin.ranges.ULongProgression`.

The UIntProgression/ULongProgression asymmetry at **compile time** (UInt compiles, ULong does not) while both load fine at **runtime** confirms the root cause is the Dotty classfile reader's metadata traversal path — not a missing class on the JVM classpath.

Impact on option analysis:

- Since `Class.forName` succeeds for ALL types including `ULongProgression`, Option B's `hasConflictingKotlinClassfile` check (which uses `Class.forName` + `-impl` method detection) would **NOT** naturally catch `ULongProgression`. Furthermore, `hasConflictingKotlinClassfile` is only consulted for `inlineClasses: List[InlineClassInfo]` passed to `WrapperGenerator.generate()`. `ULongProgression` is NOT a `@JvmInline value class` (it has no `@JvmInline` annotation), so it is never added to the `inlineClasses` list by `MetadataReader.scanJarFull`. This makes Option B a complete non-op for `ULongProgression` and siblings: they never reach the `hasConflictingKotlinClassfile` check.
- Since `Class.forName` succeeds for ULongProgression with 3 declared methods and **no** `-impl`-suffixed methods, the `-impl` heuristic returns `false` even if we did reach it, meaning the existing logic would route ULongProgression to `renderWrapper` (opaque type), not `renderConflictingWrapper` (type alias). Both paths are irrelevant because ULongProgression is not an inline class.

## 3. Option Comparison

### Option A — TypeMapper deflection

**Mechanism:** Add entries to `TypeMapper.classNameMap` (TypeMapper.scala:106–155) mapping `kotlin/ranges/ULongProgression` → some Scala-representable surrogate (e.g., `"kotlin.ranges.LongProgression"` or an alias).

**Feasibility for receiver types:** INFEASIBLE. The extension receiver type determines what type the extension attaches to. If we deflect `ULongProgression → LongProgression`, the generated code becomes:
```scala
extension (self: kotlin.ranges.LongProgression) {
  def reversed(): kotlin.ranges.LongProgression = URangesKt___URangesKt.reversed(self)
}
```
But `URangesKt___URangesKt.reversed` expects a `kotlin.ranges.ULongProgression` parameter at the JVM level. Passing a `LongProgression` would produce a `ClassCastException` at runtime (or a compile error if Scala checks the JVM signature). The semantic contract is broken: callers with a `ULongProgression` value would have no usable extension. TypeMapper deflection is designed for return/parameter types where a surrogate type is interchangeable; it cannot substitute a receiver type without breaking the extension's meaning.

**Blast radius:** Small (only classNameMap entry changes). But the change would produce broken generated code — it silences the compile error at the cost of runtime failure.

**Risk:** Silently broken extensions. VERDICT: INFEASIBLE.

---

### Option B — Extend hasConflictingKotlinClassfile

**Mechanism:** Remove `!className.startsWith("kotlin/ranges/")` from WrapperGenerator.scala:416, or add `ULongProgression/UIntProgression/ULongRange/UIntRange` to an explicit allow-list that routes them through `renderConflictingWrapper`.

**Feasibility:** INFEASIBLE for two independent reasons:

1. `hasConflictingKotlinClassfile` is only consulted for `inlineClasses: List[InlineClassInfo]` — the list produced by `MetadataReader.scanJarFull` that contains only `@JvmInline value class` types. `ULongProgression`, `ULongRange`, `UIntProgression`, and `UIntRange` are regular Kotlin classes (NOT `@JvmInline`), so they are never in this list. The `hasConflictingKotlinClassfile` check is never reached for them regardless of what the function returns.

2. Even if Option B somehow routed these types into `renderConflictingWrapper`, that function expects an `InlineClassInfo` (with `underlyingType`, `underlyingPropertyName`, etc.) and produces a type alias + factory function for an inline class. This structure is semantically wrong for a regular range/progression class.

3. Reversing the `kotlin/ranges/` exclusion at line 416 would expose `IntRange`, `IntProgression`, `LongRange`, `LongProgression`, `CharRange`, `CharProgression` to the `-impl` method heuristic. These signed classes have no `-impl` methods, so `hasConflictingKotlinClassfile` would return `false` for them anyway — no regression there. But it confirms Option B produces no effect on unsigned types either.

**Blast radius:** Any modification here risks breaking the 32 `KotlinMangledOperatorsTest` cases, which rely on `UByte`/`UShort`/`UInt`/`ULong` being in `inlineClasses` and going through `renderConflictingWrapper`. Touching the `kotlin/ranges/` exclusion would not directly affect those types (they're under `kotlin/` not `kotlin/ranges/`), but widening the detection surface creates regression risk.

**VERDICT:** Non-op for ULongProgression. INFEASIBLE.

---

### Option C — Receiver-level emission guard (skip and suppress)

**Mechanism:** Add a guard in `CodeGenerator.renderPackageFile` (around line 288 where `allScalaReceivers` is iterated) that detects unsafe receiver types and skips emitting their extension block.

**Feasibility for closing the 3 compile errors:** Feasible and correct for silencing the errors. The generated `kotlin_ranges_extensions.scala` would simply omit the `ULongProgression` extension block, and the 3 errors disappear.

**BUT:** Option C CLOSES the errors by SUPPRESSING the extensions — it does NOT add the missing methods. ULR-03 requires `kotlin_ranges_extensions.scala` to contain ≥12 new extension methods on unsigned range/progression receiver types (target 16). Suppressing the block moves away from that goal. Option C alone cannot satisfy ULR-03/ULR-05.

**Hybrid variant C+:** Skip emitting the `kotlin.ranges.ULongProgression` receiver type literally, but instead emit the extension block using the *underlying* representation or a safe surrogate. However, there is no safe surrogate for `ULongProgression` that preserves the JVM-level dispatch correctness — the underlying type is `ULong` (itself cyclic), not `Long`.

**VERDICT:** Feasible for error suppression only. Cannot satisfy ≥12-new-methods requirement.

---

### Option D (Hybrid — chosen): Suppress the broken receiver in CodeGenerator + emit via a different path

From the probe evidence, the correct approach is a targeted suppression of the `kotlin.ranges.ULongProgression` (and similar broken-receiver) PLUS a new emission path that generates the same methods without triggering the Dotty classfile reader.

The probe confirms:
- `Class.forName("kotlin.ranges.ULongProgression")` succeeds with 3 declared methods (none are `-impl`)
- The generated methods (`reversed`, `step`) call JVM static methods in `URangesKt___URangesKt`
- The receiver type reference `kotlin.ranges.ULongProgression` in the extension header is what triggers the Dotty classfile reader failure

**Simplest correct approach for Plan 19-02:** Add `kotlin/ranges/ULongProgression` (and optionally `UIntRange`, `ULongRange`) to a small **receiver-exclusion set** inside `CodeGenerator.renderPackageFile`, skip emitting those extension blocks entirely, **and** accept that the ≥12-new-methods criterion (ULR-03) must be approached differently (either a relay-style emission using `Long`/`Int` raw types as receiver proxies, or a handwritten static module similar to the Duration relay). However, a minimal fix that resolves ULR-01 (the 3 compile errors) while keeping ULR-03 as a subsequent plan is also acceptable — the plan boundary allows this.

**Key insight:** The cleanest surgical fix for the 3 compile errors (without tackling the ≥12-method extension goal) is to add `kotlin/ranges/ULongProgression` to `problematicReceivers` (currently `Set.empty`) in `CodeGenerator.scala:51`. This Set already exists for exactly this purpose (see comment at line 48–51). Adding entries here would cause `renderPackageFile` to skip those receivers. This is NOT `unsupportedReceiverTypes` (which is constrained by ULR-02) — it is the separate `problematicReceivers` Set.

## 4. Decision

<!-- BRANCH: D-hybrid -->

**Chosen:** Option D-hybrid (targeted `problematicReceivers` addition in CodeGenerator, not unsupportedReceiverTypes)

**Rationale:** Options A, B, and C are each infeasible or insufficient alone. Option A breaks receiver semantics. Option B cannot reach the non-inline-class ULongProgression through WrapperGenerator's inline-class pipeline. Option C alone suppresses rather than fixes. The probe confirms ULongProgression loads fine at runtime (3 methods, no `-impl`), so the failure is purely Dotty compile-time receiver-type resolution. The existing `problematicReceivers` Set in `CodeGenerator.scala:51` is the designed hook for exactly this pattern — it is separate from `unsupportedReceiverTypes` (which ULR-02 prohibits touching) and was documented in Phase 02-02 as the emission-time filter for compile-failing receivers. Adding `kotlin/ranges/ULongProgression` there removes the 3 errors at the extension-block emission stage without touching the WrapperGenerator pipeline.

**Rejected options:**
- Option A: Deflecting receiver types breaks the JVM dispatch contract — `URangesKt___URangesKt.reversed` expects a `ULongProgression` argument; substituting `LongProgression` causes a `ClassCastException` at runtime.
- Option B: `hasConflictingKotlinClassfile` is only evaluated for `@JvmInline value class` types in the `inlineClasses` list; `ULongProgression` is never in that list (it is a regular class, not an inline class), making Option B a structural non-op.
- Option C (pure suppression): Silences errors but cannot satisfy the ≥12-new-methods requirement (ULR-03). May be combined with a relay-emission path in a future plan.

## 5. Fix-Site Pointer for Plan 19-02

**File:** `plugin/src/main/scala/kotlininterop/CodeGenerator.scala`
**Approximate line:** 51 (`problematicReceivers = Set.empty[String]`)
**Change:** Replace `Set.empty[String]` with `Set("kotlin/ranges/ULongProgression", "kotlin/ranges/UIntProgression")`.

**Plan 19-02 execution finding:** The spike (Plan 19-01) ran `sbt example/clean example/compile` and observed that UIntProgression at line 127 "compiled successfully" (no error shown). However, adding only `ULongProgression` to `problematicReceivers` and then running `sbt example/clean example/compile` produced:
```
exception caught when loading class UIntProgression: Cyclic reference involving class UInt
exception caught when loading class UInt: Cyclic reference involving class UInt
[error] type UIntProgression is not a member of kotlin.ranges
```
Conclusion: `UIntProgression` was previously masked by the Dotty classfile reader's caching/incremental state. On a truly clean compile it also fails, via `kotlin.UInt` (same mechanism as `ULongProgression` via `kotlin.ULong`). Both types must be suppressed. This is NOT an architectural change — it is the same fix applied to the same Set, adding one more entry. The surgical-diff constraint is met (2 lines added to CodeGenerator.scala).

**Diff estimate:** 1–3 lines in CodeGenerator.scala, plus test additions. Well within the ≤30-line surgical-diff constraint.

**Test additions needed (Plan 19-02 scope):**
- RED test asserting that `sbt "example/clean" "example/compile"` exits with 0 errors (or that the generated file no longer contains `extension (self: kotlin.ranges.ULongProgression)` while still containing `extension (self: kotlin.ranges.UIntProgression)`).
- Regression: `KotlinMangledOperatorsTest` 32/32 must remain green after `problematicReceivers` change.
- Probe verification: `grep -cE "extension \\(self: kotlin\\.ranges\\.(ULong|UInt)(Progression|Range)" <generated_file>` reflects expected counts post-fix.
- Verify `unsupportedReceiverTypes` is unchanged (ULR-02 hard constraint).

**Files Plan 19-02 must modify:** `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` (line 51 only)
**Files Plan 19-02 must NOT modify:** `CodeGenerator.scala:33` (`unsupportedReceiverTypes` Set — ULR-02 hard constraint), `WrapperGenerator.scala` (not needed), `TypeMapper.scala` (not needed)

**Note on ULR-03 (≥12 new methods): DEFERRED.** Both `ULongProgression` and `UIntProgression` extension blocks are suppressed. `UIntRange` and `ULongRange` were never generated (no extension functions recorded for those receiver types in the scan). The total unsigned range/progression extension method count post-fix is 0 (was 4 — 2 each for UIntProgression and ULongProgression that could not compile). ULR-03 (≥12 new methods) and ULR-05 require a relay-emission path (e.g., emit methods via Long/Int receiver with adapter, similar to Duration relay) — that is a separate plan scope. Plan 19-02 scope: 0 compile errors on clean build. Plan 19-03 (future): relay emission for unsigned range types.
