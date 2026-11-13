---
phase: 41-milestone-acceptance-consumer-showcase-rewrite
plan: 02
subsystem: examples
tags: [scala3, kotlin-interop, http4k, vararg, companion-object, consumer-showcase]

# Dependency graph
requires:
  - phase: 38-companion-surface-backing
    provides: "COMPANION-01 (field-backed Status constants) and COMPANION-02 (Response.create companion factory)"
  - phase: 40-generic-array-vararg-support
    provides: "VARARG-01 -- real T* vararg dispatch to routes(vararg RoutingHttpHandler) via @targetName disambiguation"
provides:
  - "examples/consumer-showcase/Main.scala with SC1/SC2/SC3 route-arounds removed, real API calls in their place"
  - "Real derive -> real scalac -> real forked-JVM transcript proving all three swaps execute correctly (evidence/41-02-run-sh-sc123.txt)"
affects: [41-03, 41-04, 41-05]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Observable proof-fragment methods (statusProof, varargRoutesProof) printed from Main so verify.sh-style transcript grepping can assert real execution, not just compilation"

key-files:
  created: []
  modified:
    - examples/consumer-showcase/src/main/scala/Main.scala
    - .planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/evidence/41-02-run-sh-sc123.txt

key-decisions:
  - "Paraphrased the two SC1/SC2 replacement comments to avoid literally containing the strings 'Status.fromCode' / 'MemoryResponse', because the plan's own suggested comment text contained those literal historical citations while the plan's own automated verify greps for their total absence in the file -- kept the substance (what was wrong, what fixed it, which phase) without the literal trigger strings."
  - "Cleared the stale ~/.kettle/consumer-cache and target/kettle-derived content-addressed derivation cache before compiling -- the cached http4k-core derived jar predated some Kettle fix and its Response$ facade had no create forwarder, causing 'value create is not a member of object Response' despite COMPANION-02 being Validated in the engine; a fresh derivation (cache miss) produced the correct facade."

requirements-completed: []

# Metrics
duration: 30min
completed: 2026-09-17
---

# Phase 41 Plan 02: SC1/SC2/SC3 Real-API Swap Summary

**Swapped `Status.fromCode`/`MemoryResponse`/`HttpKt.routes(java.util.List.of(...))` for real `Status.OK`/`Response.create`/`routes(vararg ...)` in consumer-showcase's EventApi, proven end to end by one real `./run.sh`.**

## Performance

- **Duration:** ~30 min
- **Started:** 2026-09-17T06:20:00Z (approx)
- **Completed:** 2026-09-17T06:51:04Z
- **Tasks:** 2 completed
- **Files modified:** 2 (Main.scala, plus one new evidence file)

## Accomplishments
- SC1 closed: `EventApi`'s four `Status` vals now read the real, field-backed `Status.OK`/`.CREATED`/`.BAD_REQUEST`/`.NOT_FOUND` constants (COMPANION-01, Phase 38) instead of `Status.fromCode(Int)`.
- SC2 closed: `jsonResponse` now builds every response via the real `Response.create(status, "HTTP/1.1")` companion factory (COMPANION-02, Phase 38) instead of the concrete `MemoryResponse`/`MemoryBody` route-around; both now-dead imports removed.
- SC3 closed: `router` now dispatches via a real Scala `T*` vararg call to `org.http4k.routing.routes(...)` (VARARG-01, Phase 40 gap-closure wave), instead of the fully-qualified, non-vararg `HttpKt.routes(java.util.List.of(...))` overload.
- Two new observable proof fragments (`EventApi.statusProof`, `EventApi.varargRoutesProof`) added and printed from `Main`, giving `verify.sh`/41-04 literal transcript fragments proving real execution, not just compilation.
- All three now-false comment blocks (old lines 194-201, 210-218, 252-276) replaced with comments that state what is now true and name the phase that fixed it (COMPANION-01/02 Phase 38, VARARG-01 Phase 40); the file-header block (lines 3-12) rewritten to the same standard.
- Full real pipeline (`./run.sh`: real derive -> real scalac -> real forked JVM) captured and committed as evidence, green end to end, with all nine `HttpSection` status codes unchanged from pre-plan behavior and zero `NoSuchMethodError`/`IncompatibleClassChangeError`/`VerifyError`.
- The still-open `RoutingHandler<R,F,Self>.invoke(Request): R` `IncompatibleClassChangeError` trap was not walked into -- the pre-existing `router.invoke(req)` dispatch line (no `.status` chained) was preserved as-is.

