---
phase: 30-corrupted-classfile-root-cause-fix
verified: 2026-09-09T00:00:00Z
status: passed
score: 4/4 success criteria verified (+ CORRUPT-01/02 requirement ticks confirmed with real evidence)
mode: lightweight (closing-plan dual-leg gate 30-04 not re-run; SUMMARY/GATE claims spot-checked against code + evidence + a fresh default-leg test run)
human_verification: []
---

# Phase 30: Corrupted Classfile — Root-Cause & Fix — Verification Report

**Phase Goal:** Kettle's derived-jar assembler never emits a classfile that crashes a downstream JVM
classfile reader; the specific corruption behind `okhttp3/WebSocketListener.class is broken (version 52.0)` /
`ArrayIndexOutOfBoundsException: Index 499 out of bounds for length 499` is root-caused and fixed.
**Verified:** 2026-09-09
**Status:** PASSED
**Re-verification:** No — initial verification.
**Method:** Goal-backward. Did NOT re-run 30-04's ~21-min dual-matrix-leg engine gate. Instead: read
ROADMAP § Phase 30, REQUIREMENTS CORRUPT-01/02, `30-GATE-EVIDENCE.md`, `30-RESEARCH.md`, all four SUMMARYs,
every file under `evidence/`; inspected `git diff 543e355..HEAD`; and re-ran ONLY the two Phase-30 test
suites on the default Scala leg.

---

## Overall Verdict: PASS

All four ROADMAP success criteria are met against real measured evidence. The code change is exactly the
documented mechanism, scoped to exactly `kettle-tasty-emitter/src/main` (4 files). CORRUPT-01 and CORRUPT-02
are ticked `[x]` / Validated with genuine dual-leg rung-3 evidence and no other requirement was touched. The
out-of-scope `okhttp3/Handshake` `MatchError: 162` (`APPLIEDtpt`) finding is named and routed forward
(Phase 34 + v1.5 candidate) in STATE.md, PROJECT.md, the gate evidence and the SUMMARY — not silently
dropped, and correctly not blocking this phase.

---

## Success Criteria

### SC1 — Written root-cause diagnosis, byte-level, measured not speculated — **PASS**

**Criterion:** a written diagnosis names exactly which byte-level classfile-assembly step produces the
corrupted `WebSocketListener.class`, backed by real measured evidence (binary/`javap` diff before/after),
not speculation.

**Evidence found (real, in `30-RESEARCH.md` § "Real Root-Cause Investigation Log" steps 3–8, echoed in
`30-GATE-EVIDENCE.md` § SC1):**
- Step 1: real unmodified `com.squareup.okhttp3:okhttp-jvm:5.5.0` downloaded from Maven Central; `javap -v`
  confirms `WebSocketListener.class` is major version 52 — matching the bug report's "(version 52.0)".
- Step 3: `javap -v -p` on the *derived* `WebSocketListener.class` parses cleanly (4 well-formed class
  attributes, well-formed constant pool + methods) — this **rules out** `CompanionClassWriter.addTastyAttributes`
  (hand-rolled constant-pool patcher) and `ClassFileEditor`'s ASM passes. The corruption is inside the
  embedded `.tasty` content.
- Step 5: raw innermost stack frame captured verbatim on both legs —
  `ArrayIndexOutOfBoundsException: Index 499 out of bounds for length 499` at `TastyReader.nextByte` ←
  `TreeUnpickler.readModifiers`. 499 = `WebSocketListener.tasty`'s exact byte length.
- Step 6: hex dump of the 499-byte derived `WebSocketListener.tasty` — byte offset 498 (the file's literal
  last byte) is `0x09` = `dotty.tools.tasty.TastyFormat.ABSTRACT`.
- Real dotc source cross-referenced on BOTH legs: `TreeUnpickler.scala:734` (3.8.4) / `:690` (3.3.8) —
  the `ABSTRACT` case does an unguarded one-byte `nextByte` lookahead past the tag it just consumed.
- The fix mechanism was empirically validated *before* any code was written by hand-patching the derived
  `.tasty` bytes and re-running a real scalac compile that then succeeded.

**Named step:** `kettle-tasty-emitter/.../pickle/TastyFileWriter.kt` `assemble(...)` — pre-phase it emitted
exactly one `"ASTs"` section and nothing after it (enforced by a hard `require(section.name == ASTS_SECTION_NAME)`),
so an abstract-class-with-no-companion pickle ends on `0x09` at physical EOF. This is a specific, measured,
byte-level identification — not speculation.

Verdict: **PASS.**

### SC2 — Synthetic fixture derives well-formed, loads under a real reader with no crash — **PASS**

**Criterion:** a regression fixture matching the triggering bytecode shape derives to a well-formed
classfile, confirmed by loading it with a real classfile reader with no crash.

