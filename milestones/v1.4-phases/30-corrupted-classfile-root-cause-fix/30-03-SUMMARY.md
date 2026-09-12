---
phase: 30-corrupted-classfile-root-cause-fix
plan: 03
subsystem: tasty-emitter
tags: [tasty, tasty-core, dotc, TreeUnpickler, NameTableWriter, TastyFileWriter, KettlePadding, okhttp, AIOOBE, CORRUPT-01, CORRUPT-02]

# Dependency graph
requires:
  - phase: 30 (research)
    provides: HIGH-confidence root cause (ABSTRACT tag on physical EOF vs dotc's unguarded one-byte
      lookahead in TreeUnpickler.readModifiers) + empirically validated fix mechanism (trailing
      zero-length distinctly-named TASTY section)
  - phase: 30 (plan 01)
    provides: corruptFixture source set, DerivedTastyInspector, CorruptedClassfileFixtureTest (RED)
  - phase: 30 (plan 02)
    provides: OkHttpConsumerProofTest (RED) -- real okhttp-jvm SC4 sweep + three-class probe
provides:
  - every .tasty Kettle emits, on BOTH generation paths (TastyEmitter compiler-plugin path,
    Scala3TastyEmitter consumer path), unconditionally carries a well-formed zero-length trailing
    "KettlePadding" TASTY section after "ASTs"
  - TastyFileWriter.assemble(names, asts) / uuidBytes(names, asts) -- the ONLY sanctioned emission
    entry points; the old padding-less assemble(nameTable, asts) overload is DELETED
  - TastySectionData gains a per-section nameRef; the single-section require is gone
  - NameTableWriter.PADDING_SECTION_NAME constant (interned at assemble time, never in init)
  - CorruptedClassfileFixtureTest (4/4 GREEN) and OkHttpConsumerProofTest (4/4 GREEN) on the default leg
affects: [30-04 (closing -- both-legs gate, ticks CORRUPT-01/02), 31, 32, 33 (share the derived-jar
  assembly machinery), 34 (real-OkHttp acceptance -- inherits the still-open Handshake MatchError/162)]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "unconditional trailing zero-length non-standard TASTY section as a physical-EOF safety margin
       for dotc's TreeUnpickler lookaheads (matches real dotc output's always-multi-section shape)"
    - "section name interned at assemble time (last name-table index) so no pre-existing name ref shifts"
    - "NameTableWriter-taking assemble/uuidBytes overloads mutate the shared names instance idempotently
       so both hash the identical final name table regardless of call order"

key-files:
  created:
    - .planning/phases/30-corrupted-classfile-root-cause-fix/30-03-SUMMARY.md
  modified:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/NameTableWriter.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/TastyFileWriter.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/Scala3TastyEmitter.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/TastyEmitter.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TastyFileWriterTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TastyAttributionPassTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TastyEmitterTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TastyEmitterTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/EmittedDependency.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/OkHttpConsumerProofTest.kt

key-decisions:
  - "Trailing section named KettlePadding, NOT Positions -- an unrecognised name is recorded by
     TastyUnpickler.loadSections and never parsed; Positions would hand dotc's real
     PositionsSectionUnpickler a zero-length reader and move the crash rather than remove it"
  - "Padding name interned from TastyFileWriter at assemble time (lands at the LAST name-table index),
     never in NameTableWriter.init (which would shift every subsequent index by one and churn every
     golden name table)"
  - "Old assemble(nameTable, asts) overload DELETED, not deprecated -- leaving it would let a future
     caller silently emit an unsafe padding-less file, the exact defect this phase removes"

patterns-established:
  - "Pattern: TastyFileWriterTest framing guards -- last byte must be 0x80 (writeNat(0)), ASTs content
     unchanged, padding name non-standard, no pre-existing name-table index shifts"

requirements-completed: []

# Metrics
duration: ~45min
completed: 2026-09-09
---

# Phase 30 Plan 03: THE FIX -- Trailing KettlePadding TASTY Section Summary

**`TastyFileWriter.assemble` now unconditionally emits a well-formed, zero-length, non-dotc-standard
`KettlePadding` TASTY section after `ASTs` on both generation paths, removing the physical-EOF hazard
behind dotc `TreeUnpickler.readModifiers`'s unguarded `ABSTRACT`-case one-byte lookahead. Both Wave-0
regression suites are fully GREEN on the default matrix leg (Scala 3.8.4): `CorruptedClassfileFixtureTest`
4/4 and `OkHttpConsumerProofTest` 4/4, including the whole-jar sweep over all 144 derived okhttp `.tasty`
entries and the real-JVM three-class execution probe. Golden ASTs bytes and golden name tables are
byte-unchanged; only `kettle-tasty-emitter/src/main` changed among all `src/main` paths.**

