# Pitfalls Research

**Domain:** v2.2 Operator Symbols + Arrow Parity — kettle Kotlin-to-Scala generator
**Researched:** 2026-04-19
**Confidence:** HIGH — derived directly from the live codebase, Phase 14 CONTEXT/VERIFICATION, v2.1-STATS, and the known regression described in STATE.md

---

## Critical Pitfalls

### Pitfall 1: Operator Symbol Emission Gated on `fn.isOperator` — Silent Drop for Non-Operator-Flagged Methods

**Severity:** BLOCKER

**What goes wrong:**
The code path that emits `+`, `-`, `*`, `/`, `%` aliases in `CodeGenerator.buildMethodDefs` is inside an `if fn.isOperator` guard. If `isOperator` is `false` for a given mangled method, `buildMethodDefs` returns only `List(original)` — the named form only. No error, no skip, no warning. The caller gets `def plus(...)` but not `def +(...)`. This is the exact failure mode STATE.md describes: "Phase 14 spec promised +/-/*//%, actual output has named only."

**Why it happens:**
`isOperator` is a field on `KotlinExtensionFunction` set by `MetadataReader` from `KmFunction.hasAnnotation` or operator modifier flag in Kotlin metadata. Not all hash-mangled methods that participate in arithmetic are marked `operator` in metadata, especially if the method was an internal member rather than a public operator overload. The mangled name (e.g. `plus-LRDsOJo`) is necessary but not sufficient: the metadata `operator` flag must also be true.

**How to avoid:**
Before writing any emission code, verify which actual mangled methods in the 5 inline class families (UInt, ULong, UByte, UShort, Duration) have `isOperator = true` in the live scan output. Run:
```
MetadataReader.scanJarFull(kotlinStdlibJar).functions
  .filter(fn => fn.name.contains("-") && fn.containingClass == fn.receiverType.className)
  .map(fn => (fn.containingClass, fn.name, fn.isOperator))
```
If `isOperator` is false for `plus-LRDsOJo`, the fix is either (a) widen the guard to also emit the symbol alias for any stripped name that appears in `operatorMap`, regardless of `isOperator`, or (b) patch `MetadataReader` to set `isOperator = true` for known operator-name methods. Option (a) is safer and narrower: add a check `operatorMap.contains(strippedName)` as an alternative to `fn.isOperator` in the isMangledMember branch. Do NOT widen across the non-mangled branch without evidence that it's needed there too.

**Warning signs:**
- Generated files contain `def plus(...)` but no `def +(...)` for UInt/ULong families.
- `KotlinMangledOperatorsTest` passes arithmetic by named call (`a.plus(b)`) but fails `a + b` syntax.
- The `operatorMap` lookup is reached in `buildMethodDefs` but returns `Some("+")` while `fn.isOperator` is false, making the outer `if fn.isOperator` branch skip the alias entirely.

**Failure mode:** Compile-time (Scala caller writes `a + b` and gets "value + is not a member of UInt"). Not caught by the generator's own compile-test because the generated code compiles fine — only the *caller* suffers.

**Phase mapping:** Phase that fixes operator symbols (v2.2 Phase 1). Must add a runtime test asserting `a + b` syntax specifically, not just `a.plus(b)`.

---

### Pitfall 2: Operator Alias Breaking Named Form via Scalameta Parse Failure

**Severity:** BLOCKER

**What goes wrong:**
`buildMethodDef(fn, Some("+"))` constructs a Scala operator-symbol method name via `termName("+")`. Scalameta's `Term.Name` requires operator symbols to be expressed correctly. If `termName` emits a backtick-quoted `\`+\`` rather than a bare `+`, the resulting `Defn.Def.syntax` may parse incorrectly in the generated file. Worse: if the symbol method body or signature fails `parse[Term]`, the code falls back to `Term.Name("???")`, silently emitting an always-failing body. The named form (`plus`) was emitted first and is correct; the alias is appended. A parse failure on the alias body does not fail the named form.

