# Deferred items -- Phase 110 (Kotlin 2.1.x Line + Gradle-Wiring Parametrization)

## Pre-existing failures (measured before the refactor, not fixed in this phase)

Fresh `--rerun` baseline runs of `testKt19` and `testKt20` (plan 110-01, Task 1) both show the same
pre-existing pair of failures in `ResultValueClassRuntimeRoundTripTest`, on an unmodified
`kettle-compiler-plugin/build.gradle.kts`:

- `ResultValueClassRuntimeRoundTripTest # Result receivers execute from a real Scala call(Path)` -- FAILED
- `ResultValueClassRuntimeRoundTripTest # Result receivers derive with zero skips and zero warnings(Path)` -- FAILED

First line of each failure message (identical on both lines):
`java.lang.IllegalStateException: the Kotlin fixture did not compile — fix the fixture, not the assertion:`

Root compile error inside the generated fixture (`OrdinaryResult.kt:10:12 Expecting comma or ')'`, followed by
`Expecting a top level declaration` and `Unresolved reference: tag`) -- a fixture-source defect, not a
derivation or Gradle-wiring defect. `testKt24` has zero failures on the same tree.

This reproduces the stale 2026-10-25 XML counts the plan's own "Baseline facts" section named
(`testKt19` tests=579/2 failures, `testKt20` tests=593/2 failures) -- re-measured fresh here rather than
trusted from the old file. Out of scope for this phase (Gradle-wiring refactor only, no fixture-source
edits); the equivalence bar for this plan is identical pre/post results, not zero failures. Not ledgered in
`kotlin-line-exclusions/kt19.txt` or `kt20.txt` per this plan's own scope guard.

## BLOCKING: testKt21 fails almost universally -- kctfork 0.7.0's ComponentRegistrar bridge is incompatible
## with this module's dependency wiring on the 2.1.x line (plan 110-02, Task 2)

A real, fresh `./gradlew :kettle-compiler-plugin:testKt21 --rerun` run (after plan 110-02 Task 1's four-line
wiring landed, commit `80f29dca`) measured `TOTAL tests=644 failures=601 errors=0 skipped=0` -- not a small
set of API-ABSENT/CONSTRUCT-ABSENT exclusions, but a near-total collapse. Every failure has the identical
first line:

```
java.lang.IllegalStateException: the Kotlin fixture did not compile — fix the fixture, not the assertion:
...
e: The provided plugin com.tschuchort.compiletesting.MainComponentRegistrar is not compatible with this version of compiler.
java.lang.AbstractMethodError: Receiver class com.tschuchort.compiletesting.MainComponentRegistrar does not
define or inherit an implementation of the resolved method 'abstract void registerProjectComponents(com.intellij.mock.MockProject,
org.jetbrains.kotlin.config.CompilerConfiguration)' of interface org.jetbrains.kotlin.compiler.plugin.ComponentRegistrar.
	at org.jetbrains.kotlin.cli.jvm.compiler.KotlinCoreEnvironment$Companion.registerExtensionsFromPlugins$cli_base(KotlinCoreEnvironment.kt:751)
```

Full XML-derived list: `evidence/testKt21-first-run.txt` (601/644 FAILED, all with this message).

**Root cause, confirmed, not hypothesised:**
- `javap` on `com/tschuchort/compiletesting/MainComponentRegistrar.class` inside `kctfork-core-0.7.0.jar`
  shows it `extends CompilerPluginRegistrar implements ComponentRegistrar`, with
  `registerProjectComponents(org.jetbrains.kotlin.com.intellij.mock.MockProject, CompilerConfiguration)` --
  the **shaded** `MockProject` type from `kotlin-compiler-embeddable`.
