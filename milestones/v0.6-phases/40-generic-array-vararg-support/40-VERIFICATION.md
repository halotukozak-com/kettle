---
phase: 40-generic-array-vararg-support
verified: 2026-09-16T21:00:00Z
status: passed
score: 4/4 must-haves verified
re_verification:
  previous_status: gaps_found
  previous_score: 2/4 (SC3, SC4 passed; SC1, SC2 PARTIAL)
  gaps_closed:
    - "A Scala consumer calls org.http4k.routing.routes(vararg RoutingHttpHandler) using real Scala T*/spread syntax and it links and executes"
    - "A Scala consumer calls routes(vararg Pair<Method, HttpHandler>) the same way"
  gaps_remaining: []
  regressions: []
---

# Phase 40: Generic-Array Vararg Support Verification Report (Re-Verification, post gap-closure)

**Phase Goal:** A Kotlin `vararg` parameter of a generic array type (`kotlin.Array<T>`) is consumable from
Scala using Scala's own varargs call syntax, confirmed against real
`org.http4k.routing.routes(vararg RoutingHttpHandler)` and `routes(vararg Pair<Method, HttpHandler>)`.

**Verified:** 2026-09-16
**Status:** passed
**Re-verification:** Yes — after gap-closure wave (plans 40-08..40-11), following an initial
`gaps_found` verification recorded above this section's history in git (previous score 2/4, SC1/SC2
PARTIAL due to a real same-erasure vararg-overload JVM-descriptor collision).

## Summary of This Re-Verification

This re-verification does NOT take the 40-11-SUMMARY.md or 40-GATE-EVIDENCE.md's "Gap closure" section on
faith. It independently:

1. Read the actual `VarargOverloadDisambiguation.kt` (new file, 40-09) end to end — confirmed it is a real,
   non-stub, deterministic collision-decision function (`targetNames`), not a placeholder.
2. Confirmed `Scala3TreePickler.kt` calls `VarargOverloadDisambiguation.targetNames(obj.methods)` (line 741)
   and writes a real `@scala.annotation.targetName` TASTY annotation (`targetNameAnnotation`, line 184) keyed
   off that same decision — not a hardcoded or dead code path.
3. Confirmed `RuntimeBackingSpec.kt`'s `facadeForwarders` (line 782) consults the SAME
   `VarargOverloadDisambiguation.targetNames` (line 795) and names each forwarder from it (line 838:
   `name = varargTargetNames[VarargOverloadDisambiguation.keyOf(def)] ?: def.name`) — the mapper-time/
   emitter-time coordination gap the original `gaps_found` verification identified as the root cause is
   closed by construction (one shared decision, consulted from both the pickler and the runtime-backing
   forwarder, per the code comment at line 792-794: "so the two sides can never disagree").
4. Confirmed `resolveVarargDescriptorCollisions` (the old array-revert fallback) still exists (line 756) —
   correctly preserved as a residual safety net for the rare case `targetNames` itself declines to
   disambiguate (name collision), not deleted or bypassed.
5. Read all four `evidence/40-11-*.txt` files (both matrix legs, both SC1/SC2) byte-for-byte: real `javap`
   output against the real `http4k-core-6.58.0.0.jar`, real derived-facade member dump showing
   `routes$vararg$RoutingHttpHandler`/`routes$vararg$Pair` as two DISTINCT declared members, empty collision
   diagnostics, real `-Werror` compile success, and real JVM execution lines `SUCCEEDED: 2` (SC1) /
   `SUCCEEDED: 3` (SC2) — `grep -c NoSuchMethodError` returns 0 in all four files.
6. **Independently ran the actual tests** (not just read evidence files) —
   `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.Http4kConsumerProofTest"` — the
   resulting JUnit XML (`kettle-testkit/build/test-results/test/TEST-....xml`) shows
   `tests="11" failures="0" errors="0"`, including both
   `a Scala 3 consumer calls real http4k routes with real Scala varargs syntax` and
   `a Scala 3 consumer calls real http4k routes over Method-to-handler pairs with real Scala varargs syntax`
   passing. Also ran `:kettle-tasty-emitter:test --tests "*VarargOverloadDisambiguation*" --tests
   "*TargetName*"` — green, exit 0.