**Evidence found:**
- Fixture: `kettle-testkit/src/corruptFixture/kotlin/kettle/corrupt/AbstractNoCompanion.kt` — bare
  `abstract class`, no companion, no sibling top-level decl; its Kettle-derived pickled tree ends on the
  `ABSTRACT` tag.
- Guard: `dev.kettle.testkit.consumer.CorruptedClassfileFixtureTest` (4 `@Test`), driving the real
  production `DerivedJarAssembler.assemble` + a real Scala-3 compile+execute via `ScalaOracle`/`ConsumerJarOracle`.
- `evidence/30-01-fixture-consumer-scala-3.8.4.txt` and `-3.3.8.txt`: 232-byte derived `.tasty`,
  `section names: [ASTs, KettlePadding]`, `RESULT: SUCCESS -- run() returned: concrete-impl` on both legs.
- The shape-guard `@Test` ("...derived ASTs section ends on the TASTY ABSTRACT tag") still passes — the fix
  is purely a file-structure change, it does not alter the pickled tree. Pre-fix this fixture crashed real
  scalac with `Index 214 out of bounds for length 214`.
- **Independently re-run this verification (default leg, `--rerun-tasks`):** all 4
  `CorruptedClassfileFixtureTest` methods PASSED.

Verdict: **PASS.**

### SC3 — Real unmodified okhttp-jvm derives + compiles under real scalac, no reader crash, both legs — **PASS**

**Criterion:** real unmodified `com.squareup.okhttp3:okhttp-jvm` referencing `OkHttpClient` /
`OkHttpClient.Builder` / `WebSocketListener` derives via Kettle with no classfile-reader crash, confirmed by
a real scalac compile that loads the derived jar.

**Evidence found:**
- `evidence/30-02-okhttp-derivation-scala-*.txt` (both legs identical): real `DerivedJarAssembler` over the
  real published jar — `patched=130`, `alreadyAttributed=14`, `runtimeBacking.backed=186`, 144 `.tasty`
  entries. No crash at derivation.
- `evidence/30-02-okhttp-three-class-probe-scala-*.txt` (both legs): real scalac compile + **real JVM
  execution** (`classOf[...].getName`) of `WebSocketListener` | `Task` | `MemoryCache` —
  `result.success = true`, `result.errorCount = 0`, executed value = the three joined FQNs.
