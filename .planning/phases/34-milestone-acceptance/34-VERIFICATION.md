---
phase: 34-milestone-acceptance
verified: 2026-09-11T10:00:00Z
status: passed
score: 4/4 success criteria verified (independent re-check, including a fresh end-to-end re-run)
---

# Phase 34: Milestone Acceptance — Real-Library Consumer Showcase Verification Report

**Phase Goal:** `examples/consumer-showcase/` uses the REAL Kotlin libraries (http4k, kotlinx-datetime,
OkHttp) instead of the v1.3 JDK workarounds, and runs successfully end-to-end on a real JVM — the
milestone's own falsifiable proof that all four preceding engine fixes (Phases 30-33) hold together in a
real, realistic consuming project, not just in isolated unit-fixture tests.
**Verified:** 2026-09-11
**Status:** PASS
**Mode:** Goal-backward independent re-check against `34-ACCEPTANCE.md`/`34-GATE-EVIDENCE.md`'s four closing
SC verdicts, including a genuine fresh, independent re-run of `examples/consumer-showcase/verify.sh` (not
merely re-reading captured evidence files).

## Goal Achievement

### 1. Does the code genuinely achieve ROADMAP.md's Phase 34 success criteria?

**YES**, on all four, each independently spot-checked below (not just re-reading the SUMMARY/ACCEPTANCE
claims).