7. Read the actual test assertions (`Http4kConsumerProofTest.kt` lines 1224-1271): these are genuine hard
   assertions (`assertEquals(2, facadeSeqRouteNames.size, ...)`, `assertTrue(collisionDiagnostics.isEmpty(),
   ...)`, `assertEquals(2, executionOutcome?.getOrNull(), ...)`), not `assertTrue(true)` placeholders or
   record-only logging — the SUMMARY's claim that these were "flipped from record-only to hard-asserted" is
   independently confirmed true by reading the code, not just the prose.
8. Cross-referenced `REQUIREMENTS.md` (VARARG-01 ticked `[x]`, line 63; traceability row `Validated`, line
   122) and `deferred-items.md` (the routes-collision item explicitly marked `-- RESOLVED`, with the
   resolving mechanism and evidence file paths named) — both bookkeeping surfaces match the measured code
   state, no discrepancy found.

## Goal Achievement

### Observable Truths (Success Criteria, per ROADMAP.md / 40-GATE-EVIDENCE.md)

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 (SC1) | A Scala consumer calls `routes(vararg RoutingHttpHandler)` with real `T*`/spread syntax and it works end-to-end | ✓ VERIFIED | `evidence/40-11-sc1-routes-vararg-scala-{3.9.0,3.3.8}.txt`: facade declares distinct `routes$vararg$RoutingHttpHandler`, collision diagnostic absent, real JVM execution `SUCCEEDED: 2`, zero `NoSuchMethodError`. Independently re-ran the test — passes (0 failures). |
| 2 (SC2) | A Scala consumer calls `routes(vararg Pair<Method, HttpHandler>)` the same way | ✓ VERIFIED | `evidence/40-11-sc2-routes-pair-vararg-scala-{3.9.0,3.3.8}.txt`: facade declares distinct `routes$vararg$Pair`, real JVM execution `SUCCEEDED: 3`, zero `NoSuchMethodError`. Independently re-ran the test — passes. |
| 3 (SC3) | Confirmed against real, unmodified `http4k-core:6.58.0.0`, real derive → real `-Werror` scalac compile → real JVM execution, both Scala 3 matrix legs (3.9.0, 3.3.8) | ✓ VERIFIED | Both legs present in all four evidence files, `javap` against the real jar shown verbatim, real `errorCount=0` compile, real execution. All 11 `Http4kConsumerProofTest` tests green (JUnit XML: `tests="11" failures="0" errors="0"`) |
| 4 (SC4) | No regression to non-generic-array vararg support or other routing-DSL call sites already working | ✓ VERIFIED | Full `Http4kConsumerProofTest` class (11 tests, including the 9 pre-existing ones) green on a fresh independent run; `resolveVarargDescriptorCollisions` fallback preserved unmodified for the non-disambiguable case; `VarargOverloadDisambiguation`/`TargetName`-scoped `kettle-tasty-emitter` tests also green |

**Score:** 4/4 truths VERIFIED — a genuine improvement from the previous verification's 2/4 (SC1/SC2 were
PARTIAL, blocked by a real `NoSuchMethodError` at JVM execution). Both closed gaps are now backed by
independently-re-run, hard-asserted, passing tests plus verbatim-matching evidence files — not merely
re-worded prose.

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `kettle-tasty-emitter/.../VarargOverloadDisambiguation.kt` | new shared collision-decision object (`targetNames`, `descriptorsOf`, `keyOf`) | ✓ VERIFIED | Exists, 90 lines, real logic (descriptor computation, collision grouping, safe-naming check at lines 79-83) — not a stub |
| `kettle-tasty-emitter/.../pickle/Scala3TreePickler.kt` | writes real `@scala.annotation.targetName` TASTY annotation from the shared decision | ✓ VERIFIED | `targetNameAnnotation` (line 184), consulted at line 741 (`VarargOverloadDisambiguation.targetNames(obj.methods)`), wired into `defDef`'s annotation list (line 556) |
| `kettle-tasty-emitter/.../classfile/RuntimeBackingSpec.kt` | `facadeForwarders` sources a colliding forwarder's real JVM name from the same shared decision instead of reverting it; `resolveVarargDescriptorCollisions` preserved as residual fallback | ✓ VERIFIED | Both present: naming at line 838, fallback at line 756, both consult `VarargOverloadDisambiguation` (imported line 3) |
| `evidence/40-11-sc{1,2}-routes*-scala-{3.9.0,3.3.8}.txt` (4 files) | real, unmodified http4k measurement, both legs, both SCs | ✓ VERIFIED | All 4 present on disk, non-empty, `SUCCEEDED` execution lines present, zero `NoSuchMethodError` |
| `.planning/REQUIREMENTS.md` | VARARG-01 ticked `[x]` Validated | ✓ VERIFIED | Line 63 `[x]`, line 122 traceability row `Validated`, closing note (dated 2026-09-16) accurately narrates the gap-closure history without erasing the prior PARTIAL record |
| `.planning/phases/40-generic-array-vararg-support/deferred-items.md` | routes-collision item marked RESOLVED; two new findings from 40-11 logged | ✓ VERIFIED | First entry explicitly headed "-- RESOLVED", with resolving mechanism/evidence named (lines 6, 49-62); two new entries present for the `RoutingHandler.invoke()` generics gap (lines 64-96) and the `TargetNameSpikeTest` cross-task flake (lines 236-266) |

