---
gsd_state_version: 1.0
milestone: v2.0
milestone_name: Extended Coverage
status: active
stopped_at: Milestone v2.0 started — defining requirements
last_updated: "2026-04-11T19:13:44.521Z"
progress:
  total_phases: 4
  completed_phases: 4
  total_plans: 8
  completed_plans: 8
---

# Project State

## Project Reference

See: .planning/PROJECT.md (updated 2026-04-10)

**Core value:** Generator NEVER produces code that doesn't compile — any Kotlin jar in, correct Scala extensions out
**Current focus:** Milestone v2.0 — defining requirements

## Current Position

Phase: Not started (defining requirements)
Plan: —

## Performance Metrics

**Velocity:**

- Total plans completed: 1 (v1.1)
- Average duration: — (v1.0 baseline: ~20 min/plan)
- Total execution time: —

**By Phase:**

| Phase | Plans | Total | Avg/Plan |
|-------|-------|-------|----------|
| - | - | - | - |

*Updated after each plan completion*
| Phase 04-detection-registry P01 | 4 | 2 tasks | 5 files |
| Phase 04-detection-registry P02 | 3 | 2 tasks | 5 files |
| Phase 05 P01 | 116 | 1 tasks | 3 files |
| Phase 05 P02 | 218 | 2 tasks | 3 files |
| Phase 05.1 P01 | — | 1 tasks | 3 files |
| Phase 05.1 P02 | 120 | 1 tasks | 5 files |
| Phase 05.1 P04 | 15 | 2 tasks | 4 files |
| Phase 05.1 P05 | 5 | 1 tasks | 7 files |
| Phase 06-extension-generation P01 | 273 | 2 tasks | 5 files |
| Phase 06-extension-generation P02 | 120 | 1 task | 7 files |
| Phase 07-coverage-validation P01 | 5 | 2 tasks | 2 files |
| Phase 07-coverage-validation P02 | 6 | 2 tasks | 7 files |

## Accumulated Context

### Decisions

Full decision log in PROJECT.md Key Decisions table.
Key decisions for v1.1:

- Opaque types over AnyVal: `opaque type Duration = Long` — AnyVal causes JVM class identity conflict with Kotlin's boxed wrapper. Irreversible API decision.
- Start with Duration, defer Result: `kotlin.Result<T>` has generic inline class behavior requiring special handling; tackle after Duration infrastructure is proven.
- Read mangled names from JvmExtensionsKt.getSignature: Never reconstruct hash — algorithm changed in Kotlin 1.4.30 and is not public API.
- Runtime tests mandatory: CompileTestHarness cannot catch wrong dispatch names; runtime integration test required for each inline class.
- [Phase 04-detection-registry]: InlineClassInfo model uses KmClass.getInlineClassUnderlyingType/PropertyName API; toKotlinType reused from MetadataCollector without duplication; ScanResult.inlineClasses = Nil default preserves all existing call sites
- [Phase 04-detection-registry]: Mutable overlay map checked first in TypeMapper and BytecodeVerifier type resolution — inline class registrations win over static map, enabling Phase 5 to change mapped names without touching static map
- [Phase 04-detection-registry]: Duration Scala name stays kotlin.time.Duration in Phase 4 (same as replace('/','.')); registry critical in Phase 5 when switching to opaque wrapper type
- [Phase 04-detection-registry]: GeneratorMain Step 1.5 registration gated on inlineClasses.nonEmpty to avoid overhead when no inline classes detected
- [Phase 05]: WrapperGenerator uses string interpolation (not scalameta AST) for opaque type content, matching SealedClassGenerator pattern; renderTypeAliasFallback comment avoids the word 'opaque' to allow test-assertion-based fallback detection
- [Phase 05]: validateWithWrappers short-circuits to single-pass validate when either input map is empty — zero overhead when no inline classes
- [Phase 05]: Two-pass classpath extension: compile wrappers to tmpWrappersOut, then pass effectiveCp+pathSeparator+tmpWrappersOut to extension compiler args
- [Phase 05.1 P02]: Sequence extensions moved to runtime module as real Scala (not embedded string in CodeGenerator) — eliminates RN-04/RN-11 violation
- [Phase 05.1 P02]: Dynamic functionNWrapper uses List.fill(n+1)(Any) for FunctionN type args, (0 until n).map(_arg$i) for params — supports arity 0-22 without alphabet limits
- [Phase 05.1 P02]: WrapperGenerator renderTypeAliasFallback must carry type params (e.g. NonEmptyList[E]) to compile; Zinc crashes on undefined type variable without this
- [Phase 05.1 P02]: Arrow NonEmptyList inline class JVM erasure causes pre-existing type mismatch in example tests — compile-test validator uses class files (transparent), sbt uses sources together (erased); needs separate investigation
- [Phase 05.1 P04]: missingJvmClassMethods converted to Map[(String,String),String] — each of 13 entries carries a documented reason; produces MissingFacadeMethod/MissingFacadeClass SkipReasons instead of InternalOrUnsupported("MissingJvmClass(...)")
- [Phase 05.1 P04]: Named constants (KtComparable, KtNothing, KtArray, KtFunctionPrefix, KtReflectPrefix) extracted for Kotlin class name strings used in CodeGenerator/BytecodeVerifier business logic — eliminates RN-03 ad-hoc literal violations
- [Phase 05.1-05]: ASM override return types annotated as T | Null; Option(metaValues).map(_.nn) pattern for safe unwrap; toKotlinType parameters typed KmType | Null; ClassLoader.getParent() boundary typed ClassLoader | Null
- [Phase 06-extension-generation]: JvmExtensionsKt.getSignature(fn).nn.getName.nn extracts JVM method names from KmFunction; isImplMethod guards both endsWith(-impl) and containingClass==receiverType.className; _root_ prefix bypasses Scala opaque type companion for static dispatch
- [Phase 06-extension-generation P02]: kotlin.time import in test code is impossible — Scala compiler fatally scans kotlin/time/*.class when any source references kotlin.time; solution is relay files in kotlin.interop using Class.forName string literals only
- [Phase 06-extension-generation P02]: Relay pattern for conflicting inline classes: generate extension methods on underlying type (Long) in package kotlin.interop with embedded reflection, export via kotlin.interop.all; relay safety filter excludes DurationUnit params, unbound type params, kotlin root-package types
- [Phase 06-extension-generation P02]: Kotlin Duration raw encoding = nanoseconds * 2 (not nanoseconds); 1 hour = 7_200_000_000_000L; relay methods must use parentheses (def foo(): T not def foo: T) for Kotlin-style call sites
- [Phase 07-coverage-validation]: toComponents relay always dispatches to Function5 JVM overload (getDeclaredMethods.find by param count, not type); Kotlin FunctionN incompatible with Scala lambdas — toComponents untestable via relay
- [Phase 07-coverage-validation]: Unsigned relay dot-call unreachable: method name collision with Scala built-ins + private JVM methods without setAccessible(true); COV-02 met via relay import safety tests instead
- [Phase 07-coverage-validation P02]: Integration test uses > 0 assertion (not exact count) for InlineClassMangledMethod — avoids brittleness across Kotlin versions; Duration and unsigned types both produce mangled method entries

### Pending Todos

None.

### Blockers/Concerns

- Phase 6 (CodeGenerator): Scalameta backtick quoting for `Term.Name("method-impl")` containing a hyphen is unverified — needs spike during planning.

## Session Continuity

Last session: 2026-04-11T12:38:00Z
Stopped at: Completed 07-coverage-validation-02-PLAN.md
Resume file: None