## Performance

- **Duration:** ~45 min
- **Started:** 2026-09-09 (this session)
- **Completed:** 2026-09-09
- **Tasks:** 2 (both TDD)
- **Files modified:** 11 (4 main, 6 tasty-emitter tests, 1 testkit test) + 4 regenerated evidence files

## Accomplishments

- **The fix (`kettle-tasty-emitter/src/main`, 4 files).** `NameTableWriter.PADDING_SECTION_NAME =
  "KettlePadding"`; `TastyFileWriter` gains `assemble(names, asts)` / `uuidBytes(names, asts)` overloads
  that always append a zero-length `KettlePadding` section, interned at a fresh (last) name-table index
  via `NameTableWriter.utf8` and framed with `TastyBuffer.writeNat`; `TastySectionData` gains a
  `nameRef`; the blocking `require(section.name == ASTS_SECTION_NAME)` and the hardcoded `out.writeNat(0)`
  name-ref are gone; the old `assemble(nameTable, asts)` overload is deleted; both `Scala3TastyEmitter`
  and `TastyEmitter` route through the new overloads.
- **`CorruptedClassfileFixtureTest` 4/4 GREEN.** The synthetic `AbstractNoCompanion` fixture's derived
  `.tasty` still ends its ASTs section on `0x09` (shape guard), now carries `[ASTs, KettlePadding]` with a
  zero-length trailing section, ends on `0x80`, and a real Scala 3 consumer loads + executes it to
  `"concrete-impl"`.
- **`OkHttpConsumerProofTest` 4/4 GREEN.** Real unmodified `okhttp-jvm:5.5.0` derives (144 `.tasty`,
  `patched=130 backed=186 skipped=261`); the SC4 whole-jar sweep confirms every one of the 144 entries
  now carries `[ASTs, KettlePadding]` (zero-length trailing) and none ends on `0x09`; the three-class
  probe compiles `-Werror` and executes on a real JVM to
  `okhttp3.WebSocketListener|okhttp3.internal.concurrent.Task|okhttp3.internal.dns.MemoryCache`.
- **Every golden byte array unchanged.** `./gradlew :kettle-tasty-emitter:test` fully GREEN including
  every real-scalac ground-truth test; `git diff` on `Scala3TreePicklerTest.kt` shows only a one-line
  call-site migration (no `GOLDEN_*_ASTS` literal touched); `ClassPicklerTest.kt` untouched.

## Recorded facts (required by the plan's `<output>`)

| Fact | Value |
|---|---|
| `dotty.tools.tasty.TastyHash.pjwHash64(ByteArray(0))` | **`0L`** (measured via a scratch JVM probe against `tasty-core_3-3.8.4.jar`). The uuid's low half is therefore **unchanged** by the padding section; `TastyFileWriterTest`'s updated assertion uses the computed value `TastyHash.pjwHash64(ByteArray(0))`, not a hardcoded `0L`. |
| `kettle/corrupt/AbstractNoCompanion.tasty` before | 214 bytes, section list `[ASTs]` |
| `kettle/corrupt/AbstractNoCompanion.tasty` after | **232 bytes**, section list **`[ASTs, KettlePadding]`** (trailing section zero-length), last byte `0x80`, consumer executes to `concrete-impl` |
| `okhttp3/WebSocketListener.tasty` before → after | 499 → **516 bytes** (`[ASTs]` → `[ASTs, KettlePadding]`) |
| `okhttp3/internal/concurrent/Task.tasty` before → after | 313 → **330 bytes** |
| `okhttp3/internal/dns/MemoryCache.tasty` before → after | 559 → **576 bytes** |
| Whole-jar sweep | **144** total derived `.tasty` entries; **3** were ABSTRACT-terminated (ASTs section ends on `0x09`): `WebSocketListener`, `internal/concurrent/Task`, `internal/dns/MemoryCache`; **all 144** now carry the `[ASTs, KettlePadding]` zero-length trailing section; **0** end their file on `0x09` |
| Three-class probe executed value | **`okhttp3.WebSocketListener|okhttp3.internal.concurrent.Task|okhttp3.internal.dns.MemoryCache`** (`result.success = true`, `errorCount = 0`, real JVM run) |
| `OkHttpClient.Builder` probe | AIOOBE / `WebSocketListener` / `is broken` markers **all ABSENT** (the 3 unconditional `assertFalse`s pass). It did **not** compile clean end-to-end: it still hits the separate, pre-existing `scala.MatchError: 162` (`APPLIEDtpt`) on `okhttp3/Handshake.tasty` while reading `okhttp3/Response` ← `okhttp3/Call`. That is 30-RESEARCH.md Open Question 2, already routed to Phase 34 / v1.5, and is not asserted here. |

