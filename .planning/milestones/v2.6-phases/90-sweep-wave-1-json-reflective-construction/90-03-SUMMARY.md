---
phase: 90-sweep-wave-1-json-reflective-construction
plan: 03
subsystem: testing
tags: [kotlinx-serialization, scala3, consumer-proof, polymorphic-json, name-collision]

# Dependency graph
requires:
  - phase: 90-sweep-wave-1-json-reflective-construction
    provides: "reflectiveTargetFixture (90-01) -- kettle.reflectivetarget.Shape/Circle/Square plain-kotlinc target types"
provides:
  - "Real, derived kotlinx-serialization-json-jvm-1.11.0 jar proven via a real Scala 3 consumer: sealed-class polymorphic JSON encode/decode through a real Json builder, SerializersModule, PolymorphicSerializer, and two hand-written KSerializers"
  - "Two newly-measured, disclosed engine gaps, each pinned as an isolated tripwire test: a Json/Json.Default name collision, and JsonObject's unemitted interface-delegation members"
affects: [90-06-closing-disclosure, docs/FEATURE_PARITY.md]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Kettle's own real reduced-arity default-argument-forwarding overload used as the idiomatic way to obtain a library's Default-equivalent companion instance when the literal companion name collides with a derived top-level function of the same name"
    - "Gap-pinning via an isolated compile-only probe + its own @Test method, asserting the exact measured compiler-error fragment, so a real collision/delegation gap is disclosed without blocking the rest of the suite"
    - "Bypassing ConsumerJarOracle.run's own kotlinStdlibJar (which can resolve to a module's own Kettle-derived stdlib copy via a transitive project dependency) by calling ScalaOracle.invokeObjectMethod directly with a self-constructed, conflict-free classpath"

key-files:
  created:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxSerializationJsonRealLibraryConsumerProofTest.kt
    - .planning/phases/90-sweep-wave-1-json-reflective-construction/90-EVIDENCE-kotlinx-serialization-json.md
  modified: []

key-decisions:
  - "Verdict PARTIAL, not FULL PASS: all 8 planned/scaled value assertions (sealed, data, companion/object factory, generics) derive, compile, and execute correctly on a real JVM, but the plan's own must_haves.truths literally names `Json.Default` as the companion/object entry point to exercise, and that exact spelling is unreachable from Scala -- pinned as its own tripwire rather than silently routed around, even though the 8 core assertions recover full coverage via Kettle's own real default-argument-forwarding overload."
  - "Discovered during Task 2 (not anticipated by the plan): JsonObject's own Map-style element access (`get`) is a Kotlin interface-delegation member (`by content`) that Kettle's metadata front-end does not emit as a declared member -- pinned as a second isolated tripwire; DefaultProbe was redesigned to parse a bare JsonPrimitive instead of reading an object field, so this gap does not block the 8 planned assertions either."
  - "Discovered during Task 2 (test-infrastructure, not a Kettle derivation gap): `ConsumerJarOracle.run`'s `kotlinStdlibJar` (borrowed from `kotlin.Unit`'s own codeSource on this JVM) resolves to kettle-runtime's own Kettle-DERIVED kotlin-stdlib copy in this module, via a transitive `project(\":kettle-runtime\")` test dependency -- not the plain stdlib already in `siblings`. Loading both throws `IncompatibleClassChangeError` on `kotlin.collections.ArrayDeque` the first time kotlinx-serialization-json's internal buffer pooling runs. Worked around entirely within the test file (no `*/src/main/*` edit, per this plan's own scope guard) by calling `ScalaOracle.invokeObjectMethod` directly with a classpath built from `siblings` only."

patterns-established:
  - "When a plan's own call-shape assumption (e.g. \"A still stands\" for a literal companion-object reference) is contradicted by real scalac measurement, adapt the test to still exercise the real mechanism via an equally legitimate alternate call path, and record the correction plus the original assumption's gap as its own disclosed finding -- never silently substitute without disclosure, and never silently fail the whole suite either."