**Why it happens:**
Scalameta `Term.Name` for operators like `+` does not need backticks (it's a symbolic identifier in Scala 3). But if `termName()` wraps all names in backticks (check its implementation), `\`+\`` emits as literal backtick-plus-backtick in the source, which Scala 3 accepts but is unconventional. The actual risk is if the body string — which references the proxy by mangled JVM name — contains a backtick itself that Scalameta misparses. Check `termName("+")`'s behavior explicitly.

**How to avoid:**
Add a targeted unit test in `CodeGeneratorTest` asserting that `buildMethodDefs` for a synthetic mangled-operator `KotlinExtensionFunction` (with `isOperator = true` and name `"plus-LRDsOJo"`) produces exactly two `Defn.Def` entries, with the second having `Defn.Def.name.value == "+"` (not `"\`+\`"`). Inspect the `.syntax` output of both defs to confirm neither contains `???`.

**Warning signs:**
- Generated file contains `def \`+\`(...)` with literal backticks around the operator symbol.
- Two `def plus(...)` entries instead of `def plus(...)` + `def +(...)` — indicates the alias failed and fell back to the stripped name.
- `???` bodies in the output file.

**Failure mode:** Compile-time or silent wrong behavior. The generator's own compile-test will catch `???` bodies.

**Phase mapping:** Phase that fixes operator symbols. Unit test must inspect `.syntax` output, not just list length.

---

### Pitfall 3: Arrow NEL Wrapper Fix Breaking `Result[T]` Generic Pattern

**Severity:** BLOCKER

**What goes wrong:**
`NonEmptyList` and `NonEmptySet` fail with `WrapperCompileFailed` (error: "Not found: type E" and "type ListIterator is not a member of kotlin.collections"). The natural fix is to adjust `WrapperGenerator.renderWrapper` to handle Arrow's type parameter naming. But `renderWrapper` is also the path for `kotlin.Result[T]`. Any change that adjusts how `tpDecl`, `underlyingWithTp`, or `referencesTypeParam` is computed for generic inline classes can silently break the `Result[T]` wrapper, which currently works correctly. `Result[T]` has a single unbound type param (`T`) erasing to `java/lang/Object`. Arrow's `NonEmptyList[A]` may have a different type param name (`A`, `E`, or whatever Kotlin metadata exposes), and if the fix hardcodes `T` or makes assumptions about param count it will break Result.

**Why it happens:**
`renderWrapper` branches on `ic.typeParams.nonEmpty` to decide whether to add `[T]` / `[A]` clauses. The underlying property name (`value` for Result, something else for NEL) and the type param names come from `InlineClassInfo`. If Arrow's NEL metadata exposes its type param under a different name than Result's `T`, the existing `tpDecl = ic.typeParams.mkString("[", ", ", "]")` logic should still work — BUT if the fix needs to handle a collection-type underlying type (e.g. NEL wraps `List<A>`) rather than a primitive or `Any | Null`, the `underlyingWithTp` generation changes significantly.

**How to avoid:**
Before changing `renderWrapper`, add a failing test that exactly reproduces the NEL wrapper error using a synthetic `InlineClassInfo` that mimics what MetadataReader returns for `arrow.core.NonEmptyList`. Then run the existing `Result[T]` test in the same test run. Fix until both pass. Never run just one. The diagnostic assertion must be: the generated wrapper file compiles via `CompileTestHarness` — not just that the string looks right.

Also verify: does `hasConflictingKotlinClassfile` correctly return `false` for NEL (Arrow, not stdlib)? It currently excludes any class not starting with `kotlin/`. If it correctly routes NEL through `renderWrapper` rather than `renderConflictingWrapper`, the `WrapperCompileFailed` is a genuine `renderWrapper` bug for generic types with non-trivial underlying types, not a routing bug.

**Warning signs:**
- `WrapperCompileFailed` for `arrow/core/NonEmptyList` or `arrow/core/NonEmptySet` still present after the fix.
- `WrapperCompileFailed` for `kotlin/Result` appearing after the fix — regression indicator.
- `CompileTestHarness` two-pass: wrapper pass fails for NEL; extension pass then silently drops all NEL extensions. No compile error surfaces — just fewer methods and a skip reason.

**Failure mode:** Silent skip increase (WrapperCompileFailed count goes up for Result; methods disappear). Caught by `MilestoneGateTest GATE-03` (method count drop) and GATE-01a (avoidable skip increase) but only after a full run.

**Phase mapping:** NEL wrapper fix phase. Requires checking Result regression after every change to `renderWrapper`.

---

### Pitfall 4: ULongProgression Fix Using `unsupportedReceiverTypes` — The 194-Test Regression Pattern

**Severity:** BLOCKER

**What goes wrong:**
Adding `kotlin/ranges/ULongProgression` (or `UIntRange`, `ULongRange`) to `unsupportedReceiverTypes` silences the classfile crash but also blocks the filter in `isInternalOrUnsupported` from passing through UByte/UShort/UInt/ULong cross-type operators. The filter `unsupportedReceiverTypes.contains(ext.receiverType.className)` runs against the *receiver*, not the containing class. If progression types appear as receivers in methods that also generate on UInt/ULong (e.g. range extension methods where the receiver is `ULongProgression` but the method is critical), adding the progression class to `unsupportedReceiverTypes` blocks those methods. Separately, the Phase 14 widened predicate feeds ALL hyphen-containing methods for known inline classes to WrapperGenerator. If `ULongProgression` is detected as an inline class by MetadataReader (it may not be), adding it to unsupportedReceiverTypes would skip its operator methods at the CodeGenerator level but the WrapperGenerator would still attempt to build proxies — inconsistency that can cause OverloadConflict or orphan-proxy errors.

The 194-test regression from the milestone context occurred because the progression types are linked to UByte/UShort/UInt/ULong in the metadata scan — some cross-type operator methods (e.g. UByte.rangeTo returning UIntRange) have `UIntRange` in their return type or param types, and when UIntRange is blocked at the receiver level, the entire method is dropped. 194 tests represent the arithmetic operator test coverage for all 4 unsigned families.

**Why it happens:**
`unsupportedReceiverTypes` is a coarse predicate — it blocks the full receiver-type dimension. The Progression types (`ULongProgression`, `UIntRange`, etc.) are not inline classes — they are regular Kotlin classes that cause the Scala 3 Dotty classfile reader to crash when scanned. The crash happens during `CompileTestHarness` pass 2 because the generated file references `kotlin.ranges.ULongProgression` in a type position, triggering classfile loading. Adding the type to `unsupportedReceiverTypes` prevents generation of extensions *on* progressions but does NOT prevent referencing them as return types or parameter types in extensions on OTHER receivers.

**How to avoid:**
The correct fix is NOT a receiver-type blacklist. The correct fix is either:
1. **TypeMapper deflection**: map `kotlin/ranges/ULongProgression`, `kotlin/ranges/UIntRange`, etc. to a safe Scala equivalent or a raw `Any` reference that does not trigger classfile loading. The compile-test safety net will drop any method where this mapping fails.
2. **hasConflictingKotlinClassfile extension**: use the same detection mechanism as Duration/UInt — the `hasConflictingKotlinClassfile` check in `WrapperGenerator` — to add progression types to the set of types that must not be referenced directly. Then `CompileTestHarness` removes the affected extension methods.
3. **Targeted skip in `missingJvmClassReason`**: return an inherent skip reason when the method's return type or any param type references a classfile-broken progression type. This skips precisely the methods that would cause the crash, without touching the receiver-type path.

Never touch `unsupportedReceiverTypes` for this fix.

**Warning signs:**
- Avoidable skip count for `OperatorName` or `InlineClassMangledMethod` increases after adding a type to `unsupportedReceiverTypes`.
- `MilestoneGateTest GATE-01a` fails with total avoidable > 65.
- `KotlinMangledOperatorsTest` sees test count drop from 32 to something lower.
- The 194-test failure pattern: most tests fail for a non-obvious reason (cross-type return types silently dropped).

**Failure mode:** Silent method-count regression (compile succeeds, but fewer methods, fewer tests). Caught only by GATE-03 (method count) and the example test suite.

**Phase mapping:** ULongProgression fix phase. Run `MilestoneGateTest` AND `KotlinMangledOperatorsTest` immediately after any change to receiver filtering.

---

### Pitfall 5: `@volatile var` Refactor Breaking Read-After-Run Semantics in Test Suites

**Severity:** BLOCKER

**What goes wrong:**
All test suites (`SkipReportIntegrationTest`, `MilestoneGateTest`, `CodeGeneratorTest`) rely on the pattern: run pipeline → then read `CodeGenerator.lastSkippedMethods`, `BytecodeVerifier.lastAmbiguousSkips`, `WrapperGenerator.conflictingClassProxyObjects`. This read-after-run contract is guaranteed because each suite uses a `private lazy val fullPipelineSkipped` that runs the pipeline once per suite. If the refactor converts these shared mutable vars to per-invocation return values (correct direction), every call site that still reads the old var after the new API exists will get stale data (the var's initial value: `Nil`, `Set.empty`, `Map.empty`). Tests that read the var directly instead of using the returned value will silently pass with empty/wrong state.

**Why it happens:**
The refactor changes the contract: instead of `generate(...); val result = WrapperGenerator.conflictingClassProxyObjects`, the correct post-refactor pattern is `val state = WrapperGenerator.generate(...); val proxies = state.conflictingClassProxyObjects`. Any caller not updated to the new pattern will compile fine (the old var still exists during the transition) but will read pre-run state.

**How to avoid:**
Execute the refactor in two stages:
1. Add the return type (e.g. `WrapperState`) alongside the existing vars — all call sites continue to work.
2. Update all call sites to use the returned value. Run tests after EACH call site update.
3. Delete the vars only when all call sites are updated and tests pass.

Do not delete the vars before step 3. Use the compiler: if you make the vars `private`, all external reads become compile errors — use this to find every call site that needs updating.

Also: `MilestoneGateTest` and `SkipReportIntegrationTest` each intentionally run their own isolated pipeline (`private lazy val fullPipelineSkipped` in each suite). After the refactor, each suite must capture the returned state from its own pipeline run, not read from a shared global. Verify both suites operate on independent state by checking that running them in isolation vs. together produces identical results.

**Warning signs:**
- `conflictingClassProxyObjects` is empty when read by `CodeGenerator` after the refactor.
- Extensions on UInt/Duration that previously generated now emit `orphan-case InlineClassMangledMethod` skips (the proxy map is empty, so `isKnownInlineClass` returns false for all).
- `MilestoneGateTest GATE-01b` regresses on InlineClassMangledMethod count (goes from 0 to non-zero).
- `SkipReportIntegrationTest` "full pipeline skip report contains AVOIDABLE SKIPS" fails because the empty proxy map lets orphan mangled methods through as avoidable.

**Failure mode:** Silent wrong behavior — tests appear to pass (lazy val caches the first call), but if tests run in a different order, a parallel suite populates the global var with wrong state before the first suite reads it.

**Phase mapping:** Test parallelization / refactor phase. Must run the full test suite with `parallelExecution := true` as the success criterion, not just with `parallelExecution := false`.

---

### Pitfall 6: Duration UX Extension Breaking the Production Relay

**Severity:** BLOCKER

**What goes wrong:**
The existing Duration relay (`kotlin_interop_duration_relay.scala`) generates extensions on `Long` (the underlying type). Any new "Scala-side UX" feature (e.g. enabling `500.milliseconds` syntax) must define new extension methods, likely on `Int` or `Long`. If those new methods overlap names with methods already in the relay file, `kotlin.interop._durationInterop` and the new extension will export two methods with the same name in `kotlin_interop_all.scala`. The `knownConflictingMethodNames` set in `WrapperGenerator.generateConflictingRelays` currently excludes arithmetic and rotation methods but is not exhaustive. A new `def milliseconds: Long` on `Int` would not conflict with any existing relay method — but `def seconds: Long` on `Long` might conflict with the Duration relay's `isNegative`/`isFinite` methods if the naming strategy changes.

Separately: the relay pattern specifically avoids any source-level reference to `kotlin.time.Duration` or any class in the `kotlin.time` package. Any new code that adds `import kotlin.time.*` or references `kotlin.time.Duration` in a type annotation within the relay file will trigger the Scala 3 classfile scan failure ("class file broken: version 52.0"). This is the invariant from v1.1 that the relay was designed to preserve.

**Why it happens:**
The relay file is in `package kotlin.interop`, away from `kotlin.time`. Extension methods on `Long` that implement Duration semantics must use raw Long arithmetic, not Duration API calls. If the UX feature delegates to Duration methods via reflection, the reflection call is safe — but if it calls `kotlin.time.Duration.companion.plus(...)` with a direct type reference, that triggers the scan.

**How to avoid:**
All new Duration UX extensions must stay in the existing relay pattern: use only Long arithmetic or `_DurationOps`/`_DurationRelay` dispatch via reflection. No new Kotlin stdlib type references in the relay file. New names must be added to `knownConflictingMethodNames` if they overlap with any method already in `kotlin._ktInterop.*`. Run the two-pass `CompileTestHarness` with the relay file included to verify no classfile scan error.

The specific feature (`500.milliseconds`) requires adding `extension (self: Int) { def milliseconds: Long = ... }` with the Long computed as nanoseconds (Kotlin Duration uses nanosecond-precision Long). Verify this against the actual Kotlin Duration API for the correct scaling factor.

**Warning signs:**
- Compilation error "class file broken (version 52.0)" or "Cyclic reference involving class Duration" in the generated output after adding new UX code.
- `ExportConflict` or double-definition error in `kotlin_interop_all.scala` — two relay objects export the same method name.
- `example/compile` fails silently (compile-test removes the offending def without reporting it clearly).

**Failure mode:** Compile-time failure. The compile-test safety net will catch it but only after a full sbt compile cycle.

**Phase mapping:** Duration UX phase. Verify by running `sbt "example/compile"` with explicit `kotlin.time` package NOT in the classpath path scan — or equivalently, verify that the relay file contains no string `"kotlin.time"` in type-annotation positions.

---

## Technical Debt Patterns

| Shortcut | Immediate Benefit | Long-term Cost | When Acceptable |
|----------|-------------------|----------------|-----------------|
| Widen `isOperator` guard to `operatorMap.contains(strippedName)` for mangled methods only | Ships operator symbols without MetadataReader changes | Non-operator methods named `plus` on non-operator inline classes get symbol aliases they shouldn't | Acceptable in v2.2 because the mangled-member branch already requires `containingClass == receiverType.className` — the population is narrow and controlled |
| Type-alias all progression types to `Any` in TypeMapper | Prevents classfile crash without a new skip mechanism | All progression-typed return values become `Any`, losing type information for Scala callers | Never for methods where callers would observe the `Any` type; acceptable only if compile-test drops them anyway |
| Keep `@volatile var` during the refactor transition | Zero risk of breaking callers during migration | Test order sensitivity persists until vars are deleted | Acceptable as a transient state — must delete vars in the same PR, not a follow-up |
| Add Duration UX extensions as a separate file outside the relay | Simpler code, no relay modification | Creates two sources of Duration extensions on Long, possible name collision | Never — all Duration extensions on Long must live in the relay or be exported through it |

---

## Integration Gotchas

| Integration | Common Mistake | Correct Approach |
|-------------|----------------|------------------|
| WrapperGenerator → CodeGenerator state coupling | Reading `conflictingClassProxyObjects` before `WrapperGenerator.generate()` runs — or after a different invocation has reset it | Always run WrapperGenerator.generate() and CodeGenerator.generateFilesFull() in the same logical pipeline call, capturing returned state |
| `hasConflictingKotlinClassfile` detection | Assuming Arrow classes are safe because they're not in `kotlin/*` — may need per-class verification for new Arrow versions | The current heuristic (non-`kotlin/` packages are safe) is based on Arrow's standard JVM value class encoding. Re-verify if Arrow upgrades its Kotlin version |
| `CompileTestHarness` two-pass | Believing that a wrapper file that compiles in isolation also compiles when extension files reference its types | Always run the full two-pass harness; the second pass is where cross-file type references are validated |
| `MilestoneGateTest` pipeline isolation | Using `CodeGenerator.lastSkippedMethods` directly in a gate assertion without ensuring WrapperGenerator ran first in the same test's pipeline | Each gate test must execute its own complete pipeline, not rely on global state from another test's execution |
| Relay file `safeRelayOperatorUnderlyingTypes` filter | Adding a new operator relay for `Long` (Duration/ULong shared underlying) — the code explicitly excludes Long because Duration and ULong both use it | Adding Long to `safeRelayOperatorUnderlyingTypes` generates duplicated operators in two relay files; export conflict in `kotlin_interop_all.scala` |

---

## "Looks Done But Isn't" Checklist

- [ ] **Operator symbols:** Generated output contains `def +(...)` not just `def plus(...)` — verify by grepping the actual generated file for `def \+`, not just running tests that call `a.plus(b)`
- [ ] **NEL wrapper fix:** `WrapperCompileFailed` count for `arrow/core/NonEmptyList` is 0 AND `WrapperCompileFailed` count for `kotlin/Result` is still 0 — both must hold
- [ ] **ULongProgression fix:** `KotlinMangledOperatorsTest` still passes all 32 tests — specifically UByte, UShort cross-type operator tests; verify count did not decrease
- [ ] **Duration relay intact:** `example/compile` succeeds with 0 errors AND the relay file (`kotlin_interop_duration_relay.scala`) contains no type annotation referencing `kotlin.time.*`
- [ ] **`@volatile var` refactor:** `MilestoneGateTest` passes with `parallelExecution := true` in build.sbt, not just sequential
- [ ] **MilestoneGateTest gate still passes:** All 6 assertions hold after every change: GATE-01a (avoidable < 65), GATE-01b (strict zeros maintained), GATE-03 (>= 1850 methods), GATE-02a (>= 85% reduction), GATE-02b (two-section format), GATE-03b (inherent non-empty)
- [ ] **No new compiler ICE:** Scala 3.8.3 driver in CompileTestHarness completes without `java.lang.AssertionError` or "Fatal error" in the compilation output

---

## Pitfall-to-Phase Mapping

| Pitfall | Prevention Phase | Failure Mode | Severity |
|---------|------------------|--------------|----------|
| Operator symbol emission gated on `isOperator` | Operator symbols phase — diagnose `isOperator` flag before writing any code | Compile-time at call site; runtime test failure | BLOCKER |
| Scalameta parse failure in alias emission | Operator symbols phase — unit test must inspect `.syntax` output directly | Silent `???` body in generated code | BLOCKER |
| NEL fix breaking `Result[T]` generic pattern | NEL wrapper phase — run `Result[T]` tests in same test run as NEL fix | Silent skip increase; method count drop | BLOCKER |
| ULongProgression `unsupportedReceiverTypes` regression | ULongProgression phase — explicitly prohibit touching `unsupportedReceiverTypes`; run `KotlinMangledOperatorsTest` after every change | Silent method-count regression (194 tests) | BLOCKER |
| `@volatile var` refactor breaking read-after-run semantics | Test parallelization phase — delete vars only after all call sites updated; run with `parallelExecution := true` | Silent wrong state; intermittent test failures under parallel execution | BLOCKER |
| Duration relay classfile scan regression | Duration UX phase — grep relay file for `kotlin.time` references before sbt compile | Compile-time "class file broken" | BLOCKER |
| Operator symbol dedup collision (same stripped name, different arity) | Operator symbols phase — verify dedup logic in `buildMethodDefs` handles overloads without emitting `OverloadConflict` for the symbol alias | GATE-01b OverloadConflict strict-zero regression | BLOCKER |

---

## Sources

- `/Users/bkozak/IdeaProjects/kettle/plugin/src/main/scala/kotlininterop/CodeGenerator.scala` — `buildMethodDefs` operator alias path, `unsupportedReceiverTypes`, `@volatile var`
- `/Users/bkozak/IdeaProjects/kettle/plugin/src/main/scala/kotlininterop/WrapperGenerator.scala` — `renderWrapper` generic type path, `hasConflictingKotlinClassfile`, relay generation, `safeRelayOperatorUnderlyingTypes`
- `/Users/bkozak/IdeaProjects/kettle/plugin/src/test/scala/kotlininterop/MilestoneGateTest.scala` — gate assertions and tolerance thresholds
- `/Users/bkozak/IdeaProjects/kettle/plugin/src/test/scala/kotlininterop/SkipReportIntegrationTest.scala` — read-after-run pipeline pattern; `lazy val fullPipelineSkipped`
- `/Users/bkozak/IdeaProjects/kettle/.planning/STATE.md` — v2.2 known blockers, confirmed 194-test regression, confirmed operator symbol gap
- `/Users/bkozak/IdeaProjects/kettle/.planning/phases/14-inlineclassmangledmethod-proxy/14-CONTEXT.md` — Phase 14 spec: `isOperator` assumption, mangled proxy pattern, relay exclusion logic
- `/Users/bkozak/IdeaProjects/kettle/.planning/phases/14-inlineclassmangledmethod-proxy/14-VERIFICATION.md` — Phase 14 verified behavior baseline; anti-pattern: `renderConflictingWrapper` lacks `setAccessible(true)` in inline companion path (unreachable, but present)
- `/Users/bkozak/IdeaProjects/kettle/.planning/v2.1-STATS.md` — gate thresholds, strict-zero categories, deferred gaps

---

*Pitfalls research for: kettle v2.2 Operator Symbols + Arrow Parity*
*Researched: 2026-04-19*