## Task Commits

1. **Task 1: Emit the trailing zero-length KettlePadding section from TastyFileWriter (both paths)**
   — `05b415c` (feat) — `./gradlew :kettle-tasty-emitter:compileKotlin` → EXIT 0
2. **Task 2: Migrate kettle-tasty-emitter's own tests + add the unit-level framing guards**
   — `4fa83e0` (test) — `:kettle-tasty-emitter:test`, `*CorruptedClassfileFixtureTest*`,
   `OkHttpConsumerProofTest` all BUILD SUCCESSFUL

**Plan metadata:** _this commit_ (docs: complete plan)

## Files Created/Modified

- `NameTableWriter.kt` — `PADDING_SECTION_NAME` constant + KDoc on why it is neither a standard section
  name nor interned in `init`.
- `TastyFileWriter.kt` — `TastySectionData.nameRef`; `NameTableWriter`-taking `assemble`/`uuidBytes`
  overloads emitting the trailing zero-length `KettlePadding` section; per-section `nameRef` write;
  single-section `require` replaced by an ASTs-first-at-index-0 guard; old 2-arg-ByteArray overload deleted;
  object KDoc rewritten to cite the structural-safety role of the padding section.
- `Scala3TastyEmitter.kt`, `TastyEmitter.kt` — `emit()` routed through `assemble(names, asts)` /
  `uuidBytes(names, asts)`; dead `val nameTable` removed; Phase 30 / CORRUPT-01 comment added.
- `TastyFileWriterTest.kt` — 4 call sites migrated; section-list assertion → `[ASTs, KettlePadding]`;
  low-uuid-half assertion → `TastyHash.pjwHash64(ByteArray(0))`; +3 new `@Test` (never-ends-on-modifier-byte,
  name-not-standard, no-index-shift) → 7 `@Test` total.
- `TastyAttributionPassTest.kt`, `Scala3TastyEmitterTest.kt`, `Scala3TreePicklerTest.kt`,
  `EmittedDependency.kt` — mechanical call-site migration to the `NameTableWriter` overloads.
- `TastyEmitterTest.kt` — section-list assertion updated to `[ASTs, KettlePadding]` + zero-length check
  (a legitimately-broken section-list assertion, not a call-site migration — see Deviations).
- `OkHttpConsumerProofTest.kt` — three-class probe `classOf` uses `MemoryCache[?, ?]` (see Deviations).
- 4 regenerated evidence files under `evidence/` (all now record the post-fix GREEN state).

## Decisions Made