- `evidence/30-02-okhttp-builder-probe-scala-*.txt` (both legs): compiling
  `new okhttp3.OkHttpClient.Builder().build()` — the three unconditional markers
  `ArrayIndexOutOfBoundsException` / `WebSocketListener` / `is broken` are all **ABSENT** on both the 3.8.4
  tasty-first loader path and the 3.3.8 classfile-first loader path (the one that produced the original bug
  report's exact wording).
- **Independently re-run this verification (default leg, `--rerun-tasks`):** all 4 `OkHttpConsumerProofTest`
  methods PASSED, including "referencing OkHttpClient Builder no longer crashes the classfile reader" and
  "real scalac loads and executes all three ABSTRACT-terminated okhttp classes".

**Honest caveat (documented, out of scope, correctly not blocking):** the *full*
`OkHttpClient.Builder().build()` compile still returns `result.success = false` with one error — a
**separate, pre-existing** `scala.MatchError: 162` (`APPLIEDtpt`) while reading `okhttp3/Handshake` (reached
via `Call` → `Response`). Different exception type, different code path (type-reading, not modifier-reading),
named by neither CORRUPT-01 nor CORRUPT-02. The CORRUPT-01/02 corruption class — AIOOBE-499 / "is broken" on
`WebSocketListener` — is closed on both legs. See "Out-of-scope finding" below.

Verdict: **PASS** (the criterion's "no classfile-reader crash" bar for the named symbols is met on both
legs; the residual is a distinct, routed-forward defect).

### SC4 — Explicit isolated-vs-systemic statement, whole-jar sweep, all instances fixed — **PASS**

**Criterion:** the root-cause explanation states explicitly whether the same class of corruption reproduces
in any OTHER derived classfile in the same jar, or is confirmed isolated — documented either way.

**Evidence found:**
- `evidence/30-02-okhttp-abstract-terminated-scala-*.txt` (both legs): a real whole-jar sweep over all 144
  derived `.tasty` entries — **3 of 144** end their ASTs section on `0x09`:
  `okhttp3/WebSocketListener.tasty`, `okhttp3/internal/concurrent/Task.tasty`,
  `okhttp3/internal/dns/MemoryCache.tasty`.
- `30-RESEARCH.md` step 9 independently reproduced the crash signature against real scalac for
  `WebSocketListener` (`Index 499/499`) and `Task` (`Index 313/313`); Wave 30-02's three-class probe then
  reproduced **all three** (`499/499`, `313/313`, `559/559`).
- Explicitly documented as **SYSTEMIC but BOUNDED** (`30-GATE-EVIDENCE.md` § SC4, STATE.md, PROJECT.md).
- The fix is therefore **UNCONDITIONAL** — a trailing zero-length `KettlePadding` section on *every* emitted
  unit, both generation paths — not an `ABSTRACT`-special-case, exactly per `30-RESEARCH.md` Open Question 1's
  recommendation.
- **All three confirmed fixed, not just WebSocketListener:** the `OkHttpConsumerProofTest` "real scalac loads
  and executes all three ABSTRACT-terminated okhttp classes" test asserts real JVM execution returning all
  three FQNs joined (`WebSocketListener|Task|MemoryCache`) — PASSED on both legs and on this verification's
  fresh default-leg run. The "every derived tasty carries [ASTs, KettlePadding], none ends on 0x09" test
  asserts the post-fix sweep over all 144 — PASSED.

Verdict: **PASS.**

---

## Code-Change Inspection

`git diff 543e355..HEAD -- kettle-tasty-emitter/src/main` — **exactly 4 files**, matching the documented set:

| File | Change |
|---|---|
| `pickle/TastyFileWriter.kt` | New `assemble(names: NameTableWriter, asts)` + `uuidBytes(names: NameTableWriter, asts)` overloads that intern `KettlePadding` and append a zero-length trailing `TastySectionData` after `ASTs`. Old `assemble(nameTable: ByteArray, asts: ByteArray)` single-section overload **deleted** (replaced by the `NameTableWriter`-taking one). Multi-section `assemble(nameTable, sections)` generalized: each section now carries its own `nameRef`; the old `require(section.name == ASTS_SECTION_NAME) { "only the ASTs section is supported" }` guard removed, replaced by an "ASTs must be first at index 0" guard. `uuidBytes` low word now XORs over the real other-section list. |
| `pickle/NameTableWriter.kt` | New `const val PADDING_SECTION_NAME = "KettlePadding"` with KDoc explaining why the name is deliberately non-standard (dotc has no `SectionUnpickler` for it → stored and skipped, never parsed) and why it is interned at assemble time (lands last, no golden name-table index shift). |
| `Scala3TastyEmitter.kt` | Consumer path routed through `TastyFileWriter.assemble(names, asts)` / `uuidBytes(names, asts)` instead of the deleted `ByteArray` overload. |
| `TastyEmitter.kt` | Compiler-plugin path routed through the same new overloads. |

Fix matches the documented mechanism: **unconditional trailing zero-length `KettlePadding` TASTY section
after `ASTs`, on BOTH generation paths, old padding-less overload deleted.** Confirmed.

**No other module's `src/main` changed.** `git diff --name-only 543e355..HEAD` over all non-`.planning`
paths lists only the 4 files above plus test/testkit-fixture files (`kettle-tasty-emitter/src/test/*`,
`kettle-testkit/src/corruptFixture/*`, `kettle-testkit/src/test/*`, `kettle-testkit/build.gradle.kts`).
The eight frozen `src/main` paths (`kettle-model`, `kettle-mapper`, `kettle-metadata-frontend`,
`kettle-consumer`, `kettle-consumer-support`, `kettle-gradle-plugin`, `kettle-sbt-plugin`,
`kettle-mill-plugin`) show an empty diff. Frozen boundary held.

---

## Fresh Test Run (this verification)

```
./gradlew :kettle-testkit:test --tests "*CorruptedClassfileFixtureTest*" \
          --tests "dev.kettle.testkit.consumer.OkHttpConsumerProofTest" --rerun-tasks
```

`BUILD SUCCESSFUL in 53s` — **8/8 PASSED** (4 `CorruptedClassfileFixtureTest` + 4 `OkHttpConsumerProofTest`)
on the default Scala 3.8.4 leg. Matches `30-GATE-EVIDENCE.md`'s claim. (The dual-leg full engine gate was
NOT re-run — 30-04 already ran it: 3.8.4 = 210 classes / 1492 tests / 0 failures; 3.3.8 = same + 3
pre-existing version-gated skips; run strictly sequentially.)

---

## Requirements Coverage

| Requirement | Description | Status | Evidence |
|---|---|---|---|
| CORRUPT-01 | Derived-jar assembler never emits a classfile that crashes a downstream reader; root-cause + fix the `WebSocketListener` / AIOOBE-499 corruption | ✓ SATISFIED | `[x]` at REQUIREMENTS.md:67; traceability row `CORRUPT-01 | Phase 30 | Validated` (:151); `30-RESEARCH.md` diagnosis + `30-GATE-EVIDENCE.md` SC1/SC4; dual-leg gate green; fix in `kettle-tasty-emitter/src/main` |
| CORRUPT-02 | Real regression test against real `okhttp-jvm`'s `OkHttpClient`/`Builder`/`WebSocketListener` confirms the derived classfile loads under real scalac with no reader crash | ✓ SATISFIED | `[x]` at REQUIREMENTS.md:74; traceability row Validated (:152); `OkHttpConsumerProofTest` 4/4 both legs + this verification's fresh run; `evidence/30-02-okhttp-*` builder + three-class probes, all markers ABSENT both legs |

