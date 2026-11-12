---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 04
subsystem: derivation-spikes
tags: [spike, nested, inner, sealed, bounds, collisions, evidence-only]
requires: []
provides:
  - measured kotlinc 2.4.0 and scalac 3.9.0 ground truth for nested, inner, sealed, bounds, naming and (c)-proof shapes
affects: [151-19, 151-21, 151-22, 151-24, 151-25, 151-27, 151-32, 151-33, 151-36, 151-37]
key-files:
  created:
    - .planning/phases/151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-/151-SPIKE-C.md
    - .planning/phases/151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-/151-spike-c/
metrics:
  completed: 2026-11-12
---

# Phase 151 Plan 04: Spike C Summary

Evidence-only measurement pack. Kotlin probes ran on the pinned 2.4.0 embeddable compiler from the Gradle cache (inner
diagnostics and reified reflection also on 2.0.21, same result); Scala probes on scalac 3.9.0. Every fact stays
`CI-confirm` until a fixture asserts it in a green CI run. `git diff --stat <base>..HEAD -- '*/src/main/*'` is empty.

## Verdicts

| Shape | Class | Proof |
|---|---|---|
| nested `object` | (b) | scalac `Outer$Registry$` vs kotlinc `Outer$Registry`; forwarders via existing `jvmFacadeInternalName` path; consumer runs |
| nested `enum class` | (b) | scalac `Outer$Mode` equals kotlinc name; consumer with exhaustive match runs |
| inner data class | (a) | kotlinc: `modifier 'inner' is incompatible with 'data'` |
| inner in object / interface / companion | (a) | kotlinc: `modifier 'inner' is not applicable inside ...` (three diagnostics) |
| multi-level inner A.B.C | (b) | `Host$Mid$Leaf` ctor `(Host$Mid,int)`; scalac nested-object chain emits the same JVM names |
| non-public sealed child (D-5 opt. 4) | (b) | scalac keeps `sealed`, E029 names the private children, E173 on naming them; emitter lacks a class PRIVATE flag |
| `PermittedSubclasses` vs `@Metadata` | (c) | kotlinc output agrees for 3 hierarchies incl. private children; disagreement only from ASM-patched jars |
| class sibling bound | (b) | erasure identical; TASTY shape dumped |
| method multi-bound | (b) | kotlinc first-bound vs scalac `Serializable`; reconciling forwarder runs (`pear`), without it `NoSuchMethodError` |
| class multi-bound | (b) UNVERIFIED | descriptors differ; host-class overload addition not run |
| UNNAMED_PACKAGE | (b) | `<empty>` TASTY package exists; empty-package consumer works; named-package consumer unreachable (native) |
| reified call-site inlining (7a) | (c) | host throws `UnsupportedOperationException`; Scala `inline` keeps Scala trees in TASTY, no JVM method |
| reified unused by body | (b) | no marker call; reflective call returns the value |
| receiver/context name collision | (b) | JVM descriptors ignore names; renamed Scala shape compiles |
| cross-file same-erasure function | (b) | `@targetName` removes the after-erasure conflict, both overloads callable |
| cross-file property redeclaration | (a) | kotlinc: `conflicting declarations` |
| property vs same-name no-arg function | (b) | `@targetName` on val and def compiles and resolves; JVM `getFoo()`/`foo()` |
| extension fn named like companion | (c) | scalac: `Foo is already defined as object Foo` |
| other re-homing reasons | (b) UNVERIFIED | Scala shape trivial, Kettle forwarder wiring not run |
| duplicate operator alias | (c) | two `apply(i: Int)` with distinct `@targetName` compile but every call is `Ambiguous overload` |
| synthesized vs declared companion member | (b) | scalac accepts user `apply`/`copy` beside a case class |

## What the orchestrator must act on

- UNNAMED_PACKAGE is (b), not (c) (151-RULES section 6). The proof the plans assumed does not hold: scalac pickles
  `TERMREFpkg <empty>`, and an empty-package consumer compiles against it. Plan 27 assumes a retained (c) entry
  and must stop; an added lift plan (emit the bare `<empty>` package name, empty-package consumer fixtures, named-package
  negative control) is needed before the naming lane closes. Until then the requirement ends PARTIAL.
- A reified parameter that the body never uses reifiedly is host-callable (b) and no plan owns it (plans 36/37 cover the
  Class-variant route); it needs a marker-scan lift or an explicit decision.
- The top-level property vs same-name no-arg function raise (`ModuleMapping` function-vs-getter) is a sixth cause beyond
  the five named in the plan; plan 25 should own it (`@targetName` on val and def). It is UNVERIFIED that the pickler can
  write `@targetName` on a `val`.
- The inner data class and inner-in-object/interface/companion arms are dead on kotlinc 2.4.0 and 2.0.21: plan 21 should
  remove the reporting rather than lift.
- (c) retained only with CI proof: `PermittedSubclasses` disagreement (needs a fixture asserting no refusal for a private
  child), reified 7a, extension-fn-vs-companion and duplicate operator alias (each needs a fixture or test asserting the
  refusal on the pin). Until those CI lines resolve the constants stay UNCONFIRMED.

## Unverified items

- Emitter writing a class-level `PRIVATE` TASTY flag end to end (private sealed child).
- Class-level multi-bound host-class overload addition (`ClassFileEditor`); method-level bridge was modelled in Java.
- Non-extension re-homing reasons (context parameters, suspend, mangled default, copy overload) inside Kettle.
- `@targetName` pickling on a `val`.
- All Kotlin-side facts are from kotlinc 2.4.0 locally; `CI-confirm` lines unresolved by design.

## Deviations from Plan

None. The plan's wording "151-spike-c/" is the committed directory; probes are under `kt/`, `scala/`, `java/`, outputs
under `out/`.

## Task commits

Single commit for both tasks and this SUMMARY (phase rule: every file in one commit); hash reported in the hand-back.

## Self-Check: PASSED

- `151-SPIKE-C.md` has 23 `verdict:` lines (acceptance asked at least 15).
- Each (c) verdict cites a committed compiler or JVM output under `151-spike-c/out/`.
- No `src/main` change.