See `key-decisions` frontmatter. In short: `KettlePadding` (not `Positions`); interned at assemble time
(not `init`); old overload deleted (not deprecated).

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 — Bug] `TastyEmitterTest` section-list assertion broke (not in the plan's call-site list)**
- **Found during:** Task 2
- **Issue:** `TastyEmitterTest."emitted bytes are a well-formed 28_3-0 file with one ASTs section"`
  asserts `assertEquals(listOf("ASTs"), layout.sectionNames)` on `TastyEmitter().emit(BAR)` output. It
  calls `emit()`, not `TastyFileWriter.assemble` directly, so it was not in the plan's 14-site migration
  list — but the fix legitimately changes the file's section list to `[ASTs, KettlePadding]`.
- **Fix:** Updated the expected list to `[ASTs, KettlePadding]` + a `byteLength == 0` check on the
  trailing section, and renamed the test. This is exactly the plan-constraint case (b) ("update an
  assertion that is genuinely and intentionally about the file's section list") — no golden-byte or uuid
  assertion was relaxed.
- **Files modified:** `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TastyEmitterTest.kt`
- **Verification:** `./gradlew :kettle-tasty-emitter:test` BUILD SUCCESSFUL.
- **Committed in:** `4fa83e0` (Task 2 commit)

**2. [Rule 1 — Bug] `OkHttpConsumerProofTest` three-class probe used `classOf` without type args on a generic class**
- **Found during:** Task 2 (running `OkHttpConsumerProofTest`)
- **Issue:** With the AIOOBE crash fixed, the three-class probe compiled far enough to hit a genuine
  Scala type error: `classOf[okhttp3.internal.dns.MemoryCache]` — `MemoryCache` is
  `abstract class MemoryCache<K, V>`, so `classOf` needs wildcard type arguments. Pre-fix this was masked
  because scalac crashed on `MemoryCache.tasty` (AIOOBE `559/559`) before reaching the type-check. The
  30-02 probe carried this latent bug.
- **Fix:** `classOf[okhttp3.internal.dns.MemoryCache[?, ?]].getName` — `.getName` still returns the
  erased binary name, so the probe's asserted return value
  (`...MemoryCache`) is byte-identical to the plan's expected string. `WebSocketListener` / `Task` are
  non-generic and unchanged.
- **Files modified:** `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/OkHttpConsumerProofTest.kt`
- **Verification:** `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.OkHttpConsumerProofTest"`
  → BUILD SUCCESSFUL, 4/4 PASSED; probe executes to the exact expected joined string.
- **Committed in:** `4fa83e0` (Task 2 commit)

---

**Total deviations:** 2 auto-fixed (2 bugs). Both are test-only, in section-list / probe-syntax
assertions unmasked by the fix; no `src/main` scope creep, no frozen module touched, no golden byte
array or uuid assertion relaxed.

## Issues Encountered

- The `OkHttpClient.Builder` probe still fails to compile end-to-end on the pre-existing
  `scala.MatchError: 162` (`APPLIEDtpt`) on `okhttp3/Handshake.tasty`. This is explicitly out of Phase
  30's scope (30-RESEARCH.md Open Question 2; routed to Phase 34 / v1.5) and the probe does not assert
  `result.success` — its three unconditional `assertFalse`s (no AIOOBE, no `WebSocketListener` diagnostic,
  no `is broken`) all pass, which is the required bar.

## Verification Results (this plan's own `<verification>` block, Scala 3.8.4 default leg)

1. `./gradlew :kettle-tasty-emitter:compileKotlin` — **EXIT 0**.
2. `./gradlew :kettle-tasty-emitter:test` — **BUILD SUCCESSFUL**; every golden byte array unchanged
   (`Scala3TreePicklerTest` diff is a one-line call migration; `ClassPicklerTest` untouched).
3. `./gradlew :kettle-testkit:test --tests "*CorruptedClassfileFixtureTest*"` — **BUILD SUCCESSFUL**, 4/4
   PASSED.
4. `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.OkHttpConsumerProofTest"` —
   **BUILD SUCCESSFUL**, 4/4 PASSED (SC4 sweep over all 144 `.tasty`; three-class real-JVM probe).
5. `grep -rn 'TastyFileWriter.assemble(nameTable, asts)\|TastyFileWriter.uuidBytes(nameTable, asts)'
   --include='*.kt' . | grep -v '/build/'` — **prints nothing**.
6. `git diff --stat` over all eight frozen `src/main` paths (+ `kettle-model`/`kettle-mapper`/
   `kettle-metadata-frontend` `src/main`, which are technically unfrozen but the evidence does not point
   at) — **prints nothing**. Only `kettle-tasty-emitter/src/main` changed (exactly 4 files:
   `NameTableWriter.kt`, `TastyFileWriter.kt`, `Scala3TastyEmitter.kt`, `TastyEmitter.kt`).
7. `grep -c '^- \[ \] \*\*CORRUPT' .planning/REQUIREMENTS.md` — **2** (neither CORRUPT-01 nor CORRUPT-02
   ticked; 30-04's job).

**Matrix legs:** default leg (Scala 3.8.4) only, per this wave's sampling rate. The 3.3.8 leg is a
phase-gate concern for 30-04 / `/gsd:verify-work`.

## Next Phase Readiness

- **30-04** (closing): run both matrix legs (`-PscalaTestVersion=3.3.8` and default 3.8.4) sequentially,
  produce `30-GATE-EVIDENCE.md` for all four SCs, and tick CORRUPT-01 / CORRUPT-02 in `REQUIREMENTS.md`
  (the only plan that touches it). The fix is in place; both regression suites are GREEN on the default
  leg.
- **Flagged for Phase 34 / v1.5:** the pre-existing `scala.MatchError: 162` (`APPLIEDtpt`) on
  `okhttp3/Handshake.tasty` — surfaces on `OkHttpClient.Builder().build()`'s full closure, unrelated to
  CORRUPT-01/02, already on the deferred list.
- No blockers.

---
*Phase: 30-corrupted-classfile-root-cause-fix*
*Completed: 2026-09-09*

## Self-Check: PASSED

- All 4 `kettle-tasty-emitter/src/main` files + 7 test files present on disk with the changes.
- Both task commits (`05b415c`, `4fa83e0`) present in git history.
- Frozen `src/main` paths: `git diff 424ec87..HEAD` clean.
- No stale `assemble(nameTable, asts)` / `uuidBytes(nameTable, asts)` call sites anywhere in the repo.
- REQUIREMENTS.md CORRUPT unchecked count still 2 (no early tick).