requirements-completed: [COMMUNITY-03]

# Metrics
duration: ~3h (multiple session resets; see Issues Encountered)
completed: 2026-10-19
---

# Phase 90 Plan 03: kotlinx-serialization-json real-library consumer proof Summary

**Sealed-class polymorphic JSON (hand-written `KSerializer`s + `PolymorphicSerializer` + `SerializersModule` +
the real `Json` builder) proven end-to-end through the real derived kotlinx-serialization-json-jvm-1.11.0 jar
on a real Scala 3/JVM round trip -- 8/8 value assertions pass, with two real, newly-measured name-collision
and interface-delegation gaps pinned and disclosed, verdict PARTIAL.**

## Performance

- **Duration:** ~3h of active tool-calling across the session (including re-measurement after two unrelated
  session resets mid-execution; no rework was lost, each resumption picked up from the on-disk draft)
- **Completed:** 2026-10-19
- **Tasks:** 2/2 completed
- **Files modified:** 2 (both created)

## Accomplishments
- Derived the real, unmodified `kotlinx-serialization-json-jvm-1.11.0.jar` through the production
  `DerivedJarAssembler` (headline jar only) and gated all 12 planned JSON smoke call sites against the real
  derivation report (0 skipped, 10 `mapperUnsupported` -- all 10 are reified overloads/sealed-exhaustiveness
  notes never called by this proof) before any value assertion ran.
- Hand-wrote two Scala `KSerializer`s (`CircleSerializer`/`SquareSerializer`) against kotlinx-serialization's
  own public, non-reified `KSerializer`/`buildClassSerialDescriptor`/`Encoder`/`Decoder` API -- no Kotlin
  serialization compiler plugin anywhere, per this project's own standing scope decision.
- Value-asserted, on a real JVM: a built-in-serializer round trip through a default-configured `Json` instance
  (`[1,2,3]`), `parseToJsonElement` + `JsonPrimitive.content` (`3`), the default `classDiscriminator` (`type`),
  sealed-class polymorphic encode (`{"kind":"circle","radius":2.5}`), polymorphic decode (`Square`, data-equal
  to a hand-built `Square(3.0)`), `ListSerializer` over a mixed-subtype `List[Shape]`
  (`[{"kind":"circle","radius":1.0},{"kind":"square","side":2.0}]`), and the builder-configured
  `classDiscriminator` (`kind`) -- all 8 planned assertions pass exactly as expected.