**SC1 — README/build no longer describe or require JDK workarounds for the four fixed constructs.**
Read `examples/consumer-showcase/README.md` directly: `grep` for the old false claims ("cannot be added to
any Kettle-managed project today", "almost none of kotlinx-datetime-jvm's public surface") returns zero
hits. A dedicated "### Fixed (v1.4)" section names all four constructs (`data object` — DATAOBJ-01/02 Phase
31; multi-file-class merging — MULTIFILE-01/02 Phase 33; `ByteArray`-typed overload poisoning — BYTEARRAY-
01/02 Phase 32; wrongly-abstract methods — ABSTRACT-01/02 Phase 32), each stating explicitly it is fixed
and naming its runtime proof site in `Main.scala`. VERIFIED.

**SC2 — real scalac compiles against the real, unmodified jars, no Kettle step in the libraries' own
builds.** Read `examples/consumer-showcase/build.sbt` directly: `libraryDependencies` declares
`"org.http4k" % "http4k-core" % "6.58.0.0"`, `"org.jetbrains.kotlinx" % "kotlinx-datetime-jvm" % "0.8.0"`,
`"com.squareup.okhttp3" % "okhttp-jvm" % "5.5.0"` — ordinary Maven Central coordinates, substituted only on
the consumer's own classpath via the single `addSbtPlugin("dev.kettle" % "kettle-sbt-plugin" % ...)` line
in `project/plugins.sbt`. None of the three libraries' own build systems are touched. VERIFIED.

**SC3 — real end-to-end JVM execution exercising all four fixed constructs at runtime.** Read
`examples/consumer-showcase/src/main/scala/Main.scala` directly: real imports
`org.http4k.core.{MemoryBody, MemoryResponse, Method, Request, Response, Status}`,
`org.http4k.server.{SunHttp, asServer}`, `kotlinx.datetime.{LocalDateTime as KxLocalDateTime, DayOfWeek as
KxDayOfWeek}`, and inline `okhttp3.RequestBody.create(null, jsonBody)`/`org.http4k.core.BodyMode.{Memory,
Stream}` references — not stubs, not comments. Zero references to `com.sun.net.httpserver`, plain
`java.time.LocalDateTime` as the domain type, or `OkHttpClient`. VERIFIED by direct code read.

**SC4 — runs green under the project's own automated gate.** `examples/consumer-showcase/verify.sh` exists,
is executable, and wraps the real `./run.sh` three-step mechanism (Gradle publish → sbt-plugin publish →
`sbt run`), asserting six literal proof fragments via `grep -qF`. VERIFIED both by reading the script and
by independently executing it (see §2 below).

### 2. Independent fresh execution (not trusting captured evidence alone)

Ran `examples/consumer-showcase/verify.sh` myself, from a clean shell, independent of any evidence file
already committed by the executor:

```
$ cd examples/consumer-showcase && ./verify.sh > /tmp/verify-spotcheck.log 2>&1; echo "EXIT_CODE=$?"
EXIT_CODE=0
```

The freshly captured transcript (`/tmp/verify-spotcheck.log`) independently reproduces every literal proof
fragment claimed by `34-ACCEPTANCE.md`/`34-GATE-EVIDENCE.md`, with a new timestamp
(`2026-09-11T09:43:52.383482`, distinct from the committed evidence's `09:02:37`/`09:02:38`), proving this
is a genuine new run, not a stale artifact:

```
[info] === date/time (real org.jetbrains.kotlinx:kotlinx-datetime-jvm) ===
[info] now in Europe/Warsaw -> 2026-09-11T09:43:52.383482 | merge proof: 2024-01-01T00:00|2024-01-01T00:00 | DayOfWeek proof: MONDAY
[info] === data object proof (BodyMode.Memory/.Stream via real http4k-core) ===
[info] memory|stream
[info] === Event service: Arrow-validated REST API (real http4k SunHttp server + plain JDK HttpClient) ===
[info] GET  /health                      -> 200 OK
[info] okhttp3.RequestBody proof (ByteArray overload + previously-abstract methods) -> cl=75 duplex=false oneShot=false
...
[info] GET  /events/9999                 -> 404 {"error":"no event with id 9999"}
[info] Done -- all four libraries above are real, unmodified jars straight from Maven Central, ...
[success] Total time: 3 s, completed Sep 11, 2026, 9:43:53 AM
verify.sh: all expected fragments present
```

`grep -c "BUILD FAILED" /tmp/verify-spotcheck.log` → `0`. All eight HTTP requests return the documented
status-code sequence (`200/400/400/201/201/200/200/200/404`). This is the strongest possible confirmation:
a real, independently-triggered `sbt run` against real Maven Central jars, substituted by the real Kettle
sbt plugin, executed on a real forked JVM — reproduced identically to the executor's own claimed run.

### 3. Frozen boundary — independently re-derived

```
$ FIRST=$(git log --format=%H --reverse -- .planning/phases/34-milestone-acceptance/ | head -1)
8560273ef15e094641c4faf0dc1f8f59daf33676
$ ANCHOR=$(git rev-parse $FIRST^)
8cab250bbfd9e8c10cbebd28de00cf291c8b9214
$ git diff --name-only 8cab250b..HEAD -- '*/src/main/*' ':!examples/*'
(no output)
$ git diff --name-only 8cab250b..HEAD | grep -v '^\.planning/' | sort
examples/consumer-showcase/README.md
examples/consumer-showcase/build.sbt
examples/consumer-showcase/src/main/scala/Main.scala
examples/consumer-showcase/verify.sh
```

Zero `src/main` changes in any Kettle module. Exactly the four `examples/consumer-showcase/` files claimed
— nothing else. Matches `34-GATE-EVIDENCE.md`'s own "Frozen boundary" section exactly, re-derived from
scratch rather than trusted.

### 4. Are newly-discovered gaps genuinely routed to the shared triage docs, not silently dropped?

**YES, verified by direct inspection, not just citation-checking.**

- `.planning/research/post-v1.4-candidates.md` contains `## Thread 7 — two @JvmField/companion-factory
  backing gaps (v1.5, found Phase 34)` (Status's `@JvmField` constants, Response's unbacked `apply`) and
  `## Thread 8 — a FOURTH A1-family emission site: okio.ByteString implements Comparable<ByteString> (v1.5,
  found Phase 34)`. Both present with real technical detail, not placeholder stubs.
- `.planning/research/unsupported-construct-triage.md` contains `A5. Companion-surface backing gaps — found
  v1.4 Phase 34`, cross-referencing the same two http4k-core findings.
- `README.md`'s "Still residual, navigated around" section cites both threads by name
  (`post-v1.4-candidates.md § Thread 2 and § Thread 8`, `§ Thread 7`) rather than re-deriving or hiding
  them — disclosure-first, matching `arrow-showcase`'s precedent as the phase intended.
- The 34-01 Wave-0 routing-DSL spike (`34-ROUTING-SPIKE.md`, VERDICT: RED) is itself a real, measured
  finding (not assumed) that `org.http4k.routing.{bind, routes}` hits the same A1 family — it directly
  shaped `EventApi`'s hand-rolled dispatcher design, confirmed present in `Main.scala` (zero
  `org.http4k.routing`/`org.http4k.lens` references).

No gap silently disappeared; each is named, technically detailed, and cross-referenced from the disclosure-
facing README.

### 5. Anti-pattern scan

`grep -inE "TODO|FIXME|XXX|HACK|PLACEHOLDER|coming soon|not implemented"` across
`Main.scala`/`README.md`/`build.sbt`/`verify.sh` (the four files this phase touched) — zero hits. No stub
returns, no empty handlers, no placeholder implementations.

### 6. Requirements/REQUIREMENTS.md accuracy

`.planning/REQUIREMENTS.md` shows `[x] **EXAMPLE-01**` ticked, Traceability row `EXAMPLE-01 | Phase 34 |
Validated`, Coverage `Validated: 11/13`. `EXAMPLE-01` is the only requirement ID any Phase 34 plan's
frontmatter declares (`34-05-PLAN.md`'s `requirements: [EXAMPLE-01]`; 34-01 through 34-04 all declare
`requirements: []` / `contributes_to: [EXAMPLE-01]`, correctly deferring the tick to the closing plan, per
this project's own multi-plan-requirements bookkeeping discipline). No orphaned requirements — no other ID
maps to Phase 34 in REQUIREMENTS.md's traceability table. Consistent, no overstatement.

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | README/build no longer claim JDK workarounds for the four fixed constructs | ✓ VERIFIED | Direct `grep` for old false claims — zero hits; "Fixed (v1.4)" section present and accurate |
| 2 | Real, unmodified http4k-core/kotlinx-datetime-jvm/okhttp-jvm jars compiled via Kettle's consumer path, no producer-side step | ✓ VERIFIED | `build.sbt` coordinates read directly; `project/plugins.sbt`'s single plugin line |
| 3 | All four fixed constructs exercised at real runtime, not just compile time | ✓ VERIFIED | `Main.scala` read directly (real imports/calls); independently re-run `verify.sh`, fresh timestamps, all fragments present |
| 4 | Runs green under the project's own automated gate | ✓ VERIFIED | `verify.sh` independently executed, exit code 0, `0` `BUILD FAILED` occurrences |
| 5 | Frozen boundary — zero `src/main` changes in any Kettle module | ✓ VERIFIED | Independently re-derived `git diff --name-only`, empty scoped diff, exactly 4 files changed |
| 6 | Newly-discovered gaps routed to shared triage docs, not dropped | ✓ VERIFIED | `post-v1.4-candidates.md` Threads 7/8, `unsupported-construct-triage.md` A5, both cited from README |
| 7 | REQUIREMENTS.md's EXAMPLE-01 Validated claim is accurate | ✓ VERIFIED | Traceability/Coverage lines read directly; no orphaned requirement IDs for Phase 34 |

**Score:** 7/7 truths verified (independent re-check scope, including one genuine fresh execution)

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `examples/consumer-showcase/src/main/scala/Main.scala` | real http4k/kotlinx-datetime/okhttp3 references, no stubs | ✓ VERIFIED | Read directly; real imports, real calls (`BodyMode.Memory/.Stream`, `KxDayOfWeek(1)`, `RequestBody.create(null, ...)`, `SunHttp`) |
| `examples/consumer-showcase/build.sbt` | real, unmodified Maven Central coordinates | ✓ VERIFIED | Three exact coordinate lines present |
| `examples/consumer-showcase/README.md` | disclosure-first, accurate fixed-vs-residual | ✓ VERIFIED | Read fully; zero stale false claims; both threads cited |
| `examples/consumer-showcase/verify.sh` | real automated gate | ✓ VERIFIED | Executable, independently re-run, exit 0 |
| `34-ACCEPTANCE.md` | SC-by-SC case | ✓ VERIFIED (exists, all four verdicts cross-checked against source) |
| `34-GATE-EVIDENCE.md` | closing gate, full blanket both-legs | ✓ VERIFIED (exists, frozen boundary independently re-derived and matches) |
| `.planning/research/post-v1.4-candidates.md` Threads 7/8 | Phase 34 findings routed | ✓ VERIFIED | Both threads present with real technical detail |
| `.planning/research/unsupported-construct-triage.md` A5 | Phase 34 findings routed | ✓ VERIFIED | Present, cross-references Threads 7/8 |

### Key Link Verification

| From | To | Via | Status | Details |
|------|-----|-----|--------|---------|
| `Main.scala` | real http4k-core/kotlinx-datetime-jvm/okhttp-jvm jars | Kettle sbt plugin classpath substitution | WIRED | Independently re-run `sbt run`, real execution, real proof output |
| `verify.sh` | `run.sh`'s 3-step build | subprocess invocation + `tee` + `grep -qF` | WIRED | Independently executed, exit 0 |
| `README.md`'s "Still residual" section | `post-v1.4-candidates.md` Threads 2/6/7/8 | named citation | WIRED | Cross-checked both directions — threads exist, README cites them accurately |
| `34-05-PLAN.md`'s `EXAMPLE-01` tick | `REQUIREMENTS.md` | hand-edit, Coverage 11/13 | WIRED | Directly read, consistent |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|-------------|------------|--------------|--------|----------|
| EXAMPLE-01 | 34-01 through 34-05 (ticked by 34-05) | Real-library consumer showcase, end-to-end real JVM execution | ✓ SATISFIED | All four SCs independently verified; fresh `verify.sh` re-run exit 0 |

No orphaned requirements found — REQUIREMENTS.md maps exactly EXAMPLE-01 to Phase 34, matching every plan's
own `requirements`/`contributes_to` frontmatter.

### Anti-Patterns Found

None. `grep` for TODO/FIXME/XXX/HACK/PLACEHOLDER/"coming soon"/"not implemented" across all four files this
phase touched (`Main.scala`, `README.md`, `build.sbt`, `verify.sh`) returns zero hits. No stub returns, no
empty handlers.

### Human Verification Required

None — all four ROADMAP success criteria are backed by a real, independently re-executed end-to-end build
and run (not merely re-read from prior evidence files), plus direct source reads of every claimed artifact.

### Gaps Summary

No gaps found. This verification independently confirms `34-ACCEPTANCE.md`/`34-GATE-EVIDENCE.md`'s four PASS
verdicts by (a) reading `Main.scala`/`build.sbt`/`README.md`/`verify.sh` directly and confirming each
contains real, non-stub references to the real libraries and no stale false claims, (b) independently
re-executing `verify.sh` from a clean shell — a genuine fresh `./run.sh` (Gradle publish → sbt-plugin
publish → `sbt run`) against real Maven Central jars, exit code 0, all six literal proof fragments present
with new timestamps proving it wasn't a cached/stale artifact, (c) independently re-deriving the frozen-
boundary git diff from the anchor commit — empty Kettle-module-scoped `src/main` diff, exactly four
`examples/consumer-showcase/` files changed, (d) confirming the two newly-discovered Phase 34 findings
(`Status`'s `@JvmField` constants, `Response`'s unbacked `apply`, and the fourth A1-family site
`okio.ByteString`) are genuinely present in `post-v1.4-candidates.md` (Threads 7/8) and
`unsupported-construct-triage.md` (A5), not silently dropped, and cited accurately from the disclosure-
facing README, and (e) confirming REQUIREMENTS.md's `EXAMPLE-01: Validated` claim is accurate and the only
requirement ID mapped to this phase, with correct multi-plan-requirements bookkeeping (only the closing plan
ticks it).

---

*Verified: 2026-09-11*
*Verifier: Claude (gsd-verifier)*