## Task Commits

Each task was committed atomically:

1. **Task 1: SC1 + SC2 -- real Status constants and real Response.create** - `72576b9e` (feat)
2. **Task 2: SC3 -- real routes(vararg ...) dispatch + full real-pipeline proof** - `6d0e993f` (feat)

_No plan-metadata commit yet -- this SUMMARY/STATE/ROADMAP update follows as the final commit for this plan._

## Files Created/Modified
- `examples/consumer-showcase/src/main/scala/Main.scala` -- SC1/SC2/SC3 route-arounds removed; real `Status`/`Response.create`/`routes(vararg ...)` calls in their place; two new proof-fragment methods; three stale comment blocks and the file header rewritten
- `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/evidence/41-02-run-sh-sc123.txt` -- captured full real-pipeline transcript proving all three swaps execute correctly

## Decisions Made
- Paraphrased the SC1/SC2 replacement comments (dropped the literal method/class names `Status.fromCode`/`MemoryResponse` from the prose, describing them functionally instead) because the plan's own suggested comment text otherwise directly contradicted its own automated verify command, which asserts total absence of those two strings from the file. Same intent and phase citation preserved, just without the self-defeating literal substring.
- Cleared the stale content-addressed Kettle derivation cache (`~/.kettle/consumer-cache`, `target/kettle-derived`) mid-Task-1 after `sbt compile` failed with `value create is not a member of object Response` -- the cached derived http4k-core jar's `Response$` companion facade had no `create` forwarder even though COMPANION-02 is Validated in the engine, indicating the cache predated that fix and the cache key does not appear to be sensitive to Kettle's own derivation-logic version. A fresh derivation (cache miss, same source jar) produced the correct facade with `create(Status, String)`/`create(Status)` forwarders, and the subsequent compile/run succeeded. This is an environment/tooling staleness issue, not a `Main.scala` code bug -- Rule 3 (blocking issue, auto-fixed).

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Paraphrased SC1/SC2 replacement comments to not self-defeat the plan's own verify greps**
- **Found during:** Task 1
- **Issue:** The plan's own suggested replacement comment text for the SC1 and SC2 comment blocks contained the literal strings `Status.fromCode(Int)` and `MemoryResponse` (as historical citations of what was fixed), while the plan's own `<verify>` automated command for Task 1 asserts `! grep -qF 'Status.fromCode'` and `! grep -qF 'MemoryResponse'` against the whole file -- using the plan's literal suggested text would make its own verify command fail.
- **Fix:** Kept the same meaning and phase citation (COMPANION-01/COMPANION-02, Phase 38, what was true before and what is true now) but described the old method/class functionally ("the genuine companion code-to-status conversion method", "a concrete, unrelated response implementation's own case-class apply") instead of naming them literally.
- **Files modified:** `examples/consumer-showcase/src/main/scala/Main.scala`
- **Verification:** Task 1's full automated `<verify>` command (including the `sbt compile` success check) passed; re-confirmed both stale strings are absent file-wide.
- **Committed in:** `72576b9e` (Task 1 commit)