- Found and pinned two real, previously-undisclosed engine gaps as isolated tripwire tests (compile fails,
  exact error fragment asserted, no fix attempted per the milestone's scope override):
  1. `kotlinx.serialization.json.Json.Default` (the literal companion/object entry point named in this
     plan's own `must_haves.truths`) is unreachable from Scala, in both a plain expression and an explicit
     `import ... Json.Default` statement, because the derived package also carries a colliding top-level
     `Json(...)` builder function (itself legitimately overloaded by Kettle's own correct default-argument
     forwarding) -- Scala's term-position dot-chain resolution picks the term overload set and never falls
     back to the type's static-interop member.
  2. `JsonObject.get` (Map-style element access) is unreachable from Scala because it is a Kotlin
     interface-delegation member (`by content`), which Kettle's metadata front-end does not emit as a
     declared member (confirmed directly in `frontEndDiagnostics`: `MemberKind.DELEGATION function, not a
     declared member`).
- Found and worked around, entirely within the test file (no `*/src/main/*` edit), a real test-infrastructure
  issue: `ConsumerJarOracle.run`'s borrowed `kotlinStdlibJar` resolves to `kettle-runtime`'s own
  Kettle-DERIVED stdlib copy in this module (a transitive `project(":kettle-runtime")` test dependency), which
  binary-clashes with the plain stdlib already in `siblings` the first time kotlinx-serialization-json's
  internal `ArrayDeque`-based buffer pooling runs. Routed execution through `ScalaOracle.invokeObjectMethod`
  directly with a self-built, conflict-free classpath instead.

## Task Commits

Each task was committed atomically:

1. **Task 1: Create the flat kotlinx-serialization-json proof class, derive the real jar, and gate the smoke call sites** - `fdb63f71` (test)
2. **Task 2: Value-asserted Scala smoke tests for Json.Default and sealed polymorphic encode/decode; record the verdict** - `fcb2eaf8` (test)

No separate plan-metadata commit beyond this SUMMARY, per the standing project override for this milestone:
this plan touches no STATE.md/ROADMAP.md/REQUIREMENTS.md and makes no `gsd-tools` state-mutating call.

## Files Created/Modified
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxSerializationJsonRealLibraryConsumerProofTest.kt` -
  Flat consumer-proof class: derives the real headline jar, gates its call sites, hand-written
  `CircleSerializer`/`SquareSerializer`, `Shapes` module/builder wiring, `DefaultProbe`/`PolymorphicProbe`
  Scala probes (8 value assertions), and two isolated gap-pinning tripwire tests.
- `.planning/phases/90-sweep-wave-1-json-reflective-construction/90-EVIDENCE-kotlinx-serialization-json.md` -
  Scope decision, measured `javap` call shapes, verbatim derivation report, call-site gate, reified-members
  note, 8-row smoke results table, both gaps found, the template §10 evidence row, and the single verdict
  line `KOTLINX-SERIALIZATION-JSON-VERDICT: PARTIAL`.

## Decisions Made
- Verdict is **PARTIAL**, not FULL PASS, even though all 8 planned/scaled value assertions pass: the plan's
  own `must_haves.truths` explicitly names the literal `Json.Default` companion-object entry point as
  required, and that exact spelling is unreachable from Scala (a real, measured name collision) -- pinned
  and disclosed rather than silently satisfied via the equally-correct alternate call path the 8 core
  assertions actually use.
- DefaultProbe reads a bare `JsonPrimitive` (`parseToJsonElement("3")`) rather than a field off a parsed
  `JsonObject`, once `JsonObject.get` was measured unreachable (interface-delegation gap) -- kept the
  assertion's intent (`parseToJsonElement` + primitive-content extraction) genuine rather than routing
  around the gap silently.
- Execution routes through `ScalaOracle.invokeObjectMethod` directly (a public, existing testkit method)
  instead of `ConsumerJarOracle.run`, once the latter's borrowed `kotlinStdlibJar` was measured to conflict
  with `siblings`' plain stdlib in this module -- a test-file-only change, no `*/src/main/*` edit.

## Deviations from Plan

### Auto-fixed Issues (Rule 1/3 -- own test-authoring bugs, not Kettle engine gaps)

**1. [Rule 1 - Bug] `siblings + fixtureJar` silently matched `List<T>.plus(Iterable<T>)`, not `plus(T)`**
- **Found during:** Task 2, first compile attempt
- **Issue:** `java.nio.file.Path` implements `Iterable<Path>` (iterating its own name segments), so
  `siblings + fixtureJar` resolved to the iterable-append overload and corrupted the classpath with path
  segments instead of the real jar path, producing `kettle.reflectivetarget is not a member of kettle`.
- **Fix:** Wrapped as `siblings + listOf(fixtureJar)` everywhere.
- **Files modified:** the test file (within the same Task 2 commit).
- **Commit:** `fcb2eaf8`

**2. [Rule 3 - Blocking] `JsonBuilder`/`JsonConfiguration`/`JsonObject` are derived types -- idiomatic Scala
property/operator syntax needed, not raw JVM method names**
- **Found during:** Task 2
- **Issue:** Called `jb.setSerializersModule(...)`/`.setClassDiscriminator(...)`/`.getConfiguration()` (raw
  JVM accessor names), which do not exist on Kettle's own derived TASTY for these headline-jar types; the
  real derived members are idiomatic Scala `var`/`val` properties and (for `JsonObject`'s real, non-delegated
  members) nothing changes, but `get`'s delegation gap (see Gaps found) meant the field-read path itself
  needed redesigning.
- **Fix:** Used `jb.serializersModule = module`, `jb.classDiscriminator = "kind"`, `.configuration.classDiscriminator`.
- **Files modified:** the test file.
- **Commit:** `fcb2eaf8`

---

**Total deviations:** 2 auto-fixed (both Rule 1/3, own test-authoring bugs). Neither is a Kettle engine gap;
both are documented here for traceability. Separately, two REAL engine/collision gaps were found and
DISCLOSED (not fixed) per the milestone's scope override -- see "Gaps found" in the evidence file.

## Issues Encountered
- The session was interrupted mid-task by two unrelated process restarts while measuring `javap` call shapes
  and again while iterating on the Scala probe source. Each resumption re-read the on-disk draft rather than
  regenerating it, per the coordinator's own instruction; no work was lost or redone.
- `kotlinx.serialization.json.Json.Default` turned out to be unreachable from Scala for BOTH a bare
  expression and an explicit `import` statement -- contradicting the plan's own stated assumption ("A still
  stands") that only the custom-builder path (probe B) would be affected by the name collision. Recorded the
  corrected, measured finding rather than following the plan's stale assumption, consistent with
  `90-RESEARCH.md`'s own "superseded by measurement" framing.
- A second, previously-undisclosed gap (`JsonObject.get`'s interface-delegation unreachability) was found
  while writing DefaultProbe, not anticipated by the plan or research at all. Pinned it as its own tripwire
  immediately rather than deferring.
- A third issue, `ConsumerJarOracle.run`'s `kotlinStdlibJar` colliding with a Kettle-derived stdlib copy
  pulled in transitively via `project(":kettle-runtime")`, was a test-infrastructure fragility (not a Kettle
  derivation gap for this library). Worked around inside the test file only, per this plan's own `*/src/main/*`
  scope guard, rather than touching `ConsumerJarOracle.kt`.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- 90-06 (closing disclosure) can cite both pinned gaps directly from
  `90-EVIDENCE-kotlinx-serialization-json.md`'s "Gaps found" section for its `docs/FEATURE_PARITY.md` rows:
  (1) a derived-package name collision between a class's companion object and a colliding top-level builder
  function of the same name; (2) Kotlin interface-delegation members (`by content`) not emitted as declared
  members by the metadata front-end.
- The `ConsumerJarOracle.run`/`kotlinStdlibJar` test-infrastructure fragility (a transitive Kettle-derived
  stdlib copy leaking in via `project(":kettle-runtime")`) is NOT disclosed in `docs/FEATURE_PARITY.md` (it is
  a testkit harness issue, not a derivation-engine gap for the swept library) -- flagged here only, in case a
  future sibling plan (90-04/90-05, also executing in parallel worktrees) hits the same `ConsumerJarOracle.run`
  pattern against a library whose own derived jar lazily touches `kotlin.collections.ArrayDeque` or a
  similarly-affected stdlib class.
- No blockers for 90-04 (jackson-module-kotlin) or 90-05 (moshi-kotlin): this plan's files are fully disjoint
  from theirs, and the shared `reflectiveTargetFixture` (90-01) this plan also consumed is unmodified.

---
*Phase: 90-sweep-wave-1-json-reflective-construction*
*Completed: 2026-10-19*

## Self-Check: PASSED

- FOUND: kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxSerializationJsonRealLibraryConsumerProofTest.kt
- FOUND: .planning/phases/90-sweep-wave-1-json-reflective-construction/90-EVIDENCE-kotlinx-serialization-json.md
- FOUND commit: fdb63f71
- FOUND commit: fcb2eaf8