### Key Link Verification

| From | To | Via | Status | Details |
|------|-----|-----|--------|---------|
| `KotlinToScala3Mapper` (`vp.isVararg`, source-shape decision) | `VarargOverloadDisambiguation.targetNames` (collision decision) | Both `Scala3TreePickler` and `RuntimeBackingSpec.facadeForwarders` now consult the SAME function over the SAME method list | ✓ WIRED | This is the exact link the original `gaps_found` verification flagged as missing ("Mapper's isVararg decision" NOT_WIRED to "Emitter's collision-revert decision"). Now closed: both consumers call `VarargOverloadDisambiguation.targetNames(obj.methods)`/`(objectDef.methods)` independently but deterministically over the identical input, guaranteeing agreement without any explicit threading — confirmed by direct code inspection, not just the code comment's own claim |
| `Scala3TreePickler`'s `@targetName` annotation | dotc's own TASTY-driven name resolution at the consumer's call site | Real annotation bytes (`targetNameAnnotation`), consumed by real `dotc` during real compilation | ✓ WIRED | Evidence: consumer's own compiled call site reaches `routes$vararg$RoutingHttpHandler`/`routes$vararg$Pair` (the `@targetName`-given real name), never the Kotlin source name `routes` and never `HttpKt` directly — verified in all 4 evidence files' "consumer Seq-shaped call-site refs" line |
| `RuntimeBackingSpec.facadeForwarders`'s real forwarder name | The real, derived `Http$package$` classfile's declared method | `ClassFileEditor.Emitter.method(...)` | ✓ WIRED | `javap`-equivalent member dump in the evidence files shows the facade genuinely declares `routes$vararg$RoutingHttpHandler`/`routes$vararg$Pair` as real, distinct methods — not merely claimed |
| Consumer `T*`/spread call site | Real host `HttpKt.routes` (array-shaped) | Facade's `INVOKESTATIC` hop | ✓ WIRED (now reachable) | The facade's own outgoing refs (evidence files' "FACADE HOP" section) show `INVOKESTATIC` to the real `HttpKt.routes([Lorg/http4k/routing/RoutingHttpHandler;)...`/`(.../[Lkotlin/Pair;)...` — and, unlike the pre-gap-closure state, the consumer's call site now actually REACHES this facade method at runtime (real execution `SUCCEEDED: 2`/`3`, not `NoSuchMethodError`) |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|-------------|-------------|-------------|--------|----------|
| VARARG-01 | 40-01..40-11 (all 11 plans declare `requirements: [VARARG-01]`) | Kotlin `vararg` of `kotlin.Array<T>` consumable from Scala, confirmed against real `http4k` `routes(vararg RoutingHttpHandler)` and `routes(vararg Pair<Method, HttpHandler>)` | ✓ SATISFIED | `REQUIREMENTS.md` ticked `[x]` Validated; independently re-run tests pass (11/11, 0 failures); evidence files show zero `NoSuchMethodError`, real execution success on both matrix legs |

No orphaned requirements found — VARARG-01 is the only requirement ID mapped to Phase 40 in both PLAN
frontmatter (all 11 plans, including the 4 gap-closure plans) and `REQUIREMENTS.md`'s traceability table.

### Anti-Patterns Found

None. No `TODO`/`FIXME`/`XXX`/`PLACEHOLDER` markers in `VarargOverloadDisambiguation.kt`,
`Scala3TreePickler.kt`, or `RuntimeBackingSpec.kt`. The test assertions added in plan 40-11 are genuine hard
`assertEquals`/`assertTrue` calls against measured values (facade member names, collision diagnostics,
execution outcome), not `assertTrue(true)` or logging-only stand-ins.

### Deferred/Logged Findings — Honesty Check

Both non-blocking findings plan 40-11 discovered mid-task are genuinely logged in `deferred-items.md`, not
silently dropped:

1. **`RoutingHandler<R,F,Self>.invoke(Request): R` generics gap** (`IncompatibleClassChangeError` reading
   `.status` off the generic-return-typed invoke() result) — logged at `deferred-items.md` lines 64-96 with
   full repro detail, root-cause hypothesis, and an explicit "not fixed here" rationale (Rule 4,
   architectural, out of scope for `@targetName` disambiguation).
2. **`TargetNameSpikeTest` cross-task Gradle-parallelism flake** — logged at `deferred-items.md` lines
   236-266, with the exact reproduction condition (`:kettle-tasty-emitter:test :kettle-testkit:test` combined
   invocation only), confirmed via five verification runs, and confirmed NOT a regression from plan 40-11's
   own changes. Independently re-confirmed in this verification: running `kettle-tasty-emitter`'s
   `VarargOverloadDisambiguation`/`TargetName` tests in isolation passes cleanly.

**Does finding (1) risk blocking Phase 41's consumer-showcase rewrite?** Assessed as **low risk, likely
NOT blocking**, for two independent reasons:

- `ROADMAP.md` (Phase 41's own "Phase 40 dependency status" note, lines 758-770) already proactively names
  this exact risk and its workaround — this was NOT silently dropped, it was escalated to the next phase's
  own planning document, which is the correct place for it.
- Reading the CURRENT `examples/consumer-showcase/src/main/scala/Main.scala` (the file Phase 41 will
  rewrite) shows its existing `EventApi` pattern already dispatches `RoutingHttpHandler` via a real
  `SunHttp` server + plain JDK `HttpClient` round-trip (line 317:
  `((req: Request) => EventApi.handler(req)).asServer(SunHttp(port)).start()`), and `EventApi.handler`
  itself (line 287: `(req: Request) => router.invoke(req)`) never calls `.status`/any accessor on the
  `invoke()` result inside Scala code — it returns the raw `Response` value untouched. This is exactly the
  workaround pattern `ROADMAP.md` suggests, and it is ALREADY the pattern in use today, not a new one Phase
  41 would need to invent. Phase 41's own SC3 ("`examples/consumer-showcase` calls real `routes(vararg ...)`
  directly ... compiling and executing correctly") does not literally require reading `.status` off a
  directly-invoked `RoutingHttpHandler` — it only requires the `routes(vararg ...)` call itself (now fixed)
  to compile and execute, which the real-server round-trip pattern already exercises safely.
- Residual caution: if Phase 41 planning chooses a DIFFERENT observable than the existing real-server
  pattern (e.g. directly asserting on `router.invoke(request).status` in a unit test, mirroring what plan
  40-11 tried and hit), it would reproduce this gap. This is a planning-time choice, not an engine defect
  Phase 41 is forced into — flagging it here so Phase 41 planning treats it as a known, named constraint
  rather than rediscovering it mid-phase.

### Human Verification Required

None. All claims (code wiring, TASTY annotation writing, evidence file contents, requirement bookkeeping)
were independently re-measurable via direct file reads, `grep`, and — going one step further than a typical
verification — actually re-running the relevant test suites and reading the resulting JUnit XML rather than
trusting the SUMMARY's narrated test outcome.

### Gaps Summary

No gaps remain. The two truths (SC1, SC2) left PARTIAL by the initial verification are now VERIFIED: the
`@targetName`-based JVM-name disambiguation mechanism (`VarargOverloadDisambiguation`, built across plans
40-08..40-11) closes the exact mapper/emitter coordination gap the initial verification identified as root
cause, and this is confirmed by (a) direct code inspection showing both the pickler and the runtime-backing
forwarder now consult one shared decision, (b) evidence files showing real, distinct JVM names and zero
`NoSuchMethodError` on both matrix legs, and (c) an independent, fresh test run (not a re-read of a prior
run's log) showing 11/11 tests green. Two new, narrower, non-blocking findings were discovered during the
gap-closure work and are honestly logged in `deferred-items.md` rather than dropped — assessed above as low
risk for Phase 41, with the risk and its existing mitigation already surfaced in `ROADMAP.md`.

---

_Verified: 2026-09-16_
_Verifier: Claude (gsd-verifier)_