- `registerKotlinLineTestTask` (unchanged, per this plan's own scope guard) adds the **plain**
  `org.jetbrains.kotlin:kotlin-compiler:$lineVersion` to every line's main/test `Implementation`
  configurations, in addition to kctfork's own transitive `kotlin-compiler-embeddable`. The plain jar's
  `ComponentRegistrar` interface declares the SAME method with the **unshaded** `com.intellij.mock.MockProject`
  type -- a different erasure, same interface name. Whichever copy wins classpath/ServiceLoader resolution at
  the `KotlinCoreEnvironment` call site determines whether `MainComponentRegistrar`'s compiled override
  matches -- and here it does not, hence `AbstractMethodError`.
- Upstream confirmation: `https://github.com/ZacSweers/kotlin-compile-testing/issues/310` is the EXACT same
  stack trace and message, filed against kctfork `0.7.0` + Kotlin `2.1.0`, closed with the fix "use
  `kotlin-compiler-embeddable`, not plain `kotlin-compiler`, on the classpath."
- **This is not a version-skew artifact of the 2.1.21 override.** Diagnostic-only (never committed): with
  `kettleKotlinLine21Version` temporarily set to `2.1.0` -- kctfork `0.7.0`'s own exact native pin, zero
  override gap -- the identical `AbstractMethodError` reproduced on a single-class targeted run
  (`ActualDeclarationKindAcceptanceTest`). The failure is inherent to pairing kctfork `0.7.0`/`0.7.1` (same
  `MainComponentRegistrar` shape, confirmed via Maven Central + GitHub release body: `0.7.1` bundles
  `kotlin-compiler-embeddable:2.1.10`, the actual last 2.1.x-targeted kctfork release) with this module's
  existing per-line dependency wiring, which adds the plain `kotlin-compiler` artifact for every line.
  `kctfork-core-kt20` (`0.6.0`, same dual `ComponentRegistrar`+`CompilerPluginRegistrar` shape, verified by the
  same `javap`) and `kctfork-core-kt19`/`kt24` do not hit this, so the trigger is specific to how Kotlin
  2.1.x's compiler-plugin-loading path resolves the two co-present `ComponentRegistrar` classes, not to the
  override mechanism plan 110-01 built or to anything this plan's call site parameters can express.

**Why this is not auto-fixed in this plan:** the only fix path identified (stop adding the plain
`kotlin-compiler` dependency, or otherwise ensure only the embeddable `ComponentRegistrar` resolves, for the
2.1.x line) requires editing `registerKotlinLineTestTask`'s dependency-wiring body or giving it a new
per-line knob -- exactly what this plan's own SCOPE GUARD forbids ("Do NOT edit the body of
`registerKotlinLineTestTask` or the three existing call sites... STOP and report rather than special-casing
a line inside it"). Task 1's wiring (the fourth call site, the pins, the compat-seam comment widening) is
unaffected and already committed (`80f29dca`); Task 2 (the real `testKt21` run + ledger population) is
blocked pending a scope decision on how to fix `registerKotlinLineTestTask` itself, or an alternative kctfork
pairing. Candidates for that decision: (a) give the per-line dependency wiring an opt-out/override knob so
the 2.1.x call site can omit the plain `kotlin-compiler` artifact or force-exclude its `ComponentRegistrar`
class; (b) confirm whether `kctfork-core-kt21 = 0.7.1` (not `0.7.0`) -- the actual final 2.1.x-targeted
release, one patch later, same `MainComponentRegistrar` shape -- changes the outcome (untested, since it
still requires editing shared wiring or the literal pin plan 110-02's own `must_haves` fixed at `0.7.0`); (c)
some other kctfork-side workaround (for example forcing `kotlin-compiler-embeddable`'s `ComponentRegistrar`
to resolve first via a classpath-ordering fix inside the shared function). None of these are plan-110-02-
scope changes; this is a plan-authoring/architectural decision.

### Resolved (plan 110-02 revision 2)

A fresh measurement of every line's test classpath order showed the 2.1.x line is the only one whose plain
`kotlin-compiler` jar resolves before `kotlin-compiler-embeddable`: 19 and 20 already load the embeddable jar
first (plain shadowed), and 24's kctfork `0.14.0` carries no `ComponentRegistrar` bridge at all, so neither is
exposed. The earlier "specific to Kotlin 2.1.x's plugin-loading path" hypothesis above is superseded by this
ordering finding -- it is a classpath-resolution accident on this one line, not a 2.1.x compiler-plugin
change. The fix is `registerKotlinLineTestTask` gaining one defaulted parameter,
`embeddableCompilerOnlyAtTestRuntime = true` on the `line = "21"` call only, which excludes module
`kotlin-compiler` from `testKt21RuntimeClasspath`; 19/20/24 are untouched and keep the default `false`.
`kctfork-core-kt21` was also re-pinned `0.7.0` -> `0.7.1` (embeddable `2.1.10`, the final 2.1.x-targeted
release). A fresh `--rerun` of 19/20/24 after the fix measured per-testcase results identical to their
110-01 post baselines (579/2, 593/2, 666/0), and the smoke-probe class that was 7/7 `AbstractMethodError`
before the fix passed 7/7 after it.

## Handed to the CI/docs wrap-up phase (Phase 113)

Phase 110's closing plan (110-04) deliberately left these for Phase 113, recorded identically in
`110-VALIDATION.md`'s Scope Decision and `110-GATE-EVIDENCE.md`'s Scope Decision:

- `testAllKotlinLines` still depends only on `test`, `testKt19`, `testKt20` -- not yet extended to depend on
  `testKt21`/`testKt24`.
- CI's grep-assertion gates ("no Kotlin or Scala 3 version literal hardcoded outside `gradle.properties`";
  "the compatibility table lists every tested version") do not yet enumerate `2.1.21`/`2.4.21`.
- `docs/COMPATIBILITY.md` does not yet list a `2.1.21` row (or a `2.4.21` row).
- The root `printResolvedVersions` Gradle task's `kettleKotlinMatrix` output label does not yet list the
  2.1.x/2.4.x lines.
- Research finding, not adopted in this phase: `IrFunction.parameters`/`IrParameterKind` (the unified
  parameter-list IR shape) already exist at Kotlin 2.1.21 -- confirmed by `ExtensionReceiverIrProbeTest`
  passing clean on kt21 where it is API-ABSENT-excluded on kt20 -- but `mainKt21` deliberately stayed on
  the pre-unification `compatPre22`/`compatKt20` compat seam rather than adopting the newer shape or adding
  a fresh `compatKt21/` copy. A future compat-seam simplification candidate, not a KTMATRIX requirement.
