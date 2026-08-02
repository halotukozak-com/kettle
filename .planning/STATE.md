---
gsd_state_version: 1.0
milestone: v1.0
milestone_name: milestone
status: planning
stopped_at: Completed 02-05-PLAN.md — Phase 2 (TASTY Emitter Core) complete
last_updated: "2026-08-02T08:12:01.526Z"
last_activity: "2026-08-02 — Completed Phase 2 Plan 5 (real-compiler acceptance gate: MinimalClassRoundTripTest proves Kettle-emitted TASTY compiles and executes under a real scalac on both matrix legs with a TASTY-vs-companion-class discriminator; TastyHeaderVersionTest + docs/tasty-version-target.md pin and document the 28.3-0 version target; EMIT-01/EMIT-03 marked complete)"
progress:
  total_phases: 8
  completed_phases: 2
  total_plans: 10
  completed_plans: 10
  percent: 100
---

# Project State

## Project Reference

See: .planning/PROJECT.md (updated 2026-08-01)

**Core value:** A Scala 3 project can add a Kotlin library built with Kettle as a dependency, and `scalac` resolves and typechecks it directly from the generated TASTY — no Java-interop fallback needed.
**Current focus:** Phase 3 (Kotlin IR Extraction & Core Type Mapping) — not yet planned

## Current Position

Phase: 2 of 8 (TASTY Emitter Core) — complete
Plan: 5 of 5 complete (02-01, 02-02, 02-03, 02-04, 02-05 all done)
Status: Phase 2 complete — ready for Phase 3 planning
Last activity: 2026-08-02 — Completed Phase 2 Plan 5 (real-compiler acceptance gate: MinimalClassRoundTripTest proves Kettle-emitted TASTY compiles and executes under a real scalac on both matrix legs with a TASTY-vs-companion-class discriminator; TastyHeaderVersionTest + docs/tasty-version-target.md pin and document the 28.3-0 version target; EMIT-01/EMIT-03 marked complete)

Progress: [██████████] 100% (10 of 10 known plans complete across the milestone; Phase 2 is 5/5 = 100%)

## Performance Metrics

**Velocity:**
- Total plans completed: 10
- Average duration: 20.3min
- Total execution time: 3.36 hours

**By Phase:**

| Phase | Plans | Total | Avg/Plan |
|-------|-------|-------|----------|
| 01 | 5 | 98min | 19.6min |
| 02 | 5 | 105min | 21.0min |

**Recent Trend:**
- Last 5 plans: 02-01 (25min, 3 tasks, 7 files), 02-02 (20min, 3 tasks, 4 files), 02-03 (20min, 2 tasks, 4 files), 02-04 (20min, 2 tasks, 4 files), 02-05 (20min, 2 tasks, 5 files)
- Trend: steady (02-05 closed Phase 2: both new acceptance test classes passed on the first run against the already-implemented 02-04 emitter on both matrix legs; the only deviation was a Rule-3 test-worker heap bump needed to run the full module suite in one JVM fork)

*Updated after each plan completion*
| Phase 01 P04 | 20min | 2 tasks | 3 files |
| Phase 01 P03 | 30min | 2 tasks | 2 files |
| Phase 01-foundation-test-harness P05 | 20min | 2 tasks | 2 files |
| Phase 02 P01 | 25min | 3 tasks | 7 files |
| Phase 02 P03 | 20min | 2 tasks | 4 files |
| Phase 02 P02 | 20min | 3 tasks | 7 files |
| Phase 02 P04 | 20min | 2 tasks | 4 files |
| Phase 02 P05 | 20min | 2 tasks | 5 files |

## Accumulated Context

### Decisions

Decisions are logged in PROJECT.md Key Decisions table.
Recent decisions affecting current work:

- Roadmap: Kotlin compiler plugin ships before Scala 2 reader path (PROJECT.md)
- Roadmap: TASTY emitter (Phase 2) built and proven standalone with hand-built fixtures before Kotlin IR extraction (Phase 3) is trusted — no public TASTY writer library exists
- Roadmap: Data classes (Phase 4) ordered before Sealed Hierarchies (Phase 5) as a hard dependency — most real sealed subtypes (including Arrow's) are data classes
- Roadmap: Method-body IR translation (Phase 7) placed after all shape-level features so it has realistic target shapes to translate into, but before Arrow validation (Phase 8) which needs real logic to run
- [Phase 01]: 01-01: Gradle 9.6.1 requires included-project directories to exist before build files are added; module dirs created in Task 1 ahead of Task 2's build files
- [Phase 01]: 01-01: checkModelPurity guard on kettle-model scans compile/runtime/testCompile/testRuntime classpaths and is proven to fail on real (including transitive) Scala/TASTY artifacts
- [Phase 01]: 01-02: Task 3 followed strict TDD (RED test confirmed failing, then GREEN implementation) per user preference; no plan deviations needed
- [Phase 01]: 01-04: `-Werror` works unmodified on both scala3-compiler 3.3.8 and 3.8.4 for exhaustivity checking; no `-Xfatal-warnings` fallback needed
- [Phase 01]: 01-04: Tier-3 round trip shape (compile against extraClasspath, invokeObjectMethod, assertEquals on real value) is reusable verbatim by Phase 2+ once real Kettle-emitted TASTY replaces ScalaFixtures.placeholderSources()
- [Phase 01]: 01-03: `TastyInspector.open(entries)` is the reusable tier-1/2 read-back entry point for Phase 2+ against real Kettle-emitted TASTY (no fixture coupling)
- [Phase 01]: 01-03: `List<Path> + Path` is unsafe in Kotlin when appending a single path — `java.nio.file.Path` implements `Iterable<Path>` over its own name segments, so `+` silently resolves to Iterable-flattening instead of single-element append; always use `list + listOf(path)`
- [Phase 01-foundation-test-harness]: 01-05: CI matrix axis is the Scala 3 test-dependency version (-PscalaTestVersion), not a Kotlin/Gradle toolchain axis; both legs verified BUILD SUCCESSFUL locally (16s/18s) before commit
- [Phase 02-tasty-emitter-core]: 02-01: `ScalaOracle.compile`'s `result.output` was always empty (dotc's default reporter sources from `scala.Console`, which caches the real `System.out`/`err` before the redirect ever runs); fixed by constructing an explicit `ConsoleReporter` with a `PrintWriter` over the captured stream — reusable by Phase 2+ tests that assert on diagnostic text
- [Phase 02-tasty-emitter-core]: 02-01: "a bare .tasty with no companion .class is invisible to scalac" is NOT universal — true on 3.3.8 (LTS floor), false on 3.8.4 (which natively resolves a lone .tasty with no companion class). The emitter still always ships a companion .class because 3.3.8 requires it; only the "true on every compiler" framing was wrong
- [Phase 02-tasty-emitter-core]: 02-01: scalac 3.8.4 emits a 4th TASTY section, "Attributes", after Comments — absent on 3.3.8; plans 02-02/02-04 should treat this as read-only awareness, not part of the emitter's own hardcoded write target (EMIT-03)
- [Phase 02-tasty-emitter-core]: 02-03: `scala.AnyRef` has no real class symbol in Scala 3 (it's a type alias for `java.lang.Object`); `StdlibSymbols` resolves it by aliasing to `ObjectClass` and reports `isAlias = true` rather than attempting a direct lookup that would throw
- [Phase 02-tasty-emitter-core]: 02-03: `StdlibSymbols.open` must be given the whole `ScalaOracle.classpathEntries` list, not a single library jar — on 3.3.8 the stdlib spans `scala3-library_3` + `scala-library` 2.13, and on 3.8.4 `scala3-library_3` is an empty shim backed by `org.scala-lang:scala-library`; a truncated classpath resolves `scala.Any` but silently fails `scala.Product`, pinned by a regression test
- [Phase 02-tasty-emitter-core]: 02-02: TastyVersionTarget hardcodes MAJOR=28/MINOR=3/EXPERIMENTAL=0 as emitter-owned constants, never TastyFormat.MajorVersion()/MinorVersion() — a permanent test asserts the library's own MinorVersion() differs from Kettle's target so the guard cannot go vacuous
- [Phase 02-tasty-emitter-core]: 02-02: NameTableWriter's three name-tag values (UTF8=1, QUALIFIED=2, SIGNED=63) are emitter-owned constants because TastyFormat.NameTags has no Java-friendly static forwarder
- [Phase 02-tasty-emitter-core]: 02-02: CompanionClassWriter uses hand-rolled ByteBuffer/ByteArrayOutputStream constant-pool parsing instead of adding an ASM dependency, keeping the class-file patch to two appended UTF8 constants plus two appended class attributes
- [Phase 02-tasty-emitter-core]: 02-04: TASTY nat encoding writes the continuation bit SET on the terminal byte (`0x80 | value`), so small nat-encoded name-table indices numerically collide with real node-tag byte values (e.g. index 3 == the `TYPEDEF` tag byte); any differential/structural test over raw ASTs bytes must decode by known grammar shape, never by generic byte-range heuristics
- [Phase 02-tasty-emitter-core]: 02-04: dotc's `SHAREDtype` back-reference for a repeated owner type can be replaced by writing the referenced `TYPEREF`/`TERMREFpkg` pair out a second time with zero address bookkeeping (`reserveAddr`/`fillAddr`); verified accepted by both scalac 3.3.8/3.8.4 and tasty-query 1.8.0 during 02-04 planning and confirmed again at execution time
- [Phase 02-tasty-emitter-core]: 02-04: EMIT-01/EMIT-02 are still NOT complete after this plan — `ClassPickler`/`TastyEmitter` are proven byte-exact and tasty-query-readable, but the full literal EMIT-01 scope (a real scalac compile-and-execute round trip) is 02-05's job; left unchecked in REQUIREMENTS.md deliberately
- [Phase 02]: 02-05: MinimalClassRoundTripTest + TastyHeaderVersionTest prove the full EMIT-01/EMIT-03 real-compiler round trip end-to-end on both matrix legs; EMIT-01 and EMIT-03 marked complete in REQUIREMENTS.md for the first time
- [Phase 02]: 02-05: kettle-tasty-emitter:test needs maxHeapSize = "3g" once real-compiler acceptance tests run alongside the rest of the module's tests in one JVM fork

### Pending Todos

None yet.

### Blockers/Concerns

- Phase 5 (Sealed Hierarchies): two-pass whole-module analysis design has no prior art for this exact cross-language combination — needs careful design with explicit multi-file test fixtures during planning
- Phase 7 (Method-Body IR Translation): largest, least-scoped item in the whole feature set — likely needs its own scoping pass during planning to bound the realistic control-flow subset for v1
- Nullable-type target (`T | Null` vs plain type, FIDELITY-03 in v2) needs an explicit decision before any phase's mapping touches nullable types in practice

## Session Continuity

Last session: 2026-08-02T08:03:48.161Z
Stopped at: Completed 02-05-PLAN.md — Phase 2 (TASTY Emitter Core) complete
Resume file: None