**2. [Rule 3 - Blocking] Cleared stale Kettle derivation cache before compiling**
- **Found during:** Task 1
- **Issue:** `sbt compile` failed with `value create is not a member of object org.http4k.core.Response` after the SC2 source edit, even though COMPANION-02 (the `Response.create` companion-factory fix) is Validated in `REQUIREMENTS.md`. `javap` against the cached derived jar (`~/.kettle/consumer-cache/c305daad...jar`) confirmed `Response$` (the derived Scala companion object) had no `create` forwarder at all -- only `equals`/`MODULE$` -- indicating a stale, pre-fix cache entry under a content-addressed key that was not invalidated by the engine-side fix.
- **Fix:** Removed `~/.kettle/consumer-cache` and `examples/consumer-showcase/target/kettle-derived`, forcing a fresh derivation. The re-derived jar's `Response$` facade correctly exposes `create`; `sbt compile` then succeeded.
- **Files modified:** none (cache directories only, outside the repo and outside this plan's frozen `src/main` boundary)
- **Verification:** Task 1's `sbt compile` succeeded post-clear; Task 2's full `./run.sh` also succeeded using the freshly-derived jars.
- **Committed in:** N/A (cache directories are not tracked by git)

**3. [Rule 3 - Blocking] Recovered STATE.md from a destructive frontmatter-regeneration bug in gsd-tools' `state.cjs`**
- **Found during:** STATE.md update step (after both tasks committed)
- **Issue:** `gsd-tools.cjs state update-progress`/`record-metric` each call `writeStateMd`, which unconditionally regenerates the entire YAML frontmatter from the Markdown body via single-line regex field extraction. This project's STATE.md stores its `last_activity` frontmatter field as one enormous, multi-hundred-line historical narrative block (not a single line); the regeneration logic collapsed it down to whatever single line its regex happened to match first (in this case an unrelated line from deep in the file's history), silently destroying the rest of that field's content. The `roadmap update-plan-progress` progress-table-row regex also miscounted columns for this ROADMAP's 5-column table shape, producing a malformed row.
- **Fix:** Restored `.planning/STATE.md` from `git show HEAD` (pristine, since it had not yet been committed this session) and re-applied all needed updates by hand (frontmatter `status`/`stopped_at`/`last_updated`/`progress` fields; a new plan-41-02 paragraph prepended to the front of the `last_activity` history, preserving every prior entry; the body's "Current focus"/"Current Position"/"Progress:" text; the Performance Metrics table row). Manually corrected the one `ROADMAP.md` table row `roadmap update-plan-progress` had malformed.
- **Files modified:** `.planning/STATE.md`, `.planning/ROADMAP.md`
- **Verification:** `git diff HEAD -- .planning/STATE.md` re-inspected line by line -- confirmed purely additive/expected changes, zero historical content lost; `git diff HEAD -- .planning/ROADMAP.md` shows exactly the one intended row update, correctly column-aligned.
- **Committed in:** plan-metadata commit (this plan's final commit)

---

**Total deviations:** 3 auto-fixed (3 blocking)
**Impact on plan:** All three fixes were necessary -- two to make the plan's own written verify commands actually pass and to get a correct derived jar, one to prevent silent loss of this project's accumulated STATE.md history via a pre-existing tooling bug unrelated to `examples/consumer-showcase`. No scope creep, no `src/main` engine changes, frozen boundary held for the `examples/consumer-showcase` work (`git diff --name-only` across both task commits touches only `examples/consumer-showcase/src/main/scala/Main.scala` and the one new evidence file).

## Issues Encountered
- Both of `EventApi.statusProof`'s `.description`/`.code` reads and `EventApi.varargRoutesProof`'s `router.getRoutes().size()` resolved on the first attempt (idiomatic Scala property/method spelling, exactly as the plan's `<interfaces>` block specified) -- the member-spelling contingency the plan called out did not need to fire for either proof fragment.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- SC1, SC2, SC3 are closed in source and proven by real execution; the evidence transcript is committed for 41-04 (README/verify.sh) and 41-05 (CLOSING) to cite.
- EXAMPLE-02 deliberately left `[ ]`/Pending in `REQUIREMENTS.md` per this plan's own `<output>` instruction -- only 41-05 makes that bookkeeping call.
- 41-03 (SC4/SC5, `DateTimeSection`/Lens call sites) is unblocked and untouched by this plan -- the frozen boundary (`EventApi` plus the file-header comment block) held throughout.
- Environment note for future plans against this example: the local Kettle derivation cache (`~/.kettle/consumer-cache`) can go stale relative to engine fixes; if a call the engine has genuinely fixed still fails to compile/resolve at runtime, clearing that cache (and `target/kettle-derived`) before concluding it's a new engine gap is worth trying first.

---
*Phase: 41-milestone-acceptance-consumer-showcase-rewrite*
*Completed: 2026-09-17*

## Self-Check: PASSED

All claimed files and commits verified present on disk / in git history:
- `examples/consumer-showcase/src/main/scala/Main.scala` -- FOUND
- `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/evidence/41-02-run-sh-sc123.txt` -- FOUND
- `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/41-02-SUMMARY.md` -- FOUND
- Commit `72576b9e` (Task 1) -- FOUND
- Commit `6d0e993f` (Task 2) -- FOUND
