---
phase: 72-regression-fixtures-real-library-sweep
plan: 04
subsystem: testing
tags: [kotlin-multiplatform, expect-actual, kotlinx-atomicfu, kotlinx-serialization, ktor, multifile-facade, scala3]

# Dependency graph
requires:
  - phase: 72-regression-fixtures-real-library-sweep
    provides: "72-02's dotted-source-file facade fix (X.common.kt/X.jvm.kt no longer silently skip); 72-03's atomicfuProbe/kotlinxSerializationCoreProbe/ktorClientCoreProbe Gradle wiring in kettle-testkit/build.gradle.kts"
provides:
  - "AtomicfuRealLibraryConsumerProofTest: real atomicfu-jvm:0.33.0 consumed end to end (actual class/fun/var, dotted common facade, two monomorphic actual typealias)"
  - "SerializationCoreRealLibraryConsumerProofTest: real kotlinx-serialization-core-jvm:1.11.0 consumed end to end (real two-part multifile SerializersKt facade, PrimitiveSerialDescriptor, ListSerializer) -- second real-library MULTIFILE-01/02 data point"
  - "KtorClientCoreRealLibraryConsumerProofTest: real ktor-client-core-jvm:3.6.0 consumed end to end (actual object/fun/typealias/class), never calling HttpClient { }"
  - "72-04-real-library-sweep.txt evidence file: per-library derivation reports, skip/unsupported classification, multifile/dotted-facade measurement, machine-readable SC3 block"
affects: [72-05-real-library-consumer-sweep, 72-06-closing]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "declarationNameOf(message): String -- scoping a forbidden-term check to a skip/unsupported entry's OWN fully-qualified owner.member declaration (the kettle: <fqn>.<member> prefix), not a substring match over the whole free-text message, to avoid false positives when an UNRELATED declaration's own parameter types or overload family happens to mention a target's simple name"
    - "Positive-assertion classification: hard-assert (not just print) that a known general-limit frontEndDiagnostic is still present for a target that cannot be exercised, so a future silent fix is caught rather than missed"

key-files:
  created:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/AtomicfuRealLibraryConsumerProofTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/SerializationCoreRealLibraryConsumerProofTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KtorClientCoreRealLibraryConsumerProofTest.kt
    - .planning/phases/72-regression-fixtures-real-library-sweep/evidence/72-04-real-library-sweep.txt
  modified: []

key-decisions:
  - "atomicfu-jvm:0.33.0's real AtomicRef<T> is a genuine standalone class, not the roadmap's assumed generic platform-class alias -- this proof exercises ordinary actual class/fun/var + monomorphic actual typealias + the dotted common facade instead, documented as honest scope, not forced to match a stale assumption"
  - "Refined the forbidden-term skip/unsupported check (first drafted as a bare message.contains(term)) to scope strictly to each entry's own declaration name/FQN after measurement showed unrelated declarations (atomicfu's loop overloads, serialization-core's BuiltinSerializersKt.serializer family) legitimately mention a target's simple name as a PARAMETER type, which would have produced a false RED"
  - "ProxyConfig.type (ktor's own actual val extension property) is NOT exercised in the Scala probe: Kettle's metadata front-end refuses EVERY extension property with a receiver type (a pre-existing, general, already-known limit -- KotlinxDatetimeConsumerProofTest's own KDoc documents the identical refusal for isoDayNumber), confirmed non-actual-specific via ~15 unrelated non-actual occurrences in the SAME derivation run; the probe's own joined E2E value was reduced from 6 to 5 fields as the documented, honest consequence -- not silently papered over"
  - "REQUIREMENTS.md left untouched (KMP-06 spans both 72-04 and 72-05; bookkeeping deferred to 72-06, per this project's own multi-plan requirement-completion discipline)"

patterns-established:
  - "Real-library sweep per-task structure: measure jar shape first (unzip/javap, never assumed), derive via the real DerivedJarAssembler, assert zero expect/actual-specific skip/unsupported via an FQN-scoped check, compile+execute a real Scala 3 -Werror probe, classify every skip/unsupported entry in a hand-written evidence file"

requirements-completed: []

# Metrics
duration: ~22min
completed: 2026-10-08
---