**No other requirement touched.** All of DATAOBJ-01/02, MULTIFILE-01/02, BYTEARRAY-01/02, ABSTRACT-01/02,
EXAMPLE-01, SCALA39-01/02 remain `[ ]` / Pending. Coverage line confirms "Validated: 2/13 (CORRUPT-01,
CORRUPT-02)". Only 30-04 ticked these (the designated closing plan) — 30-01/02/03 SUMMARYs carry no
requirement ticks. Matches the milestone's "only the closing plan ticks" rule.

---

## Out-of-Scope Finding — Routed Forward, Not Dropped

`okhttp3/Handshake.tasty` (3.8.4) / `Handshake.class` (3.3.8) — `scala.MatchError: 162 (of class
java.lang.Integer)`, TASTY tag `APPLIEDtpt`, hit while dotc reads a *type* (reached via `Call` → `Response`).
Surfaced only because it is the *next* error after `WebSocketListener`'s AIOOBE was fixed.

Confirmed routed forward and NOT blocking:
- `30-GATE-EVIDENCE.md` § "Out-of-scope findings routed forward" #1 — named, explained (different exception
  type, different code path, named by neither CORRUPT-01 nor CORRUPT-02), routed to **Phase 34 + a v1.5
  candidate** per the milestone's "no speculative gap-hunting" rule.
- `STATE.md` lines 24, 66, 143–149 — "KNOWN, ROUTED FORWARD, NOT FIXED", present on both legs.
- `PROJECT.md` lines 188, 195 — Phase 34 "inherits the `okhttp3/Handshake` `APPLIEDtpt`/162 finding".
- `30-04-SUMMARY.md` lines 78, 122–125.
- The builder-probe evidence files record it as `MARKER: scala.MatchError: 162 / Handshake -> PRESENT --
  PRE-EXISTING, OUT OF PHASE-30 SCOPE` and the test deliberately does NOT assert `result.success` for that
  probe (only the three CORRUPT-owned `assertFalse` markers).

Correctly does not block Phase 30 closure.

---

## Anti-Patterns / Concerns

None blocking. Two minor documentation-bookkeeping nits (do NOT affect goal achievement, not gaps against
any success criterion or requirement):

| Location | Issue | Severity |
|---|---|---|
| `ROADMAP.md` Progress table, row 30 (line ~404) | Still reads `1/4 \| In progress \| -` for Phase 30. The phase checkbox (line 157, `[x] ... completed 2026-09-09`), the prose summary (line ~449, "v1.4: 1/6 phases, 4 plans complete"), STATE.md and REQUIREMENTS.md all correctly show Phase 30 complete. Table row is stale. | ℹ️ Info |
| `ROADMAP.md` line 40 | Milestone bullet says "Phases 30-34" while the rest of the doc (line 112, Progress §) says "Phases 30-35" after Phase 35 was added mid-phase by user decision. | ℹ️ Info |

Recommend the orchestrator / next milestone-bookkeeping step refresh the ROADMAP Progress table row for
Phase 30 and reconcile the "30-34" vs "30-35" wording. Neither is a Phase 30 goal gap.

---

## Human Verification Required

None. All four success criteria are backed by real automated rung-3 evidence (real jar → real derivation →
real scalac → real JVM execution), verified on both matrix legs by 30-04 and spot-re-run on the default leg
here.

---

## Gaps Summary

No gaps. Phase 30's goal is achieved:
- The corruption is root-caused to a specific measured byte-level step (SC1).
- A synthetic regression fixture and the real okhttp-jvm jar both derive to well-formed `.tasty` that real
  scalac loads and executes without crashing, on both matrix legs (SC2, SC3).
- The defect class is explicitly characterised (SYSTEMIC / BOUNDED, 3 of 144) and all three instances are
  confirmed fixed by real JVM execution, not just `WebSocketListener` (SC4).
- The fix is exactly the documented mechanism, scoped to exactly `kettle-tasty-emitter/src/main` (4 files),
  with all eight other `src/main` boundaries proven byte-frozen.
- CORRUPT-01/02 are the only requirements ticked, with genuine dual-leg evidence.
- The one honest residual (`Handshake` `APPLIEDtpt`/162) is a distinct pre-existing defect, named and routed
  to Phase 34 + v1.5, correctly not blocking.

---

_Verified: 2026-09-09_
_Verifier: Claude (gsd-verifier) — lightweight mode_