# Phase 72 Plan 04: Real-Library Consumer Sweep (atomicfu, kotlinx-serialization-core, ktor-client-core) Summary

**Three real, unmodified KMP libraries (`atomicfu-jvm:0.33.0`, `kotlinx-serialization-core-jvm:1.11.0`, `ktor-client-core-jvm:3.6.0`) consumed end to end through the real `DerivedJarAssembler`/`ConsumerJarOracle` pipeline with real Scala 3 `-Werror` consumers executing on a real JVM, zero expect/actual-specific defect across 31 skipped + 135 mapperUnsupported entries, and one general (non-actual) Kettle representability gap found and classified (extension properties with a receiver type cannot be derived at all).**

## Performance

- **Duration:** ~22 min
- **Started:** 2026-10-08T00:03:00Z (approx)
- **Completed:** 2026-10-08T00:26:00Z
- **Tasks:** 3
- **Files modified:** 4 (all created)

## Accomplishments
- `atomicfu-jvm:0.33.0` consumed end to end: `actual class` (`AtomicInt`/`AtomicLong`/`AtomicBoolean`/`AtomicRef`), `actual fun` (`atomic(...)`), `actual var` (`value`), the dotted `AtomicFU.common.kt` facade's `atomicArrayOfNulls` (72-02's fix directly load-bearing here), and two monomorphic `actual typealias` declarations (`locks.ReentrantLock`/`locks.SynchronizedObject`) -- all exercised on a real JVM (`KMP-06-ATOMICFU-E2E: 5|true|11|b|true|8|3|false`)
- `kotlinx-serialization-core-jvm:1.11.0` consumed end to end: both halves of the real two-part multifile `SerializersKt` facade (`serializer(Type)` jvm half + `serializer(KClass)` common half) merged into ONE derived Scala facade and both invoked in the same probe, plus `PrimitiveSerialDescriptor`/`ListSerializer` -- the second real-library MULTIFILE-01/02 data point beyond `kotlinx-datetime` (`KMP-06-SERIALIZATION-E2E: kotlin.String|kotlin.Int|kettle.Id|STRING|kotlin.collections.ArrayList`)
- `ktor-client-core-jvm:3.6.0` consumed end to end: `actual object`+`actual fun` (`ProxyBuilder.socks`), two `actual typealias` (`ProxyConfig`/`SocketTimeoutException`), `actual class`+`actual constructor` (`ConnectTimeoutException`) -- all exercised on a real JVM without ever calling the zero-arg `HttpClient { }` factory (`KMP-06-KTOR-E2E: SOCKS|true|t|c|true`)
- Zero expect/actual-specific skip/unsupported entry across all three libraries (31 skipped + 135 mapperUnsupported total, every single one classified in the evidence file as a pre-existing general limit: `$default`-bridge-does-not-exist, name-mangled value-class methods, forwarders to non-public statics, companion-object-descriptor mismatches, primitive-vs-boxed-return erasure mismatches, reified-type-parameter (FUTURE-01), suspend-with-default-parameter (SUSPEND-02), `@JvmInline` value-class-with-default (FUTURE-05), sealed-hierarchy-with-unemittable-child (SEALED-01), class-level type-parameter bound (BOUNDS-02 residual), default-argument overload collision (FIDELITY-01))
- One genuine, general (non-expect/actual-specific) Kettle representability gap found and classified: `ProxyConfig.type` (ktor's own `actual val` extension property) cannot be derived in ANY form because Kettle's metadata front-end refuses every extension property with a receiver type outright -- confirmed general (not actual-specific) via ~15 unrelated non-actual extension properties hitting the byte-identical refusal in the same derivation run, plus the pre-existing `isoDayNumber` precedent already documented in `KotlinxDatetimeConsumerProofTest`

## Task Commits

1. **Task 1: atomicfu-jvm real-library consumer proof** - `65a7d42c` (test)
2. **Task 2: kotlinx-serialization-core-jvm real-library consumer proof** - `bf7e9414` (test)
3. **Task 3: ktor-client-core-jvm real-library consumer proof + sweep machine-readable block** - `58ff0c3a` (test)

_All three tasks were GREEN-first regression fixtures per `kettle-regression-fixture-green-first`; the two compile-error/value-mismatch iterations each task needed (Scala calling-convention spelling, forbidden-term check precision, the `ProxyConfig.type` gap) were resolved inline before the task's own first commit, not left RED and re-run._

## Files Created/Modified
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/AtomicfuRealLibraryConsumerProofTest.kt` - 2 tests: derivation hygiene (tasty-key presence + FQN-scoped forbidden-term check), real Scala 3 -Werror execution
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/SerializationCoreRealLibraryConsumerProofTest.kt` - 2 tests: multifile-facade merge confirmation + FQN-scoped forbidden-term check, real Scala 3 -Werror execution (calls both multifile halves)
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KtorClientCoreRealLibraryConsumerProofTest.kt` - 2 tests: derivation hygiene (including a hard-asserted positive confirmation of the `ProxyConfig.type` general refusal) + real Scala 3 -Werror execution
- `.planning/phases/72-regression-fixtures-real-library-sweep/evidence/72-04-real-library-sweep.txt` - per-library jar-shape measurements, derivation reports with every skip/unsupported entry classified, E2E markers, MULTIFILE-01/02 observation, the one Gap found, and the sweep-wide Machine-readable block

## Decisions Made
- Documented atomicfu's real `AtomicRef<T>` as a genuine standalone class (not the roadmap's assumed generic alias) rather than forcing the test to pretend otherwise -- the roadmap's own illustrative example no longer matches the real, currently-published jar (already flagged by `71-RESEARCH.md`/`72-RESEARCH.md`, re-confirmed here via `javap`).
- Refined the forbidden-term skip/unsupported check from a bare `message.contains(term)` to a declaration-name/FQN-scoped comparison after real measurement showed unrelated declarations (atomicfu's `loop` overloads mentioning `AtomicInt`/`AtomicLong`/etc. as parameter types; serialization-core's `BuiltinSerializersKt.serializer` family sharing the bare name `serializer` with the plan's own `SerializersKt` target) would otherwise false-positive the check.
- Dropped `ProxyConfig.type` from the Scala probe (and reduced the joined E2E value from the plan's originally-specified 6 fields to 5) per the plan's own genuine-gap protocol: the limit is general (not expect/actual-specific, confirmed by ~15 unrelated non-actual occurrences of the identical refusal in the same run), and NO "closest equivalent call" exists because Kettle never derives any form of this declaration at all -- the probe instead asserts the refusal itself is still present, keeping the finding honest rather than vacuous.
- `REQUIREMENTS.md` deliberately NOT touched -- `KMP-06`'s acceptance bar spans both this plan and 72-05; the bookkeeping call is 72-06's (CLOSING) job.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Scala extension-function calling convention required an extra empty argument list**
- **Found during:** Task 2 and Task 3
- **Issue:** `kotlinx.serialization.serializer(kc)` and `io.ktor.client.engine.resolveAddress(p)` both failed to compile with "missing argument list" -- Kettle derives a top-level extension function with no other parameters as a curried method requiring an explicit trailing `()`.
- **Fix:** Changed both call sites to `serializer(kc)()` / `resolveAddress(p)()`.
- **Files modified:** `SerializationCoreRealLibraryConsumerProofTest.kt`, `KtorClientCoreRealLibraryConsumerProofTest.kt`
- **Verification:** Both files' `-Werror` compile succeeded on re-run.
- **Committed in:** `bf7e9414`, `58ff0c3a` (folded into each task's own first commit, never committed RED)

**2. [Rule 1 - Bug] Forbidden-term check over-matched unrelated skip/unsupported entries**
- **Found during:** Task 1 (atomicfu's `loop` overloads) and Task 2 (serialization-core's `BuiltinSerializersKt.serializer` family)
- **Issue:** A bare `message.contains(term)` check over the whole free-text skip/unsupported message false-positived on entries describing an UNRELATED declaration whose own parameter types or shared bare name happened to mention one of this plan's targeted simple names.
- **Fix:** Added `declarationNameOf(message): String`, extracting each entry's own `kettle: <fqn>.<member>` prefix, and scoped every forbidden-term check to that extracted declaration (exact match for atomicfu/serialization-core's FQN-qualified targets, declaration-scoped substring for ktor's broader term list).
- **Files modified:** All three new test files (each carries its own file-private copy, per this project's own established convention for this exact recipe).
- **Verification:** Re-run confirmed each check now passes for the correct reason (no false positive) while still catching a genuine hit if one existed.
- **Committed in:** `65a7d42c`, `bf7e9414`, `58ff0c3a` (each folded into its own task's first commit)

**3. [Rule 1 - Bug, test-design] `PrimitiveKind.STRING.toString()` does not delegate to the real host's overridden `toString()`**
- **Found during:** Task 2
- **Issue:** The planned probe compared `prim.kind` (a derived nested Kotlin `object`) via string interpolation, expecting `"STRING"`; measured actual value was `"PrimitiveKind$STRING$"` (the derived Scala-side object's own default toString, not a delegate to the real `SerialKind.toString()` override). Confirmed general (not expect/actual-specific): `PrimitiveKind`/`SerialKind` have zero multiplatform relationship.
- **Fix:** Replaced the direct `toString()` comparison with an identity/equality check (`prim.kind == PrimitiveKind.STRING`) that still exercises the real singleton correctly, labeled `"STRING"` only when true.
- **Files modified:** `SerializationCoreRealLibraryConsumerProofTest.kt`
- **Verification:** Re-run confirmed the probe reaches the expected literal value via the equality path; documented as a found-but-not-fixed general gap in the evidence file (no production code touched, per this plan's own test-only scope).
- **Committed in:** `bf7e9414`

**Total deviations:** 3 auto-fixed (2 Scala-spelling/test-precision bugs, 1 test-design adjustment around a found, documented, out-of-scope general gap)
**Impact on plan:** No scope creep -- all three were either pure test-code corrections or a documented, honest adjustment in response to a measured, pre-existing (not self-introduced) Kettle representability gap. Zero production code touched across the whole plan (`git log --format= --name-only -3 | grep -c '/src/main/'` = 0).

## Issues Encountered
- `ktor-client-core`'s own dotted units live at `io.ktor.client.io.PlatformStaticConfig_jvmKt`/`io.ktor.client.statement.DispatcherSwitching_jvmKt`, not under `io.ktor.client.engine` as the plan's own `<interfaces>` block assumed -- corrected via direct `unzip -l`/`javap` measurement before writing the test, not left as an unverified assumption.
- `DispatcherSwitching_jvmKt`'s own single public-bytecode member (`getUseEngineDispatcher`) produced no derived `.tasty` facade at all -- NOT a 72-02 regression: it is Kotlin-`internal` (an unmangled, `@PublishedApi`-style shape, the same pattern `kotlinx-serialization-core`'s `Platform_commonKt` showed in Task 2), so the whole file maps to zero public declarations and correctly produces no facade and no diagnostic. `PlatformStaticConfig_jvmKt`'s own dotted facade, by contrast, DID derive correctly in the same run, confirming 72-02's fix is intact.
- One parallel-wave hazard from this plan's own concurrent sibling (72-05, same wave, same working tree): no git-index sweep-ins occurred (every commit's `git show --stat` confirmed only this plan's own intended files), and no Gradle build-directory contention was observed this session.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- SC3/KMP-06's real-library sweep is now 3/3 libraries complete for this plan's own scope (atomicfu, kotlinx-serialization-core, ktor-client-core); 72-05 covers the remaining two already-pinned real libraries (kotlinx-datetime, kotlinx-coroutines-core) in this same wave.
- `72-06` (CLOSING) can cite this plan's own `evidence/72-04-real-library-sweep.txt` Machine-readable block directly (`KMP-06-SC3-LIBRARIES-PROVEN: 3/3`, `KMP-06-SC3-EXPECT-ACTUAL-SPECIFIC-DEFECTS: 0`) alongside 72-05's own evidence when making the final `KMP-06` bookkeeping call.
- The one general Gap found (`ProxyConfig.type` extension-property-with-receiver-type) is routed forward, not blocking -- it is a pre-existing, already-partially-documented limit (not introduced by this plan), confirmed non-actual-specific, and does not affect any other requirement.
- No blockers for 72-05/72-06.

---
*Phase: 72-regression-fixtures-real-library-sweep*
*Completed: 2026-10-08*

## Self-Check: PASSED

All 4 created files confirmed present on disk; all 3 task commits (`65a7d42c`, `bf7e9414`, `58ff0c3a`)
confirmed present in `git log --oneline --all`.
